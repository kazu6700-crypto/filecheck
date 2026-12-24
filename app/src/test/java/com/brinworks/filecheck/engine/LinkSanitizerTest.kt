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
}
