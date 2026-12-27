package com.brinworks.filecheck.engine

import org.json.JSONArray
import org.json.JSONObject

/** 문자 본문에서 뽑은 링크. 본문·발신번호·쿼리스트링은 담지 않는다. */
data class ExtractedLink(
    /** 문자에서 실제로 찾은 표기(원문 표시용이 아니라 중복 제거·확인용). */
    val raw: String,
    /** 스킴을 붙이고 쿼리·프래그먼트를 뺀 주소. 화면·내보내기에는 host+path만 표시한다. */
    val url: String,
    val host: String,
    val path: String,
    val isShortener: Boolean
) {
    /** AI에 보내는 값: 호스트와 경로만. 쿼리스트링·발신번호·본문은 절대 넣지 않는다. */
    fun aiUrl(): String = "https://$host$path"
    fun display(): String = if (path.isEmpty()) host else "$host$path"
}

enum class LinkVerdictType {
    LISTED, WHITELISTED, AI_CAUTION, UNKNOWN, REPUTATION_CAUTION,
    /** V8.0: 기기 안의 URL 모델이 계산한 '주의(AI 보조 판정 · 오프라인 추정)'. 확정된 위협이 아니다. */
    ON_DEVICE_CAUTION,
    /** V8.0: 도메인 대신 IP 주소로 연결되는 링크 규칙('주의 · IP 주소 연결'). 확정된 위협이 아니다. */
    IP_CAUTION
}

/** V6.9 링크 평판 조회 결과(도메인 등록 나이 · Safe Browsing · URLhaus). 목록 일치가 아닌 '주의' 근거. */
data class ReputationCaution(
    /** 사람이 읽는 한 줄 이유. */
    val reason: String,
    /** 근거 출처: "도메인 등록 나이(RDAP)" / "Google Safe Browsing 조회" / "URLhaus 호스트 조회" */
    val basis: String
)

data class LinkVerdict(
    val type: LinkVerdictType,
    /** 사람이 읽는 한 줄 근거. */
    val reason: String,
    /** 근거의 출처: "도메인 목록 일치" / "정상 도메인 목록" / "AI 추정" / "확인 안 됨" */
    val basis: String,
    /**
     * LinkSanitizer(뮤린 모듈)의 정제·휴리스틱 참고 근거. 판정 종류에는 영향을 주지 않는다.
     * 없으면 빈 문자열.
     */
    val reference: String = ""
) {
    val isThreat: Boolean get() = type == LinkVerdictType.LISTED
    val isCaution: Boolean
        get() = type == LinkVerdictType.AI_CAUTION || type == LinkVerdictType.REPUTATION_CAUTION ||
            type == LinkVerdictType.ON_DEVICE_CAUTION || type == LinkVerdictType.IP_CAUTION
    val shouldWarn: Boolean get() = isThreat || isCaution

    /** 화면·알림의 근거 한 줄(LinkSanitizer 참고 근거 포함). 판정 자체는 type·reason 그대로다. */
    val reasonWithReference: String
        get() = if (reference.isBlank()) reason else "$reason · $reference"
}

