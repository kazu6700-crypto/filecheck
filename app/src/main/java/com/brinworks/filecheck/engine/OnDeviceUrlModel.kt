package com.brinworks.filecheck.engine

import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * V8.0 브린가드 온디바이스 URL 위험 모델 v1 (오프라인 AI 보조 판정).
 *
 * - 입력: LinkGuard가 정제한 host와 path만. 쿼리·문자 본문·발신번호는 쓰지 않는다.
 * - 모델: assets/ai/model_url_v1.json (약 20KB, 로지스틱 회귀, 순수 Kotlin 추론)
 * - 호출 규칙: LinkGuard.evaluate에서 화이트리스트·피싱 목록에 걸리지 않은 링크에만 부른다.
 * - 판정: '주의(AI 보조 판정 · 오프라인 추정)'에만 쓴다. '확인된 위협'으로 단정하지 않는다.
 * - 네트워크·외부 호출 없음. 기기 안에서만 계산한다(유지비 0원).
 *
 * out_v2/url_parity_vectors.json(196건)의 golden vector로 Python 학습 구현과
 * score ±0.0002 이내인지 OnDeviceModelParityTest가 검증한다.
 */
class OnDeviceUrlModel(private val doc: JSONObject) {

    data class Reason(val feature: String, val contribution: Double, val text: String)
    data class Result(
        val score: Double,
        val flagged: Boolean,
        val flaggedStrict: Boolean,
        val topReasons: List<Reason>
    )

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
    private val tldTable: Map<String, Double> = buildMap {
        val t = doc.getJSONObject("tld_risk_feature").getJSONObject("table")
        for (k in t.keys()) put(k, t.getDouble(k))
    }
    private val tldUnknown: Double = doc.getJSONObject("tld_risk_feature").optDouble("unknown_value", 0.0)

    private val thresholds = doc.getJSONObject("thresholds")
    val thresholdDefault: Double = thresholds.optDouble("default", thresholds.optDouble("fpr_0.5pct", 0.875))
    val thresholdStrict: Double = thresholds.optDouble("fpr_0.1pct", 0.974)

    // ---- 상수(모델 JSON constants) ----
    private val c = doc.getJSONObject("constants")
    private val brands: List<String> = c.getJSONArray("brands").let { a -> List(a.length()) { a.getString(it) } }
    private val hostBait: List<String> = c.getJSONArray("host_bait_words").let { a -> List(a.length()) { a.getString(it) } }
    private val koreanBait: List<String> = c.getJSONArray("korean_bait_words").let { a -> List(a.length()) { a.getString(it) } }
    private val sharedHosting: List<String> = c.getJSONArray("shared_hosting").let { a -> List(a.length()) { a.getString(it) } }
    private val shorteners: List<String> = c.getJSONArray("shorteners").let { a -> List(a.length()) { a.getString(it) } }
    private val twoLevelSuffixes: Set<String> = c.getJSONArray("two_level_suffixes").let { a -> List(a.length()) { a.getString(it) }.toSet() }

