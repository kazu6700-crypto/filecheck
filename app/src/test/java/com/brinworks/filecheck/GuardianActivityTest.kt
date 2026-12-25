package com.brinworks.filecheck

import com.brinworks.filecheck.engine.ActivityEvent
import com.brinworks.filecheck.engine.ActivityKind
import com.brinworks.filecheck.engine.ActivityTimeline
import com.brinworks.filecheck.engine.GuardianHistory
import com.brinworks.filecheck.engine.GuardianHistoryCodec
import com.brinworks.filecheck.engine.ScanTrendAggregator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class GuardianActivityTest {

    private val zone = ZoneId.of("Asia/Seoul")
    private val day = LocalDate.of(2026, 12, 25)
    private fun at(hour: Int, minute: Int = 0): Long =
        day.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test fun recordScan_firstScan_setsCountFirstTimeAndDailyRecord() {
        val h0 = GuardianHistory()
        val h1 = h0.recordScan(at(10), day.toEpochDay(), threats = 1, cautions = 2, note = "위협 1 · 주의 2")
        assertEquals(1, h1.totalScans)
        assertEquals(at(10), h1.firstScanAtMillis)
        assertEquals(1, h1.daily.size)
        assertEquals(day.toEpochDay(), h1.daily[0].epochDay)
        assertEquals(1, h1.daily[0].scans)
        assertEquals(3, h1.daily[0].detections)
        assertEquals(1, h1.events.size)
        assertEquals(ActivityKind.SCAN, h1.events[0].kind)
        assertEquals("위협 1 · 주의 2", h1.events[0].detail)
        assertEquals(at(10), h1.events[0].atMillis)
    }

    @Test fun recordScan_secondScanSameDay_mergesDailyAndKeepsFirstTime() {
        val h1 = GuardianHistory().recordScan(at(9), day.toEpochDay(), 0, 0, "위협 0 · 주의 0")
        val h2 = h1.recordScan(at(18), day.toEpochDay(), 0, 4, "위협 0 · 주의 4")
        assertEquals(2, h2.totalScans)
        assertEquals(at(9), h2.firstScanAtMillis)
        assertEquals(1, h2.daily.size)
        assertEquals(2, h2.daily[0].scans)
        assertEquals(4, h2.daily[0].detections)
        assertEquals(2, h2.events.size)
    }

    @Test fun recordScan_trimsDailyRecordsOlderThan30Days() {
        val oldDay = day.toEpochDay() - 45
        val h1 = GuardianHistory().recordScan(at(9), oldDay, 0, 0, "옛 기록")
        assertEquals(1, h1.daily.size)
        val h2 = h1.recordScan(at(10), day.toEpochDay(), 0, 0, "새 기록")
        assertEquals(1, h2.daily.size)
        assertEquals(day.toEpochDay(), h2.daily[0].epochDay)
        assertEquals(2, h2.totalScans)
    }

    @Test fun addEvent_appendsAndCapsAtMaxEvents() {
        var h = GuardianHistory()
        for (i in 0 until 70) {
            h = h.addEvent(ActivityEvent(at(1) + i * 1000L, ActivityKind.WIFI, "점검 $i", ""))
        }
        assertEquals(GuardianHistory.MAX_EVENTS, h.events.size)
        assertEquals("점검 10", h.events.first().title)
        assertEquals("점검 69", h.events.last().title)
        // 기록 상한을 넘어도 검사 횟수는 따로 셉니다.
        assertEquals(0, h.totalScans)
    }

    @Test fun eventsOn_filtersTodayAndSortsNewestFirst() {
        val yesterday = day.minusDays(1).atTime(22, 0).atZone(zone).toInstant().toEpochMilli()
        val h = GuardianHistory()
            .addEvent(ActivityEvent(at(9), ActivityKind.WIFI, "아침 점검"))
            .addEvent(ActivityEvent(yesterday, ActivityKind.SCAN, "어제 검사"))
            .addEvent(ActivityEvent(at(15), ActivityKind.LINK, "문자 확인"))
        val today = h.eventsOn(day.toEpochDay(), zone)
        assertEquals(listOf("문자 확인", "아침 점검"), today.map { it.title })
        val timeline = ActivityTimeline.todayEvents(h, at(20), zone)
        assertEquals(2, timeline.size)
        assertEquals("문자 확인", timeline.first().title)
    }

    @Test fun codec_roundTripsWholeHistory() {
        val history = GuardianHistory()
            .recordScan(at(9), day.toEpochDay(), 1, 2, "위협 1 · 주의 2")
            .recordScan(at(11), day.toEpochDay(), 0, 0, "위협 0 · 주의 0")
            .addEvent(ActivityEvent(at(12), ActivityKind.WIFI, "Wi-Fi 암호화 점검", "Home_5G · WPA2/WPA3 보안"))
            .addEvent(ActivityEvent(at(13), ActivityKind.CLEANER, "미사용 앱 확인", "90일 넘게 사용하지 않은 앱 2개"))
        val encoded = GuardianHistoryCodec.encode(history)
        val decoded = GuardianHistoryCodec.decode(encoded)
        assertEquals(history.totalScans, decoded.totalScans)
        assertEquals(history.firstScanAtMillis, decoded.firstScanAtMillis)
        assertEquals(history.daily, decoded.daily)
        assertEquals(history.events, decoded.events)
    }

    @Test fun codec_handlesNullOrBrokenJson() {
        assertEquals(GuardianHistory(), GuardianHistoryCodec.decode(null))
        assertEquals(GuardianHistory(), GuardianHistoryCodec.decode(""))
        assertEquals(GuardianHistory(), GuardianHistoryCodec.decode("{not json"))
        assertEquals(GuardianHistory(), GuardianHistoryCodec.decode("{}"))
    }

    @Test fun timeline_labelsAndEmptyMessage() {
        assertEquals("09:05", ActivityTimeline.timeLabel(at(9, 5), zone))
        assertEquals("00:00", ActivityTimeline.timeLabel(day.atStartOfDay(zone).toInstant().toEpochMilli(), zone))
        val empty = ActivityTimeline.todayEvents(GuardianHistory(), at(12), zone)
        assertTrue(empty.isEmpty())
        assertTrue(ActivityTimeline.emptyMessage().contains("아직 없습니다"))
        assertTrue(ActivityTimeline.emptyMessage().endsWith("됩니다."))
    }

    @Test fun history_worksWithScanTrendAggregator() {
        val h = GuardianHistory().recordScan(at(9), day.toEpochDay(), 0, 1, "위협 0 · 주의 1")
        val trend = ScanTrendAggregator.aggregate(h.daily, day.toEpochDay())
        assertEquals(1, trend.totalScans)
        assertEquals(1, trend.totalDetections)
        assertTrue(trend.hasData)
        assertFalse(trend.buckets.take(6).any { it.scans > 0 })
    }
}