/** 앱에 내장한 피싱 도메인 목록. 스키마 brinworks.phishing/1 */
class PhishingSet(
    val version: String,
    val generatedAt: String,
    val hosts: Set<String>,
    val source: String = DEFAULT_SOURCE
) {
    fun containsHost(host: String): Boolean {
        val h = LinkGuard.normalizeHost(host)
        if (h.isEmpty()) return false
        if (hosts.contains(h)) return true
        // 목록에 "evil.com"이 있으면 "www.evil.com" 같은 하위 호스트도 같은 곳으로 본다.
        var idx = h.indexOf('.')
        while (idx > 0) {
            val suffix = h.substring(idx + 1)
            if (hosts.contains(suffix)) return true
            idx = h.indexOf('.', idx + 1)
        }
        return false
    }

    fun toJson(): String {
        val root = JSONObject()
        root.put("schema", SCHEMA)
        root.put("version", version)
        root.put("generated_at", generatedAt)
        root.put("source", source)
        root.put("source_url", SOURCE_URL)
        root.put("count", hosts.size)
        root.put("hosts", JSONArray(hosts.sorted()))
        return root.toString()
    }

    companion object {
        const val SCHEMA = "brinworks.phishing/1"
        const val DEFAULT_SOURCE = "OpenPhish free feed"
        const val SOURCE_URL = "https://openphish.com/feed.txt"

        /** 공동 호스팅 최상위 도메인. 피드에 이 이름만 단독으로 있으면 무시한다(오탐 방지). */
        val SHARED_HOSTING = setOf(
            "pages.dev", "vercel.app", "web.app", "firebaseapp.com", "workers.dev", "github.io",
            "blogspot.com", "weebly.com", "wixsite.com", "netlify.app", "r2.dev", "glitch.me",
            "repl.co", "herokuapp.com", "azurewebsites.net", "000webhostapp.com", "cloudfront.net",
            "amazonaws.com", "duckdns.org", "cpanel.site", "sharepoint.com", "docs.google.com",
            "sites.google.com", "forms.gle", "onedrive.live.com"
        )

        /** 잘못된 JSON이면 IllegalArgumentException. */
        fun parse(json: String): PhishingSet {
            val root = JSONObject(json)
            val schema = root.optString("schema", "")
            require(schema == SCHEMA) { "지원하지 않는 피싱 목록 형식입니다: $schema" }
            val version = root.optString("version", "").trim()
            require(version.isNotEmpty()) { "version이 없습니다." }
            val generatedAt = root.optString("generated_at", "").trim()
            val source = root.optString("source", DEFAULT_SOURCE).trim().ifEmpty { DEFAULT_SOURCE }
            val arr = root.optJSONArray("hosts") ?: throw IllegalArgumentException("hosts 배열이 없습니다.")
            val set = LinkedHashSet<String>()
            for (i in 0 until arr.length()) {
                val h = LinkGuard.normalizeHost(arr.optString(i, ""))
                if (h.isNotEmpty() && h.contains('.')) set.add(h)
            }
            val declared = root.optInt("count", set.size)
            require(declared == set.size) { "count($declared)와 실제 호스트 수(${set.size})가 다릅니다." }
            return PhishingSet(version, generatedAt, set, source)
        }

        /** OpenPhish feed.txt(한 줄에 URL 하나)를 호스트 목록으로 바꾼다. */
        fun fromOpenPhishText(text: String, version: String, generatedAt: String): PhishingSet {
            val set = LinkedHashSet<String>()
            for (line in text.lineSequence()) {
                val s = line.trim()
                if (s.isEmpty() || s.startsWith("#")) continue
                val link = LinkGuard.parseSingleUrl(s) ?: continue
                val h = link.host
                if (h.isEmpty() || !h.contains('.')) continue
                if (SHARED_HOSTING.contains(h)) continue
                set.add(h)
            }
            return PhishingSet(version, generatedAt, set, DEFAULT_SOURCE)
        }
    }
}

/**
 * 문자 링크 추출·화이트리스트·피싱 목록·AI 추정을 한 곳에서 다루는 순수 Kotlin 도구.
 * 문자 본문은 여기서 처리하고 저장하지 않는다.
 */
object LinkGuard {

    /** 정상 도메인 화이트리스트(1차 거름용). 목록에 있으면 AI·경고 대상에서 뺀다. */
    val WHITELIST: List<String> = listOf(
        // 포털·메신저·SNS
        "naver.com", "naver.me", "kakao.com", "kakaocorp.com", "kakaotalk.com", "kko.to",
        "daum.net", "daumcorp.com", "google.com", "google.co.kr", "youtube.com", "youtu.be",
        "instagram.com", "facebook.com", "fb.com", "twitter.com", "x.com", "t.co", "linkedin.com",
        "band.us", "line.me", "lin.ee", "telegram.me", "t.me", "whatsapp.com", "wa.me",
        "apple.com", "icloud.com", "microsoft.com", "live.com", "outlook.com", "office.com",
        "github.com", "notion.so", "slack.com", "dropbox.com", "zoom.us",
        // 쇼핑·생활
        "coupang.com", "gmarket.co.kr", "11st.co.kr", "auction.co.kr", "ssg.com", "emart.com",
        "lotte.com", "lottemart.com", "musinsa.com", "29cm.co.kr", "oliveyoung.co.kr", "zigzag.kr",
        "baemin.com", "yogiyo.co.kr", "catchtable.co.kr", "coupangeats.com", "tmap.co.kr",
        // 공공·금융·통신·공익
        "go.kr", "gov.kr", "korea.kr", "nhis.or.kr", "4insure.or.kr", "bcsecure.or.kr",
        "shinhan.com", "shinhancard.com", "kbcard.com", "kbfg.com", "kbstar.com", "ibk.co.kr",
        "wooribank.com", "wooricard.com", "hanabank.com", "hanacard.co.kr", "nhbank.com", "nhcard.co.kr",
        "scfirstbank.com", "standardchartered.co.kr", "kakaobank.com", "kakaopay.com", "tosspayments.com",
        "toss.im", "naverpay.com", "payco.com", "samsungcard.com", "samsunglife.com", "samsungfire.com",
        "hyundaicard.com", "lottecard.co.kr", "bccard.com", "suhyupbank.co.kr", "kjbank.com", "jbbank.co.kr",
        "sktelecom.com", "skt.co.kr", "kt.com", "kt.co.kr", "olleh.com", "lguplus.co.kr", "lguplus.com",
        "uplus.co.kr", "tworld.co.kr", "kepco.co.kr", "kogas.or.kr", "korail.com", "letskorail.com", "sr.co.kr"
    )

