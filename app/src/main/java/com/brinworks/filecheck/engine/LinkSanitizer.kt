package com.brinworks.filecheck.engine

/**
 * BRINGUARD 문자 링크 URL 정제 엔진.
 *
 * 호스트와 경로만 남기고 userinfo·query·fragment·발신번호 등
 * 식별·추적 정보를 제거한 형태로만 다룹니다. 읽기 전용이며,
 * 결과 문구는 사실 보고(~입니다 체)만 사용합니다.
 * Android 의존성이 없는 순수 Kotlin 로직입니다.
 */

data class SanitizedLink(
    /** 정제된 표시용 URL. <scheme://host/path> 형태만 포함합니다. */
    val displayUrl: String,
    val host: String,
    val path: String,
    val isShortener: Boolean,
    val isIpHost: Boolean,
    val looksLikeApk: Boolean,
    val similarDomainOf: String?,
    val sentence: String
)

object LinkSanitizer {

    private val SHORTENER_HOSTS = setOf(
        "bit.ly", "tinyurl.com", "t.co", "goo.gl", "ow.ly", "is.gd",
        "v.gd", "rebrand.ly", "cutt.ly", "shorturl.at", "han.gl", "me2.do"
    )

    /** 유사 도메인 판정 대상인 주요 서비스 도메인. */
    private val KNOWN_DOMAINS = listOf(
        "naver.com", "kakao.com", "google.com", "samsung.com",
        "coupang.com", "gov.kr", "or.kr", "kakaobank.com", "toss.im"
    )

    private val URL_REGEX = Regex("""(?i)\bhttps?://[^\s<>"']+""")
    private val PHONE_REGEX = Regex("""(?<!\d)01[016789][-\s]?\d{3,4}[-\s]?\d{4}(?!\d)""")

    /** 호스트 정규화: 소문자, 끝 점 제거, www. 제거, 포트 제거. */
    fun normalizeHost(rawHost: String?): String {
        var h = rawHost.orEmpty().trim().lowercase()
        h = h.substringBefore(':').trimEnd('.')
        if (h.startsWith("www.")) h = h.removePrefix("www.")
        return h
    }

    fun isShortener(host: String): Boolean = normalizeHost(host) in SHORTENER_HOSTS

    fun isIpHost(host: String): Boolean {
        val h = normalizeHost(host)
        val parts = h.split('.')
        return parts.size == 4 && parts.all { p ->
            p.isNotEmpty() && p.all { it.isDigit() } && (p.toIntOrNull() ?: 256) in 0..255
        }
    }

    /**
     * 단일 URL 정제.
     * - userinfo(user:pass@) 제거
     * - query(?...)와 fragment(#...) 제거
     * - 경로에 섞인 전화번호 형태 문자열 제거
     * 파싱할 수 없으면 null입니다.
     */
    fun sanitize(rawUrl: String): SanitizedLink? {
        val trimmed = rawUrl.trim().trimEnd('.', ',', ')', ']', '>')
        val schemeEnd = trimmed.indexOf("://")
        if (schemeEnd <= 0) return null
        val scheme = trimmed.substring(0, schemeEnd).lowercase()
        if (scheme != "http" && scheme != "https") return null

        var rest = trimmed.substring(schemeEnd + 3)
        // fragment, query 제거
        rest = rest.substringBefore('#').substringBefore('?')
        // userinfo 제거
        val at = rest.lastIndexOf('@')
        val hostAndPath = if (at >= 0) rest.substring(at + 1) else rest

        val slash = hostAndPath.indexOf('/')
        val rawHost = if (slash >= 0) hostAndPath.substring(0, slash) else hostAndPath
        var path = if (slash >= 0) hostAndPath.substring(slash) else "/"
        if (path.isBlank()) path = "/"
        // 경로 속 전화번호 형태 제거
        path = PHONE_REGEX.replace(path, "")

        val host = normalizeHost(rawHost)
        if (host.isEmpty() || !host.contains('.') && !isIpHost(host)) {
            // 점 없는 호스트는 일반 웹 주소로 보지 않습니다. (localhost 등 제외)
            if (host != "localhost") return null
        }

        val shortener = isShortener(host)
        val ip = isIpHost(host)
        val apk = path.lowercase().endsWith(".apk")
        val similar = similarDomainOf(host)

        val notes = mutableListOf<String>()
        if (shortener) notes += "단축 URL이라 실제 도착지를 바로 알 수 없는 링크입니다."
        if (ip) notes += "도메인 대신 IP 주소로 연결되는 링크입니다."
        if (apk) notes += "앱 설치 파일(.apk)로 이어지는 링크입니다."
        if (similar != null) notes += "$similar 와(과) 비슷하게 생긴 도메인의 링크입니다."
        val sentence = if (notes.isEmpty()) {
            "호스트와 경로만 남겨 정제한 링크입니다."
        } else notes.joinToString(" ")

        return SanitizedLink(
            displayUrl = "$scheme://$host$path",
            host = host,
            path = path,
            isShortener = shortener,
            isIpHost = ip,
            looksLikeApk = apk,
            similarDomainOf = similar,
            sentence = sentence
        )
    }

    /** 본문에서 링크를 추출해 정제된 목록으로 반환합니다. 중복은 제거합니다. */
    fun extractAndSanitize(text: String): List<SanitizedLink> =
        URL_REGEX.findAll(text)
            .mapNotNull { sanitize(it.value) }
            .distinctBy { it.displayUrl }
            .toList()

    /**
     * 유사 도메인 휴리스틱:
     * - 알려진 도메인을 부분 문자열로 품은 다른 도메인 (naver.com.evil.example)
     * - 알려진 도메인과 편집 거리 1~2인 도메인 (naver-login.com 류는 접두/접미 검사)
     * 정확히 일치하거나 정상 서브도메인이면 null입니다.
     */
    fun similarDomainOf(host: String): String? {
        val h = normalizeHost(host)
        for (known in KNOWN_DOMAINS) {
            if (h == known || h.endsWith(".$known")) continue
            if (h.contains(known)) return known
            val knownLabel = known.substringBefore('.')
            val hostLabels = h.split('.')
            // 라벨 안에 알려진 이름이 붙어 있는 경우: naver-login, kakaobank-secure 등
            if (hostLabels.any { it != knownLabel && it.contains(knownLabel) }) return known
            // 편집 거리 1인 라벨: navar, kakaoo 등
            if (hostLabels.any { levenshtein(it, knownLabel) == 1 }) return known
        }
        return null
    }

    internal fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        var prev = IntArray(b.length + 1) { it }
        var curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = minOf(prev[j] + 1, curr[j - 1] + 1, prev[j - 1] + cost)
            }
            val tmp = prev; prev = curr; curr = tmp
        }
        return prev[b.length]
    }
}
