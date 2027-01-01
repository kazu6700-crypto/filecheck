package com.brinworks.filecheck

import com.brinworks.filecheck.engine.LinkGuard
import com.brinworks.filecheck.engine.LinkReputationRules
import com.brinworks.filecheck.engine.LinkSanitizer
import com.brinworks.filecheck.engine.LinkVerdictType
import com.brinworks.filecheck.engine.PhishingBlockText
import com.brinworks.filecheck.engine.PhishingSet
import com.brinworks.filecheck.engine.ReputationCaution
import com.brinworks.filecheck.engine.SignatureSet
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V6.9 해시 목록 확대 · 링크 평판 조회 · 배포 검증.
 * - 악성코드 해시 69,386 → 206,041건 (무료 피드 3곳 · malicious-hash 다부품 · blackpot.io · TweetFeed)
 * - 피싱 도메인 270 → 17,594개 (OpenPhish · URLhaus 도메인 · Phishing Domains Blocklist)
 * - 링크 평판: 도메인 등록 나이(RDAP, 키 불필요) · Google Safe Browsing(무료 키) · abuse.ch URLhaus(무료 Auth-Key)
 * - 버전 6.9.0 (versionCode 16) · ?v=69 · ‘치료’ 문구 3곳은 V8.1에서 ‘보호’로 변경.
 */
class V69ContentTest {

    private val strings = File("src/main/res/values/strings.xml").readText()
    private val gradle = File("build.gradle.kts").readText()
    private val html = File("../docs/index.html").readText()
    private val readme = File("../README.md").readText()
    private val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
    private val linkCheck = File("src/main/java/com/brinworks/filecheck/platform/LinkCheckService.kt").readText()
    private val linkReputation = File("src/main/java/com/brinworks/filecheck/platform/LinkReputationService.kt").readText()
    private val phishingRepo = File("src/main/java/com/brinworks/filecheck/platform/PhishingRepository.kt").readText()
    private val smsWatch = File("src/main/java/com/brinworks/filecheck/platform/SmsWatch.kt").readText()
    private val updateSignatures = File("../tools/update_signatures.py").readText()
    private val updatePhishing = File("../tools/update_phishing.py").readText()

    private fun stringValue(name: String): String? {
        val m = Regex("<string name=\"$name\">([^<]*)</string>").find(strings) ?: return null
        return m.groupValues[1]
    }

    // ---------- 버전 · 배포 ----------
    // V6.9 버전·설치 페이지 검사는 V7.0에서 V70ContentTest로 옮겼습니다(현재 버전 검사는 최신 버전 테스트·GuardianKirinAssetTest가 담당).

    // ---------- 해시 목록 확대 ----------

    @Test
    fun signatureFeeds_expandedWithFreeSources() {
        assertTrue("malicious-hash 다부품 패턴", updateSignatures.contains("full-hash-sha256-{part}"))
        assertTrue("blackpot.io 피드", updateSignatures.contains("https://blackpot.io/threat-feed/hashes.txt"))
        assertTrue("blackpot 라이선스 표기", updateSignatures.contains("\"license\": \"CC0-1.0\""))
        assertTrue("TweetFeed 유지", updateSignatures.contains("https://api.tweetfeed.live/v1/blocklist/sha256.txt"))
        assertTrue("상한 400,000 이상", updateSignatures.contains("default=400000"))
        assertFalse("abuse.ch 키 없이 쓰지 않는다", updateSignatures.contains("mb-api.abuse.ch"))
    }

