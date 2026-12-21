package com.brinworks.filecheck.platform

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AppOpsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import android.view.accessibility.AccessibilityManager
import com.brinworks.filecheck.engine.AppRecord
import java.security.MessageDigest

/**
 * PackageManager와 접근성 서비스 목록에서 설치 앱 정보를 모은다.
 * 앱 내부 파일이나 APK 바이트는 읽지 않는다.
 */
class AppInventory(private val context: Context) {

    fun collect(): List<AppRecord> {
        val pm = context.packageManager
        val accEnabled = HashSet<String>()
        try {
            val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)?.forEach { info ->
                val pkg = info.resolveInfo?.serviceInfo?.packageName
                if (!pkg.isNullOrEmpty()) accEnabled.add(pkg)
            }
        } catch (_: Exception) {
        }
        val accDeclared = HashSet<String>()
        try {
            val intent = Intent("android.accessibilityservice.AccessibilityService")
            pm.queryIntentServices(intent, 0)?.forEach { ri ->
                ri.serviceInfo?.packageName?.let { accDeclared.add(it) }
            }
        } catch (_: Exception) {
        }

        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNATURES
        }
        val packages: List<PackageInfo> = try {
            pm.getInstalledPackages(flags)
        } catch (_: Exception) {
            emptyList()
        }
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
        val self = context.packageName
        val out = ArrayList<AppRecord>(packages.size)

        for (pi in packages) {
            val appInfo = pi.applicationInfo ?: continue
            val pkg = pi.packageName ?: continue
            if (pkg == self) continue
            val isSystem = (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            val label = try {
                pm.getApplicationLabel(appInfo).toString()
            } catch (_: Exception) {
                pkg
            }
            val installer: String? = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val isi = pm.getInstallSourceInfo(pkg)
                    isi.installingPackageName ?: isi.initiatingPackageName
                } else {
                    @Suppress("DEPRECATION")
                    pm.getInstallerPackageName(pkg)
                }
            } catch (_: Exception) {
                null
            }
            val perms: List<String> = pi.requestedPermissions?.toList() ?: emptyList()
            val declared = accDeclared.contains(pkg) ||
                (pi.services?.any { it.permission == "android.permission.BIND_ACCESSIBILITY_SERVICE" } == true)
            val enabled = accEnabled.contains(pkg)
            var overlay = perms.contains("android.permission.SYSTEM_ALERT_WINDOW")
            if (!overlay && appOps != null) {
                try {
                    val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, appInfo.uid, pkg)
                    } else {
                        @Suppress("DEPRECATION")
                        appOps.checkOpNoThrow(AppOpsManager.OPSTR_SYSTEM_ALERT_WINDOW, appInfo.uid, pkg)
                    }
                    if (mode == AppOpsManager.MODE_ALLOWED) overlay = true
                } catch (_: Exception) {
                }
            }
            val signer: String? = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    val si = pi.signingInfo
                    val signers = when {
                        si == null -> null
                        si.hasMultipleSigners() -> si.apkContentsSigners
                        else -> si.signingCertificateHistory
                    }
                    signers?.firstOrNull()?.let { sha256Hex(it.toByteArray()) }
                } else {
                    @Suppress("DEPRECATION")
                    pi.signatures?.firstOrNull()?.let { sha256Hex(it.toByteArray()) }
                }
            } catch (_: Exception) {
                null
            }
            out.add(
                AppRecord(
                    packageName = pkg,
                    label = label,
                    versionName = pi.versionName,
                    isSystem = isSystem,
                    installer = installer,
                    firstInstallTime = pi.firstInstallTime,
                    lastUpdateTime = pi.lastUpdateTime,
                    requestedPermissions = perms,
                    accessibilityDeclared = declared,
                    accessibilityEnabled = enabled,
                    overlayGranted = overlay,
                    signerSha256 = signer
                )
            )
        }
        return out
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val d = MessageDigest.getInstance("SHA-256").digest(bytes)
        val chars = "0123456789abcdef".toCharArray()
        val sb = StringBuilder(d.size * 2)
        for (b in d) {
            val v = b.toInt() and 0xFF
            sb.append(chars[v ushr 4]).append(chars[v and 0x0F])
        }
        return sb.toString()
    }
}
