package com.brinworks.filecheck

import com.brinworks.filecheck.engine.LinkGuard
import com.brinworks.filecheck.engine.LinkVerdictType
import com.brinworks.filecheck.engine.PhishingSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkGuardTest {

    private val feedText = """
        # comment
        https://www.roblox.com.ss/users/123/profile
        https://support-wallet-ledger-live-login-cd-five.vercel.app/ledger%20form/index.html
        https://tetes-air.pages.dev/product-reviews/B0DG4WZZPV?ie=UTF8
        https://evil-login.example.com/account?token=abc
        pages.dev
    """.trimIndent()

    @Test
    fun extractsMultipleLinksWithPunctuationAndKoreanText() {
        val body = "안녕하세요. [긴급] https://evil-login.example.com/account?token=abc 를 확인하세요. " +
            "두 번째 링크는 (http://bit.ly/3abcDEF) 이고 세 번째는 www.naver.com 입니다."
        val links = LinkGuard.extractLinks(body)
        assertEquals(3, links.size)
        val evil = links.first { it.host == "evil-login.example.com" }
        assertEquals("/account", evil.path)
        assertEquals("https://evil-login.example.com/account", evil.url)
        assertFalse(evil.url.contains("token"))
        assertEquals("https://evil-login.example.com/account", evil.aiUrl())

        val short = links.first { it.host == "bit.ly" }
        assertTrue(short.isShortener)
        assertEquals("http://bit.ly/3abcDEF", short.url)

        val naver = links.first { it.host == "www.naver.com" }
        assertTrue(LinkGuard.isWhitelisted(naver.host))
    }

    @Test
    fun extractsBareDomainsAndDefangedLinks() {
        val body = "이벤트 확인: naver-secure-login.xyz/promo 그리고 hxxp://evil-host.xyz/a?x=1"
        val links = LinkGuard.extractLinks(body)
        assertEquals(2, links.size)
        assertEquals("naver-secure-login.xyz", links[0].host)
        assertEquals("/promo", links[0].path)
        assertEquals("evil-host.xyz", links[1].host)
        assertEquals("/a", links[1].path)
        assertEquals("https://evil-host.xyz/a", links[1].aiUrl())
    }

    @Test
    fun ignoresEmailAddressesAndFileNames() {
        val body = "문의는 help@example.com 이고 파일은 photo.jpg 와 report.pdf 입니다."
        val links = LinkGuard.extractLinks(body)
        assertTrue(links.isEmpty())
    }

    @Test
    fun deduplicatesSameLink() {
        val body = "https://evil.example.com/a?x=1 https://evil.example.com/a?x=2 https://EVIL.example.com/a"
        val links = LinkGuard.extractLinks(body)
        assertEquals(1, links.size)
        assertEquals("evil.example.com", links[0].host)
    }

    @Test
    fun whitelistPassesLegitDomainsAndRejectsSpoofs() {
        assertTrue(LinkGuard.isWhitelisted("naver.com"))
        assertTrue(LinkGuard.isWhitelisted("m.naver.com"))
        assertTrue(LinkGuard.isWhitelisted("www.naver.com"))
        assertTrue(LinkGuard.isWhitelisted("kakao.com"))
        assertTrue(LinkGuard.isWhitelisted("www.gov.kr"))
        assertTrue(LinkGuard.isWhitelisted("hometax.go.kr"))
        assertTrue(LinkGuard.isWhitelisted("shinhan.com"))
        assertTrue(LinkGuard.isWhitelisted("www.sktelecom.com"))

        assertFalse(LinkGuard.isWhitelisted("naver.com.evil.kr"))
        assertFalse(LinkGuard.isWhitelisted("evilnaver.com"))
        assertFalse(LinkGuard.isWhitelisted("naver-com-secure.xyz"))
        assertFalse(LinkGuard.isWhitelisted("gov.kr.evil.com"))
    }

    @Test
    fun phishingFeedParsingSkipsCommentAndSharedApex() {
        val set = PhishingSet.fromOpenPhishText(feedText, "2026.12.21", "2026-12-21T00:00:00Z")
        assertEquals(4, set.hosts.size)
        assertFalse(set.hosts.contains("pages.dev"))
        assertTrue(set.containsHost("tetes-air.pages.dev"))
        assertTrue(set.containsHost("sub.tetes-air.pages.dev"))
        assertTrue(set.containsHost("EVIL-LOGIN.EXAMPLE.COM"))
        assertFalse(set.containsHost("example.com"))
        assertFalse(set.containsHost("vercel.app"))
    }

    @Test
    fun phishingJsonRoundTripAndSchemaCheck() {
        val set = PhishingSet.fromOpenPhishText(feedText, "2026.12.21", "2026-12-21T00:00:00Z")
        val parsed = PhishingSet.parse(set.toJson())
        assertEquals(set.hosts, parsed.hosts)
        assertEquals("2026.12.21", parsed.version)
        try {
            PhishingSet.parse("""{"schema":"other/1","version":"1","count":0,"hosts":[]}""")
            throw AssertionError("schema 오류를 거부해야 합니다.")
        } catch (_: IllegalArgumentException) {
        }
    }

    @Test
    fun twoStageVerdictRespectsWhitelistAndListOrder() {
        val set = PhishingSet.fromOpenPhishText(feedText, "2026.12.21", "2026-12-21T00:00:00Z")

        // 1) 화이트리스트가 먼저 — 목록에 있어도 정상 도메인
        val naver = LinkGuard.parseSingleUrl("https://m.naver.com/login?x=1")!!
        assertEquals(LinkVerdictType.WHITELISTED, LinkGuard.evaluate(naver, set, "AI도 의심했다").type)
        assertFalse(LinkGuard.needsAiCheck(naver, set))

        // 2) 목록 일치 — 확인된 위협, AI는 보내지 않음
        val listed = LinkGuard.parseSingleUrl("https://tetes-air.pages.dev/product-reviews/B0DG4WZZPV?ie=UTF8")!!
        val vListed = LinkGuard.evaluate(listed, set, "AI도 의심했다")
        assertEquals(LinkVerdictType.LISTED, vListed.type)
        assertTrue(vListed.isThreat)
        assertTrue(vListed.shouldWarn)
        assertEquals("도메인 목록 일치", vListed.basis)
        assertFalse(LinkGuard.needsAiCheck(listed, set))

        // 3) AI 추정 — 주의 (단정 아님)
        val unknown = LinkGuard.parseSingleUrl("https://look-alike-bank.xyz/login?token=secret")!!
        assertTrue(LinkGuard.needsAiCheck(unknown, set))
        assertFalse(unknown.aiUrl().contains("secret"))
        val vAi = LinkGuard.evaluate(unknown, set, "은행을 사칭하는 낯선 도메인입니다")
        assertEquals(LinkVerdictType.AI_CAUTION, vAi.type)
        assertTrue(vAi.isCaution)
        assertTrue(vAi.reason.startsWith("AI 추정:"))

        // 4) 확신 없으면 주의가 아니라 확인 안 됨
        val vUnknown = LinkGuard.evaluate(unknown, set, null)
        assertEquals(LinkVerdictType.UNKNOWN, vUnknown.type)
        assertFalse(vUnknown.shouldWarn)
        assertTrue(vUnknown.reason.contains("확인 안 됨"))
    }

    @Test
    fun shortenerIsDetectedButNotAutoFlagged() {
        val l = LinkGuard.parseSingleUrl("bit.ly/3xyz")
        assertNotNull(l)
        assertTrue(l!!.isShortener)
        assertEquals("bit.ly", l.host)
        assertEquals("/3xyz", l.path)
        assertEquals(LinkVerdictType.UNKNOWN, LinkGuard.evaluate(l, null, null).type)
    }

    @Test
    fun parseSingleUrlRejectsNonLinks() {
        assertNull(LinkGuard.parseSingleUrl("hello"))
        assertNull(LinkGuard.parseSingleUrl("1234.5678"))
        assertNull(LinkGuard.parseSingleUrl(""))
    }
}
