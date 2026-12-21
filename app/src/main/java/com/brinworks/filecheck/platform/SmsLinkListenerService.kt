package com.brinworks.filecheck.platform

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * 문자 링크 감시(사용자가 설정에서 직접 켤 때만 동작).
 * 문자 앱의 메시지 알림만 골라 본문 속 링크를 확인한다.
 * 문자 내용은 저장하거나 외부로 보내지 않는다(메모리에서 링크 추출 후 폐기).
 */
class SmsLinkListenerService : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val s = sbn ?: return
        if (!WatchPrefs.smsWatchEnabled(this)) return
        val pkg = s.packageName ?: return
        if (!SmsWatch.isSmsPackage(pkg)) return
        val n = s.notification ?: return
        val category = n.category
        if (category != null && category.isNotEmpty() && category != Notification.CATEGORY_MESSAGE) return
        val body = SmsWatch.extractText(n) ?: return
        if (!SmsWatch.isMessageNotification(pkg, category, body.isNotBlank())) return
        if (!SmsWatch.markIfNew(body)) return
        scope.launch {
            try {
                SmsWatch.handle(applicationContext, body)
            } catch (_: Exception) {
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