    fun score(hostRaw: String, pathRaw: String): Result {
        val host = normalizeHost(hostRaw)
        val path = pathRaw.ifEmpty { "/" }.let { if (it.startsWith("/")) it else "/$it" }
        val f = HashMap<String, Double>(64)
        val meta = HashMap<String, Any?>(16)

        val labels = host.split('.').filter { it.isNotEmpty() }
        val regDomain = registrableDomain(host)
        val regDomainLabels = regDomain.split('.').count { it.isNotEmpty() }
        val reg = registrableLabel(host)
        val tld = tldOf(host)
        val hostNoDots = host.replace(".", "")
        val digitsHost = host.count { it.isDigit() }
        val subAll = if (labels.size > regDomainLabels) labels.subList(0, labels.size - regDomainLabels) else emptyList()
        val hasWwwSub = subAll.contains("www")
        val subLabels = subAll.filter { it != "www" }
        val subText = subLabels.joinToString("")
        val subDigits = subText.count { it.isDigit() }

        val hyphenTokens = reg.split('-').filter { it.isNotEmpty() }
        val (brandSim, brandHit, brandKind) = brandSimilarity(reg, subLabels, hyphenTokens)
        meta["brand_hit"] = brandHit
        meta["brand_kind"] = brandKind

        val hostTokens = host.split('.', '-', '_').filter { it.isNotEmpty() }
        fun baitHits(words: List<String>): List<String> = words.filter { w ->
            hostTokens.any { t -> if (w.length <= 3) t == w else t.contains(w) }
        }
        val baitHits = baitHits(hostBait)
        val krHits = baitHits(koreanBait)
        meta["bait_hits"] = baitHits
        meta["kr_hits"] = krHits

        f["host_len"] = host.length / 10.0
        f["host_labels"] = min(labels.size, 6).toDouble()
        f["subdomain_depth"] = min(max(0, labels.size - regDomainLabels - (if (hasWwwSub) 1 else 0)), 4).toDouble()
        f["reg_label_len"] = reg.length / 10.0
        f["longest_label_len"] = min(labels.maxOfOrNull { it.length } ?: 0, 30) / 10.0
        f["digit_count_host"] = min(digitsHost, 10).toDouble()
        f["digit_ratio_host"] = digitsHost.toDouble() / max(hostNoDots.length, 1)
        f["hyphen_count_host"] = min(host.count { it == '-' }, 6).toDouble()
        f["hyphen_in_reg_label"] = if (reg.contains('-')) 1.0 else 0.0
        f["is_shortener"] = if (isShortener(host)) 1.0 else 0.0
        f["free_hosting_random"] = if (isFreeHostingRandom(host, subLabels)) 1.0 else 0.0
        f["entropy_reg_label"] = shannonEntropy(reg) / 4.0
        f["max_digit_run"] = min(maxRun(host) { it.isDigit() }, 6).toDouble()
        f["max_repeat_run"] = min(maxRepeatRun(host), 6).toDouble()
        f["consonant_run"] = min(maxRun(reg) { it.isLetter() && it !in VOWELS }, 6).toDouble()
        f["brand_similarity"] = brandSim
        f["bait_words_host"] = min(baitHits.size, 3).toDouble()
        f["korean_bait_host"] = min(krHits.size, 3).toDouble()
        f["digit_in_reg_label"] = if (reg.any { it.isDigit() }) 1.0 else 0.0
        f["non_ascii_host"] = if (host.any { it.code > 127 }) 1.0 else 0.0
        f["subdomain_digit_ratio"] = if (subLabels.isEmpty()) 0.0 else subDigits.toDouble() / max(subText.length, 1)
        f["subdomain_entropy"] = if (subLabels.isEmpty()) 0.0 else shannonEntropy(subText) / 4.0
        f["host_has_underscore"] = if (host.contains('_')) 1.0 else 0.0
        f["tld_len"] = tld.replace(".", "").length / 5.0
        f["path_is_apk"] = if (looksLikeApkPath(path)) 1.0 else 0.0
        val tldRisk = tldTable[tld] ?: tldUnknown
        f["tld_risk"] = tldRisk

        var z = intercept
        val contribs = ArrayList<Reason>()
        for ((name, w) in features) {
            val v = f[name] ?: 0.0
            if (v == 0.0) continue
            val contrib = w * v
            z += contrib
            if (contrib > 0.0) {
                contribs.add(Reason(name, contrib, reasonText(name, f, meta, tld, path, tldRisk)))
            }
        }
        val p = 1.0 / (1.0 + exp(-max(-30.0, min(30.0, z))))
        contribs.sortByDescending { it.contribution }
        return Result(
            score = p,
            flagged = p >= thresholdDefault,
            flaggedStrict = p >= thresholdStrict,
            topReasons = contribs.take(3)
        )
    }

    // ------------------------------------------------------------------
    private fun reasonText(name: String, f: Map<String, Double>, meta: Map<String, Any?>, tld: String, path: String, tldRisk: Double): String {
        return when (name) {
            "tld_risk" ->
                if (tldRisk > 0) "최상위 도메인(.$tld)이 피싱·악성 링크에 자주 쓰입니다"
                else "최상위 도메인(.$tld)은 일반 도메인보다 안전한 편입니다"
            "brand_similarity" -> {
                val hit = meta["brand_hit"] as? String ?: ""
                when (meta["brand_kind"] as? String) {
                    "token" -> "브랜드 이름 '$hit'이 다른 단어와 붙어 있습니다"
                    "lev1" -> "공식 브랜드 '$hit' 이름과 비슷하게 생긴 도메인입니다"
                    else -> reasons[name] ?: name
                }
            }
            "digit_count_host" -> "도메인에 숫자가 많습니다(${(f[name] ?: 0.0).roundToInt()}개)"
            "hyphen_count_host" -> "도메인에 하이픈(-)이 많습니다(${(f[name] ?: 0.0).roundToInt()}개)"
            "bait_words_host" -> {
                val hits = (meta["bait_hits"] as? List<*>)?.filterIsInstance<String>()?.take(3) ?: emptyList()
                if (hits.isEmpty()) reasons[name] ?: name else "도메인에 인증·로그인 유도 단어가 있습니다(${hits.joinToString(", ")})"
            }
            "korean_bait_host" -> {
                val hits = (meta["kr_hits"] as? List<*>)?.filterIsInstance<String>()?.take(3) ?: emptyList()
                if (hits.isEmpty()) reasons[name] ?: name else "기관·금융 사칭 로마자 단어가 있습니다(${hits.joinToString(", ")})"
            }
            "subdomain_digit_ratio" -> "하위 도메인에 숫자가 많습니다(${((f[name] ?: 0.0) * 100).roundToInt()}%)"
            "free_hosting_random" -> "무료 공동 호스팅에 무작위로 보이는 이름으로 올라 있습니다"
            "path_is_apk" -> "앱 설치 파일(.apk)로 이어지는 주소입니다"
            else -> reasons[name] ?: name
        }
    }

