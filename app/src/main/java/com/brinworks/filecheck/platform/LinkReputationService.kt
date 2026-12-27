package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.engine.LinkReputationRules
import com.brinworks.filecheck.engine.LinkSanitizer
import com.brinworks.filecheck.engine.ReputationCaution
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.zip.GZIPInputStream

/**
 * V6.9 링크 평판 조회 — 키 없이 되는 것과 무료 키를 넣었을 때만 되는 것을 나눠 부른다.
 * ① 도메인 등록 나이(RDAP, 키 불필요): 등록한 지 [LinkReputationRules.MIN_DOMAIN_AGE_DAYS]일 미만이면 주의.
 * ② abuse.ch URLhaus host 조회(무료 Auth-Key): 악성코드 배포 호스트로 등록돼 있으면 주의.
 * ③ Google Safe Browsing v4 Lookup(무료 API 키): 위협 목록 일치 시 주의.
 *
 * 보내는 값은 도메인(호스트)과 정제된 경로뿐이다. 쿼리스트링·발신번호·문자 본문은 보내지 않는다.
 * 어느 조회든 실패하면 조용히 null(오프라인 안전) — 기존 목록·AI 판정만으로 계속 동작한다.
 * 키는 AI 키와 마찬가지로 이 기기 SharedPreferences에만 저장하고 외부로 보내지 않는다.
 */
