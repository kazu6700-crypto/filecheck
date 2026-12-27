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
        // userinfo 제거: authority(첫 '/' 앞부분) 안의 '@'만 userinfo 구분자입니다.
        // 경로 속 '@'(예: /@user/path)는 정상 경로이므로 그대로 둡니다.
        val authority = rest.substringBefore('/')
        val at = authority.lastIndexOf('@')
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
        val apk = looksLikeApkPath(path)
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

    /**
     * .apk 경로 판정. 퍼센트 인코딩된 점(%2e)도 풀어 확인합니다.
     * 예: /files/app%2eapk, /files/app.apk/ 형태도 설치 파일 링크입니다.
     */
    fun looksLikeApkPath(path: String): Boolean {
        val decoded = path.lowercase()
            .replace("%2e", ".")
            .trimEnd('/')
        return decoded.endsWith(".apk")
    }

    /** 스킴 없는 단축 링크(bit.ly/abc 형태) 추출용. 알려진 단축 호스트만 대상입니다. */
    private val SCHEMELESS_SHORTENER_REGEX = Regex(
        """(?i)(?<![\w./-])(""" +
            SHORTENER_HOSTS.joinToString("|") { Regex.escape(it) } +
            """)/[^\s<>"']+"""
    )

    /**
     * 본문에서 링크를 추출해 정제된 목록으로 반환합니다. 중복은 제거합니다.
     * 스킴이 있는 URL과, 알려진 단축 호스트의 스킴 없는 링크(bit.ly/abc)만
     * 추출합니다. 일반 도메인 형태의 단어는 링크로 보지 않아 오탐을 막습니다.
     * 단축 URL이라는 사실만으로 주의·위협 등급을 올리지 않습니다.
     */
    fun extractAndSanitize(text: String): List<SanitizedLink> {
        val withScheme = URL_REGEX.findAll(text).mapNotNull { sanitize(it.value) }
        val schemeless = SCHEMELESS_SHORTENER_REGEX.findAll(text)
            .mapNotNull { sanitize("https://" + it.value) }
        return (withScheme + schemeless)
            .distinctBy { it.displayUrl }
            .toList()
    }

    /** 2단계 공개 접미사. 등록 라벨 위치를 정할 때 사용합니다. */
    private val TWO_LEVEL_SUFFIXES = setOf(
        "co.kr", "or.kr", "go.kr", "ne.kr", "re.kr", "pe.kr", "ac.kr",
        "co.jp", "co.uk", "com.au", "com.br", "com.cn", "com.tw"
    )

    /**
     * 등록 라벨(예: example.co.kr → example, mail.naver.com → naver).
     * 편집 거리 검사는 이 라벨에만 적용합니다. TLD 라벨(kr, com 등)을
     * 비교하면 example.kr이 or.kr 유사 도메인으로 잡히는 오탐이 생깁니다.
     */
    internal fun registrableLabel(host: String): String {
        val labels = normalizeHost(host).split('.').filter { it.isNotEmpty() }
        if (labels.isEmpty()) return ""
        if (labels.size >= 3 &&
            (labels[labels.size - 2] + "." + labels.last()) in TWO_LEVEL_SUFFIXES
        ) {
            return labels[labels.size - 3]
        }
        return if (labels.size >= 2) labels[labels.size - 2] else labels[0]
    }

    /**
     * V6.9 RDAP 조회에 쓰는 등록 도메인(예: a.b.example.co.kr → example.co.kr, www.naver.com → naver.com).
     * 서브도메인·www.는 떼고 공개 접미사(co.kr 등)는 남긴다.
     */
    fun registrableDomain(host: String): String {
        val labels = normalizeHost(host).split('.').filter { it.isNotEmpty() }
        if (labels.size < 2) return labels.joinToString(".")
        if (labels.size >= 3 &&
            (labels[labels.size - 2] + "." + labels.last()) in TWO_LEVEL_SUFFIXES
        ) {
            return labels.takeLast(3).joinToString(".")
        }
        return labels.takeLast(2).joinToString(".")
    }

    /**
     * 유사 도메인 휴리스틱. 오탐 방지가 우선입니다.
     * 1) 알려진 도메인과 정확히 일치하거나 정상 서브도메인이면 null입니다.
     *    (kakaobank.com은 kakao.com 유사 도메인이 아닙니다.)
     * 2) 등록 라벨이 알려진 이름과 같으면 다른 TLD의 같은 이름으로 보고
     *    유사 판정하지 않습니다. (kakaobank.co.kr, naver.co.kr 등)
     * 3) 알려진 도메인을 라벨 경계로 품은 도메인(naver.com.evil.example),
     *    라벨 안에 알려진 이름(길이 5 이상)이 붙은 경우(naver-login)를 봅니다.
     * 4) 편집 거리 1 검사는 등록 라벨에만, 알려진 이름 길이 5 이상에만
     *    적용합니다. 짧은 이름(or, gov, toss)은 boss.com 같은 정상
     *    도메인과 거리 1로 겹쳐 오탐이 되기 때문입니다.
     */
    fun similarDomainOf(host: String): String? {
        val h = normalizeHost(host)
        if (h.isEmpty() || isIpHost(h)) return null
        // 1) 정확 일치·정상 서브도메인 제외
        if (KNOWN_DOMAINS.any { h == it || h.endsWith(".$it") }) return null
        val regLabel = registrableLabel(h)
        // 2) 등록 라벨이 알려진 이름 자체이면 제외
        if (KNOWN_DOMAINS.any { it.substringBefore('.') == regLabel }) return null
        val hostLabels = h.split('.')
        for (known in KNOWN_DOMAINS) {
            // 3a) 라벨 경계로 알려진 도메인을 품은 경우
            if (h.startsWith("$known.") || h.contains(".$known.")) return known
            val knownLabel = known.substringBefore('.')
            if (knownLabel.length < 5) continue
            // 3b) 라벨 안에 알려진 이름이 붙어 있는 경우: naver-login 등
            if (hostLabels.any { it != knownLabel && it.contains(knownLabel) }) return known
            // 4) 편집 거리 1인 등록 라벨: navar, kakaoo 등
            if (levenshtein(regLabel, knownLabel) == 1) return known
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
