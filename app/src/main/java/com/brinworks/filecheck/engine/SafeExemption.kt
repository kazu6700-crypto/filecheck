package com.brinworks.filecheck.engine

import org.json.JSONArray
import org.json.JSONObject

/** V7.0 '이 앱은 안전해요(다시 안 띄우기)' 예외 항목의 종류. */
enum class ExemptionKind { APP, LINK }

/** V7.0 예외 한 건(기기에만 저장). APP = 패키지명, LINK = 링크의 호스트(경로·쿼리스트링은 저장하지 않는다). */
data class ExemptionEntry(
    val kind: ExemptionKind,
    val key: String,
    val label: String,
    val addedAtMillis: Long
)

/**
 * V7.0 '이 앱은 안전해요(다시 안 띄우기)' 예외 목록 순수 판정 로직.
 *
 * 판정 원칙:
 * - 예외로 둘 수 있는 것은 '주의(CAUTION)'뿐이다. 해시 목록 일치(어플·APK)와 피싱 도메인 목록 일치(링크) 같은
 *   '확인된 위협(THREAT)'은 무시할 수 없고, 예외 목록에 같은 키가 있어도 경고를 약화하지 않는다.
 * - 어플은 패키지명, 링크는 호스트 단위로 기억한다(경로·쿼리스트링·문자 본문은 저장하지 않는다).
 * - 목록은 기기 안에만 저장하며 최신순으로 최대 [MAX_ENTRIES]개까지 둔다.
 */
object SafeExemption {
    const val MAX_ENTRIES = 100

    /** 경고 문구에 붙이는 '무시된 항목' 표시. */
    const val EXEMPTED_MARK = "무시됨(다시 안 띄우기)"

    fun appKey(packageName: String): String = packageName.trim().lowercase()

    fun linkKey(host: String): String = LinkGuard.normalizeHost(host)

    fun keyOf(kind: ExemptionKind, raw: String): String =
        if (kind == ExemptionKind.APP) appKey(raw) else linkKey(raw)

    /** 결과 분류가 예외 대상인지. 확인된 위협(THREAT)과 일반·참고는 예외로 둘 수 없다. */
    fun isExemptible(category: ResultCategory): Boolean = category == ResultCategory.CAUTION

    /** 링크 판정 중 예외로 둘 수 있는 것은 '주의'(AI 추정 · 링크 평판 · 온디바이스 AI 보조 판정 · IP 주소 규칙)뿐이다.
     *  목록 일치(LISTED)는 확인된 위협이므로 예외로 둘 수 없다. 예외는 이 기기의 표시 억제에만 쓰고 외부로 보내지 않는다. */
    fun isExemptibleLinkType(type: LinkVerdictType): Boolean =
        type == LinkVerdictType.AI_CAUTION || type == LinkVerdictType.REPUTATION_CAUTION ||
            type == LinkVerdictType.ON_DEVICE_CAUTION || type == LinkVerdictType.IP_CAUTION

    fun find(entries: List<ExemptionEntry>, kind: ExemptionKind, raw: String): ExemptionEntry? {
        val k = keyOf(kind, raw)
        if (k.isEmpty()) return null
        return entries.firstOrNull { it.kind == kind && it.key == k }
    }

    fun isExempt(entries: List<ExemptionEntry>, kind: ExemptionKind, raw: String): Boolean =
        find(entries, kind, raw) != null

    /**
     * 예외를 적용한 결과 분류.
     * 확인된 위협(THREAT)은 예외 목록에 있어도 절대 바꾸지 않는다.
     */
    fun applyExemption(base: ResultCategory, exempt: Boolean): ResultCategory =
        if (exempt && base == ResultCategory.CAUTION) ResultCategory.INFO else base

    /**
     * 링크 주의 판정이 예외 목록에 있으면 경고·알림 가리기·차단 기록에서 뺀다.
     * 피싱 도메인 목록 일치(LISTED)는 예외 목록에 같은 호스트가 있어도 그대로 경고한다.
     */
    fun isExemptedLink(entries: List<ExemptionEntry>, host: String, type: LinkVerdictType): Boolean =
        isExemptibleLinkType(type) && isExempt(entries, ExemptionKind.LINK, host)

    /** 새 예외를 맨 앞에 넣는다. 같은 종류·키가 있으면 최신으로 바꾸고, 상한까지 자른다. */
    fun add(entries: List<ExemptionEntry>, entry: ExemptionEntry): List<ExemptionEntry> {
        val key = keyOf(entry.kind, entry.key)
        if (key.isEmpty()) return entries
        val normalized = entry.copy(key = key)
        return (listOf(normalized) + entries.filterNot { it.kind == normalized.kind && it.key == normalized.key })
            .take(MAX_ENTRIES)
    }

    fun remove(entries: List<ExemptionEntry>, kind: ExemptionKind, raw: String): List<ExemptionEntry> {
        val k = keyOf(kind, raw)
        return entries.filterNot { it.kind == kind && it.key == k }
    }

    fun encode(list: List<ExemptionEntry>): String {
        val arr = JSONArray()
        for (e in list) {
            arr.put(
                JSONObject()
                    .put("kind", e.kind.name)
                    .put("key", e.key)
                    .put("label", e.label)
                    .put("at", e.addedAtMillis)
            )
        }
        return arr.toString()
    }

    fun decode(json: String?): List<ExemptionEntry> {
        if (json.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(json)
            val out = ArrayList<ExemptionEntry>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val kind = runCatching { ExemptionKind.valueOf(o.optString("kind", "")) }.getOrNull() ?: continue
                val rawKey = o.optString("key", "")
                val key = keyOf(kind, rawKey)
                if (key.isEmpty()) continue
                out.add(
                    ExemptionEntry(
                        kind = kind,
                        key = key,
                        label = o.optString("label", key).ifBlank { key },
                        addedAtMillis = o.optLong("at", 0L)
                    )
                )
            }
            out.sortedByDescending { it.addedAtMillis }.take(MAX_ENTRIES)
        } catch (_: Exception) {
            emptyList()
        }
    }

    /** 설정 목록 한 줄: "어플 · 카카오톡 (com.kakao.talk)" / "링크 주소 · example.com". */
    fun rowLabel(e: ExemptionEntry): String = when (e.kind) {
        ExemptionKind.APP -> "어플 · ${e.label} (${e.key})"
        ExemptionKind.LINK -> "링크 주소 · ${e.label}"
    }
}
