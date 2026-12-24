package com.brinworks.filecheck.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrustGuardTest {

    private val signer = "a".repeat(64)
    private val otherSigner = "b".repeat(64)
    private val whitelist = listOf(
        TrustedPublisher("BRINWORKS", "com.brinworks.app", signer)
    )

    @Test fun normalizeHash_removesSeparatorsAndLowercases() {
        assertEquals("abcd12", TrustGuard.normalizeHash("AB:CD-12 "))
        assertEquals("", TrustGuard.normalizeHash(null))
    }

    @Test fun isValidSha256_checksLengthAndHex() {
        assertTrue(TrustGuard.isValidSha256(signer))
        assertTrue(TrustGuard.isValidSha256(signer.uppercase()))
        assertFalse(TrustGuard.isValidSha256("abc"))
        assertFalse(TrustGuard.isValidSha256("z".repeat(64)))
        assertFalse(TrustGuard.isValidSha256(null))
    }

    @Test fun verifyPinnedSigner_matchesNormalized() {
        val formatted = signer.chunked(2).joinToString(":").uppercase()
        assertTrue(TrustGuard.verifyPinnedSigner(formatted, signer))
        assertFalse(TrustGuard.verifyPinnedSigner(otherSigner, signer))
        assertFalse(TrustGuard.verifyPinnedSigner(null, signer))
        assertFalse(TrustGuard.verifyPinnedSigner(signer, "invalid"))
    }

    @Test fun evaluate_allMatch_isTrusted() {
        val r = TrustGuard.evaluate("brinworks", "com.brinworks.app", signer, whitelist)
        assertEquals(TrustVerdict.TRUSTED, r.verdict)
    }

    @Test fun evaluate_signerMismatch_isImpersonationGuard() {
        val r = TrustGuard.evaluate("BRINWORKS", "com.brinworks.app", otherSigner, whitelist)
        assertEquals(TrustVerdict.SIGNER_MISMATCH, r.verdict)
    }

    @Test fun evaluate_publisherMismatch() {
        val r = TrustGuard.evaluate("Someone Else", "com.brinworks.app", signer, whitelist)
        assertEquals(TrustVerdict.PUBLISHER_MISMATCH, r.verdict)
    }

    @Test fun evaluate_unknownPackage() {
        val r = TrustGuard.evaluate("BRINWORKS", "com.unknown.app", signer, whitelist)
        assertEquals(TrustVerdict.UNKNOWN, r.verdict)
    }

    @Test fun detectAddedPermissions_reportsOnlyNew() {
        val baseline = mapOf(
            "com.a" to TrustGuard.BaselineEntry(setOf("CAMERA", "INTERNET"), 100L)
        )
        val r = TrustGuard.detectAddedPermissions(
            "com.a", setOf("CAMERA", "INTERNET", "READ_SMS"), baseline
        )
        assertEquals(listOf("READ_SMS"), r.addedPermissions)
    }

    @Test fun detectAddedPermissions_noIncrease() {
        val baseline = mapOf(
            "com.a" to TrustGuard.BaselineEntry(setOf("CAMERA", "INTERNET"), 100L)
        )
        val r = TrustGuard.detectAddedPermissions("com.a", setOf("CAMERA"), baseline)
        assertTrue(r.addedPermissions.isEmpty())
    }

    @Test fun detectAddedPermissions_newPackageNotIncrease() {
        val r = TrustGuard.detectAddedPermissions("com.new", setOf("CAMERA"), emptyMap())
        assertTrue(r.addedPermissions.isEmpty())
    }

    @Test fun detectAllIncreases_filtersAndSorts() {
        val baseline = mapOf(
            "com.b" to TrustGuard.BaselineEntry(setOf("INTERNET"), 1L),
            "com.a" to TrustGuard.BaselineEntry(setOf("INTERNET"), 1L)
        )
        val current = mapOf(
            "com.b" to setOf("INTERNET", "CAMERA"),
            "com.a" to setOf("INTERNET")
        )
        val r = TrustGuard.detectAllIncreases(current, baseline)
        assertEquals(1, r.size)
        assertEquals("com.b", r[0].packageName)
    }
}