class LinkReputationService(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    var safeBrowsingKey: String
        get() = prefs.getString(KEY_SAFE_BROWSING, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SAFE_BROWSING, value.trim()).apply()

    var abuseChKey: String
        get() = prefs.getString(KEY_ABUSE_CH, "") ?: ""
        set(value) = prefs.edit().putString(KEY_ABUSE_CH, value.trim()).apply()

    var domainAgeEnabled: Boolean
        get() = prefs.getBoolean(KEY_DOMAIN_AGE, true)
        set(value) = prefs.edit().putBoolean(KEY_DOMAIN_AGE, value).apply()

    fun isSafeBrowsingConfigured(): Boolean = safeBrowsingKey.isNotBlank()
    fun isUrlhausConfigured(): Boolean = abuseChKey.isNotBlank()

    fun isEnabled(): Boolean = domainAgeEnabled || isSafeBrowsingConfigured() || isUrlhausConfigured()

    /** 설정 대화상자 요약 한 줄. */
    fun summary(): String {
        val age = if (domainAgeEnabled) "도메인 나이 조회 켜짐" else "도메인 나이 조회 꺼짐"
        val sb = if (isSafeBrowsingConfigured()) "Safe Browsing 설정됨" else "Safe Browsing 사용 안 함"
        val uh = if (isUrlhausConfigured()) "URLhaus 설정됨" else "URLhaus 사용 안 함"
        return "$age · $sb · $uh"
    }

    /** 블로킹. IO 스레드에서 호출한다. 찾은 단서가 없으면 null. */
    fun lookup(host: String, path: String): ReputationCaution? {
        val h = LinkSanitizer.normalizeHost(host)
        if (h.isEmpty() || !h.contains('.') || LinkSanitizer.isIpHost(h)) return null
        if (domainAgeEnabled) {
            lookupDomainAge(h)?.let { return it }
        }
        if (isUrlhausConfigured()) {
            lookupUrlhaus(h)?.let { return it }
        }
        if (isSafeBrowsingConfigured()) {
            lookupSafeBrowsing(h, path)?.let { return it }
        }
        return null
    }

    /** RDAP(rdap.org)에 등록 도메인만 물어 등록 시각을 본다. */
    private fun lookupDomainAge(host: String): ReputationCaution? {
        val domain = LinkSanitizer.registrableDomain(host)
        if (domain.isEmpty() || !domain.contains('.')) return null
        val body = try {
            http("GET", "$RDAP_URL/domain/$domain", null, mapOf("Accept" to "application/rdap+json"), CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS)
        } catch (_: Exception) {
            return null
        }
        val reason = LinkReputationRules.youngDomainCaution(body, domain, System.currentTimeMillis()) ?: return null
        return ReputationCaution(reason, "도메인 등록 나이(RDAP)")
    }

    /** abuse.ch URLhaus host 조회 — 호스트만 보낸다. */
    private fun lookupUrlhaus(host: String): ReputationCaution? {
        val key = abuseChKey
        if (key.isBlank()) return null
        val form = "host=" + URLEncoder.encode(host, "UTF-8")
        val body = try {
            http(
                "POST", URLHAUS_URL, form,
                mapOf("Content-Type" to "application/x-www-form-urlencoded", "Auth-Key" to key),
                CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS
            )
        } catch (_: Exception) {
            return null
        }
        val reason = LinkReputationRules.urlhausCaution(body) ?: return null
        return ReputationCaution(reason, "URLhaus 호스트 조회")
    }

    /** Google Safe Browsing v4 threatMatches:find — 호스트와 정제된 경로만 보낸다(쿼리스트링 제외). */
    private fun lookupSafeBrowsing(host: String, path: String): ReputationCaution? {
        val key = safeBrowsingKey
        if (key.isBlank()) return null
        val cleanPath = if (path.startsWith("/")) path else if (path.isEmpty()) "" else "/$path"
        val target = "https://$host$cleanPath"
        val payload = JSONObject()
            .put("client", JSONObject().put("clientId", "brinworks-filecheck").put("clientVersion", "6.9.0"))
            .put(
                "threatInfo",
                JSONObject()
                    .put("threatTypes", JSONArray().put("MALWARE").put("SOCIAL_ENGINEERING").put("UNWANTED_SOFTWARE").put("POTENTIALLY_HARMFUL_APPLICATION"))
                    .put("platformTypes", JSONArray().put("ANY_PLATFORM"))
                    .put("threatEntryTypes", JSONArray().put("URL"))
                    .put("threatEntries", JSONArray().put(JSONObject().put("url", target)))
            )
            .toString()
        val url = "$SAFE_BROWSING_URL?key=" + URLEncoder.encode(key, "UTF-8")
        val body = try {
            http(
                "POST", url, payload,
                mapOf("Content-Type" to "application/json; charset=utf-8"),
                CONNECT_TIMEOUT_MS, READ_TIMEOUT_MS
            )
        } catch (_: Exception) {
            return null
        }
        val reason = LinkReputationRules.safeBrowsingCaution(body) ?: return null
        return ReputationCaution(reason, "Google Safe Browsing 조회")
    }

    private fun http(
        method: String,
        url: String,
        body: String?,
        headers: Map<String, String>,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = method
            conn.connectTimeout = connectTimeoutMs
            conn.readTimeout = readTimeoutMs
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Accept-Encoding", "gzip")
            conn.setRequestProperty("User-Agent", "brinworks-filecheck/2.0")
            for ((k, v) in headers) conn.setRequestProperty(k, v)
            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            }
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code")
            val stream = conn.inputStream
            val gz = (conn.contentEncoding ?: "").contains("gzip", ignoreCase = true)
            return stream.use { input ->
                val s = if (gz) GZIPInputStream(input) else input
                val out = ByteArrayOutputStream()
                val buf = ByteArray(16 * 1024)
                var total = 0
                while (true) {
                    val n = s.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > MAX_RESPONSE_BYTES) throw IllegalStateException("응답이 너무 큽니다")
                    out.write(buf, 0, n)
                }
                out.toByteArray().toString(Charsets.UTF_8)
            }
        } finally {
            conn.disconnect()
        }
    }

    companion object {
        private const val PREFS = "link_reputation"
        private const val KEY_SAFE_BROWSING = "safe_browsing_key"
        private const val KEY_ABUSE_CH = "abuse_ch_key"
        private const val KEY_DOMAIN_AGE = "domain_age_enabled"
        private const val RDAP_URL = "https://rdap.org"
        private const val URLHAUS_URL = "https://urlhaus-api.abuse.ch/v1/host/"
        private const val SAFE_BROWSING_URL = "https://safebrowsing.googleapis.com/v4/threatMatches:find"
        private const val CONNECT_TIMEOUT_MS = 4000
        private const val READ_TIMEOUT_MS = 5000
        private const val MAX_RESPONSE_BYTES = 512 * 1024
    }
}
