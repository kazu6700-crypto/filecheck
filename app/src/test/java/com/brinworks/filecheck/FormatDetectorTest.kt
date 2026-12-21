package com.brinworks.filecheck

import com.brinworks.filecheck.engine.Ev
import com.brinworks.filecheck.engine.FormatDetector
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FormatDetectorTest {

    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }
    private fun withText(prefix: ByteArray, text: String): ByteArray = prefix + text.toByteArray(Charsets.ISO_8859_1)

    @Test
    fun pdfMatch() {
        val a = FormatDetector.assess("a.pdf", "%PDF-1.7 test".toByteArray())
        assertEquals(Ev.FORMAT_MATCH, a.evidenceCode)
        assertEquals(true, a.matched)
        assertEquals("PDF", a.detectedLabel)
    }

    @Test
    fun pngMatchAndJpgMismatch() {
        val png = bytes(0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0)
        assertEquals(Ev.FORMAT_MATCH, FormatDetector.assess("photo.png", png).evidenceCode)
        val mismatch = FormatDetector.assess("photo.jpg", png)
        assertEquals(Ev.FORMAT_MISMATCH, mismatch.evidenceCode)
        assertEquals("PNG", mismatch.detectedLabel)
        assertEquals("JPEG", mismatch.expectedLabel)
    }

    @Test
    fun jpgExtensionWithZipContentIsMismatch() {
        val zip = withText(bytes(0x50, 0x4B, 0x03, 0x04), "word/document.xml")
        val a = FormatDetector.assess("note.jpg", zip)
        assertEquals(Ev.FORMAT_MISMATCH, a.evidenceCode)
        assertEquals(true, a.detectedLabel!!.contains("ZIP"))
        assertEquals(true, a.detail.contains("ZIP"))
        assertEquals(true, a.detail.contains(".jpg"))
    }

    @Test
    fun officeZipSubtypes() {
        val docx = withText(bytes(0x50, 0x4B, 0x03, 0x04), "word/document.xml")
        assertEquals(true, FormatDetector.detect(docx)!!.label.contains("Word"))
        val xlsx = withText(bytes(0x50, 0x4B, 0x03, 0x04), "xl/workbook.xml")
        assertEquals(true, FormatDetector.detect(xlsx)!!.label.contains("Excel"))
        val pptx = withText(bytes(0x50, 0x4B, 0x03, 0x04), "ppt/presentation.xml")
        assertEquals(true, FormatDetector.detect(pptx)!!.label.contains("PowerPoint"))
        val hwpx = withText(bytes(0x50, 0x4B, 0x03, 0x04), "mimetypeapplication/hwp+zip")
        assertEquals(true, FormatDetector.detect(hwpx)!!.label.contains("HWPX"))
        val apk = withText(bytes(0x50, 0x4B, 0x03, 0x04), "AndroidManifest.xml")
        assertEquals(true, FormatDetector.detect(apk)!!.label.contains("APK"))
    }

    @Test
    fun oldOfficeAndHwpAreOle2() {
        val ole = bytes(0xD0, 0xCF, 0x11, 0xE0, 0xA1, 0xB1, 0x1A, 0xE1, 0, 0)
        assertEquals(Ev.FORMAT_MATCH, FormatDetector.assess("old.doc", ole).evidenceCode)
        assertEquals(Ev.FORMAT_MATCH, FormatDetector.assess("old.hwp", ole).evidenceCode)
        assertEquals(Ev.FORMAT_MATCH, FormatDetector.assess("old.xls", ole).evidenceCode)
        // .docx인데 OLE2(구형)이면 불일치
        assertEquals(Ev.FORMAT_MISMATCH, FormatDetector.assess("fake.docx", ole).evidenceCode)
    }

    @Test
    fun mp4Mp3Webp() {
        val mp4 = bytes(0, 0, 0, 0x18, 0x66, 0x74, 0x79, 0x70, 0x69, 0x73, 0x6F, 0x6D)
        assertEquals(Ev.FORMAT_MATCH, FormatDetector.assess("clip.mp4", mp4).evidenceCode)
        val mp3 = "ID3\u0003\u0000".toByteArray(Charsets.ISO_8859_1)
        assertEquals(Ev.FORMAT_MATCH, FormatDetector.assess("song.mp3", mp3).evidenceCode)
        val mp3frame = bytes(0xFF, 0xFB, 0x90, 0x64)
        assertEquals("MP3", FormatDetector.detect(mp3frame)!!.family)
        val webp = "RIFF\u0000\u0000\u0000\u0000WEBPVP8 ".toByteArray(Charsets.ISO_8859_1)
        assertEquals(Ev.FORMAT_MATCH, FormatDetector.assess("img.webp", webp).evidenceCode)
    }

    @Test
    fun peDisguisedAsJpg() {
        val pe = bytes(0x4D, 0x5A, 0x90, 0x00, 0x03, 0x00, 0x00, 0x00)
        val a = FormatDetector.assess("photo.jpg", pe)
        assertEquals(Ev.FORMAT_MISMATCH, a.evidenceCode)
        assertEquals("PE", FormatDetector.detect(pe)!!.family)
    }

    @Test
    fun emptyFile() {
        val a = FormatDetector.assess("empty.pdf", ByteArray(0))
        assertEquals(Ev.EMPTY_FILE, a.evidenceCode)
        assertNull(a.detectedLabel)
    }

    @Test
    fun unknownAndUnsupportedExtension() {
        val text = "hello world".toByteArray()
        assertEquals(Ev.FORMAT_UNKNOWN, FormatDetector.assess("readme.txt", text).evidenceCode)
        assertEquals(Ev.FORMAT_UNKNOWN, FormatDetector.assess("noext", text).evidenceCode)
        // 지원하지 않는 확장자지만 ZIP 서명이면 형식은 단서로 남는다
        val zip = bytes(0x50, 0x4B, 0x03, 0x04, 0, 0)
        val unsupported = FormatDetector.assess("archive.bin", zip)
        assertEquals(Ev.FORMAT_UNKNOWN, unsupported.evidenceCode)
        assertEquals(true, unsupported.detectedLabel!!.contains("ZIP"))
    }
}
