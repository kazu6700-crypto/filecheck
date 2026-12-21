package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.engine.SignatureSet
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/**
 * signatures.json을 앱 내부 저장소(assets 동봉분 → 갱신본)에서 읽고,
 * GitHub Pages에서 HTTPS로 새 버전을 받아 교체한다. 보내는 데이터는 없다.
 */
class SignatureRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val activeFile = File(context.filesDir, "signatures.json")

    val remoteUrl: String = "https://kazu6700-crypto.github.io/filecheck/signatures.json"

    data class Loaded(val set: SignatureSet, val fromActive: Boolean)

    sealed class UpdateResult {
        data class Updated(val set: SignatureSet) : UpdateResult()
        data class UpToDate(val set: SignatureSet) : UpdateResult()
        data class Failed(val message: String) : UpdateResult()
    }

    fun load(): Loaded? {
        if (activeFile.exists()) {
            try {
                return Loaded(SignatureSet.parse(activeFile.readText(Charsets.UTF_8)), true)
            } catch (_: Exception) {
                try {
                    activeFile.delete()
                } catch (_: Exception) {
                }
            }
        }
        return try {
            val text = context.assets.open(ASSET_NAME).use { it.readBytes().toString(Charsets.UTF_8) }
            Loaded(SignatureSet.parse(text), false)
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

    /** 새 버전을 확인하고, 있으면 받아 교체한다. 실패하면 저장된 목록은 그대로 둔다. */
    fun checkForUpdate(): UpdateResult {
        val now = System.currentTimeMillis()
        lastCheckMillis = now
        val body: String = try {
            fetch(remoteUrl)
        } catch (e: Exception) {
            return UpdateResult.Failed(e.message ?: "network error")
        }
        val remote: SignatureSet = try {
            SignatureSet.parse(body)
        } catch (e: Exception) {
            return UpdateResult.Failed("응답 형식 오류")
        }
        val local = load()
        if (local != null && local.fromActive &&
            local.set.generatedAt == remote.generatedAt && local.set.count == remote.count
        ) {
            return UpdateResult.UpToDate(local.set)
        }
        if (local != null && !local.fromActive && remote.generatedAt <= local.set.generatedAt &&
            remote.count == local.set.count
        ) {
            return UpdateResult.UpToDate(local.set)
        }
        return try {
            val tmp = File(context.filesDir, "signatures.json.tmp")
            tmp.writeText(body, Charsets.UTF_8)
            if (activeFile.exists()) activeFile.delete()
            if (!tmp.renameTo(activeFile)) {
                tmp.copyTo(activeFile, overwrite = true)
                tmp.delete()
            }
            lastSuccessMillis = now
            UpdateResult.Updated(remote)
        } catch (e: Exception) {
            UpdateResult.Failed("저장 실패")
        }
    }

    private fun fetch(url: String): String {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 8000
            conn.readTimeout = 20000
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("Accept-Encoding", "gzip")
            conn.setRequestProperty("User-Agent", "brinworks-filecheck/1.0")
            val code = conn.responseCode
            if (code != 200) throw IllegalStateException("HTTP $code")
            val encoding = conn.contentEncoding
            val raw = conn.inputStream.use { input ->
                val stream = if (encoding != null && encoding.contains("gzip", ignoreCase = true)) GZIPInputStream(input) else input
                val out = ByteArrayOutputStream()
                val buf = ByteArray(64 * 1024)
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

    companion object {
        private const val PREFS = "filecheck_sig"
        private const val KEY_LAST_CHECK = "last_check_ms"
        private const val KEY_LAST_SUCCESS = "last_success_ms"
        private const val ASSET_NAME = "signatures.json"
        private const val CHECK_INTERVAL_MS = 24L * 60 * 60 * 1000
        private const val MAX_BYTES = 32L * 1024 * 1024
    }
}
