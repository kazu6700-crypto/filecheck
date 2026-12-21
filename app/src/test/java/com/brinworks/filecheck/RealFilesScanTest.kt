package com.brinworks.filecheck

import com.brinworks.filecheck.engine.Ev
import com.brinworks.filecheck.engine.Limits
import com.brinworks.filecheck.engine.RandomAccess
import com.brinworks.filecheck.engine.ScanEngine
import com.brinworks.filecheck.engine.ScanSource
import com.brinworks.filecheck.engine.ScanStatus
import com.brinworks.filecheck.engine.SignatureSet
import com.brinworks.filecheck.engine.SourceException
import com.brinworks.filecheck.engine.SourceItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.security.MessageDigest

/** 실제 디스크 파일로 엔진을 끝까지 돌려 보는 스모크 테스트(가짜 소스 대신 파일시스템 사용). */
class RealFilesScanTest {

    @get:Rule
    val tmp = TemporaryFolder()

    private class LocalSource(private val rootDir: File, private val label: String) : ScanSource {
        override fun roots() = listOf(SourceItem(rootDir.absolutePath, label, true))
        override fun listChildren(dir: SourceItem): List<SourceItem> {
            val f = File(dir.id)
            val arr = f.listFiles() ?: throw SourceException("FOLDER_LIST_FAILED")
            return arr.map {
                SourceItem(it.absolutePath, it.name, it.isDirectory, if (it.isDirectory) null else it.length())
            }
        }
        override fun readPrefix(item: SourceItem, maxBytes: Int): ByteArray {
            FileInputStream(item.id).use { ins ->
                val out = ByteArray(maxBytes)
                var off = 0
                while (off < maxBytes) {
                    val n = ins.read(out, off, maxBytes - off)
                    if (n < 0) break
                    off += n
                }
                return if (off == out.size) out else out.copyOf(off)
            }
        }
        override fun openStream(item: SourceItem): InputStream = FileInputStream(item.id)
        override fun randomAccess(item: SourceItem): RandomAccess {
            val raf = RandomAccessFile(item.id, "r")
            return object : RandomAccess {
                override fun length() = raf.length()
                override fun read(offset: Long, length: Int): ByteArray {
                    raf.seek(offset)
                    val b = ByteArray(length)
                    var off = 0
                    while (off < length) {
                        val n = raf.read(b, off, length - off)
                        if (n < 0) break
                        off += n
                    }
                    return if (off == b.size) b else b.copyOf(off)
                }
                override fun close() = raf.close()
            }
        }
    }

    private fun sha256(f: File): String {
        val d = MessageDigest.getInstance("SHA-256").digest(f.readBytes())
        return d.joinToString("") { "%02x".format(it) }
    }

    @Test
    fun scansRealDirectoryWithHashMatchMismatchAndEmpty() {
        val root = tmp.newFolder("store")
        val sub = File(root, "Download").apply { mkdirs() }
        val pdf = File(root, "doc.pdf").apply { writeText("%PDF-1.7 sample") }
        val disguised = File(sub, "photo.jpg").apply { writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04) + "word/document.xml".toByteArray()) }
        val known = File(sub, "sample.bin").apply { writeText("known-malware-sample-bytes") }
        val empty = File(root, "empty.txt").apply { writeText("") }
        val apk = File(sub, "unsigned.apk").apply {
            writeBytes(byteArrayOf(0x50, 0x4B, 0x03, 0x04) + "AndroidManifest.xml".toByteArray() + ByteArray(64))
        }

        val hash = sha256(known)
        val sigJson = """{"schema":"brinworks.signatures/1","version":"2026.12.21","generated_at":"2026-12-21T00:00:00Z","count":1,"sha256":["$hash"]}"""
        val sig = SignatureSet.parse(sigJson)

        val report = ScanEngine.scan(LocalSource(root, "내 저장소"), Limits(), signatures = sig)
        assertEquals(ScanStatus.COMPLETED, report.status)
        assertEquals(5, report.coverage.discovered)
        assertEquals(5, report.coverage.checked)

        val byName = report.files.associateBy { it.fileName }
        assertEquals(Ev.FORMAT_MATCH, byName["doc.pdf"]!!.evidence.first().code)
        assertTrue(byName["doc.pdf"]!!.hashChecked)
        assertTrue(byName["photo.jpg"]!!.hasMismatch)
        assertEquals("ZIP 계열(Word 문서 단서)", byName["photo.jpg"]!!.detectedLabel)
        assertTrue(byName["sample.bin"]!!.signatureMatch)
        assertEquals("2026.12.21", report.signatureVersion)
        assertEquals(Ev.EMPTY_FILE, byName["empty.txt"]!!.evidence.first().code)
        assertTrue(byName["unsigned.apk"]!!.isApkUnsigned)
        assertTrue(byName["unsigned.apk"]!!.apkSigned == false)
        assertTrue(report.files.all { it.displayPath.startsWith("내 저장소/") })
        // path에는 URI·content://가 없다
        assertTrue(report.files.none { it.displayPath.contains("content://") })
    }
}
