package com.brinworks.filecheck.platform

import android.app.Notification
import android.content.Context
import androidx.core.app.NotificationCompat
import com.brinworks.filecheck.engine.ActivityEvent
import com.brinworks.filecheck.engine.ActivityKind
import com.brinworks.filecheck.engine.LinkGuard
import com.brinworks.filecheck.engine.LinkVerdictType
import com.brinworks.filecheck.engine.PhishingBlockRecord
import com.brinworks.filecheck.engine.SafeExemption

/** 문자 감시가 위험하다고 판정한 링크 하나(메모리에서만 씀 — 문자 본문·발신번호는 담지 않음). */
data class PhishingHit(
    val host: String,
    val path: String,
    val type: LinkVerdictType,
    val basis: String,
    val reason: String
)

/**
 * 문자 감시 도우미. 문자 본문은 메모리에서만 링크 추출에 쓰고 저장하지 않는다.
 * 링크 자동 열기·문자 삭제·답장은 하지 않는다.
 *
 * V6.8: 알림 접근 단계(NotificationListenerService)에서 위험 판정된 문자 알림을
 * cancelNotification()으로 가리고(‘피싱 알림 자동 가리기’, 기본 ON) 차단 기록을 남긴 뒤
 * 자체 「피싱 차단 경고」 알림을 띄운다. 문자 원본은 안드로이드 정책상 삭제하지 않는다.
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

    /** 문자 본문(메모리)에서 링크를 뽑아 판정하고, 위험 대상 중 가장 위험한 하나를 돌려줍니다. 없으면 null.
     *  V7.0: '이 주소는 안전해요(다시 안 띄우기)' 예외 목록에 있는 호스트의 '주의' 판정은 경고·가림·차단 기록에서
     *  뺀다. 피싱 도메인 목록 일치(LISTED — 확인된 위협)는 예외가 있어도 그대로 경고한다. */
    fun findThreat(context: Context, body: String): PhishingHit? {
        val links = LinkGuard.extractLinks(body)
        if (links.isEmpty()) return null
        val results = LinkCheckService(context).checkAll(links)
        val exemptions = try {
            SafeExemptionStore.load(context)
        } catch (_: Exception) {
            emptyList()
        }
        val warn = results
            .filter { it.verdict.shouldWarn }
            .filterNot { SafeExemption.isExemptedLink(exemptions, it.link.host, it.verdict.type) }
            .sortedBy {
                when (it.verdict.type) {
                    LinkVerdictType.LISTED -> 0
                    LinkVerdictType.REPUTATION_CAUTION -> 1
                    LinkVerdictType.ON_DEVICE_CAUTION -> 2
                    LinkVerdictType.IP_CAUTION -> 3
                    else -> 4
                }
            }
            .firstOrNull() ?: return null
        return PhishingHit(
            host = warn.link.host,
            path = warn.link.path,
            type = warn.verdict.type,
            basis = warn.verdict.basis,
            reason = warn.verdict.reasonWithReference
        )
    }

    /**
     * 위험 판정된 문자 알림을 처리합니다.
     * - hidden = true: 알림 접근 단계에서 원래 문자 알림을 cancelNotification()으로 가렸음 →
     *   차단 기록(로그 보기) 저장 + 활동 기록 + 「피싱 차단 경고」 알림
     * - hidden = false: 가리지 않음 → 기존 그대로 「위험한 문자 링크 감지」 알림
     */
    fun onThreatDetected(context: Context, hit: PhishingHit, hidden: Boolean) {
        val now = System.currentTimeMillis()
        val display = if (hit.path.isEmpty()) hit.host else "${hit.host}${hit.path}"
        if (hidden) {
            try {
                PhishingBlockStore.add(
                    context,
                    PhishingBlockRecord(
                        atMillis = now,
                        host = hit.host,
                        path = hit.path,
                        verdictType = hit.type.name,
                        basis = hit.basis,
                        reason = hit.reason,
                        hidden = true
                    )
                )
            } catch (_: Exception) {
            }
            try {
                GuardianHistoryStore.addEvent(
                    context,
                    ActivityEvent(now, ActivityKind.LINK, "피싱 문자 알림 가림", "$display · ${hit.basis}")
                )
            } catch (_: Exception) {
            }
        }
        Notifications.postPhishingAlert(
            context = context,
            host = hit.host,
            path = hit.path,
            verdictType = hit.type.name,
            basis = hit.basis,
            reason = hit.reason,
            hidden = hidden
        )
    }

    /** 문자 본문(메모리)에서 링크를 뽑아 판정하고, 경고 대상이면 알림 하나를 띄운다(가리지 않는 경로). */
    fun handle(context: Context, body: String) {
        val hit = findThreat(context, body) ?: return
        onThreatDetected(context, hit, hidden = false)
    }
}
