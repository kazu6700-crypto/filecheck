package com.brinworks.filecheck.engine

import org.json.JSONObject
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

/**
 * V8.0 브린가드 온디바이스 APK 권한 위험 모델 v1 (오프라인 AI 보조 판정).
 *
 * - 입력: AppRecord.requestedPermissions (문자열 목록)만. 패키지 이름·파일 내용은 쓰지 않는다.
 * - 모델: assets/ai/model_apk_v1.json (약 12KB, 로지스틱 회귀, 순수 Kotlin 추론)
 * - 호출 규칙: 시스템 앱 제외, 자사 서명(TrustedSigners)·신뢰 게시자(삼성·구글·카카오·네이버 등) 제외,
 *   해시 일치(확인된 위협)와는 별개. '주의(AI 보조 판정 · 오프라인 추정)'에만 쓴다.
 * - V7.0 '이 앱은 안전해요' 예외(SafeExemption, CAUTION만)가 있는 앱에는 AI 주의를 내린다.
 * - 네트워크·외부 호출 없음. 기기 안에서만 계산한다(유지비 0원).
 *
 * out_v2/apk_parity_vectors.json(46건)의 golden vector로 Python 학습 구현과
 * score ±0.0002 이내인지 OnDeviceModelParityTest가 검증한다.
 */
class OnDeviceApkModel(private val doc: JSONObject) {

    data class Reason(val feature: String, val contribution: Double, val text: String)
    data class Result(val score: Double, val flagged: Boolean, val flaggedSensitive: Boolean, val flaggedF1Max: Boolean, val topReasons: List<Reason>)

    private val features: List<Pair<String, Double>> = buildList {
        val arr = doc.getJSONArray("features")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            add(o.getString("name") to o.getDouble("weight"))
        }
    }
    private val reasons: Map<String, String> = buildMap {
        val arr = doc.getJSONArray("features")
        for (i in 0 until arr.length()) {
            val o = arr.getJSONObject(i)
            put(o.getString("name"), o.optString("reason", o.getString("name")))
        }
    }
    private val intercept: Double = doc.getDouble("intercept")
    private val groups: Map<String, List<String>> = buildMap {
        val g = doc.getJSONObject("permission_groups")
        for (k in g.keys()) {
            val a = g.getJSONArray(k)
            put(k, List(a.length()) { a.getString(it) })
        }
    }
    private val dangerousGroups: List<String> = doc.getJSONArray("dangerous_groups").let { a -> List(a.length()) { a.getString(it) } }
    private val thresholds = doc.getJSONObject("thresholds")
    val thresholdDefault: Double = thresholds.optDouble("default", 0.947)
    val thresholdSensitive: Double = thresholds.optDouble("fpr_1pct", 0.851)
    val thresholdF1Max: Double = thresholds.optDouble("f1max", 0.474)

    fun score(requestedPermissions: Collection<String>): Result {
        val perms = requestedPermissions.toHashSet()

        fun groupOn(g: String): Double = if (groups[g]?.any { it in perms } == true) 1.0 else 0.0

        val gv = HashMap<String, Double>()
        for (g in groups.keys) gv[g] = groupOn(g)

        val f = HashMap<String, Double>(gv)
        fun g(name: String) = gv[name] ?: 0.0
        f["c_sms_call"] = g("g_sms") * g("g_call")
        f["c_overlay_sms"] = g("g_overlay") * g("g_sms")
        f["c_overlay_call"] = g("g_overlay") * g("g_call")
        f["c_overlay_contacts"] = g("g_overlay") * g("g_contacts")
        f["c_boot_sms"] = g("g_boot") * g("g_sms")
        f["c_overlay_boot"] = g("g_overlay") * g("g_boot")
        f["danger_group_count"] = dangerousGroups.sumOf { g(it) } / 5.0
        f["group_count"] = gv.values.sum() / 10.0
        f["perm_count_known"] = groups.values.sumOf { cols -> cols.count { it in perms } } / 20.0
        f["system_control_count"] = (groups["g_system_control"] ?: emptyList()).count { it in perms } / 10.0

        var z = intercept
        val contribs = ArrayList<Reason>()
        for ((name, w) in features) {
            val v = f[name] ?: 0.0
            if (v == 0.0) continue
            val c = w * v
            z += c
            if (c > 0) contribs.add(Reason(name, c, reasons[name] ?: name))
        }
        val p = 1.0 / (1.0 + exp(-max(-30.0, min(30.0, z))))
        contribs.sortByDescending { it.contribution }
        return Result(
            score = p,
            flagged = p >= thresholdDefault,
            flaggedSensitive = p >= thresholdSensitive,
            flaggedF1Max = p >= thresholdF1Max,
            topReasons = contribs.take(3)
        )
    }

    companion object {
        const val SCHEMA = "brinworks.ondevice.apk/1"
        const val FEATURE_VERSION = "apk_perm_groups_v1"
    }
}
