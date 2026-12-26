package com.brinworks.filecheck.platform

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.brinworks.filecheck.MainActivity
import com.brinworks.filecheck.R
import com.brinworks.filecheck.engine.PhishingBlockText

/** 브린가드 알림(실시간 감시 상태 1줄, 새 앱 확인, 문자 링크 확인). */
object Notifications {
    const val CHANNEL_STATUS = "watch_status"
    const val CHANNEL_APP_ALERT = "watch_alert"
    const val CHANNEL_LINK_ALERT = "link_alert"
    const val CHANNEL_SCAN_RESULT = "scan_result"

    const val NOTIF_ID_STATUS = 1001
    const val NOTIF_ID_APP_ALERT = 2001
    const val NOTIF_ID_LINK_ALERT = 3001
    const val NOTIF_ID_SCAN_RESULT = 2002

    const val EXTRA_OPEN_LINK_VERDICT = "open_link_verdict"
    const val EXTRA_LINK_HOST = "link_host"
    const val EXTRA_LINK_PATH = "link_path"
    const val EXTRA_LINK_TYPE = "link_type"
    const val EXTRA_LINK_BASIS = "link_basis"
    const val EXTRA_LINK_REASON = "link_reason"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val status = NotificationChannel(
            CHANNEL_STATUS, "실시간 감시 상태", NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "실시간 감시가 켜져 있는 동안 알림창에 한 줄로 표시합니다."
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        val appAlert = NotificationChannel(
            CHANNEL_APP_ALERT, "새 앱 확인", NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "새로 설치되거나 업데이트된 앱에서 확인할 항목이 있을 때 알립니다."
        }
        val linkAlert = NotificationChannel(
            CHANNEL_LINK_ALERT, "문자 링크 확인", NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "문자에 있는 링크가 위험할 수 있을 때 알립니다."
        }
        val scanResult = NotificationChannel(
            CHANNEL_SCAN_RESULT, "주기 검사 결과", NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "하루 한 번 백그라운드 주기 검사에서 확인할 항목이 있을 때 알립니다."
        }
        nm.createNotificationChannel(status)
        nm.createNotificationChannel(appAlert)
        nm.createNotificationChannel(linkAlert)
        nm.createNotificationChannel(scanResult)
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        }
        return true
    }

    private fun openAppIntent(context: Context, extraLink: Intent? = null): PendingIntent {
        val i = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (extraLink != null) {
                putExtras(extraLink)
            }
        }
        return PendingIntent.getActivity(
            context, 10, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    /** 포그라운드 서비스 상시 알림: 작은 줄 하나. 탭하면 앱이 열리고, '끄기'로 바로 끌 수 있다. */
    fun statusNotification(context: Context): Notification {
        val stop = Intent(context, RealtimeWatchService::class.java).apply {
            action = RealtimeWatchService.ACTION_STOP
        }
        val stopPi = PendingIntent.getService(
            context, 11, stop,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val offAction = NotificationCompat.Action.Builder(0, "끄기", stopPi).build()
        return NotificationCompat.Builder(context, CHANNEL_STATUS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name))
            .setContentText("실시간 감시 중")
            .setContentIntent(openAppIntent(context))
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setShowWhen(false)
            .addAction(offAction)
            .build()
    }

    /** 새 앱·업데이트에서 확인할 항목이 있을 때 담백한 한 줄. */
    fun postAppAlert(context: Context, appLabel: String, line: String) {
        if (!canPost(context)) return
        ensureChannels(context)
        val n = NotificationCompat.Builder(context, CHANNEL_APP_ALERT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name) + " · 새 앱 확인")
            .setContentText("$appLabel — $line")
            .setStyle(NotificationCompat.BigTextStyle().bigText("$appLabel — $line"))
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_APP_ALERT, n)
        } catch (_: SecurityException) {
        }
    }

    /** V6.3 주기 백그라운드 검사에서 확인할 항목이 있을 때 담백한 한 줄. */
    fun postScanResult(context: Context, threats: Int, cautions: Int) {
        if (!canPost(context)) return
        ensureChannels(context)
        val line = com.brinworks.filecheck.engine.BackgroundWatch.periodicResultSummary(threats, cautions)
        val n = NotificationCompat.Builder(context, CHANNEL_SCAN_RESULT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.app_name) + " · 주기 검사")
            .setContentText(line)
            .setStyle(NotificationCompat.BigTextStyle().bigText("주기 검사에서 확인한 결과입니다. $line · 앱을 열어 ‘로그 보기’에서 확인하시면 됩니다."))
            .setContentIntent(openAppIntent(context))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_SCAN_RESULT, n)
        } catch (_: SecurityException) {
        }
    }

    /**
     * V6.8: 문자 속 링크가 위험할 수 있거나 알림을 가렸을 때. 탭하면 앱에서 그 링크의 판정 근거를 보여 준다.
     * hidden = true 이면 원래 문자 알림을 cancelNotification()으로 가렸다는 뜻이고 제목이 「피싱 차단 경고」가 됩니다.
     * 원본 링크를 자동으로 열지 않고 도메인·위험 근거만 보여 줍니다.
     * 가족 위험 알림 번호가 저장돼 있으면 「가족에게 알리기」 동작(ACTION_SENDTO 문자 초안)을 붙입니다.
     * 자동 발송이 아니며 사용자가 문자 앱에서 보내기를 눌러야 발송됩니다(SEND_SMS 권한 없음).
     */
    fun postPhishingAlert(
        context: Context,
        host: String,
        path: String,
        verdictType: String,
        basis: String,
        reason: String,
        hidden: Boolean = false,
        familyNumber: String = ""
    ) {
        if (!canPost(context)) return
        ensureChannels(context)
        val display = if (path.isEmpty()) host else "$host$path"
        val title = if (hidden) "피싱 차단 경고" else "위험한 문자 링크 감지"
        val evidence = "근거: $basis — $reason"
        val hiddenLine = if (hidden) "\n위험한 문자 알림을 가렸습니다. 문자 원본은 문자 앱에서 확인하실 수 있습니다." else ""
        val extras = Intent().apply {
            putExtra(EXTRA_OPEN_LINK_VERDICT, true)
            putExtra(EXTRA_LINK_HOST, host)
            putExtra(EXTRA_LINK_PATH, path)
            putExtra(EXTRA_LINK_TYPE, verdictType)
            putExtra(EXTRA_LINK_BASIS, basis)
            putExtra(EXTRA_LINK_REASON, reason)
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_LINK_ALERT)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(evidence)
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("$title\n$evidence\n주소: $display$hiddenLine")
            )
            .setContentIntent(openAppIntent(context, extras))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        if (familyNumber.isNotBlank()) {
            try {
                val digits = familyNumber.trim().replace("-", "").replace(" ", "")
                val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$digits")).apply {
                    putExtra("sms_body", PhishingBlockText.familySmsDraft(host, path, verdictType))
                }
                val send = PendingIntent.getActivity(
                    context, 12, sms,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(0, context.getString(R.string.phishing_family_action), send)
            } catch (_: Exception) {
            }
        }
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_LINK_ALERT, builder.build())
        } catch (_: SecurityException) {
        }
    }
}