    private fun normalizeHost(raw: String): String =
        raw.trim().lowercase().substringBefore(':').trimEnd('.')

    private fun labels(host: String): List<String> = host.split('.').filter { it.isNotEmpty() }

    private fun registrableDomain(host: String): String {
        val l = labels(host)
        if (l.size < 2) return l.joinToString(".")
        if (l.size >= 3 && (l[l.size - 2] + "." + l[l.size - 1]) in twoLevelSuffixes) {
            return l.takeLast(3).joinToString(".")
        }
        return l.takeLast(2).joinToString(".")
    }

    private fun registrableLabel(host: String): String {
        val l = labels(host)
        if (l.isEmpty()) return ""
        if (l.size >= 3 && (l[l.size - 2] + "." + l[l.size - 1]) in twoLevelSuffixes) return l[l.size - 3]
        return if (l.size >= 2) l[l.size - 2] else l[0]
    }

    private fun tldOf(host: String): String {
        val l = labels(host)
        if (l.isEmpty()) return ""
        if (l.size >= 2 && (l[l.size - 2] + "." + l[l.size - 1]) in twoLevelSuffixes) {
            return l[l.size - 2] + "." + l[l.size - 1]
        }
        return l.last()
    }

    private fun isShortener(host: String): Boolean =
        shorteners.any { host == it || host.endsWith(".$it") }

    private fun isFreeHostingRandom(host: String, subLabels: List<String>): Boolean {
        val under = sharedHosting.any { host != it && host.endsWith(".$it") }
        if (!under || subLabels.isEmpty()) return false
        val sub = subLabels.joinToString("")
        val maxLab = subLabels.maxOf { it.length }
        val digits = sub.count { it.isDigit() }
        if (maxLab >= 20) return true
        if (digits >= 2 && digits.toDouble() / max(sub.length, 1) >= 0.10) return true
        if (sub.contains("--") && maxLab >= 12) return true
        if (maxLab >= 12 && shannonEntropy(sub) / 4.0 >= 0.85) return true
        return false
    }

    private fun looksLikeApkPath(path: String): Boolean =
        path.lowercase().replace("%2e", ".").trimEnd('/').endsWith(".apk")

    private fun brandSimilarity(reg: String, subLabels: List<String>, hyphenTokens: List<String>): Triple<Double, String, String> {
        var best = 0.0
        var bestBrand = ""
        var bestKind = ""
        val cands = listOf(reg) + subLabels
        for (b in brands) {
            if (b.length < 2) continue
            for (c in cands) {
                if (c.isEmpty() || c == b) continue
                if (b.length >= 6 && abs(c.length - b.length) <= 1) {
                    val d = levenshtein(c, b)
                    if (d <= 1) {
                        val sim = 1.0 - d.toDouble() / max(b.length, c.length)
                        if (sim > best) { best = sim; bestBrand = b; bestKind = "lev1" }
                    }
                }
            }
            if (hyphenTokens.size >= 2) {
                for (tok in hyphenTokens) {
                    if (tok == b) {
                        if (0.85 > best) { best = 0.85; bestBrand = b; bestKind = "token" }
                    }
                }
            }
        }
        return Triple(best, bestBrand, bestKind)
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var cur = IntArray(b.length + 1)
        for (i in 1..a.length) {
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            val tmp = prev; prev = cur; cur = tmp
        }
        return prev[b.length]
    }

    private fun shannonEntropy(s: String): Double {
        if (s.isEmpty()) return 0.0
        val counts = HashMap<Char, Int>()
        for (ch in s) counts[ch] = (counts[ch] ?: 0) + 1
        val n = s.length.toDouble()
        var h = 0.0
        for (v in counts.values) {
            val p = v / n
            h -= p * (ln(p) / ln(2.0))
        }
        return h
    }

    private fun maxRun(s: String, pred: (Char) -> Boolean): Int {
        var best = 0; var cur = 0
        for (ch in s) {
            if (pred(ch)) { cur++; if (cur > best) best = cur } else cur = 0
        }
        return best
    }

    private fun maxRepeatRun(s: String): Int {
        var best = 0; var cur = 0; var prev = '\u0000'
        for (ch in s) {
            cur = if (ch == prev) cur + 1 else 1
            prev = ch
            if (cur > best) best = cur
        }
        return best
    }

    companion object {
        const val SCHEMA = "brinworks.ondevice.url/1"
        const val FEATURE_VERSION = "url_v3_host"
        private val VOWELS = setOf('a', 'e', 'i', 'o', 'u', 'y')
    }
}
