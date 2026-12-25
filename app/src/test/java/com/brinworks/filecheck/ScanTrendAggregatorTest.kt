package com.brinworks.filecheck

import com.brinworks.filecheck.engine.DailyScanRecord
import com.brinworks.filecheck.engine.ScanTrendAggregator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ScanTrendAggregatorTest {

    private val zone = ZoneId.of("Asia/Seoul")
    private val today = LocalDate.of(2026, 12, 25) // 금요일
    private val todayEpoch = today.toEpochDay()

    @Test fun epochDayOf_matchesLocalDateInZone() {
        val millis = today.atTime(15, 30).atZone(zone).toInstant().toEpochMilli()
        assertEquals(todayEpoch, ScanTrendAggregator.epochDayOf(millis, zone))
    }

    @Test fun dayLabel_returnsKoreanWeekday() {
        assertEquals("금", ScanTrendAggregator.dayLabel(todayEpoch))
        assertEquals("목", ScanTrendAggregator.dayLabel(todayEpoch - 1))
        assertEquals("토", ScanTrendAggregator.dayLabel(todayEpoch + 1))
        assertEquals("일", ScanTrendAggregator.dayLabel(todayEpoch + 2))
        assertEquals("월", ScanTrendAggregator.dayLabel(todayEpoch + 3))
    }

    @Test fun aggregate_withNoRecords_isCleanZeroBaseline() {
        val trend = ScanTrendAggregator.aggregate(emptyList(), todayEpoch)
        assertEquals(7, trend.buckets.size)
        assertFalse(trend.hasData)
        assertEquals(0, trend.maxScans)
        assertEquals(0, trend.totalScans)
        assertEquals(0, trend.totalDetections)
        assertTrue(trend.buckets.all { it.scans == 0 && it.detections == 0 })
        val last = trend.buckets.last()
        assertTrue(last.isToday)
        assertEquals("금", last.dayLabel)
        assertFalse(trend.buckets.take(6).any { it.isToday })
    }

    @Test fun aggregate_ordersOldestToToday_andPutsRealRecordsInRightDay() {
        val records = listOf(
            DailyScanRecord(todayEpoch, 2, 1),
            DailyScanRecord(todayEpoch - 2, 1, 0),
            DailyScanRecord(todayEpoch - 6, 3, 2),
            DailyScanRecord(todayEpoch - 10, 5, 5) // 7일 밖이라 제외
        )
        val trend = ScanTrendAggregator.aggregate(records, todayEpoch)
        assertEquals(7, trend.buckets.size)
        // 오래된 날 → 오늘 순서
        for (i in 0 until 6) {
            assertEquals(trend.buckets[i].epochDay + 1, trend.buckets[i + 1].epochDay)
        }
        assertEquals(todayEpoch - 6, trend.buckets.first().epochDay)
        assertEquals(todayEpoch, trend.buckets.last().epochDay)
        assertEquals(3, trend.buckets.first().scans)
        assertEquals(2, trend.buckets.first().detections)
        assertEquals(1, trend.buckets[4].scans)
        assertEquals(2, trend.buckets.last().scans)
        assertEquals(1, trend.buckets.last().detections)
        assertEquals(3, trend.maxScans)
        assertEquals(6, trend.totalScans)
        assertEquals(3, trend.totalDetections)
        assertTrue(trend.hasData)
    }

    @Test fun aggregate_sumsDuplicateDayRecords() {
        val records = listOf(
            DailyScanRecord(todayEpoch, 1, 0),
            DailyScanRecord(todayEpoch, 2, 3)
        )
        val trend = ScanTrendAggregator.aggregate(records, todayEpoch)
        assertEquals(3, trend.buckets.last().scans)
        assertEquals(3, trend.buckets.last().detections)
        assertEquals(3, trend.maxScans)
    }

    @Test fun aggregate_clampsNegativeValuesToZero() {
        val trend = ScanTrendAggregator.aggregate(
            listOf(DailyScanRecord(todayEpoch, -2, -1)), todayEpoch
        )
        assertEquals(0, trend.buckets.last().scans)
        assertEquals(0, trend.buckets.last().detections)
        assertFalse(trend.hasData)
    }

    @Test fun aggregate_onlyDetections_isStillData() {
        val trend = ScanTrendAggregator.aggregate(
            listOf(DailyScanRecord(todayEpoch - 1, 0, 2)), todayEpoch
        )
        assertEquals(2, trend.totalDetections)
        assertEquals(0, trend.totalScans)
        assertTrue(trend.hasData)
        assertEquals(2, trend.buckets[5].detections)
    }
}
