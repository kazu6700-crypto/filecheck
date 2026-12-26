package com.brinworks.filecheck.platform

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.brinworks.filecheck.engine.BackgroundWatch
import java.util.concurrent.TimeUnit

/**
 * V6.3: WorkManager로 하루 한 번(24시간) 어플 해시 대조를 백그라운드에서 다시 합니다.
 * - 배터리가 부족하지 않을 때만 실행합니다(제약).
 * - 안드로이드 절전·배터리 최적화 정책에 따라 실제 실행 시각은 늦어지거나 건너뛰어질 수 있습니다(OS 제약).
 * - 서버는 쓰지 않습니다(0원 원칙).
 */
object BackgroundScan {

    fun ensureScheduled(context: Context) {
        try {
            val request = PeriodicWorkRequestBuilder<PeriodicScanWorker>(
                BackgroundWatch.INTERVAL_HOURS, TimeUnit.HOURS
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiresBatteryNotLow(true)
                        .build()
                )
                .setBackoffCriteria(BackoffPolicy.LINEAR, 30, TimeUnit.MINUTES)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniquePeriodicWork(
                    BackgroundWatch.WORK_NAME,
                    ExistingPeriodicWorkPolicy.UPDATE,
                    request
                )
        } catch (_: Exception) {
        }
    }

    fun cancel(context: Context) {
        try {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(BackgroundWatch.WORK_NAME)
        } catch (_: Exception) {
        }
    }

    /** 토글을 켜거나 끌 때 함께 호출합니다. */
    fun setEnabled(context: Context, enabled: Boolean) {
        WatchPrefs.setPeriodicScanEnabled(context, enabled)
        if (enabled) ensureScheduled(context) else cancel(context)
    }
}
