package com.brinworks.filecheck

import com.brinworks.filecheck.engine.AtomicCancellation
import com.brinworks.filecheck.engine.Ev
import com.brinworks.filecheck.engine.FileState
import com.brinworks.filecheck.engine.IssueCode
import com.brinworks.filecheck.engine.Limits
import com.brinworks.filecheck.engine.RandomAccess
import com.brinworks.filecheck.engine.Reason
import com.brinworks.filecheck.engine.ScanEngine
import com.brinworks.filecheck.engine.ScanSource
import com.brinworks.filecheck.engine.ScanStatus
import com.brinworks.filecheck.engine.SignatureSet
import com.brinworks.filecheck.engine.SourceException
import com.brinworks.filecheck.engine.SourceItem
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Test

class ScanEngineTest {

    private class FakeSource(private val root: SourceItem, private val tree: Map<String, List<SourceItem>>, private val contents: Map<String, ByteArray>) : ScanSource {
        val failListIds = mutableSetOf<String>()
        override fun roots(): List<SourceItem> = listOf(root)
        override fun listChildren(dir: SourceItem): List<SourceItem> {
            if (failListIds.contains(dir.id)) throw SourceException(IssueCode.FOLDER_LIST_FAILED)
            return tree[dir.id] ?: emptyList()
        }
        override fun readPrefix(item: SourceItem, maxBytes: Int): ByteArray {
            val c = contents[item.id] ?: throw SourceException(Reason.OPEN_FAILED)
            return c.copyOf(minOf(maxBytes, c.size))
        }
        override fun openStream(item: SourceItem): InputStream = ByteArrayInputStream(contents[item.id] ?: ByteArray(0))
        override fun randomAccess(item: SourceItem): RandomAccess {
            val data = contents[item.id] ?: throw SourceException(Reason.OPEN_FAILED)
            return object : RandomAccess {
                override fun length(): Long = data.size.toLong()
                override fun read(offset: Long, length: Int): ByteArray {
                    if (offset < 0 || offset >= data.size) return ByteArray(0)
                    val end = minOf(data.size.toLong(), offset + length).toInt()
                    return data.copyOfRange(offset.toInt(), end)
                }
                override fun close() {}
            }
        }
    }

    private fun sha256(b: ByteArray): String {
        val d = MessageDigest.getInstance("SHA-256").digest(b)
        return d.joinToString("") { "%02x".format(it) }
    }

    private fun sig(vararg hashes: String): SignatureSet =
        SignatureSet.parse(
            """{"schema":"brinworks.signatures/1","version":"2026.12.21","generated_at":"2026-12-21T00:00:00Z","count":${hashes.size},"sha256":[${hashes.joinToString(",") { "\"$it\"" }}],"sources":[{"name":"test","url":"https://example.org","license":"MIT"}]}"""
        )

    private val root = SourceItem("root", "내 저장소", true)

    @Test
    fun normalFolderScansFormatsHashesAndEmpty() {
        val pdf = "%PDF-1.4 hello".toByteArray()
        val badJpg = byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x00, 0x00) // ZIP
        val malicious = "malicious-sample-bytes".toByteArray()
        val empty = ByteArray(0)

        val tree = mapOf(
            "root" to listOf(
                SourceItem("root/a.pdf", "a.pdf", false, pdf.size.toLong()),
                SourceItem("root/b.jpg", "b.jpg", false, badJpg.size.toLong()),
                SourceItem("root/malware.bin", "malware.bin", false, malicious.size.toLong()),
                SourceItem("root/empty.txt", "empty.txt", false, 0L),
                SourceItem("root/sub", "sub", true),
                SourceItem("root/restricted", "Android", true)
            ),
            "root/sub" to listOf(SourceItem("root/sub/c.png", "c.png", false, 8L)),
            "root/restricted" to listOf(
                SourceItem("root/restricted/data", "data", true, null, "시스템 제한 영역")
            )
        )
        val contents = mapOf(
            "root/a.pdf" to pdf,
            "root/b.jpg" to badJpg,
            "root/malware.bin" to malicious,
            "root/empty.txt" to empty,
            "root/sub/c.png" to byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        )
        val source = FakeSource(root, tree, contents)
        val report = ScanEngine.scan(source, Limits(), signatures = sig(sha256(malicious)))

