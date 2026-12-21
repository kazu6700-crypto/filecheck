package com.brinworks.filecheck.engine

/**
 * APK 파일의 서명 정보가 들어 있는지만 확인한다.
 * 암호학적 유효성 검증이나 패키지명·권한 해석은 하지 않는다.
 */
object ApkInspector {

    enum class Result { SIGNED, UNSIGNED, UNKNOWN }

    private val SIG_BLOCK_MAGIC = "APK Sig Block 42".toByteArray(Charsets.US_ASCII)
    private val EOCD_MAGIC = byteArrayOf(0x50, 0x4B, 0x05, 0x06)

    fun inspect(ra: RandomAccess): Pair<Result, String?> {
        val len = ra.length()
        if (len < 32) return Result.UNSIGNED to "APK 서명 정보를 찾지 못했습니다."

        val tailLen = minOf(len, 4L * 1024 * 1024).toInt()
        val tail = ra.read(len - tailLen, tailLen)
        if (tail.isEmpty()) return Result.UNKNOWN to null

        val hasV2 = indexOf(tail, SIG_BLOCK_MAGIC) >= 0
        var hasV1 = false
        val eocd = lastIndexOf(tail, EOCD_MAGIC)
        if (eocd >= 0 && eocd + 20 <= tail.size) {
            val cdSize = le32(tail, eocd + 12)
            val cdOffset = le32(tail, eocd + 16)
            if (cdOffset > 0 && cdSize > 0 && cdOffset + cdSize <= len && cdSize <= 64L * 1024 * 1024) {
                val cd = ra.read(cdOffset, cdSize.toInt())
                val s = String(cd, Charsets.ISO_8859_1)
                if (s.contains("META-INF/") &&
                    (s.contains(".RSA") || s.contains(".DSA") || s.contains(".EC") || s.contains(".SF"))
                ) hasV1 = true
            }
        }
        return when {
            hasV1 && hasV2 -> Result.SIGNED to "APK 서명 블록(v2+)과 서명 파일(v1)이 있습니다. 서명의 유효성 검증은 하지 않습니다."
            hasV2 -> Result.SIGNED to "APK 서명 블록(v2+)이 있습니다. 서명의 유효성 검증은 하지 않습니다."
            hasV1 -> Result.SIGNED to "APK 서명 파일(v1, META-INF)이 있습니다. 서명의 유효성 검증은 하지 않습니다."
            else -> Result.UNSIGNED to "APK 서명 정보(서명 블록 v2+ 또는 META-INF 서명 파일)를 찾지 못했습니다."
        }
    }

    private fun le32(b: ByteArray, off: Int): Long {
        if (off + 4 > b.size) return 0
        return (b[off].toLong() and 0xFF) or
            ((b[off + 1].toLong() and 0xFF) shl 8) or
            ((b[off + 2].toLong() and 0xFF) shl 16) or
            ((b[off + 3].toLong() and 0xFF) shl 24)
    }

    private fun indexOf(hay: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || hay.size < needle.size) return -1
        outer@ for (i in 0..hay.size - needle.size) {
            for (j in needle.indices) {
                if (hay[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }

    private fun lastIndexOf(hay: ByteArray, needle: ByteArray): Int {
        if (needle.isEmpty() || hay.size < needle.size) return -1
        outer@ for (i in hay.size - needle.size downTo 0) {
            for (j in needle.indices) {
                if (hay[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}