    @Test
    fun signatureData_requestedSizeAndSources() {
        val f = File("../docs/signatures.json")
        val assets = File("src/main/assets/signatures.json")
        assertTrue("docs 목록 존재", f.exists())
        assertTrue("assets 목록 존재", assets.exists())
        assertTrue("앱 assets 목록은 다운로드 상한 32MB 미만", assets.length() < 32L * 1024 * 1024)
        assertEquals("assets와 docs는 같은 파일", f.readText(), assets.readText())
        // 건수 범위는 생성기(update_signatures.py) 기본값과 같은 계약을 쓴다.
        // 라이브 피드가 하루하루 달라져도(예: blackpot.io 503으로 2곳만 살아 있을 때) 이 불변조건은 지켜진다.
        val minCount = Regex("--min-count\"[^\\n]*default=(\\d+)").find(updateSignatures)?.groupValues?.get(1)?.toInt()
            ?: fail("update_signatures.py --min-count 기본값을 찾지 못했습니다")
        val maxCount = Regex("--max-count\"[^\\n]*default=(\\d+)").find(updateSignatures)?.groupValues?.get(1)?.toInt()
            ?: fail("update_signatures.py --max-count 기본값을 찾지 못했습니다")
        assertTrue("최소 건수 기본값이 합리적 범위", minCount in 50000..150000)
        assertTrue("상한 기본값이 합리적 범위", maxCount in 200000..500000)
        val text = f.readText(Charsets.UTF_8)
        val s = SignatureSet.parse(text)
        val root = JSONObject(text)
        assertTrue("시그니처 ${minCount}건 이상(실제 ${s.count})", s.count >= minCount)
        assertTrue("시그니처 상한 ${maxCount}건 이하(실제 ${s.count})", s.count <= maxCount)
        assertEquals("count와 실제 항목 수", s.count, s.hashes.size)
        assertTrue("모든 해시가 소문자 SHA-256 64자", s.hashes.all { Regex("^[0-9a-f]{64}$").matches(it) })
        assertTrue("version 형식(YYYY.MM.DD)", Regex("^\\d{4}\\.\\d{2}\\.\\d{2}$").matches(s.version))
        assertTrue("generated_at 형식(ISO UTC)", Regex("^\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}Z$").matches(s.generatedAt))
        assertEquals("schema", SignatureSet.SCHEMA, root.optString("schema"))
        assertEquals("hash_algorithm", "sha256", root.optString("hash_algorithm"))
        val truncated = root.optBoolean("truncated", false)
        if (truncated) assertEquals("truncated면 상한에서 잘림", maxCount, s.count)
        // 출처는 그날 살아 있던 무료 공개 피드(최대 3곳)만 쓰고, 필수 필드를 채운다.
        assertTrue("출처 1곳 이상(실제 ${s.sources.size}곳)", s.sources.size in 1..3)
        assertTrue("출처 필수 필드", s.sources.all { it.name.isNotBlank() && it.url.startsWith("https://") && it.license.isNotBlank() })
        assertTrue("알려진 무료 출처만", s.sources.all { src ->
            (src.name.contains("malicious-hash") && src.license == "MIT") ||
                (src.name.contains("blackpot.io") && src.license == "CC0-1.0") ||
                (src.name.contains("TweetFeed") && src.license == "CC0-1.0")
        })
        assertTrue("생성기에 세 피드가 모두 설정돼 있다",
            updateSignatures.contains("malicious-hash") && updateSignatures.contains("blackpot.io") && updateSignatures.contains("TweetFeed"))
    }

    // ---------- 피싱 도메인 목록 확대 ----------

    @Test
    fun phishingFeeds_mergedFromFreeLists() {
        assertTrue("URLhaus 도메인 미러", updatePhishing.contains("urlhaus-filter-domains.txt"))
        assertTrue("Phishing Domains Blocklist", updatePhishing.contains("phishing-filter-domains.txt"))
        assertTrue("OpenPhish 유지", updatePhishing.contains("https://openphish.com/feed.txt"))
        assertTrue("CC BY-SA 4.0 표기", updatePhishing.contains("CC BY-SA 4.0"))
    }

