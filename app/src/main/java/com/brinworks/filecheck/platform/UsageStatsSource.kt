package com.brinworks.filecheck.platform

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import com.brinworks.filecheck.engine.AppUsageEntry
import java.io.File

/**
 * V4 클리너의 미사용 앱 목록용 사용 기록 조회 도우미입니다.
 *
 * 사용자가 ‘사용 정보 접근’을 허용한 경우에만 값이 나오며,
 * 모든 조회는 기기 안에서 끝나고 외부로 보내지 않습니다.
 * (판정 기준·유예 기간은 engine.UnusedAppHelper가 정합니다.)
 */
object UsageStatsSource {

    /** ‘사용 정보 접근’이 허용되었는지 확인합니다. */
    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                appOps.unsafeCheckOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            } else {
                @Suppress("DEPRECATION")
                appOps.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(),
                    context.packageName
                )
            }
        } catch (_: Exception) {
            return false
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /**
     * 설치된 앱의 사용 기록을 모읍니다.
     * 사용 기록이 없는 앱은 마지막 사용 시각을 설치 시각으로 둡니다.
     */
    fun collectAppUsage(
        context: Context,
        nowMillis: Long = System.currentTimeMillis()
    ): List<AppUsageEntry> {
        val pm = context.packageManager
        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
        val lastUsed = HashMap<String, Long>()
        try {
            val from = nowMillis - 365L * 24 * 60 * 60 * 1000
            usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, from, nowMillis)?.forEach { s ->
                val pkg = s.packageName ?: return@forEach
                val t = s.lastTimeUsed
                if (t > (lastUsed[pkg] ?: 0L)) lastUsed[pkg] = t
            }
        } catch (_: Exception) {
        }

        val apps = try {
            pm.getInstalledApplications(0)
        } catch (_: Exception) {
            emptyList()
        }
        val self = context.packageName
        val out = ArrayList<AppUsageEntry>(apps.size)
        for (ai in apps) {
            val pkg = ai.packageName ?: continue
            if (pkg == self) continue
            val isSystem = (ai.flags and (ApplicationInfo.FLAG_SYSTEM or ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0
            val label = try {
                pm.getApplicationLabel(ai).toString()
            } catch (_: Exception) {
                pkg
            }
            val installedAt = try {
                pm.getPackageInfo(pkg, 0).firstInstallTime
            } catch (_: Exception) {
                0L
            }
            val size = try {
                File(ai.sourceDir).length()
            } catch (_: Exception) {
                0L
            }
            out.add(
                AppUsageEntry(
                    packageName = pkg,
                    label = label,
                    lastUsedAtMillis = lastUsed[pkg] ?: installedAt,
                    installedAtMillis = installedAt,
                    sizeBytes = size,
                    isSystemApp = isSystem
                )
            )
        }
        return out
    }
}
