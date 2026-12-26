package com.brinworks.filecheck.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * V6.3: 기기 재부팅(BOOT_COMPLETED)이나 앱 업데이트(MY_PACKAGE_REPLACED) 뒤에
 * 사용자가 켜 두었던 실시간 감시·주기 검사를 다시 연결합니다.
 * 꺼 두었던 기능은 절대 켜지 않습니다(WatchPrefs 값이 true일 때만).
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        val ctx = context?.applicationContext ?: return
        val action = intent?.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_LOCKED_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED
        ) return
        try {
            if (WatchPrefs.realtimeEnabled(ctx)) RealtimeWatchService.start(ctx)
            if (WatchPrefs.periodicScanEnabled(ctx)) BackgroundScan.ensureScheduled(ctx)
        } catch (_: Exception) {
        }
    }
}