    @Test
    fun phishingData_mergedAndParsesInApp() {
        val f = File("../docs/phishing.json")
        val assets = File("src/main/assets/phishing.json")
        assertTrue("docs 피싱 목록 존재", f.exists())
        assertEquals("assets와 docs는 같은 파일", f.readText(), assets.readText())
        val text = f.readText(Charsets.UTF_8)
        val set = PhishingSet.parse(text)
        assertTrue("피싱 호스트 1만 개 이상(실제 ${set.hosts.size})", set.hosts.size >= 10000)
        assertTrue("앱 다운로드 상한 8MB 미만", text.toByteArray(Charsets.UTF_8).size < 8 * 1024 * 1024)
        val root = JSONObject(text)
        val sources = root.optJSONArray("sources") ?: fail("sources 배열이 없습니다")
        assertEquals(3, sources.length())
        assertTrue("합본 출처 표기", set.source.contains("OpenPhish"))
        assertTrue("합본 출처 표기(URLhaus)", set.source.contains("URLhaus"))
        // 오탐 방지: 공동 호스팅 최상위 도메인 단독 항목은 없다.
        for (shared in PhishingSet.SHARED_HOSTING) assertFalse("공동 호스팅 단독 항목: $shared", set.hosts.contains(shared))
        // 정상 도메인 화이트리스트와 겹쳐도 화이트리스트가 우선한다.
        val naver = LinkGuard.parseSingleUrl("https://www.naver.com/login")!!
        assertFalse(LinkGuard.evaluate(naver, set, null, ReputationCaution("새 도메인입니다.", "도메인 등록 나이(RDAP)")).isCaution)
    }

    private fun fail(message: String): Nothing = throw AssertionError(message)

    // ---------- 링크 평판 판정 ----------

    @Test
    fun reputationCaution_verdictAndPrecedence() {
        val link = LinkGuard.parseSingleUrl("https://fresh-scam.example/login")!!
        val rep = ReputationCaution("등록한 지 3일 된 새 도메인입니다(fresh-scam.example).", "도메인 등록 나이(RDAP)")
        val v = LinkGuard.evaluate(link, null, null, rep)
        assertEquals(LinkVerdictType.REPUTATION_CAUTION, v.type)
        assertEquals("등록한 지 3일 된 새 도메인입니다(fresh-scam.example).", v.reason)
        assertEquals("도메인 등록 나이(RDAP)", v.basis)
        assertTrue("주의로 경고 대상", v.shouldWarn)
        assertTrue("isCaution", v.isCaution)
        assertFalse("확인된 위협은 아니다", v.isThreat)
    }

    @Test
    fun reputationCaution_order_listedThenReputationThenAi() {
        val link = LinkGuard.parseSingleUrl("https://known-phish.example/pay")!!
        val rep = ReputationCaution("URLhaus에 악성코드 배포 호스트로 등록된 도메인입니다.", "URLhaus 호스트 조회")
        val listedSet = PhishingSet("2026.12.27", "2026-12-27T00:00:00Z", setOf("known-phish.example"))
        assertEquals(
            "목록 일치가 평판·AI보다 먼저",
            LinkVerdictType.LISTED, LinkGuard.evaluate(link, listedSet, "AI도 의심", rep).type
        )
        assertEquals(
            "평판 단서가 AI 추정보다 먼저",
            LinkVerdictType.REPUTATION_CAUTION, LinkGuard.evaluate(link, null, "AI도 의심", rep).type
        )
        assertEquals(
            "평판 단서가 없으면 AI 추정",
            LinkVerdictType.AI_CAUTION, LinkGuard.evaluate(link, null, "은행을 사칭하는 낯선 도메인입니다", null).type
        )
        assertEquals(
            "빈 평판 문구는 무시",
            LinkVerdictType.UNKNOWN, LinkGuard.evaluate(link, null, null, ReputationCaution("  ", "근거")).type
        )
    }

