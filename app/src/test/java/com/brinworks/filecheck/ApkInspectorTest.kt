package com.brinworks.filecheck

import com.brinworks.filecheck.engine.ApkInspector
import com.brinworks.filecheck.engine.RandomAccess
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.io.RandomAccessFile

class ApkInspectorTest {

    private fun ra(bytes: ByteArray): RandomAccess = object : RandomAccess {
        override fun length(): Long = bytes.size.toLong()
        override fun read(offset: Long, length: Int): ByteArray {
            if (offset < 0 || offset >= bytes.size) return ByteArray(0)
            val end = minOf(bytes.size.toLong(), offset + length).toInt()
            return bytes.copyOfRange(offset.toInt(), end)
        }
        override fun close() {}
    }

    private fun fileRa(f: File): RandomAccess {
        val raf = RandomAccessFile(f, "r")
        return object : RandomAccess {
            override fun length(): Long = raf.length()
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
            override fun close() { raf.close() }
        }
    }

    @Test
    fun unsignedZipLikeIsUnsigned() {
        val bytes = byteArrayOf(0x50, 0x4B, 0x03, 0x04) + "AndroidManifest.xml".toByteArray() + ByteArray(128)
        val (res, detail) = ApkInspector.inspect(ra(bytes))
        assertEquals(ApkInspector.Result.UNSIGNED, res)
        assertTrue(detail!!.contains("찾지 못했습니다"))
    }

    @Test
    fun signingBlockMagicIsSigned() {
        val bytes = ByteArray(256) + "APK Sig Block 42".toByteArray()
        val (res, _) = ApkInspector.inspect(ra(bytes))
        assertEquals(ApkInspector.Result.SIGNED, res)
    }

    @Test
    fun v1SignatureFilesAreSigned() {
        // 중앙 디렉터리(이름들) + EOCD(PK\x05\x06) 를 가진 최소 구조
        val cd = "META-INF/MANIFEST.MF".toByteArray() + "META-INF/CERT.RSA".toByteArray() + "META-INF/CERT.SF".toByteArray()
        val cdOffset = 64
        val eocd = ByteArray(22)
        eocd[0] = 0x50; eocd[1] = 0x4B; eocd[2] = 0x05; eocd[3] = 0x06
        val size = cd.size
        eocd[12] = (size and 0xFF).toByte(); eocd[13] = ((size shr 8) and 0xFF).toByte(); eocd[14] = ((size shr 16) and 0xFF).toByte(); eocd[15] = ((size shr 24) and 0xFF).toByte()
        eocd[16] = (cdOffset and 0xFF).toByte(); eocd[17] = ((cdOffset shr 8) and 0xFF).toByte(); eocd[18] = ((cdOffset shr 16) and 0xFF).toByte(); eocd[19] = ((cdOffset shr 24) and 0xFF).toByte()
        val total = ByteArray(cdOffset + cd.size + eocd.size)
        System.arraycopy(cd, 0, total, cdOffset, cd.size)
        System.arraycopy(eocd, 0, total, cdOffset + cd.size, eocd.size)
        val (res, _) = ApkInspector.inspect(ra(total))
        assertEquals(ApkInspector.Result.SIGNED, res)
    }

    @Test
    fun builtApkIsDetectedAsSigned() {
        val apk = File("../docs/filecheck.apk")
        assumeTrue("docs/filecheck.apk 없음", apk.exists())
        val r = fileRa(apk)
        try {
            val (res, detail) = ApkInspector.inspect(r)
            assertEquals(ApkInspector.Result.SIGNED, res)
            assertTrue(detail!!.contains("서명"))
        } finally {
            r.close()
        }
    }
}
