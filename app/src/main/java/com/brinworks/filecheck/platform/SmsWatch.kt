package com.brinworks.filecheck.platform

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import com.brinworks.filecheck.engine.LinkGuard
import com.brinworks.filecheck.engine.LinkVerdictType

/**
 * 문자 링크 감시 도우미. 문자 본문은 메모리에서만 링크 추출에 쓰고 저장하지 않는다.
 * 링크 자동 열기·문자 삭제·차단·답장은 하지 않는다.
 */
object SmsWatch {

    /** SMS/MMS 계열 문자 앱 패키지. */
    val SMS_PACKAGES: Set<String> = setOf(
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.mms",
        "com.android.messaging",
        "com.oneplus.mms",
        "com.coloros.mms",
        "com.oplus.mms",
        "com.huawei.message",
        "com.hihonor.mms",
        "com.vivo.mms"
    )

    fun isSmsPackage(pkg: String?): Boolean = pkg != null && SMS_PACKAGES.contains(pkg)

    /** 문자 앱의 알림 중 메시지 알림만. (패키지 + 메시지 카테고리/본문 유무) */
    fun isMessageNotification(pkg: String?, category: String?, hasBody: Boolean): Boolean {
        if (!isSmsPackage(pkg)) return false
        if (!hasBody) return false
        if (category == null || category.isEmpty()) return true
        return category == Notification.CATEGORY_MESSAGE
    }

    /** 알림에서 문자 본문만 뽑는다(메모리). 발신번호는 쓰지 않는다. */
    fun extractText(n: Notification): String? {
        val e = n.extras ?: return null
        val parts = LinkedHashSet<String>()
        try {
            e.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
            e.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
            e.getCharSequenceArray(Notification.EXTRA_TEXT_LINES)?.forEach { cs ->
                cs?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
            }
        } catch (_: Exception) {
        }
        try {
            val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
            style?.messages?.forEach { m ->
                m.text?.toString()?.takeIf { it.isNotBlank() }?.let { parts.add(it) }
            }
        } catch (_: Exception) {
        }
        if (parts.isEmpty()) return null
        return parts.joinToString("\n")
    }

    // 같은 알림이 여러 번 올 때 중복 처리하지 않는다. 본문이 아닌 해시만 메모리에 둔다.
    private val recentHashes = LinkedHashMap<Int, Long>()

    @Synchronized
    fun markIfNew(body: String): Boolean {
        val now = System.currentTimeMillis()
        recentHashes.entries.removeAll { now - it.value > 120_000L }
        val h = body.hashCode()
        val last = recentHashes[h]
        if (last != null && now - last <= 120_000L) return false
        recentHashes[h] = now
        while (recentHashes.size > 32) {
            val it = recentHashes.entries.iterator()
            if (it.hasNext()) {
                it.next()
                it.remove()
            }
        }
        return true
    }

    /** 문자 본문(메모리)에서 링크를 뽑아 판정하고, 경고 대상이면 알림 하나를 띄운다. */
    fun handle(context: Context, body: String) {
        val links = LinkGuard.extractLinks(body)
        if (links.isEmpty()) return
        val results = LinkCheckService(context).checkAll(links)
        val warn = results
            .filter { it.verdict.shouldWarn }
            .sortedBy { if (it.verdict.type == LinkVerdictType.LISTED) 0 else 1 }
            .firstOrNull() ?: return
        Notifications.postLinkAlert(
            context = context,
            host = warn.link.host,
            path = warn.link.path,
            verdictType = warn.verdict.type.name,
            basis = warn.verdict.basis,
            reason = warn.verdict.reasonWithReference
        )
    }
}
