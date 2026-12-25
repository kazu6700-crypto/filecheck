package com.brinworks.filecheck.engine

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** 하루 단위 검사 횟수와 감지(위협+주의) 건수입니다. epochDay는 1970-01-01부터의 일수입니다. */
data class DailyScanRecord(
    val epochDay: Long,
    val scans: Int,
    val detections: Int
)

/** 막대그래프 한 칸. */
data class TrendBucket(
    val epochDay: Long,
    val dayLabel: String,
    val scans: Int,
    val detections: Int,
    val isToday: Boolean
)

/** 최근 7일 막대그래프용 묶음. 기록이 없으면 모든 칸이 0이고 hasData는 false입니다. */
data class ScanTrend(
    val buckets: List<TrendBucket>,
    val maxScans: Int,
    val totalScans: Int,
    val totalDetections: Int,
    val hasData: Boolean
)

/**
 * 기기에 저장된 하루 단위 기록을 최근 7일 막대로 묶습니다.
 * 기록이 없는 날은 0으로 두며, 감지 건수를 지어내지 않습니다.
 */
object ScanTrendAggregator {

    const val DAYS = 7
    private val DAY_LABELS = arrayOf("월", "화", "수", "목", "금", "토", "일")

    fun epochDayOf(millis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

    fun dayLabel(epochDay: Long): String {
        val dow = LocalDate.ofEpochDay(epochDay).dayOfWeek.value // 1=월 … 7=일
        return DAY_LABELS[(dow - 1).coerceIn(0, DAY_LABELS.size - 1)]
    }

    fun aggregate(records: List<DailyScanRecord>, todayEpochDay: Long): ScanTrend {
        val byDay = HashMap<Long, Pair<Int, Int>>()
        for (r in records) {
            val prev = byDay[r.epochDay]
            val scans = (prev?.first ?: 0) + r.scans.coerceAtLeast(0)
            val detections = (prev?.second ?: 0) + r.detections.coerceAtLeast(0)
            byDay[r.epochDay] = scans to detections
        }
        val buckets = ArrayList<TrendBucket>(DAYS)
        for (offset in DAYS - 1 downTo 0) {
            val day = todayEpochDay - offset
            val pair = byDay[day]
            val scans = pair?.first ?: 0
            val detections = pair?.second ?: 0
            buckets.add(
                TrendBucket(
                    epochDay = day,
                    dayLabel = dayLabel(day),
                    scans = scans,
                    detections = detections,
                    isToday = offset == 0
                )
            )
        }
        val maxScans = buckets.maxOfOrNull { it.scans } ?: 0
        val totalScans = buckets.sumOf { it.scans }
        val totalDetections = buckets.sumOf { it.detections }
        return ScanTrend(
            buckets = buckets,
            maxScans = maxScans,
            totalScans = totalScans,
            totalDetections = totalDetections,
            hasData = totalScans > 0 || totalDetections > 0
        )
    }
}