    private val SHORTENERS = setOf(
        "bit.ly", "tinyurl.com", "goo.gl", "me2.do", "vo.la", "buly.kr", "han.gl", "url.kr", "urls.kr",
        "lnkd.in", "ow.ly", "is.gd", "v.gd", "rebrand.ly", "cutt.ly", "shorturl.at", "rb.gy", "s.id",
        "surl.li", "bit.do", "t.ly", "tiny.cc", "soo.gd", "durl.me", "kko.to", "naver.me", "t.co", "lin.ee"
    )

    private val FILE_EXTENSIONS = setOf(
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "svg", "heic", "pdf", "apk", "hwp", "hwpx", "doc",
        "docx", "xls", "xlsx", "ppt", "pptx", "txt", "csv", "json", "xml", "html", "htm", "js", "css",
        "zip", "rar", "7z", "tar", "gz", "mp3", "mp4", "mov", "avi", "mkv", "wav", "amr", "m4a", "exe", "dmg"
    )

    private val SCHEME_REGEX = Regex(
        """(?i)(?:https?://|hxxps?://|www\.)[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]+"""
    )

    private val BARE_REGEX = Regex(
        """(?i)(?<![A-Za-z0-9@._-])(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+(?:co\.kr|or\.kr|go\.kr|com|net|org|kr|io|xyz|top|site|online|shop|store|info|biz|club|vip|link|live|life|world|today|icu|cc|me|ly|gl|be|app|dev|cloud|website|space|fun|click|buzz|cam|pro|asia|ai|tech|to|gg|ink|so|sh|st|im|pw|tk|ml|ga|cf|gq)(?::\d{2,5})?(?:/[A-Za-z0-9\-._~:/?#\[\]@!$&'()*+,;=%]*)?"""
    )

    private val TRAILING_PUNCT = charArrayOf('.', ',', ';', ':', '!', '?', '"', '\'', '>', ']', '}', ')', '의', '를', '을', '은', '는', '이', '가', '에', '로', '와', '과')

    fun normalizeHost(host: String): String =
        host.trim().trimEnd('.').substringAfterLast('@').substringBefore(':').lowercase()

    /** V8.0: IPv4 주소 형식의 호스트인지(점으로 나눈 네 자리, 각각 0~255). */
    fun isIpv4Host(host: String): Boolean {
        val h = normalizeHost(host)
        val parts = h.split('.')
        if (parts.size != 4) return false
        return parts.all { p ->
            p.isNotEmpty() && p.length <= 3 && p.all { it.isDigit() } && (p.toIntOrNull() ?: 256) in 0..255
        }
    }

    fun isWhitelisted(host: String): Boolean {
        val h = normalizeHost(host)
        if (h.isEmpty()) return false
        for (w in WHITELIST) {
            if (h == w || h.endsWith(".$w")) return true
        }
        return false
    }

    fun isShortener(host: String): Boolean {
        val h = normalizeHost(host)
        if (h.isEmpty()) return false
        if (SHORTENERS.contains(h)) return true
        return SHORTENERS.any { h.endsWith(".$it") }
    }

    /** 문자 본문에서 링크를 모두 뽑는다(본문에 나온 순서 유지·중복 제거). 본문은 저장하지 않는다. */
    fun extractLinks(body: String): List<ExtractedLink> {
        if (body.isBlank()) return emptyList()
        data class Hit(val start: Int, val link: ExtractedLink)
        val hits = ArrayList<Hit>()
        val schemeRanges = ArrayList<IntRange>()
        for (m in SCHEME_REGEX.findAll(body)) {
            schemeRanges.add(m.range)
            val link = parseSingleUrl(m.value) ?: continue
            hits.add(Hit(m.range.first, link))
        }
        for (m in BARE_REGEX.findAll(body)) {
            // 이미 뽑은 스킴 주소 안의 조각이면 건너뛴다.
            if (schemeRanges.any { m.range.first >= it.first && m.range.last <= it.last }) continue
            val text = m.value
            val hostPart = text.substringBefore('/').substringBefore(':').lowercase()
            val tld = hostPart.substringAfterLast('.')
            if (FILE_EXTENSIONS.contains(tld)) continue
            if (body.getOrNull(m.range.first - 1) == '@') continue
            val link = parseSingleUrl(text) ?: continue
            hits.add(Hit(m.range.first, link))
        }
        hits.sortBy { it.start }
        val found = ArrayList<ExtractedLink>()
        val seen = HashSet<String>()
        for (h in hits) {
            val key = h.link.host + h.link.path.lowercase()
            if (seen.add(key)) found.add(h.link)
        }
        return found
    }