    @Test
    fun reputationRules_domainAgeFromRdap() {
        val rdap = """{"ldhName":"FRESH-SCAM.EXAMPLE","events":[{"eventAction":"expiration","eventDate":"2027-12-20T00:00:00Z"},{"eventAction":"registration","eventDate":"2026-12-20T00:00:00Z"}]}"""
        val reg = LinkReputationRules.parseIsoUtcMillis("2026-12-20T00:00:00Z")
        assertNotNull(reg)
        val now = reg!! + 3L * 86_400_000L
        assertEquals(3, LinkReputationRules.ageDaysFromRdap(rdap, now))
        assertTrue(LinkReputationRules.isYoungDomain(3))
        assertFalse(LinkReputationRules.isYoungDomain(LinkReputationRules.MIN_DOMAIN_AGE_DAYS))
        assertFalse(LinkReputationRules.isYoungDomain(-1))
        val reason = LinkReputationRules.youngDomainCaution(rdap, "fresh-scam.example", now)
        assertNotNull(reason)
        assertTrue(reason!!.contains("3일"))
        assertTrue(reason.contains("fresh-scam.example"))
        assertNull("30일 넘은 도메인은 주의 아님", LinkReputationRules.youngDomainCaution(rdap, "fresh-scam.example", reg + 40L * 86_400_000L))
        assertNull("registration 이벤트 없음", LinkReputationRules.ageDaysFromRdap("""{"events":[{"eventAction":"expiration","eventDate":"2027-12-20T00:00:00Z"}]}""", now))
        assertNull("JSON 아님", LinkReputationRules.ageDaysFromRdap("not json", now))
        assertEquals(1191954050000L, LinkReputationRules.parseIsoUtcMillis("2007-10-09T18:20:50Z"))
        assertNull("짧은 문자열", LinkReputationRules.parseIsoUtcMillis("2007-10-09"))
    }

    @Test
    fun reputationRules_safeBrowsing() {
        assertNull("일치 없음", LinkReputationRules.safeBrowsingCaution("{}"))
        assertNull("빈 matches", LinkReputationRules.safeBrowsingCaution("""{"matches":[]}"""))
        val hit = LinkReputationRules.safeBrowsingCaution(
            """{"matches":[{"threatType":"SOCIAL_ENGINEERING","platformType":"ANY_PLATFORM","threat":{"url":"https://scam.example/"}},{"threatType":"MALWARE"}]}"""
        )
        assertNotNull(hit)
        assertTrue(hit!!.contains("Google Safe Browsing 위협 목록과 일치"))
        assertTrue(hit.contains("피싱(사회공학)"))
        assertTrue(hit.contains("악성코드"))
        assertNull("해석 불가", LinkReputationRules.safeBrowsingCaution("<html>error</html>"))
    }

    @Test
    fun reputationRules_urlhaus() {
        val hit = LinkReputationRules.urlhausCaution("""{"query_status":"is_malware","host":"bad.example","url_count":3}""")
        assertNotNull(hit)
        assertTrue(hit!!.contains("URLhaus"))
        assertTrue(hit.contains("URL 3개"))
        assertNull("목록에 없음", LinkReputationRules.urlhausCaution("""{"query_status":"no_results"}"""))
        assertNull("키 오류는 조용히 무시", LinkReputationRules.urlhausCaution("""{"query_status":"invalid_auth_key"}"""))
        assertNull("해석 불가", LinkReputationRules.urlhausCaution("oops"))
    }

    @Test
    fun registrableDomain_forRdapLookup() {
        assertEquals("naver.com", LinkSanitizer.registrableDomain("www.naver.com"))
        assertEquals("example.co.kr", LinkSanitizer.registrableDomain("a.b.example.co.kr"))
        assertEquals("scam.example", LinkSanitizer.registrableDomain("login.scam.example"))
        assertEquals("kakao.com", LinkSanitizer.registrableDomain("kakao.com"))
    }

    // ---------- 배선 · 개인정보 ----------

