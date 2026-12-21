package com.brinworks.filecheck.platform

import android.content.Context
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import com.brinworks.filecheck.engine.ApkInspectInput
import com.brinworks.filecheck.engine.ApkInspector
import com.brinworks.filecheck.engine.ApkJudgement
import com.brinworks.filecheck.engine.ApkPrecheck
import com.brinworks.filecheck.engine.RandomAccess
import com.brinworks.filecheck.engine.SignatureSet
import java.io.File
import java.io.RandomAccessFile
import java.security.MessageDigest

/**
 * 설치 전 APK 파일 검사. PackageManager.getPackageArchiveInfo로 패키지명·앱 이름·요청 권한·서명을 읽고,
 * 파일 SHA-256을 알려진 악성코드 목록과 대조한다. 설치하지 않는다.
 */
class ApkFileInspector(private val context: Context) {

    data class Result(
        val fileName: String,
        val packageName: String?,
        val label: String?,
        val versionName: String?,
        val signerSha256: String?,
        val requestedPermissions: List<String>,
        val apkSha256: String?,
        val signed: Boolean?,
        val sizeBytes: Long,
        val input: ApkInspectInput,
        val judgement: ApkJudgement
    )

    fun inspectUri(
        uri: Uri,
        sigSet: SignatureSet?,
        onBytes: (Long) -> Unit = {},
        cancel: () -> Boolean = { false }
    ): Result? {
        val tmp = File(context.cacheDir, "apk_check_tmp.apk")
        try {
            val name = displayName(uri) ?: "선택한 파일.apk"
            val md = MessageDigest.getInstance("SHA-256")
            var size = 0L
            val input = context.contentResolver.openInputStream(uri) ?: return null
            input.use { ins ->
                tmp.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        if (cancel()) return null
                        val n = ins.read(buf)
                        if (n < 0) break
                        if (n == 0) continue
                        size += n
                        if (size > MAX_BYTES) return null
                        out.write(buf, 0, n)
                        md.update(buf, 0, n)
                        onBytes(size)
                    }
                }
            }
            val sha = FileHashing.toHex(md.digest())
            return inspectFile(tmp, name, sha, size, sigSet)
        } catch (_: Exception) {
            return null
        } finally {
            try {
                tmp.delete()
            } catch (_: Exception) {
            }
        }
    }

    private fun inspectFile(
        file: File,
        fileName: String,
        apkSha256: String?,
        sizeBytes: Long,
        sigSet: SignatureSet?
    ): Result? {
        val pm = context.packageManager
        val flags: Int = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNATURES
        }
        val pi: PackageInfo = (try {
            pm.getPackageArchiveInfo(file.absolutePath, flags)
        } catch (_: Exception) {
            null
        }) ?: return null
        val pkg = pi.packageName
        val appInfo = pi.applicationInfo
        var label: String? = null
        if (appInfo != null) {
            appInfo.sourceDir = file.absolutePath
            appInfo.publicSourceDir = file.absolutePath
            label = try {
                pm.getApplicationLabel(appInfo).toString()
            } catch (_: Exception) {
                null
            }
        }
        val perms = pi.requestedPermissions?.toList() ?: emptyList()
        val signer: String? = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val si = pi.signingInfo
                val signers = when {
                    si == null -> null
                    si.hasMultipleSigners() -> si.apkContentsSigners
                    else -> si.signingCertificateHistory
                }
                signers?.firstOrNull()?.let { AppInventory.sha256Hex(it.toByteArray()) }
            } else {
                @Suppress("DEPRECATION")
                pi.signatures?.firstOrNull()?.let { AppInventory.sha256Hex(it.toByteArray()) }
            }
        } catch (_: Exception) {
            null
        }
        val signed: Boolean? = try {
            val raf = RandomAccessFile(file, "r")
            val ra = object : RandomAccess {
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

                override fun close() {
                    raf.close()
                }
            }
            try {
                val (res, _) = ApkInspector.inspect(ra)
                when (res) {
                    ApkInspector.Result.SIGNED -> true
                    ApkInspector.Result.UNSIGNED -> false
                    ApkInspector.Result.UNKNOWN -> null
                }
            } finally {
                ra.close()
            }
        } catch (_: Exception) {
            null
        }
        val hashMatch = apkSha256 != null && sigSet != null && sigSet.contains(apkSha256)
        val inp = ApkInspectInput(
            fileName = fileName,
            packageName = pkg,
            label = label,
            versionName = pi.versionName,
            signerSha256 = signer,
            requestedPermissions = perms,
            apkSha256 = apkSha256,
            hashMatch = hashMatch,
            signaturePresent = signed,
            sizeBytes = sizeBytes
        )
        return Result(
            fileName = fileName,
            packageName = pkg,
            label = label,
            versionName = pi.versionName,
            signerSha256 = signer,
            requestedPermissions = perms,
            apkSha256 = apkSha256,
            signed = signed,
            sizeBytes = sizeBytes,
            input = inp,
            judgement = ApkPrecheck.evaluate(inp)
        )
    }

    private fun displayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val MAX_BYTES = 300L * 1024 * 1024
    }
}
