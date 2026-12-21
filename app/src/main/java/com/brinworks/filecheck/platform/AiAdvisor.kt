package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.engine.AiCandidate
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/**
 * 해시로 결론이 나지 않은 항목의 메타데이터만 무료 한도 AI API에 보내
 * '주의 + 한 줄 이유'를 받는다. 실패해도 검사는 계속 동작한다.
 * API 키는 기기 내부 SharedPreferences에만 저장하고 GitHub 등 외부로 보내지 않는다.
 */
class AiAdvisor(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val cacheFile = File(context.filesDir, "ai_cache.json")

    sealed class Result {
        data class Ok(val cautions: Map<String, String>) : Result()
        data class Failed(val message: String) : Result()
        object NotConfigured : Result()
    }

    var provider: String
        get() = prefs.getString(KEY_PROVIDER, PROVIDER_NONE) ?: PROVIDER_NONE
        set(value) = prefs.edit().putString(KEY_PROVIDER, value).apply()

    var apiKey: String
        get() = prefs.getString(KEY_API_KEY, "") ?: ""
        set(value) = prefs.edit().putString(KEY_API_KEY, value.trim()).apply()

    var model: String
        get() {
            val saved = prefs.getString(KEY_MODEL, "") ?: ""
            return if (saved.isNotBlank()) saved else defaultModel(provider)
        }
        set(value) = prefs.edit().putString(KEY_MODEL, value.trim()).apply()

    fun isConfigured(): Boolean = provider != PROVIDER_NONE && apiKey.isNotBlank()

    fun defaultModel(p: String): String = when (p) {
        // 모델 이름은 자주 바뀝니다. 설정 화면에서 직접 바꿀 수 있습니다. (2026-12 기준 무료 한도 모델)
        PROVIDER_GEMINI -> "gemini-3.5-flash-lite"
        PROVIDER_GROQ -> "openai/gpt-oss-20b"
        PROVIDER_OPENROUTER -> "openrouter/free"
        else -> ""
    }

    fun providerLabel(p: String): String = when (p) {
        PROVIDER_GEMINI -> "Google Gemini API (무료 한도 키)"
        PROVIDER_GROQ -> "Groq API (무료 한도 키)"
        PROVIDER_OPENROUTER -> "OpenRouter (무료 모델)"
        else -> "사용 안 함"
    }

    /** 후보 중 캐시에 없는 항목만 호출하고, 전체 후보에 대한 주의(키→이유) 맵을 돌려준다. */
    fun evaluate(candidates: List<AiCandidate>): Result {
        if (!isConfigured()) return Result.NotConfigured
        if (candidates.isEmpty()) return Result.Ok(emptyMap())

        val cache = loadCache()
        val need = candidates.filter { !cache.has(it.key) }
        val fresh = HashMap<String, String>() // key -> reason (빈 문자열이면 주의 아님)
        if (need.isNotEmpty()) {
            val responseText: String = try {
                callProvider(need)
            } catch (e: Exception) {
                return Result.Failed(e.message ?: "AI 호출 실패")
            }
            val parsed = try {
                parseResponse(responseText, need.size)
            } catch (e: Exception) {
                return Result.Failed("AI 응답 해석 실패")
            }
            for ((id, pair) in parsed) {
                val c = need[id - 1]
                fresh[c.key] = if (pair.first) (pair.second.ifBlank { "메타데이터 기준으로 주의가 필요합니다." }) else ""
            }
            if (fresh.isNotEmpty()) {
                for ((k, v) in fresh) cache.put(k, JSONObject().put("reason", v).put("ts", System.currentTimeMillis()))
                saveCache(cache)
            }
        }

        val out = HashMap<String, String>()
        for (c in candidates) {
            val reason: String? = when {
                cache.has(c.key) -> cache.optJSONObject(c.key)?.optString("reason", "") ?: ""
                fresh.containsKey(c.key) -> fresh[c.key]
                else -> null
            }
            if (!reason.isNullOrBlank()) out[c.key] = reason
        }
        return Result.Ok(out)
    }

    private fun callProvider(items: List<AiCandidate>): String {
        val lines = items.mapIndexed { i, c -> "${i + 1}. ${c.payload.toString()}" }.joinToString("\n")
        val prompt = buildString {
            append("너는 안드로이드 파일·앱의 메타데이터만 보고 주의 여부를 추정하는 보조 판단자다.\n")
            append("규칙:\n")
            append("1) '위험', '감염', '악성', '안전'이라고 단정하지 않는다. '주의' 여부만 추정한다.\n")
            append("2) 각 항목에 주의할 단서가 있으면 cautious=true 와 한국어 한 줄 이유(40자 이내), 없으면 cautious=false, reason=\"\".\n")
            append("3) 반드시 JSON 배열만 출력한다. 예: [{\"id\":1,\"cautious\":true,\"reason\":\"실행 파일인데 확장자가 .jpg입니다\"}]\n")
            append("4) 모든 id에 대해 하나씩 답한다.\n\n항목:\n")
            append(lines)
        }
        return callPrompt(prompt)
    }

    private fun callPrompt(prompt: String): String {
        val key = apiKey
        val p = provider
        val m = model
        return when (p) {
            PROVIDER_GEMINI -> {
                val url = "https://generativelanguage.googleapis.com/v1beta/models/$m:generateContent"
                val body = JSONObject()
                    .put("contents", JSONArray().put(JSONObject().put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
                    .put("generationConfig", JSONObject().put("temperature", 0).put("responseMimeType", "application/json"))
                val resp = postJson(url, body.toString(), mapOf("x-goog-api-key" to key))
                val root = JSONObject(resp)
                root.getJSONArray("candidates").getJSONObject(0).getJSONObject("content")
                    .getJSONArray("parts").getJSONObject(0).getString("text")
            }

            PROVIDER_GROQ, PROVIDER_OPENROUTER -> {
                val url = if (p == PROVIDER_GROQ) "https://api.groq.com/openai/v1/chat/completions"
                else "https://openrouter.ai/api/v1/chat/completions"
                val body = JSONObject()
                    .put("model", m)
                    .put("temperature", 0)
                    .put(
                        "messages",
                        JSONArray().put(JSONObject().put("role", "user").put("content", prompt))
                    )
                val resp = postJson(url, body.toString(), mapOf("Authorization" to "Bearer $key"))
                val root = JSONObject(resp)
                root.getJSONArray("choices").getJSONObject(0).getJSONObject("message").getString("content")
            }

            else -> throw IllegalStateException("AI 제공자가 설정되지 않았습니다.")
        }
    }

    sealed class LinkResult {
        data class Ok(val cautious: Boolean, val reason: String) : LinkResult()
        data class Failed(val message: String) : LinkResult()
        object NotConfigured : LinkResult()
    }

    /**
     * 문자 링크의 호스트와 경로만 보내 피싱 여부를 '추정'한다.
     * 쿼리스트링·발신번호·문자 본문은 절대 보내지 않는다.
     */
    fun evaluateLink(host: String, path: String): LinkResult {
        if (!isConfigured()) return LinkResult.NotConfigured
        val cleanPath = if (path.startsWith("/")) path else if (path.isEmpty()) "" else "/$path"
        val target = "https://$host$cleanPath"
        val prompt = buildString {
            append("너는 문자에 포함된 링크의 호스트와 경로만 보고 피싱 여부를 '추정'하는 보조 판단자다.\n")
            append("규칙:\n")
            append("1) '위험', '악성', '안전'이라고 단정하지 않는다. '주의' 여부만 추정한다.\n")
            append("2) 호스트가 최근 생성된 유사 도메인·낯선 도메인·금융 사칭·단축 링크 등 의심 단서가 있으면 cautious=true와 한국어 한 줄 이유(40자 이내), 아니면 cautious=false, reason=\"\".\n")
            append("3) 반드시 JSON 객체만 출력한다. 예: {\"cautious\":true,\"reason\":\"은행을 사칭하는 낯선 도메인입니다\"}\n\n")
            append("주소(호스트+경로만): ").append(target)
        }
        return try {
            val text = callPrompt(prompt)
            val start = text.indexOf('{')
            val end = text.lastIndexOf('}')
            if (start < 0 || end <= start) return LinkResult.Failed("AI 응답 해석 실패")
            val o = JSONObject(text.substring(start, end + 1))
            val cautious = o.optBoolean("cautious", false)
            val reason = o.optString("reason", "").trim().take(80)
            LinkResult.Ok(cautious && reason.isNotBlank(), reason)
        } catch (e: Exception) {
            LinkResult.Failed(e.message ?: "AI 호출 실패")
        }
    }

    private fun postJson(url: String, body: String, headers: Map<String, String>): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 10000
            conn.readTimeout = 30000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Accept-Encoding", "gzip")
            conn.setRequestProperty("User-Agent", "brinworks-filecheck/2.0")
            for ((k, v) in headers) conn.setRequestProperty(k, v)
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.use { input ->
                val s = if ((conn.contentEncoding ?: "").contains("gzip", ignoreCase = true)) GZIPInputStream(input) else input
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val n = s.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > 4 * 1024 * 1024) throw IllegalStateException("AI 응답이 너무 큽니다")
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            } ?: ByteArray(0)
            val text = raw.toString(Charsets.UTF_8)
            if (code !in 200..299) throw IllegalStateException("AI API 오류(HTTP $code)")
            return text
        } finally {
            conn.disconnect()
        }
    }

    /** (id → cautious, reason). 본문에서 첫 '['부터 마지막 ']'까지만 해석한다. */
    private fun parseResponse(text: String, maxId: Int): Map<Int, Pair<Boolean, String>> {
        val start = text.indexOf('[')
        val end = text.lastIndexOf(']')
        if (start < 0 || end <= start) throw IllegalArgumentException("JSON 배열이 없습니다.")
        val arr = JSONArray(text.substring(start, end + 1))
        val out = HashMap<Int, Pair<Boolean, String>>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optInt("id", -1)
            if (id !in 1..maxId) continue
            val cautious = o.optBoolean("cautious", false)
            val reason = o.optString("reason", "").trim().take(120)
            out[id] = Pair(cautious, reason)
        }
        return out
    }

    private fun loadCache(): JSONObject {
        return try {
            if (cacheFile.exists()) JSONObject(cacheFile.readText(Charsets.UTF_8)) else JSONObject()
        } catch (_: Exception) {
            JSONObject()
        }
    }

    private fun saveCache(cache: JSONObject) {
        try {
            val tmp = File(context.filesDir, "ai_cache.json.tmp")
            tmp.writeText(cache.toString(), Charsets.UTF_8)
            if (cacheFile.exists()) cacheFile.delete()
            if (!tmp.renameTo(cacheFile)) {
                tmp.copyTo(cacheFile, overwrite = true)
                tmp.delete()
            }
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val PREFS = "ai_cfg"
        private const val KEY_PROVIDER = "provider"
        private const val KEY_API_KEY = "api_key"
        private const val KEY_MODEL = "model"
        const val PROVIDER_NONE = "none"
        const val PROVIDER_GEMINI = "gemini"
        const val PROVIDER_GROQ = "groq"
        const val PROVIDER_OPENROUTER = "openrouter"
    }
}
