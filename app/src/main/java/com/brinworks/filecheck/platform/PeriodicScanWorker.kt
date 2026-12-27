package com.brinworks.filecheck.platform

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.brinworks.filecheck.engine.ActivityEvent
import com.brinworks.filecheck.engine.ActivityKind
import com.brinworks.filecheck.engine.AppJudge
import com.brinworks.filecheck.engine.AppRecord
import com.brinworks.filecheck.engine.BackgroundWatch
import com.brinworks.filecheck.engine.LastScanCodec
import com.brinworks.filecheck.engine.LastScanSummary
import com.brinworks.filecheck.engine.StepKind
import com.brinworks.filecheck.engine.StepOutcome
import java.io.File

/**
 * V6.3 주기 백그라운드 검사(WorkManager, 하루 1회).
 * 어플 목록과 설치된 APK 해시를 알려진 악성코드 목록과 대조합니다(파일·문자는 읽지 않습니다).
 * 결과는 기기 안 WatchPrefs·GuardianHistoryStore·마지막 검사 요약에만 기록하고,
 * 확인할 항목이 있을 때만 알림 한 줄을 띄웁니다.
 */
class PeriodicScanWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        if (!WatchPrefs.periodicScanEnabled(ctx)) return Result.success()
        return try {
            runPeriodicScan(ctx)
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        /** 어플 해시 대조만 하는 주기 검사. 결과(위협, 주의)를 돌려줍니다. */
        fun runPeriodicScan(context: Context): Pair<Int, Int> {
            val ctx = context.applicationContext
            val now = System.currentTimeMillis()
            // V8.0 온디바이스 APK 권한 모델(오프라인). 실패하면 null → 기존 규칙만으로 판정한다.
            val apkModel = try {
                OnDeviceModelRepository(ctx).apkModel()
            } catch (_: Exception) {
                null
            }
            val sigSet = try {
                SignatureRepository(ctx).load()?.set
            } catch (_: Exception) {
                null
            }
            val records = try {
                AppInventory(ctx).collect()
            } catch (_: Exception) {
                emptyList<AppRecord>()
            }
            val enriched = records.map { r ->
                if (r.isSystem || sigSet == null) {
                    r
                } else {
                    val dir = r.sourceDir
                    val hash = if (!dir.isNullOrBlank()) {
                        try {
                            FileHashing.sha256File(File(dir), maxBytes = 200L * 1024 * 1024)
                        } catch (_: Exception) {
                            null
                        }
                    } else null
                    r.copy(
                        apkSha256 = hash,
                        hashChecked = hash != null,
                        hashMatch = hash != null && sigSet.contains(hash)
                    )
                }
            }
            val findings = enriched.filter { !it.isSystem }.map { AppJudge.judge(it, now, apkModel) }
            val threats = findings.count { it.confirmedThreat }
            // V7.0: '이 앱은 안전해요' 예외 목록에 있는 앱의 '주의'는 건수와 목록에서 뺀다. 확인된 위협은 그대로다.
            val exemptPackages = try {
                SafeExemptionStore.appKeys(ctx)
            } catch (_: Exception) {
                emptySet<String>()
            }
            val items = AppJudge.toResultItems(findings, exemptPackages = exemptPackages)
            val cautions = items.count { it.category == com.brinworks.filecheck.engine.ResultCategory.CAUTION }

            WatchPrefs.setLastScan(ctx, now, threats, cautions)
            WatchPrefs.setPeriodicLastRunAt(ctx, now)
            GuardianHistoryStore.recordScan(ctx, now, threats, cautions, "주기 검사 · 위협 $threats · 주의 $cautions")
            GuardianHistoryStore.addEvent(
                ctx,
                ActivityEvent(now, ActivityKind.SCAN, "주기 백그라운드 검사", BackgroundWatch.periodicResultSummary(threats, cautions))
            )
            val summary = LastScanSummary.from(
                atMillis = now,
                outcomes = listOf(StepOutcome(StepKind.APP, executed = true, items = items)),
                items = items,
                cancelled = false
            )
            OnboardingPrefs.setLastResultJson(ctx, LastScanCodec.encode(summary))
            if (threats > 0 || cautions > 0) Notifications.postScanResult(ctx, threats, cautions)
            return threats to cautions
        }
    }
}
