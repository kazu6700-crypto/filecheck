package com.brinworks.filecheck.engine

import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** 오늘의 활동 타임라인에 쓰는 기록 종류. */
enum class ActivityKind(val label: String) {
    SCAN("검사"),
    LINK("문자"),
    WIFI("Wi-Fi"),
    CLEANER("클리너"),
    PROTECT("보호")
}

/** 기기에만 남기는 실제 활동 한 줄. */
data class ActivityEvent(
    val atMillis: Long,
    val kind: ActivityKind,
    val title: String,
    val detail: String = ""
)

/**
 * 기기에 저장하는 가디언 기록 전체.
 * totalScans·firstScanAtMillis는 보호 메달, daily는 최근 7일 막대그래프,
 * events는 오늘의 활동 타임라인에 씁니다. 모두 실제로 실행한 일만 쌓입니다.
 */
data class GuardianHistory(
    val totalScans: Int = 0,
    val firstScanAtMillis: Long = 0L,
    val daily: List<DailyScanRecord> = emptyList(),
    val events: List<ActivityEvent> = emptyList()
) {
    fun recordScan(atMillis: Long, todayEpochDay: Long, threats: Int, cautions: Int, note: String): GuardianHistory {
        val detections = (threats.coerceAtLeast(0) + cautions.coerceAtLeast(0))
        val existing = daily.firstOrNull { it.epochDay == todayEpochDay }
        val updatedDaily = if (existing == null) {
            daily + DailyScanRecord(todayEpochDay, 1, detections)
        } else {
            daily.map {
                if (it.epochDay == todayEpochDay) it.copy(scans = it.scans + 1, detections = it.detections + detections)
                else it
            }
        }
        val trimmedDaily = updatedDaily
            .filter { it.epochDay >= todayEpochDay - 30 }
            .sortedBy { it.epochDay }
        val event = ActivityEvent(atMillis, ActivityKind.SCAN, "기기 검사 완료", note)
        return copy(
            totalScans = totalScans + 1,
            firstScanAtMillis = if (firstScanAtMillis <= 0L) atMillis else minOf(firstScanAtMillis, atMillis),
            daily = trimmedDaily,
            events = (events + event).takeLast(MAX_EVENTS)
        )
    }

    fun addEvent(event: ActivityEvent): GuardianHistory =
        copy(events = (events + event).takeLast(MAX_EVENTS))

    fun eventsOn(epochDay: Long, zone: ZoneId = ZoneId.systemDefault()): List<ActivityEvent> =
        events.filter { ScanTrendAggregator.epochDayOf(it.atMillis, zone) == epochDay }
            .sortedByDescending { it.atMillis }

    companion object {
        const val MAX_EVENTS = 60
    }
}

/** GuardianHistory를 JSON 문자열로 저장하고 다시 읽습니다. */
object GuardianHistoryCodec {

    fun encode(history: GuardianHistory): String {
        val root = JSONObject()
        root.put("total_scans", history.totalScans)
        root.put("first_scan_at", history.firstScanAtMillis)
        val daily = JSONArray()
        for (d in history.daily) {
            daily.put(
                JSONObject()
                    .put("day", d.epochDay)
                    .put("scans", d.scans)
                    .put("detections", d.detections)
            )
        }
        root.put("daily", daily)
        val events = JSONArray()
        for (e in history.events) {
            events.put(
                JSONObject()
                    .put("at", e.atMillis)
                    .put("kind", e.kind.name)
                    .put("title", e.title)
                    .put("detail", e.detail)
            )
        }
        root.put("events", events)
        return root.toString()
    }

    fun decode(json: String?): GuardianHistory {
        if (json.isNullOrBlank()) return GuardianHistory()
        return try {
            val root = JSONObject(json)
            val dailyArr = root.optJSONArray("daily") ?: JSONArray()
            val daily = ArrayList<DailyScanRecord>()
            for (i in 0 until dailyArr.length()) {
                val o = dailyArr.optJSONObject(i) ?: continue
                daily.add(
                    DailyScanRecord(
                        epochDay = o.optLong("day", 0L),
                        scans = o.optInt("scans", 0),
                        detections = o.optInt("detections", 0)
                    )
                )
            }
            val eventArr = root.optJSONArray("events") ?: JSONArray()
            val events = ArrayList<ActivityEvent>()
            for (i in 0 until eventArr.length()) {
                val o = eventArr.optJSONObject(i) ?: continue
                val kind = runCatching { ActivityKind.valueOf(o.optString("kind", "PROTECT")) }
                    .getOrDefault(ActivityKind.PROTECT)
                events.add(
                    ActivityEvent(
                        atMillis = o.optLong("at", 0L),
                        kind = kind,
                        title = o.optString("title", ""),
                        detail = o.optString("detail", "")
                    )
                )
            }
            GuardianHistory(
                totalScans = root.optInt("total_scans", 0),
                firstScanAtMillis = root.optLong("first_scan_at", 0L),
                daily = daily.sortedBy { it.epochDay },
                events = events.sortedBy { it.atMillis }
            )
        } catch (_: Exception) {
            GuardianHistory()
        }
    }
}

/** 오늘의 활동 타임라인 문구 도우미. */
object ActivityTimeline {

    private val TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm")

    fun timeLabel(atMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
        TIME_FORMAT.format(Instant.ofEpochMilli(atMillis).atZone(zone))

    fun todayEvents(
        history: GuardianHistory,
        nowMillis: Long,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<ActivityEvent> {
        val today = ScanTrendAggregator.epochDayOf(nowMillis, zone)
        return history.eventsOn(today, zone)
    }

    fun emptyMessage(): String =
        "오늘 기록된 활동이 아직 없습니다. ‘전체 검사’를 실행하시면 여기에 기록됩니다."
}
