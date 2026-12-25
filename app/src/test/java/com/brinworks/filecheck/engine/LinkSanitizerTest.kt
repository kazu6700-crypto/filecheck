package com.brinworks.filecheck.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LinkSanitizerTest {

    @Test fun sanitize_stripsUserinfoQueryFragment() {
        val r = LinkSanitizer.sanitize("https://user:pass@Example.COM/path/page?token=abc#frag")
        assertNotNull(r)
        assertEquals("https://example.com/path/page", r!!.displayUrl)
        assertEquals("example.com", r.host)
        assertEquals("/path/page", r.path)
    }

    @Test fun sanitize_removesPhoneNumberFromPath() {
        val r = LinkSanitizer.sanitize("https://example.com/010-1234-5678/check")
        assertNotNull(r)
        assertFalse(r!!.displayUrl.contains("010"))
    }

    @Test fun sanitize_rejectsNonHttpAndGarbage() {
        assertNull(LinkSanitizer.sanitize("<ftp://example.com/file>"))
        assertNull(LinkSanitizer.sanitize("not a url"))
        assertNull(LinkSanitizer.sanitize("https://nodot/path"))
    }

    @Test fun normalizeHost_stripsWwwPortAndCase() {
        assertEquals("example.com", LinkSanitizer.normalizeHost("WWW.Example.COM:443"))
    }

    @Test fun shortener_detected() {
        val r = LinkSanitizer.sanitize("https://bit.ly/3abcXYZ")
        assertTrue(r!!.isShortener)
        assertTrue(LinkSanitizer.isShortener("tinyurl.com"))
        assertFalse(LinkSanitizer.isShortener("example.com"))
    }

    @Test fun ipHost_detected() {
        val r = LinkSanitizer.sanitize("http://192.168.0.1/login")
        assertTrue(r!!.isIpHost)
        assertFalse(LinkSanitizer.isIpHost("999.1.1.1"))
        assertFalse(LinkSanitizer.isIpHost("example.com"))
    }

    @Test fun apkLink_detected() {
        val r = LinkSanitizer.sanitize("https://example.com/files/app.apk?x=1")
        assertTrue(r!!.looksLikeApk)
    }

    @Test fun similarDomain_subdomainTrick() {
        assertEquals("naver.com", LinkSanitizer.similarDomainOf("naver.com.evil.example"))
    }

    @Test fun similarDomain_labelContains() {
        assertEquals("naver.com", LinkSanitizer.similarDomainOf("naver-login.example.com"))
    }

    @Test fun similarDomain_typo() {
        assertEquals("kakao.com", LinkSanitizer.similarDomainOf("kakaoo.com"))
    }

    @Test fun similarDomain_legitIsNull() {
        assertNull(LinkSanitizer.similarDomainOf("naver.com"))
        assertNull(LinkSanitizer.similarDomainOf("mail.naver.com"))
        assertNull(LinkSanitizer.similarDomainOf("example.com"))
    }

    @Test fun extractAndSanitize_fromSmsText() {
        val text = "[Web발신] 확인 부탁드립니다 https://bit.ly/abc?u=1 그리고 https://example.com/a#x"
        val links = LinkSanitizer.extractAndSanitize(text)
        assertEquals(2, links.size)
        assertTrue(links[0].isShortener)
        assertEquals("https://example.com/a", links[1].displayUrl)
    }

    @Test fun extractAndSanitize_dedupes() {
        val text = "https://example.com/a?x=1 https://example.com/a?x=2"
        assertEquals(1, LinkSanitizer.extractAndSanitize(text).size)
    }

    // --- 2026-12-25 오탐 수정 회귀 테스트 ---
    @Test fun similarDomain_exampleKrIsNotOrKr() {
        assertNull(LinkSanitizer.similarDomainOf("example.kr"))
        assertNull(LinkSanitizer.similarDomainOf("example.co.kr"))
        assertNull(LinkSanitizer.similarDomainOf("www.example.or.kr"))
    }

    @Test fun similarDomain_kakaobankIsNotKakao() {
        assertNull(LinkSanitizer.similarDomainOf("kakaobank.com"))
        assertNull(LinkSanitizer.similarDomainOf("www.kakaobank.com"))
        assertNull(LinkSanitizer.similarDomainOf("kakaobank.co.kr"))
    }

    @Test fun similarDomain_bossIsNotToss() {
        assertNull(LinkSanitizer.similarDomainOf("boss.com"))
        assertNull(LinkSanitizer.similarDomainOf("toss.im"))
    }

    @Test fun similarDomain_stillCatchesImpersonation() {
        assertEquals("naver.com", LinkSanitizer.similarDomainOf("navar.com"))
        assertEquals("kakao.com", LinkSanitizer.similarDomainOf("kakao-login.example.com"))
        assertEquals("naver.com", LinkSanitizer.similarDomainOf("login.naver.com.evil.example"))
    }

    @Test fun sanitize_keepsAtSignInPath() {
        val r = LinkSanitizer.sanitize("https://example.com/@user/path")
        assertNotNull(r)
        assertEquals("https://example.com/@user/path", r!!.displayUrl)
        assertEquals("example.com", r.host)
    }

    @Test fun sanitize_stripsUserinfoButKeepsPathAt() {
        val r = LinkSanitizer.sanitize("https://user:pass@example.com/@user")
        assertEquals("https://example.com/@user", r!!.displayUrl)
    }

    @Test fun apkLink_percentEncodedDot() {
        val r = LinkSanitizer.sanitize("https://example.com/files/app%2eapk")
        assertTrue(r!!.looksLikeApk)
        assertTrue(LinkSanitizer.looksLikeApkPath("/files/app.apk/"))
        assertFalse(LinkSanitizer.looksLikeApkPath("/files/app.apkx"))
    }

    @Test fun extract_schemelessShortenerOnly() {
        val links = LinkSanitizer.extractAndSanitize("확인 bit.ly/abc123 그리고 example.com/page")
        assertEquals(1, links.size)
        assertTrue(links[0].isShortener)
        assertEquals("https://bit.ly/abc123", links[0].displayUrl)
    }

    @Test fun registrableLabel_cases() {
        assertEquals("example", LinkSanitizer.registrableLabel("example.co.kr"))
        assertEquals("naver", LinkSanitizer.registrableLabel("mail.naver.com"))
        assertEquals("boss", LinkSanitizer.registrableLabel("boss.com"))
    }
}
