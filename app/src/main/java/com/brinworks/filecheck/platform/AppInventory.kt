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
import com.brinworks.filecheck.engine.InstallSourceInfo
import java.security.MessageDigest

/**
 * PackageManager와 접근성 서비스 목록에서 설치 앱 정보를 모은다.
 * 앱 내부 파일이나 APK 바이트는 읽지 않는다(APK 해시는 MainActivity/서비스가 별도로 계산).
 */
class AppInventory(private val context: Context) {

    fun collect(onRecord: (AppRecord) -> Unit = {}): List<AppRecord> {
        val pm = context.packageManager
        val accEnabled = enabledAccessibilityPackages(context)
        val accDeclared = declaredAccessibilityPackages(pm)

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
            val rec = buildRecord(pi, pm, appOps, accDeclared, accEnabled, self, flags) ?: continue
            out.add(rec)
            try {
                onRecord(rec)
            } catch (_: Exception) {
            }
        }
        return out
    }

    /** 실시간 감시에서 한 패키지만 조회한다. 없으면 null. */
    fun collectPackage(pkg: String): AppRecord? {
        if (pkg == context.packageName) return null
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_PERMISSIONS or PackageManager.GET_SIGNATURES
        }
        val pi: PackageInfo = try {
            pm.getPackageInfo(pkg, flags)
        } catch (_: Exception) {
            return null
        }
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager
        return buildRecord(
            pi, pm, appOps,
            declaredAccessibilityPackages(pm), enabledAccessibilityPackages(context),
            context.packageName, flags
        )
    }

    private fun enabledAccessibilityPackages(context: Context): Set<String> {
        val accEnabled = HashSet<String>()
        try {
            val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
            am?.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)?.forEach { info ->
                val pkg = info.resolveInfo?.serviceInfo?.packageName
                if (!pkg.isNullOrEmpty()) accEnabled.add(pkg)
            }
        } catch (_: Exception) {
        }
        return accEnabled
    }

    private fun declaredAccessibilityPackages(pm: PackageManager): Set<String> {
        val accDeclared = HashSet<String>()
        try {
            val intent = Intent("android.accessibilityservice.AccessibilityService")
            pm.queryIntentServices(intent, 0)?.forEach { ri ->
                ri.serviceInfo?.packageName?.let { accDeclared.add(it) }
            }
        } catch (_: Exception) {
        }
        return accDeclared
    }

    private fun buildRecord(
        pi: PackageInfo,
        pm: PackageManager,
        appOps: AppOpsManager?,
        accDeclared: Set<String>,
        accEnabled: Set<String>,
        self: String,
        flags: Int
    ): AppRecord? {
        val appInfo = pi.applicationInfo ?: return null
        val pkg = pi.packageName ?: return null
        if (pkg == self) return null
        val isSystem = (appInfo.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
        val label = try {
            pm.getApplicationLabel(appInfo).toString()
        } catch (_: Exception) {
            pkg
        }

        var legacyInstaller: String? = null
        var installSource: InstallSourceInfo? = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val isi = pm.getInstallSourceInfo(pkg)
                legacyInstaller = isi.installingPackageName ?: isi.initiatingPackageName
                installSource = InstallSourceInfo(
                    initiatingPackageName = isi.initiatingPackageName,
                    installingPackageName = isi.installingPackageName,
                    originatingPackageName = isi.originatingPackageName,
                    readable = true
                )
            } catch (_: SecurityException) {
                // 권한이 부족해 읽지 못한 경우 — 앱이 죽지 않게 "확인 불가"로 표시한다.
                installSource = InstallSourceInfo(readable = false)
                legacyInstaller = null
            } catch (_: Exception) {
                installSource = InstallSourceInfo(readable = false)
                legacyInstaller = null
            }
        } else {
            try {
                @Suppress("DEPRECATION")
                val ins = pm.getInstallerPackageName(pkg)
                legacyInstaller = ins
                installSource = InstallSourceInfo(
                    initiatingPackageName = ins,
                    installingPackageName = ins,
                    originatingPackageName = null,
                    readable = true
                )
            } catch (_: Exception) {
                installSource = InstallSourceInfo(readable = false)
                legacyInstaller = null
            }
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
        return AppRecord(
            packageName = pkg,
            label = label,
            versionName = pi.versionName,
            isSystem = isSystem,
            installer = legacyInstaller,
            firstInstallTime = pi.firstInstallTime,
            lastUpdateTime = pi.lastUpdateTime,
            requestedPermissions = perms,
            accessibilityDeclared = declared,
            accessibilityEnabled = enabled,
            overlayGranted = overlay,
            signerSha256 = signer,
            installSource = installSource,
            sourceDir = appInfo.sourceDir
        )
    }

    companion object {
        fun sha256Hex(bytes: ByteArray): String {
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
}
