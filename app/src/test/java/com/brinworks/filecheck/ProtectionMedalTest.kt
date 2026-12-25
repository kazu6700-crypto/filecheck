package com.brinworks.filecheck

import com.brinworks.filecheck.engine.MedalTier
import com.brinworks.filecheck.engine.ProtectionMedal
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ProtectionMedalTest {

    private val zone = ZoneId.of("Asia/Seoul")

    private fun millisAt(y: Int, m: Int, d: Int, hour: Int = 0): Long =
        LocalDate.of(y, m, d).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

    @Test fun daysBetween_countsCalendarDaysInZone() {
        val first = millisAt(2026, 12, 20, 23)
        val sameDay = millisAt(2026, 12, 20, 23) + 60_000L
        val threeDays = millisAt(2026, 12, 23, 1)
        assertEquals(0, ProtectionMedal.daysBetween(first, sameDay, zone))
        assertEquals(3, ProtectionMedal.daysBetween(first, threeDays, zone))
    }

    @Test fun daysBetween_handlesMissingOrFutureValues() {
        assertEquals(0, ProtectionMedal.daysBetween(0L, millisAt(2026, 12, 25), zone))
        assertEquals(0, ProtectionMedal.daysBetween(millisAt(2026, 12, 25), 0L, zone))
        assertEquals(0, ProtectionMedal.daysBetween(millisAt(2026, 12, 25), millisAt(2026, 12, 20), zone))
    }

    @Test fun noScans_isBronzeWithZeroProgress() {
        val m = ProtectionMedal.evaluate(0, 0)
        assertEquals(MedalTier.BRONZE, m.tier)
        assertEquals(MedalTier.SILVER, m.nextTier)
        assertEquals(3, m.scansRequired)
        assertEquals(3, m.daysRequired)
        assertEquals(0f, m.fraction, 0.0001f)
        assertEquals("검사 0/3회 · 첫 검사 후 0/3일", m.progressLine)
        assertTrue(m.nextLine.contains("실버"))
        assertTrue(m.nextLine.endsWith("입니다") || m.nextLine.contains("요건"))
    }

    @Test fun oneScan_showsActualProgress() {
        val m = ProtectionMedal.evaluate(1, 0)
        assertEquals(MedalTier.BRONZE, m.tier)
        assertEquals(1, m.scansTowardNext)
        assertEquals(0, m.daysTowardNext)
        assertEquals("검사 1/3회 · 첫 검사 후 0/3일", m.progressLine)
        assertEquals((1f / 3f + 0f) / 2f, m.fraction, 0.0001f)
    }

    @Test fun bronze_requiresBothScansAndDays() {
        assertEquals(MedalTier.BRONZE, ProtectionMedal.evaluate(3, 2).tier)
        assertEquals(MedalTier.BRONZE, ProtectionMedal.evaluate(2, 5).tier)
        assertEquals(MedalTier.BRONZE, ProtectionMedal.evaluate(99, 0).tier)
        assertEquals(MedalTier.BRONZE, ProtectionMedal.evaluate(0, 99).tier)
    }

    @Test fun silver_startsAtThreeScansAndThreeDays() {
        val m = ProtectionMedal.evaluate(3, 3)
        assertEquals(MedalTier.SILVER, m.tier)
        assertEquals(MedalTier.GOLD, m.nextTier)
        assertEquals(7, m.scansRequired)
        assertEquals(7, m.daysRequired)
        assertEquals("검사 3/7회 · 첫 검사 후 3/7일", m.progressLine)
        assertTrue(m.nextLine.contains("골드"))
        assertEquals(((3f / 7f) + (3f / 7f)) / 2f, m.fraction, 0.0001f)
    }

    @Test fun gold_startsAtSevenScansAndSevenDays_andIsTopTier() {
        val m = ProtectionMedal.evaluate(7, 7)
        assertEquals(MedalTier.GOLD, m.tier)
        assertNull(m.nextTier)
        assertEquals(1f, m.fraction, 0.0001f)
        assertEquals("검사 7회 · 첫 검사 후 7일", m.progressLine)
        assertTrue(m.nextLine.contains("최고 등급"))
        assertTrue(m.nextLine.endsWith("됩니다."))
    }

    @Test fun negativeValues_areTreatedAsZero() {
        val m = ProtectionMedal.evaluate(-3, -1)
        assertEquals(MedalTier.BRONZE, m.tier)
        assertEquals(0, m.totalScans)
        assertEquals(0, m.daysSinceFirstScan)
    }

    @Test fun tierLabels_areKorean() {
        assertEquals("브론즈", MedalTier.BRONZE.label)
        assertEquals("실버", MedalTier.SILVER.label)
        assertEquals("골드", MedalTier.GOLD.label)
        assertEquals("🥉", MedalTier.BRONZE.symbol)
        assertEquals("🥈", MedalTier.SILVER.symbol)
        assertEquals("🥇", MedalTier.GOLD.symbol)
    }
}