        assertEquals(ScanStatus.COMPLETED, report.status)
        assertEquals(5, report.coverage.discovered)
        assertEquals(5, report.coverage.checked)
        assertEquals(0, report.coverage.notChecked)
        assertEquals(true, report.coverage.enumerationComplete)

        val byPath = report.files.associateBy { it.displayPath }
        assertEquals(Ev.FORMAT_MATCH, byPath["내 저장소/a.pdf"]!!.evidence.first().code)
        assertEquals(true, byPath["내 저장소/a.pdf"]!!.hashChecked)
        assertEquals(true, byPath["내 저장소/b.jpg"]!!.hasMismatch)
        assertEquals(true, byPath["내 저장소/malware.bin"]!!.signatureMatch)
        assertEquals(true, byPath["내 저장소/malware.bin"]!!.isFlagged)
        assertEquals(Ev.EMPTY_FILE, byPath["내 저장소/empty.txt"]!!.evidence.first().code)
        assertEquals(Ev.FORMAT_MATCH, byPath["내 저장소/sub/c.png"]!!.evidence.first().code)
        // 시스템 제한 영역은 건너뛰되 기록을 남긴다
        assertEquals(1, report.issues.count { it.code == IssueCode.RESTRICTED_SKIPPED })
        // 파일 URI·원본 바이트가 보고서에 들어가지 않는다
        assertEquals(false, report.files.any { it.rowId.contains("/") })
    }

    @Test
    fun nodeLimitMakesPartial() {
        val children = (1..20).map { SourceItem("root/f$it.txt", "f$it.txt", false, 3L) }
        val contents = children.associate { it.id to "abc".toByteArray() }
        val source = FakeSource(root, mapOf("root" to children), contents)
        val report = ScanEngine.scan(source, Limits(maxNodes = 5))
        assertEquals(ScanStatus.PARTIAL, report.status)
        assertEquals(5, report.coverage.discovered)
        assertEquals(false, report.coverage.enumerationComplete)
        assertEquals(true, report.issues.any { it.code == IssueCode.LIMIT_REACHED })
    }

    @Test
    fun cancellationStopsAndKeepsPartialResult() {
        val children = (1..10).map { SourceItem("root/f$it.pdf", "f$it.pdf", false, 9L) }
        val contents = children.associate { it.id to "%PDF-1.4".toByteArray() }
        val source = object : ScanSource {
            private val inner = FakeSource(root, mapOf("root" to children), contents)
            val cancel = AtomicCancellation()
            override fun roots() = inner.roots()
            override fun listChildren(dir: SourceItem) = inner.listChildren(dir)
            override fun readPrefix(item: SourceItem, maxBytes: Int): ByteArray {
                if (cancel.isCancelled) throw IllegalStateException("stopped")
                val out = inner.readPrefix(item, maxBytes)
                cancel.isCancelled = true // 첫 파일 뒤 취소
                return out
            }
            override fun openStream(item: SourceItem): InputStream = inner.openStream(item)
        }
        val report = ScanEngine.scan(source, Limits(), cancel = source.cancel)
        assertEquals(ScanStatus.CANCELLED, report.status)
        assertEquals(1, report.coverage.checked)
        assertEquals(false, report.coverage.enumerationComplete)
        assertEquals(true, report.issues.any { it.code == IssueCode.USER_CANCELLED })
    }

    @Test
    fun folderListFailureIsRecorded() {
        val tree = mapOf(
            "root" to listOf(SourceItem("root/good.pdf", "good.pdf", false, 9L), SourceItem("root/locked", "locked", true)),
            "root/locked" to emptyList()
        )
        val source = FakeSource(root, tree, mapOf("root/good.pdf" to "%PDF-1.4".toByteArray()))
        source.failListIds.add("root/locked")
        val report = ScanEngine.scan(source, Limits())
        assertEquals(ScanStatus.PARTIAL, report.status)
        assertEquals(1, report.coverage.checked)
        assertEquals(true, report.issues.any { it.code == IssueCode.FOLDER_LIST_FAILED })
    }

    @Test
    fun emptyRootIsEmptyStatus() {
        val source = FakeSource(root, mapOf("root" to emptyList()), emptyMap())
        val report = ScanEngine.scan(source, Limits())
        assertEquals(ScanStatus.EMPTY, report.status)
        assertEquals(0, report.coverage.discovered)
        assertEquals(true, report.coverage.enumerationComplete)
    }

    @Test
    fun unreadableFileIsNotCheckedWithReason() {
        val tree = mapOf(
            "root" to listOf(
                SourceItem("root/missing.pdf", "missing.pdf", false, 5L),
                SourceItem("root/ok.pdf", "ok.pdf", false, 9L)
            )
        )
        val source = FakeSource(root, tree, mapOf("root/ok.pdf" to "%PDF-1.4".toByteArray()))
        val report = ScanEngine.scan(source, Limits())
        assertEquals(ScanStatus.PARTIAL, report.status)
        val missing = report.files.first { it.fileName == "missing.pdf" }
        assertEquals(FileState.NOT_CHECKED, missing.state)
        assertEquals(Reason.OPEN_FAILED, missing.reasonCode)
        assertEquals(1, report.coverage.notChecked)
    }

    @Test
    fun oversizedFileSkipsHash() {
        val big = "%PDF-1.4".toByteArray()
        val item = SourceItem("root/big.pdf", "big.pdf", false, 999L)
        val tree = mapOf("root" to listOf(item))
        val source = FakeSource(root, tree, mapOf("root/big.pdf" to big))
        val report = ScanEngine.scan(source, Limits(maxHashBytes = 100), signatures = sig(sha256(big)))
        val f = report.files.first()
        assertEquals(false, f.hashChecked)
        assertEquals(true, f.evidence.any { it.code == Ev.SIGNATURE_SKIPPED_SIZE })
        assertEquals(1, report.skippedByReason[Ev.SIGNATURE_SKIPPED_SIZE])
    }

    @Test
    fun apkUnsignedIsFlagged() {
        val zip = byteArrayOf(0x50, 0x4B, 0x03, 0x04) + "AndroidManifest.xml".toByteArray() + ByteArray(64)
        val item = SourceItem("root/app.apk", "app.apk", false, zip.size.toLong())
        val source = FakeSource(root, mapOf("root" to listOf(item)), mapOf("root/app.apk" to zip))
        val report = ScanEngine.scan(source, Limits())
        val f = report.files.first()
        assertEquals(true, f.isApkUnsigned)
        assertEquals(true, f.isFlagged)
        assertEquals(false, f.apkSigned) // 서명 정보가 없는 APK로 판정된다
    }

    @Test
    fun rootUnavailableIsFailed() {
        val source = object : ScanSource {
            override fun roots(): List<SourceItem> = throw SourceException(IssueCode.ROOT_UNAVAILABLE)
            override fun listChildren(dir: SourceItem): List<SourceItem> = emptyList()
            override fun readPrefix(item: SourceItem, maxBytes: Int): ByteArray = ByteArray(0)
            override fun openStream(item: SourceItem): InputStream = ByteArrayInputStream(ByteArray(0))
        }
        val report = ScanEngine.scan(source, Limits())
        assertEquals(ScanStatus.FAILED, report.status)
        assertEquals(true, report.issues.any { it.code == IssueCode.ROOT_UNAVAILABLE })
    }
}
