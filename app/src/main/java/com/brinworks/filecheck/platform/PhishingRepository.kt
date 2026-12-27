package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.engine.PhishingSet
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.zip.GZIPInputStream

/**
 * 피싱 도메인 목록을 앱 내부(assets 동봉분 → 갱신본)에서 읽고, 하루 한 번 새로 받는다.
 * V6.9: 여러 무료 목록을 합쳐 매일 만든 GitHub Pages 미러(phishing.json)를 먼저 받고,
 * 미러가 실패할 때만 OpenPhish 무료 피드(https://openphish.com/feed.txt)를 직접 받는다.
 * (미러에는 OpenPhish·URLhaus 도메인·PhishTank 등 합본이 들어 있어, 직접 피드만 받으면 목록이 줄어든다.)
 * 보내는 데이터는 없다.
 */
class PhishingRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val activeFile = File(context.filesDir, "phishing.json")

    val feedUrl: String = PhishingSet.SOURCE_URL
    val mirrorUrl: String = "https://kazu6700-crypto.github.io/filecheck/phishing.json"

    data class Loaded(val set: PhishingSet, val fromActive: Boolean)

    sealed class UpdateResult {
        data class Updated(val set: PhishingSet) : UpdateResult()
        data class UpToDate(val set: PhishingSet) : UpdateResult()
        data class Failed(val message: String) : UpdateResult()
    }

    fun load(): Loaded? {
        if (activeFile.exists()) {
            try {
                return Loaded(PhishingSet.parse(activeFile.readText(Charsets.UTF_8)), true)
            } catch (_: Exception) {
                try {
                    activeFile.delete()
                } catch (_: Exception) {
                }
            }
        }
        return try {
            val text = context.assets.open(ASSET_NAME).use { it.readBytes().toString(Charsets.UTF_8) }
            Loaded(PhishingSet.parse(text), false)
        } catch (_: Exception) {
            null
        }
    }

    var lastCheckMillis: Long
        get() = prefs.getLong(KEY_LAST_CHECK, 0L)
        private set(value) = prefs.edit().putLong(KEY_LAST_CHECK, value).apply()

    var lastSuccessMillis: Long
        get() = prefs.getLong(KEY_LAST_SUCCESS, 0L)
        private set(value) = prefs.edit().putLong(KEY_LAST_SUCCESS, value).apply()

    fun isDue(nowMillis: Long): Boolean = nowMillis - lastCheckMillis >= CHECK_INTERVAL_MS

    /** 새 피드를 받아 호스트 목록으로 바꾼다. 실패하면 저장된 목록은 그대로 둔다. */
    fun checkForUpdate(): UpdateResult {
        val now = System.currentTimeMillis()
        lastCheckMillis = now
        var remote: PhishingSet? = null
        var lastError = "network error"
        // 1) GitHub Pages 미러(무료 목록 합본 JSON) 우선
        try {
            val text = fetchText(mirrorUrl)
            val set = PhishingSet.parse(text)
            if (set.hosts.isNotEmpty()) remote = set else lastError = "빈 목록"
        } catch (e: Exception) {
            lastError = e.message ?: "network error"
        }
        // 2) 미러 실패 시 OpenPhish 무료 피드 직접
        if (remote == null) {
            try {
                val text = fetchText(feedUrl)
                val set = PhishingSet.fromOpenPhishText(text, versionOf(now), isoUtc(now))
                if (set.hosts.isNotEmpty()) {
                    remote = set
                } else {
                    lastError = "빈 피드"
                }
            } catch (e: Exception) {
                lastError = e.message ?: lastError
            }
        }
        val fresh = remote ?: return UpdateResult.Failed(lastError)
        val local = load()
        if (local != null) {
            val same = local.set.hosts == fresh.hosts
            if (same) return UpdateResult.UpToDate(local.set)
        }
        return try {
            val tmp = File(context.filesDir, "phishing.json.tmp")
            tmp.writeText(fresh.toJson(), Charsets.UTF_8)
            if (activeFile.exists()) activeFile.delete()
            if (!tmp.renameTo(activeFile)) {
                tmp.copyTo(activeFile, overwrite = true)
                tmp.delete()
            }
            lastSuccessMillis = now
            UpdateResult.Updated(fresh)
        } catch (_: Exception) {
            UpdateResult.Failed("저장 실패")
        }
    }

    private fun fetchText(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 8000
            conn.readTimeout = 20000
            conn.setRequestProperty("Accept", "*/*")
            conn.setRequestProperty("Accept-Encoding", "gzip")
            conn.setRequestProperty("User-Agent", "brinworks-filecheck/2.0")
            val code = conn.responseCode
            if (code != 200) throw IllegalStateException("HTTP $code")
            val encoding = conn.contentEncoding
            val raw = conn.inputStream.use { input ->
                val stream = if (encoding != null && encoding.contains("gzip", ignoreCase = true)) GZIPInputStream(input) else input
                val out = ByteArrayOutputStream()
                val buf = ByteArray(32 * 1024)
                var total = 0L
                while (true) {
                    val n = stream.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > MAX_BYTES) throw IllegalStateException("목록이 너무 큽니다")
                    out.write(buf, 0, n)
                }
                out.toByteArray()
            }
            return raw.toString(Charsets.UTF_8)
        } finally {
            conn.disconnect()
        }
    }

    private fun versionOf(ms: Long): String {
        val f = SimpleDateFormat("yyyy.MM.dd", Locale.US)
        f.timeZone = TimeZone.getTimeZone("Asia/Seoul")
        return f.format(Date(ms))
    }

    private fun isoUtc(ms: Long): String {
        val f = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        f.timeZone = TimeZone.getTimeZone("UTC")
        return f.format(Date(ms))
    }

    companion object {
        private const val PREFS = "filecheck_phishing"
        private const val KEY_LAST_CHECK = "last_check_ms"
        private const val KEY_LAST_SUCCESS = "last_success_ms"
        private const val ASSET_NAME = "phishing.json"
        private const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
        private const val MAX_BYTES = 8L * 1024 * 1024
    }
}
