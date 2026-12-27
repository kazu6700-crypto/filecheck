package com.brinworks.filecheck.engine

import org.json.JSONArray
import org.json.JSONObject

/** 마지막 검사에서 확인한 항목 하나(로그의 ‘마지막 검사’ 카드에 다시 보여 주기 위한 요약). */
data class FlaggedItem(
    val title: String,
    val verdict: String,
    val threat: Boolean,
    val caution: Boolean
)

/**
 * 마지막 검사 결과 요약입니다. 결과 화면을 닫은 뒤에도 ‘로그 보기 → 마지막 검사’에서
 * 건수만이 아니라 어떤 항목이었는지 다시 확인할 수 있게 기기에만 저장합니다.
 * 전체 경로·문자 본문은 담지 않으며, 앱 이름·링크 주소·한 줄 판정만 남깁니다.
 */
data class LastScanSummary(
    val atMillis: Long,
    val threats: Int,
    val cautions: Int,
    val info: Int,
    val total: Int,
    val cancelled: Boolean,
    val steps: List<String>,
    val flagged: List<FlaggedItem>
) {
    val headline: String get() = ResultSummary.headline(threats, cancelled)

    fun countsLine(): String = "확인된 위협 $threats · 주의 $cautions · 참고 $info · 전체 ${total}개"

    companion object {
        const val MAX_FLAGGED = 12

        fun from(
            atMillis: Long,
            outcomes: List<StepOutcome>,
            items: List<ResultItem>,
            cancelled: Boolean
        ): LastScanSummary {
            // V7.0: '이 앱은 안전해요'로 무시한 항목은 마지막 검사 요약에서도 주의에서 뺀다.
            val flaggedItems = items
                .filter { it.threat || it.category == ResultCategory.CAUTION }
                .sortedWith(compareBy<ResultItem> { !it.threat }.thenBy { it.title.lowercase() })
                .take(MAX_FLAGGED)
                .map { FlaggedItem(it.title, it.verdictShort, it.threat, it.caution) }
            return LastScanSummary(
                atMillis = atMillis,
                threats = items.count { it.threat },
                cautions = items.count { it.category == ResultCategory.CAUTION },
                info = items.count { it.category == ResultCategory.INFO },
                total = items.size,
                cancelled = cancelled,
                steps = outcomes.map { it.summaryLine() },
                flagged = flaggedItems
            )
        }
    }
}

object LastScanCodec {

    fun encode(s: LastScanSummary): String {
        val root = JSONObject()
        root.put("at", s.atMillis)
        root.put("threats", s.threats)
        root.put("cautions", s.cautions)
        root.put("info", s.info)
        root.put("total", s.total)
        root.put("cancelled", s.cancelled)
        root.put("steps", JSONArray(s.steps))
        val arr = JSONArray()
        for (f in s.flagged) {
            arr.put(
                JSONObject()
                    .put("title", f.title)
                    .put("verdict", f.verdict)
                    .put("threat", f.threat)
                    .put("caution", f.caution)
            )
        }
        root.put("flagged", arr)
        return root.toString()
    }

    fun decode(json: String?): LastScanSummary? {
        if (json.isNullOrBlank()) return null
        return try {
            val root = JSONObject(json)
            val stepsArr = root.optJSONArray("steps") ?: JSONArray()
            val steps = ArrayList<String>()
            for (i in 0 until stepsArr.length()) steps.add(stepsArr.optString(i, ""))
            val flagArr = root.optJSONArray("flagged") ?: JSONArray()
            val flagged = ArrayList<FlaggedItem>()
            for (i in 0 until flagArr.length()) {
                val o = flagArr.optJSONObject(i) ?: continue
                flagged.add(
                    FlaggedItem(
                        title = o.optString("title", ""),
                        verdict = o.optString("verdict", ""),
                        threat = o.optBoolean("threat", false),
                        caution = o.optBoolean("caution", false)
                    )
                )
            }
            LastScanSummary(
                atMillis = root.optLong("at", 0L),
                threats = root.optInt("threats", 0),
                cautions = root.optInt("cautions", 0),
                info = root.optInt("info", 0),
                total = root.optInt("total", 0),
                cancelled = root.optBoolean("cancelled", false),
                steps = steps,
                flagged = flagged
            )
        } catch (_: Exception) {
            null
        }
    }
}