    @Test
    fun linkCheckService_usesReputationBeforeAi() {
        assertTrue(linkCheck.contains("LinkReputationService(context)"))
        assertTrue(linkCheck.contains("needsReputationCheck"))
        assertTrue(linkCheck.contains("MAX_REPUTATION_PER_SCAN = 5"))
        assertTrue(linkCheck.contains("reputationFindings"))
        assertTrue("평판 단서가 있으면 AI 호출을 건너뛴다", linkCheck.contains("if (reputationFindings.containsKey(key)) continue"))
        val evalIdx = linkCheck.indexOf("LinkGuard.evaluate(link, phishing, aiReasons[key], reputationFindings[key], onDeviceResults[key])")
        assertTrue("평판·온디바이스 결과를 evaluate에 넘긴다", evalIdx > 0)
    }

    @Test
    fun reputationService_endpointsAndPrivacy() {
        assertTrue("RDAP", linkReputation.contains("https://rdap.org"))
        assertTrue("Safe Browsing v4", linkReputation.contains("https://safebrowsing.googleapis.com/v4/threatMatches:find"))
        assertTrue("URLhaus host", linkReputation.contains("https://urlhaus-api.abuse.ch/v1/host/"))
        assertTrue("Auth-Key 헤더", linkReputation.contains("\"Auth-Key\" to key"))
        assertTrue("호스트만 보낸다(URLhaus 폼)", linkReputation.contains("\"host=\" + URLEncoder.encode(host"))
        assertTrue("정제 경로만 보낸다", linkReputation.contains("val cleanPath = if (path.startsWith(\"/\")) path"))
        assertTrue("도메인 나이 기본 켜짐", linkReputation.contains("getBoolean(KEY_DOMAIN_AGE, true)"))
        assertTrue("실패는 조용히 null", linkReputation.contains("return null"))
        assertFalse("문자 본문을 보내지 않는다", linkReputation.contains("smsBody") || linkReputation.contains("body_text"))
    }

    @Test
    fun phishingRepository_prefersMergedMirror() {
        val fn = phishingRepo.indexOf("fun checkForUpdate")
        assertTrue(fn > 0)
        val body = phishingRepo.substring(fn)
        val mirrorIdx = body.indexOf("fetchText(mirrorUrl)")
        val feedIdx = body.indexOf("fetchText(feedUrl)")
        assertTrue("미러와 직접 피드가 모두 있다", mirrorIdx > 0 && feedIdx > 0)
        assertTrue("V6.9: 합본 미러를 먼저 받는다", mirrorIdx < feedIdx)
    }

    @Test
    fun uiAndLabels_wiredForReputationCaution() {
        assertTrue("설정 버튼 문자열", strings.contains("name=\"settings_btn_link_reputation\""))
        assertTrue("평판 범위 안내 문자열", strings.contains("name=\"link_reputation_scope\""))
        assertTrue("설정 대화상자", main.contains("private fun showLinkReputationSettingsDialog()"))
        assertTrue("설정 버튼 배선", main.contains("showLinkReputationSettingsDialog()"))
        assertTrue("요약 한 줄", main.contains("링크 평판: "))
        assertTrue("경고 대화상자 평판 분기", main.contains("LinkVerdictType.REPUTATION_CAUTION.name ->"))
        assertTrue("결과 카드 평판 분기", main.contains("주의(링크 평판)"))
        assertTrue("문자 감시 정렬 평판 포함", smsWatch.contains("LinkVerdictType.REPUTATION_CAUTION -> 1"))
        assertEquals("링크 평판 주의", PhishingBlockText.typeLabel(LinkVerdictType.REPUTATION_CAUTION.name))
        assertTrue("판정 문구 존댓말", main.contains("링크 평판에서 위험 단서가 나왔습니다."))
        assertTrue("V8.1 보호 문구 반영", strings.contains("보호") && !strings.contains("치료"))
    }
}