    /** 한 토큰(또는 피드의 한 줄 URL)을 링크로 해석한다. 링크가 아니면 null. */
    fun parseSingleUrl(input: String): ExtractedLink? {
        var s = input.trim()
        // 괄호·따옴표로 감싼 경우 제거
        if (s.startsWith("[") || s.startsWith("(") || s.startsWith("<")) s = s.substring(1)
        // 뒤쪽 문장부호·한국어 조사 제거
        while (s.isNotEmpty() && (s.last() in TRAILING_PUNCT || s.last().isWhitespace())) {
            // 닫는 괄호가 짝을 이루면 남긴다(주소 안에 괄호가 있는 경우는 드물다)
            s = s.dropLast(1)
        }
        if (s.isEmpty()) return null
        var scheme = "https"
        var rest = s
        val lower = s.lowercase()
        when {
            lower.startsWith("https://") -> { scheme = "https"; rest = s.substring(8) }
            lower.startsWith("http://") -> { scheme = "http"; rest = s.substring(7) }
            lower.startsWith("hxxps://") -> { scheme = "https"; rest = s.substring(8) }
            lower.startsWith("hxxp://") -> { scheme = "http"; rest = s.substring(7) }
            lower.startsWith("www.") -> { scheme = "https"; rest = s }
            else -> {
                // 스킴 없는 도메인 조각만 허용(공백·경로 시작 전까지)
                if (!s.contains('.')) return null
            }
        }
        // 사용자정보(user:pass@host) 제거
        val slash = rest.indexOf('/')
        var authority = if (slash >= 0) rest.substring(0, slash) else rest
        var path = if (slash >= 0) rest.substring(slash) else ""
        authority = authority.substringBefore('?').substringBefore('#')
        authority = authority.substringAfterLast('@')
        val host = authority.substringBefore(':').trimEnd('.').lowercase()
        if (host.isEmpty() || host.length > 253 || host.any { it.isWhitespace() }) return null
        if (!host.contains('.')) return null
        if (!host.all { it.isLetterOrDigit() || it == '.' || it == '-' || it == '_' }) return null
        // 경로에서 쿼리·프래그먼트 제거
        path = path.substringBefore('?').substringBefore('#')
        if (path.isNotEmpty() && !path.startsWith("/")) path = "/$path"
        if (path == "/") path = ""
        // 호스트의 각 라벨이 비거나 하이픈으로 시작/끝나지 않는지 간단 확인
        val labels = host.split('.')
        if (labels.any { it.isEmpty() || it.startsWith("-") || it.endsWith("-") }) return null
        // V8.0: IP 호스트(예: 203.0.113.10)도 링크로 채택한다. 예전에는 마지막 라벨에 글자가 없어 통째로 누락됐다.
        val ipHost = isIpv4Host(host)
        if (!ipHost) {
            if (labels.last().length < 2) return null
            if (!labels.last().any { it.isLetter() }) return null
        }
        val normalizedUrl = "$scheme://$host$path"
        return ExtractedLink(raw = s, url = normalizedUrl, host = host, path = path, isShortener = isShortener(host))
    }

