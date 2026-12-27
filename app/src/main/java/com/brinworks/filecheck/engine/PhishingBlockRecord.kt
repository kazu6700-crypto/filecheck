package com.brinworks.filecheck.engine

import org.json.JSONArray
import org.json.JSONObject

/**
 * V6.8 피싱 문자 차단 기록 한 줄(기기에만 저장).
 *
 * 안드로이드 정책상 서드파티 앱은 기본 문자 앱이 아니면 문자 원본을 삭제할 수 없습니다.
 * 그래서 브린가드는 알림 접근(NotificationListenerService) 단계에서 위험 판정된 문자 알림을
 * cancelNotification()으로 가리고, 자체 「피싱 차단 경고」 알림을 띄운 뒤 이 기록을 남깁니다.
 * 문자 본문·발신번호는 저장하지 않고, 위험 링크의 호스트·경로와 판정 근거만 남깁니다.
 */
data class PhishingBlockRecord(
    val atMillis: Long,
    val host: String,
    val path: String,
    val verdictType: String,
    val basis: String,
    val reason: String,
    val hidden: Boolean
) {
    /** 화면에 보여 줄 주소(host + path). 쿼리스트링은 담지 않습니다. */
    val displayAddress: String get() = if (path.isEmpty()) host else "$host$path"
}

/** 피싱 차단 기록을 JSON 문자열로 저장하고 다시 읽습니다. */
object PhishingBlockCodec {

    const val MAX_RECORDS = 50

    fun encode(list: List<PhishingBlockRecord>): String {
        val arr = JSONArray()
        for (r in list) {
            arr.put(
                JSONObject()
                    .put("at", r.atMillis)
                    .put("host", r.host)
                    .put("path", r.path)
                    .put("type", r.verdictType)
                    .put("basis", r.basis)
                    .put("reason", r.reason)
                    .put("hidden", r.hidden)
            )
        }
        return arr.toString()
    }

    fun decode(json: String?): List<PhishingBlockRecord> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val out = ArrayList<PhishingBlockRecord>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val host = o.optString("host", "")
                if (host.isBlank()) continue
                out.add(
                    PhishingBlockRecord(
                        atMillis = o.optLong("at", 0L),
                        host = host,
                        path = o.optString("path", ""),
                        verdictType = o.optString("type", LinkVerdictType.UNKNOWN.name),
                        basis = o.optString("basis", ""),
                        reason = o.optString("reason", ""),
                        hidden = o.optBoolean("hidden", false)
                    )
                )
            }
            out.sortedByDescending { it.atMillis }
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** 새 기록을 맨 앞에 넣고 상한(MAX_RECORDS)까지 자릅니다. */
    fun add(existing: List<PhishingBlockRecord>, record: PhishingBlockRecord): List<PhishingBlockRecord> =
        (listOf(record) + existing).take(MAX_RECORDS)
}

/** 피싱 차단 기록 · 가족 알림 문구 도우미. */
object PhishingBlockText {

    fun typeLabel(verdictType: String): String = when (verdictType) {
        LinkVerdictType.LISTED.name -> "알려진 피싱 도메인 목록 일치"
        LinkVerdictType.REPUTATION_CAUTION.name -> "링크 평판 주의"
        LinkVerdictType.AI_CAUTION.name -> "AI 추정 주의"
        else -> "위험 링크"
    }

    fun actionLabel(hidden: Boolean): String = if (hidden) "알림 가림" else "경고 표시"

    /** 예: "2026-12-27 05:12:08 · scam.example/pay · 알려진 피싱 도메인 목록 일치 · 알림 가림" */
    fun line(r: PhishingBlockRecord, atLabel: String): String {
        val sb = StringBuilder()
        sb.append(atLabel).append(" · ").append(r.displayAddress)
            .append(" · ").append(typeLabel(r.verdictType))
            .append(" · ").append(actionLabel(r.hidden))
        if (r.reason.isNotBlank()) sb.append("\n   ").append(r.reason)
        return sb.toString()
    }

    /**
     * 가족에게 보내는 문자 초안. 도메인과 판정 근거만 담고, 원래 문자 본문·발신번호는 담지 않습니다.
     * 자동 발송하지 않고, 가족 알림 동작(PendingIntent · ACTION_SENDTO)으로 문자 앱에 미리 채워 넣기만 합니다.
     */
    fun familySmsDraft(host: String, path: String, verdictType: String): String {
        val address = if (path.isEmpty()) host else "$host$path"
        return "브린가드: 위험한 문자(피싱 의심)가 감지되었습니다.\n" +
            "주소: $address\n" +
            "판정: ${typeLabel(verdictType)}\n" +
            "링크를 누르지 마시고 발신처를 확인해 주세요."
    }
}
