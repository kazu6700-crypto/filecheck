package com.brinworks.filecheck

import com.brinworks.filecheck.engine.SignatureSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SignatureSetTest {

    private val h1 = "a".repeat(64)
    private val h2 = "B".repeat(64)

    @Test
    fun parsesValidJson() {
        val json = """{"schema":"brinworks.signatures/1","version":"2026.12.21","generated_at":"2026-12-21T00:00:00Z","count":2,"sha256":["$h1","$h2"],"sources":[{"name":"feed","url":"https://example.org","license":"MIT"}]}"""
        val s = SignatureSet.parse(json)
        assertEquals(2, s.count)
        assertEquals("2026.12.21", s.version)
        assertTrue(s.contains(h1))
        assertTrue(s.contains(h2.lowercase()))
        assertFalse(s.contains("c".repeat(64)))
        assertEquals("feed", s.sources.first().name)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsWrongSchema() {
        SignatureSet.parse("""{"schema":"other/1","version":"1","generated_at":"x","count":0,"sha256":[]}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBadHash() {
        SignatureSet.parse("""{"schema":"brinworks.signatures/1","version":"1","generated_at":"x","count":1,"sha256":["nothex"]}""")
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsCountMismatch() {
        SignatureSet.parse("""{"schema":"brinworks.signatures/1","version":"1","generated_at":"x","count":5,"sha256":["$h1"]}""")
    }
}