    /**
     * 2단 판정 + V8.0 온디바이스 AI 보조 판정.
     * ① 화이트리스트 → 정상 도메인(경고·AI 대상 아님)
     * ② 피싱 도메인 목록 일치 → 확인된 위협(목록 일치). **이 판정은 어떤 모델 점수로도 낮추지 않는다.**
     * ③ V6.9 링크 평판 조회(도메인 등록 나이 · Safe Browsing · URLhaus) 단서가 있으면 주의(링크 평판)
     * ④ V8.0 IP 호스트(도메인 대신 숫자 주소) → 규칙으로 주의(IP 주소 연결)
     * ⑤ V8.0 온디바이스 URL 모델이 기본 임계값 이상이면 주의(AI 보조 판정 · 오프라인 추정) + 근거 Top 3
     * ⑥ 온라인 AI 추정이 있으면 주의(AI 추정)
     * ⑦ 아무 결론 없으면 확인 안 됨
     *
     * LinkSanitizer 휴리스틱(단축URL·유사도메인·APK 경로)은 [LinkVerdict.reference]에
     * 참고 근거로만 붙이며, 단축URL만으로 AI_CAUTION이나 위협으로 올리지 않는다.
     */
    fun evaluate(
        link: ExtractedLink,
        phishing: PhishingSet?,
        aiCaution: String?,
        reputation: ReputationCaution? = null,
        onDevice: OnDeviceUrlModel.Result? = null
    ): LinkVerdict {
        val base = when {
            isWhitelisted(link.host) ->
                LinkVerdict(LinkVerdictType.WHITELISTED, "정상 도메인 목록에 있는 주소입니다.", "정상 도메인 목록")
            phishing != null && phishing.containsHost(link.host) ->
                LinkVerdict(LinkVerdictType.LISTED, "알려진 피싱 도메인 목록에 있습니다.", "도메인 목록 일치")
            reputation != null && reputation.reason.isNotBlank() ->
                LinkVerdict(LinkVerdictType.REPUTATION_CAUTION, reputation.reason.trim(), reputation.basis)
            isIpv4Host(link.host) ->
                LinkVerdict(
                    LinkVerdictType.IP_CAUTION,
                    "도메인 대신 IP 주소로 연결되는 링크입니다. 확인된 위협은 아니지만 주의가 필요합니다.",
                    "규칙(IP 주소 연결)"
                )
            onDevice != null && onDevice.flagged ->
                LinkVerdict(
                    LinkVerdictType.ON_DEVICE_CAUTION,
                    "AI 보조 판정(오프라인) 추정: ${onDeviceReasonLine(onDevice)}",
                    "AI 보조 판정(오프라인)"
                )
            !aiCaution.isNullOrBlank() ->
                LinkVerdict(LinkVerdictType.AI_CAUTION, "AI 추정: ${aiCaution.trim()}", "AI 추정")
            else ->
                LinkVerdict(LinkVerdictType.UNKNOWN, "알려진 목록에서 찾지 못했습니다. 확인 안 됨.", "확인 안 됨")
        }
        return base.copy(reference = sanitizerReference(link))
    }

    /** 온디바이스 모델의 양(+) 기여 근거 Top 3를 사용자 친화적 한국어 문장으로 잇는다. */
    fun onDeviceReasonLine(result: OnDeviceUrlModel.Result): String {
        val reasons = result.topReasons.map { it.text.trim() }.filter { it.isNotEmpty() }
        return if (reasons.isEmpty()) "도메인 문자열에서 주의 단서가 나왔습니다." else reasons.take(3).joinToString(" · ")
    }

    /**
     * LinkSanitizer(뮤린 모듈)의 정제·휴리스틱을 참고 근거 한 줄로 만든다.
     * 호스트·경로만 넘기므로(쿼리스트링·사용자정보·전화번호·본문 없음) 정제된 주소만 남는다.
     * 판정 종류·경고 여부는 바꾸지 않는다.
     */
    fun sanitizerReference(link: ExtractedLink): String {
        val s = LinkSanitizer.sanitize("https://${link.host}${link.path}") ?: return ""
        val notes = ArrayList<String>()
        if (link.isShortener || s.isShortener) notes.add("단축 URL이라 실제 도착지를 바로 알 수 없는 링크입니다.")
        if (s.isIpHost) notes.add("도메인 대신 IP 주소로 연결되는 링크입니다.")
        if (s.looksLikeApk) notes.add("앱 설치 파일(.apk)로 이어지는 링크입니다.")
        s.similarDomainOf?.let { notes.add("$it 와(과) 비슷하게 생긴 도메인의 링크입니다.") }
        val head = "참고(LinkSanitizer): 정제 주소 ${s.displayUrl}"
        return if (notes.isEmpty()) "$head · 호스트와 경로만 남긴 주소입니다." else "$head · ${notes.joinToString(" ")}"
    }

    /** AI에 보낼 후보인지(화이트리스트·목록 일치가 아닌 링크만). */
    fun needsAiCheck(link: ExtractedLink, phishing: PhishingSet?): Boolean =
        !isWhitelisted(link.host) && !(phishing != null && phishing.containsHost(link.host))

    /** V6.9 온라인 링크 평판 조회 대상인지(화이트리스트·목록 일치가 아닌 링크만). */
    fun needsReputationCheck(link: ExtractedLink, phishing: PhishingSet?): Boolean =
        needsAiCheck(link, phishing)
}
