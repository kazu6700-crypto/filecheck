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
 * 문자 감시(사용자가 설정에서 직접 켤 때만 동작).
 * 문자 앱의 메시지 알림만 골라 본문 속 링크를 확인한다.
 * 문자 내용은 저장하거나 외부로 보내지 않는다(메모리에서 링크 추출 후 폐기).
 *
 * V6.8: 위험 판정된 문자 알림은 ‘피싱 알림 자동 가리기’(기본 ON)가 켜져 있으면
 * cancelNotification(sbn.key)으로 알림창에서 즉시 가린다. 문자 원본은 삭제하지 않는다
 * (안드로이드 정책상 기본 문자 앱만 문자를 삭제할 수 있음).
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
        val key = s.key
        scope.launch {
            try {
                val hit = SmsWatch.findThreat(applicationContext, body) ?: return@launch
                // V6.8: 피싱 알림 자동 가리기(기본 ON). 이 서비스가 돌고 있다는 것 자체가 알림 접근 허용 상태입니다.
                var hidden = false
                if (WatchPrefs.phishingBlockEnabled(this@SmsLinkListenerService) && !key.isNullOrBlank()) {
                    try {
                        cancelNotification(key)
                        hidden = true
                    } catch (_: Exception) {
                    }
                }
                SmsWatch.onThreatDetected(applicationContext, hit, hidden)
            } catch (_: Exception) {
            }
        }
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }
}
