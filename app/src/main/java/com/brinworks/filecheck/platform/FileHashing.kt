package com.brinworks.filecheck.platform

import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest

/** 파일 APK·저장소 파일 해시 계산(내용은 저장·전송하지 않는다). */
object FileHashing {
    const val DEFAULT_MAX_BYTES = 200L * 1024 * 1024

    /** 파일 전체의 SHA-256. 취소되면 null. 크기 한도를 넘으면 null. */
    fun sha256File(
        file: File,
        maxBytes: Long = DEFAULT_MAX_BYTES,
        cancel: () -> Boolean = { false },
        onBytes: (Long) -> Unit = {}
    ): String? {
        return try {
            if (!file.exists() || !file.isFile) return null
            if (file.length() > maxBytes) return null
            FileInputStream(file).use { ins -> sha256Stream(ins, maxBytes, cancel, onBytes) }
        } catch (_: Exception) {
            null
        }
    }

    fun sha256Stream(
        ins: InputStream,
        maxBytes: Long = DEFAULT_MAX_BYTES,
        cancel: () -> Boolean = { false },
        onBytes: (Long) -> Unit = {}
    ): String? {
        try {
            val md = MessageDigest.getInstance("SHA-256")
            val buf = ByteArray(64 * 1024)
            var total = 0L
            var lastReport = 0L
            while (true) {
                if (cancel()) return null
                val n = ins.read(buf)
                if (n < 0) break
                if (n == 0) continue
                total += n
                if (total > maxBytes) return null
                md.update(buf, 0, n)
                if (total - lastReport >= 512 * 1024) {
                    lastReport = total
                    onBytes(total)
                }
            }
            return toHex(md.digest())
        } catch (_: Exception) {
            return null
        }
    }

    fun toHex(bytes: ByteArray): String {
        val chars = "0123456789abcdef".toCharArray()
        val sb = StringBuilder(bytes.size * 2)
        for (b in bytes) {
            val v = b.toInt() and 0xFF
            sb.append(chars[v ushr 4]).append(chars[v and 0x0F])
        }
        return sb.toString()
    }
}
