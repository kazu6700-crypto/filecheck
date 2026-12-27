package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.engine.OnDeviceApkModel
import com.brinworks.filecheck.engine.OnDeviceUrlModel
import org.json.JSONObject
import java.io.ByteArrayOutputStream

/**
 * V8.0 온디바이스 AI 모델(v1) 로더.
 *
 * - assets/ai/model_url_v1.json · assets/ai/model_apk_v1.json 을 읽어
 *   스키마·특징 버전·파일 크기·임계값·배열 길이를 검증한 뒤 모델을 만듭니다.
 * - 서버·네트워크를 쓰지 않습니다(완전 오프라인 · 유지비 0원).
 * - 모델 파일에는 실행 코드가 없습니다(가중치·숫자·문자열 상수만).
 * - 검증에 실패하면 null을 돌려주고, 앱은 기존 규칙(화이트리스트·목록·평판·온라인 AI)만으로 계속 동작합니다.
 */
class OnDeviceModelRepository(private val context: Context) {

    fun urlModel(): OnDeviceUrlModel? = loadUrlModel(context)

    fun apkModel(): OnDeviceApkModel? = loadApkModel(context)

    companion object {
        const val ASSET_URL = "ai/model_url_v1.json"
        const val ASSET_APK = "ai/model_apk_v1.json"
        const val MAX_URL_BYTES = 100 * 1024
        const val MAX_APK_BYTES = 50 * 1024
        const val MAX_ARRAY_ENTRIES = 500
        const val MAX_FEATURES = 100
        const val MAX_GROUPS = 64
        const val MIN_THRESHOLD = 0.5
        const val MAX_THRESHOLD = 0.999

        @Volatile private var cachedUrl: OnDeviceUrlModel? = null
        @Volatile private var cachedApk: OnDeviceApkModel? = null
        @Volatile private var urlAttempted = false
        @Volatile private var apkAttempted = false

        fun loadUrlModel(context: Context): OnDeviceUrlModel? {
            if (urlAttempted) return cachedUrl
            synchronized(this) {
                if (!urlAttempted) {
                    cachedUrl = try {
                        val text = readAsset(context, ASSET_URL, MAX_URL_BYTES) ?: ""
                        parseUrlModel(text)
                    } catch (_: Exception) {
                        null
                    }
                    urlAttempted = true
                }
            }
            return cachedUrl
        }

        fun loadApkModel(context: Context): OnDeviceApkModel? {
            if (apkAttempted) return cachedApk
            synchronized(this) {
                if (!apkAttempted) {
                    cachedApk = try {
                        val text = readAsset(context, ASSET_APK, MAX_APK_BYTES) ?: ""
                        parseApkModel(text)
                    } catch (_: Exception) {
                        null
                    }
                    apkAttempted = true
                }
            }
            return cachedApk
        }

        /** 테스트에서 캐시를 비울 때 씁니다. */
        fun clearCacheForTest() {
            cachedUrl = null
            cachedApk = null
            urlAttempted = false
            apkAttempted = false
        }

        private fun readAsset(context: Context, name: String, maxBytes: Int): String? {
            return context.assets.open(name).use { input ->
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8 * 1024)
                var total = 0
                while (true) {
                    val n = input.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > maxBytes) return null
                    out.write(buf, 0, n)
                }
                out.toString("UTF-8")
            }
        }

        /** URL 모델 JSON 문자열을 검증하고 모델을 만듭니다. 하나라도 어긋나면 null. */
        fun parseUrlModel(text: String): OnDeviceUrlModel? {
            if (text.isBlank() || text.toByteArray(Charsets.UTF_8).size > MAX_URL_BYTES) return null
            return try {
                val doc = JSONObject(text)
                if (doc.optString("schema") != OnDeviceUrlModel.SCHEMA) return null
                if (doc.optString("feature_version") != OnDeviceUrlModel.FEATURE_VERSION) return null
                if (!doc.has("intercept") || !doc.getDouble("intercept").isFinite()) return null
                val features = doc.optJSONArray("features") ?: return null
                if (features.length() !in 1..MAX_FEATURES) return null
                for (i in 0 until features.length()) {
                    val o = features.optJSONObject(i) ?: return null
                    if (o.optString("name").isBlank()) return null
                    if (!o.has("weight") || !o.getDouble("weight").isFinite()) return null
                }
                val th = doc.optJSONObject("thresholds") ?: return null
                val def = th.optDouble("default", Double.NaN)
                val strict = th.optDouble("fpr_0.1pct", Double.NaN)
                if (!validThreshold(def) || !validThreshold(strict)) return null
                val table = doc.optJSONObject("tld_risk_feature")?.optJSONObject("table") ?: return null
                if (table.length() > MAX_ARRAY_ENTRIES) return null
                val keys = table.keys()
                while (keys.hasNext()) {
                    val v = table.optDouble(keys.next(), Double.NaN)
                    if (!v.isFinite()) return null
                }
                val constants = doc.optJSONObject("constants") ?: return null
                val cKeys = constants.keys()
                while (cKeys.hasNext()) {
                    val arr = constants.optJSONArray(cKeys.next()) ?: return null
                    if (arr.length() > MAX_ARRAY_ENTRIES) return null
                }
                OnDeviceUrlModel(doc)
            } catch (_: Exception) {
                null
            }
        }

        /** APK 권한 모델 JSON 문자열을 검증하고 모델을 만듭니다. 하나라도 어긋나면 null. */
        fun parseApkModel(text: String): OnDeviceApkModel? {
            if (text.isBlank() || text.toByteArray(Charsets.UTF_8).size > MAX_APK_BYTES) return null
            return try {
                val doc = JSONObject(text)
                if (doc.optString("schema") != OnDeviceApkModel.SCHEMA) return null
                if (doc.optString("feature_version") != OnDeviceApkModel.FEATURE_VERSION) return null
                if (!doc.has("intercept") || !doc.getDouble("intercept").isFinite()) return null
                val features = doc.optJSONArray("features") ?: return null
                if (features.length() !in 1..MAX_FEATURES) return null
                for (i in 0 until features.length()) {
                    val o = features.optJSONObject(i) ?: return null
                    if (o.optString("name").isBlank()) return null
                    if (!o.has("weight") || !o.getDouble("weight").isFinite()) return null
                }
                val th = doc.optJSONObject("thresholds") ?: return null
                if (!validThreshold(th.optDouble("default", Double.NaN))) return null
                val groups = doc.optJSONObject("permission_groups") ?: return null
                if (groups.length() !in 1..MAX_GROUPS) return null
                val gKeys = groups.keys()
                while (gKeys.hasNext()) {
                    val arr = groups.optJSONArray(gKeys.next()) ?: return null
                    if (arr.length() > MAX_ARRAY_ENTRIES) return null
                }
                val danger = doc.optJSONArray("dangerous_groups") ?: return null
                if (danger.length() > MAX_GROUPS) return null
                OnDeviceApkModel(doc)
            } catch (_: Exception) {
                null
            }
        }

        private fun validThreshold(v: Double): Boolean = v.isFinite() && v in MIN_THRESHOLD..MAX_THRESHOLD
    }
}
