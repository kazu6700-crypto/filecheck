package com.brinworks.filecheck

import com.brinworks.filecheck.engine.KiriniGrowth
import com.brinworks.filecheck.engine.KiriniGrowthState
import com.brinworks.filecheck.engine.KiriniStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

/** V6.3 가디언 키리니 키우기 규칙(성장·먹이·가챠·실시간 감시 24시간) 단위 테스트. */
class KiriniGrowthTest {

    private val day1 = 20_800L
    private val day2 = 20_801L

    @Test fun stageFor_threeStagesByPoints() {
        assertEquals(KiriniStage.BABY, KiriniGrowth.stageFor(0))
        assertEquals(KiriniStage.BABY, KiriniGrowth.stageFor(KiriniGrowth.POINTS_PER_STAGE - 1))
        assertEquals(KiriniStage.YOUTH, KiriniGrowth.stageFor(KiriniGrowth.POINTS_PER_STAGE))
        assertEquals(KiriniStage.YOUTH, KiriniGrowth.stageFor(KiriniGrowth.TOTAL_POINTS - 1))
        assertEquals(KiriniStage.ADULT, KiriniGrowth.stageFor(KiriniGrowth.TOTAL_POINTS))
    }

    @Test fun progressFraction_withinStage_noNumbersShown() {
        assertEquals(0f, KiriniGrowth.progressFraction(KiriniGrowthState()), 0.001f)
        assertEquals(0.5f, KiriniGrowth.progressFraction(KiriniGrowthState(growthPoints = 5)), 0.001f)
        assertEquals(0f, KiriniGrowth.progressFraction(KiriniGrowthState(growthPoints = 10)), 0.001f)
        assertEquals(0.5f, KiriniGrowth.progressFraction(KiriniGrowthState(growthPoints = 15)), 0.001f)
        assertEquals(1f, KiriniGrowth.progressFraction(KiriniGrowthState(growthPoints = 20)), 0.001f)
        // 화면 문구에는 레벨 숫자·등급명이 없고 "성장 중"만 있습니다.
        assertTrue(KiriniGrowth.homeLine(KiriniGrowthState(normalFood = 4)).startsWith("성장 중"))
        assertTrue(KiriniGrowth.homeLine(KiriniGrowthState(normalFood = 4)).contains("먹이 4개"))
        assertFalse(KiriniGrowth.homeLine(KiriniGrowthState(growthPoints = 15)).contains("레벨"))
    }

    @Test fun fullScan_givesThreeOncePerDay() {
        val (after1, r1) = KiriniGrowth.grantForScan(KiriniGrowthState(), isFullScan = true, executedSteps = 3, threats = 0, cancelled = false, todayEpochDay = day1, roll = 0.99f)
        assertTrue(r1.granted)
        assertEquals(3, r1.normalFood)
        assertEquals(0, r1.goldenFood)
        assertEquals(3, after1.normalFood)
        assertEquals(day1, after1.lastFullGrantDay)
        assertTrue(r1.message.contains("먹이 3개"))

        // 같은 날 다시 전체 검사 → 0개 (반복 파밍 방지)
        val (after2, r2) = KiriniGrowth.grantForScan(after1, isFullScan = true, executedSteps = 3, threats = 0, cancelled = false, todayEpochDay = day1, roll = 0.01f)
        assertFalse(r2.granted)
        assertEquals(0, r2.normalFood)
        assertEquals(0, r2.goldenFood)
        assertEquals(3, after2.normalFood)
        assertTrue(r2.message.contains("이미"))

        // 다음 날에는 다시 받습니다.
        val (after3, r3) = KiriniGrowth.grantForScan(after2, isFullScan = true, executedSteps = 3, threats = 0, cancelled = false, todayEpochDay = day2, roll = 0.99f)
        assertTrue(r3.granted)
        assertEquals(6, after3.normalFood)
    }

    @Test fun partialScan_givesOneOncePerDay_andFullScanCoversIt() {
        val (after1, r1) = KiriniGrowth.grantForScan(KiriniGrowthState(), isFullScan = false, executedSteps = 1, threats = 0, cancelled = false, todayEpochDay = day1, roll = 0.99f)
        assertTrue(r1.granted)
        assertEquals(1, r1.normalFood)
        assertEquals(1, after1.normalFood)

        // 같은 날 두 번째 부분 검사 → 0개
        val (_, r2) = KiriniGrowth.grantForScan(after1, isFullScan = false, executedSteps = 1, threats = 0, cancelled = false, todayEpochDay = day1, roll = 0.99f)
        assertFalse(r2.granted)

        // 부분 검사 뒤 같은 날 전체 검사 → 전체 검사 보상은 아직 안 받았으므로 3개
        val (afterFull, rFull) = KiriniGrowth.grantForScan(after1, isFullScan = true, executedSteps = 3, threats = 0, cancelled = false, todayEpochDay = day1, roll = 0.99f)
        assertTrue(rFull.granted)
        assertEquals(3, rFull.normalFood)
        assertEquals(4, afterFull.normalFood)

        // 전체 검사를 한 날에는 부분 검사 먹이를 따로 주지 않습니다.
        val (_, r3) = KiriniGrowth.grantForScan(afterFull.copy(lastPartialGrantDay = -1L), isFullScan = false, executedSteps = 1, threats = 0, cancelled = false, todayEpochDay = day1, roll = 0.99f)
        assertFalse(r3.granted)
    }

    @Test fun cancelled_orNoExecutedStep_givesNothing() {
        val (s1, r1) = KiriniGrowth.grantForScan(KiriniGrowthState(), isFullScan = true, executedSteps = 3, threats = 0, cancelled = true, todayEpochDay = day1, roll = 0.01f)
        assertFalse(r1.granted)
        assertEquals(0, s1.normalFood)
        val (_, r2) = KiriniGrowth.grantForScan(KiriniGrowthState(), isFullScan = true, executedSteps = 0, threats = 0, cancelled = false, todayEpochDay = day1, roll = 0.01f)
        assertFalse(r2.granted)
        assertEquals("", r2.message)
    }

    @Test fun gacha_goldenOnlyWhenClean_andWithinTenPercentBand() {
        // 확률 경계: 0.10 미만이면 황금 먹이, 이상이면 없음
        val (withGolden, g) = KiriniGrowth.grantForScan(KiriniGrowthState(), isFullScan = true, executedSteps = 3, threats = 0, cancelled = false, todayEpochDay = day1, roll = 0.0999f)
        assertTrue(g.granted)
        assertEquals(1, g.goldenFood)
        assertEquals(1, withGolden.goldenFood)
        assertTrue(g.message.contains("큰 먹이"))
        assertTrue(g.message.endsWith("도착했습니다.") || g.message.contains("도착했습니다."))

        val (_, noGolden) = KiriniGrowth.grantForScan(KiriniGrowthState(), isFullScan = true, executedSteps = 3, threats = 0, cancelled = false, todayEpochDay = day1, roll = 0.10f)
        assertEquals(0, noGolden.goldenFood)

        // 위협이 있으면 깨끗하지 않아 가챠를 굴리지 않습니다.
        val (_, dirty) = KiriniGrowth.grantForScan(KiriniGrowthState(), isFullScan = true, executedSteps = 3, threats = 1, cancelled = false, todayEpochDay = day1, roll = 0.0f)
        assertTrue(dirty.granted)
        assertEquals(0, dirty.goldenFood)
        assertTrue(KiriniGrowth.GOLDEN_CHANCE in 0.05f..0.10f)
    }

    @Test fun gacha_rateIsAboutTenPercent_overManyRolls() {
        var golden = 0
        val n = 20000
        val rnd = java.util.Random(42)
        var state = KiriniGrowthState()
        for (i in 0 until n) {
            val (next, r) = KiriniGrowth.grantForScan(
                state, isFullScan = true, executedSteps = 3, threats = 0, cancelled = false,
                todayEpochDay = day1 + i, roll = rnd.nextFloat()
            )
            if (r.goldenFood > 0) golden++
            state = next
        }
        val rate = golden.toDouble() / n
        assertTrue("황금 먹이 확률은 약 10%여야 합니다: $rate", rate in 0.085..0.115)
    }

    @Test fun feed_normalAddsOneCell_goldenAddsFiveCells() {
        val s = KiriniGrowthState(normalFood = 2, goldenFood = 1)
        val n1 = KiriniGrowth.feed(s, golden = false)
        assertTrue(n1.fed)
        assertEquals(1, n1.state.normalFood)
        assertEquals(1, n1.state.growthPoints)
        assertEquals(KiriniStage.BABY, n1.state.stage)
        assertFalse(n1.stageUp)

        val g1 = KiriniGrowth.feed(s, golden = true)
        assertTrue(g1.fed)
        assertEquals(0, g1.state.goldenFood)
        assertEquals(KiriniGrowth.GOLDEN_FOOD_POINTS, g1.state.growthPoints)
        assertTrue(g1.message.contains("황금"))
        // 황금 먹이 = 보통 먹이 4~5개만큼
        assertTrue(KiriniGrowth.GOLDEN_FOOD_POINTS in 4..5)
    }

    @Test fun feed_stageUpAtThreshold_andMaxedAtAdult() {
        val almost = KiriniGrowthState(normalFood = 5, growthPoints = 9)
        val up = KiriniGrowth.feed(almost, golden = false)
        assertTrue(up.stageUp)
        assertEquals(KiriniStage.YOUTH, up.state.stage)
        assertEquals(10, up.state.growthPoints)
        assertTrue(up.message.contains("한 단계"))

        // 황금 먹이로 청년기 → 어른 단계까지 한 번에
        val youth = KiriniGrowthState(goldenFood = 1, growthPoints = 15)
        val adult = KiriniGrowth.feed(youth, golden = true)
        assertTrue(adult.stageUp)
        assertEquals(KiriniStage.ADULT, adult.state.stage)
        assertEquals(KiriniGrowth.TOTAL_POINTS, adult.state.growthPoints)
        assertTrue(adult.maxed)

        // 다 자란 뒤에는 더 이상 포인트가 오르지 않습니다.
        val maxedState = KiriniGrowthState(normalFood = 3, growthPoints = KiriniGrowth.TOTAL_POINTS, stage = KiriniStage.ADULT)
        val after = KiriniGrowth.feed(maxedState, golden = false)
        assertTrue(after.fed)
        assertTrue(after.maxed)
        assertFalse(after.stageUp)
        assertEquals(KiriniGrowth.TOTAL_POINTS, after.state.growthPoints)
        assertEquals(2, after.state.normalFood)
    }

    @Test fun feed_withoutFood_doesNothing() {
        val out = KiriniGrowth.feed(KiriniGrowthState(), golden = false)
        assertFalse(out.fed)
        assertTrue(out.message.contains("먹이가 없습니다"))
        val outG = KiriniGrowth.feed(KiriniGrowthState(normalFood = 5), golden = true)
        assertFalse(outG.fed)
        assertEquals(5, outG.state.normalFood)
    }

    @Test fun watchGrant_24HoursOnce_thenResetsWhenDisabled() {
        val t0 = 1_000_000_000_000L
        // 감시를 켜면 타이머가 시작됩니다.
        val start = KiriniGrowth.tickWatch(KiriniGrowthState(), enabled = true, nowMillis = t0)
        assertFalse(start.granted)
        assertEquals(t0, start.state.watchAnchorAt)

        // 23시간 뒤에는 아직 지급하지 않습니다.
        val before = KiriniGrowth.tickWatch(start.state, enabled = true, nowMillis = t0 + 23 * 3600_000L)
        assertFalse(before.granted)
        assertEquals(0, before.state.normalFood)

        // 24시간을 채우면 먹이 1개.
        val after = KiriniGrowth.tickWatch(start.state, enabled = true, nowMillis = t0 + 24 * 3600_000L)
        assertTrue(after.granted)
        assertEquals(1, after.state.normalFood)
        assertEquals(t0 + 24 * 3600_000L, after.state.watchAnchorAt)

        // 바로 다시 불러도 중복 지급하지 않습니다.
        val again = KiriniGrowth.tickWatch(after.state, enabled = true, nowMillis = t0 + 24 * 3600_000L + 1000L)
        assertFalse(again.granted)
        assertEquals(1, again.state.normalFood)

        // 감시를 끄면 타이머가 0으로 초기화됩니다(다음에 켜면 처음부터 24시간).
        val off = KiriniGrowth.tickWatch(after.state, enabled = false, nowMillis = t0 + 25 * 3600_000L)
        assertEquals(0L, off.state.watchAnchorAt)
        assertFalse(off.granted)
    }

    @Test fun safeDays_countsFirstDayAsOne() {
        val zone = ZoneId.of("Asia/Seoul")
        val first = ZonedDateTime.of(2026, 12, 26, 10, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertEquals(0, KiriniGrowth.safeDays(0L, first))
        assertEquals(1, KiriniGrowth.safeDays(first, first + 3600_000L))
        assertEquals(2, KiriniGrowth.safeDays(first, first + 24 * 3600_000L))
        assertEquals(4, KiriniGrowth.safeDays(first, first + 3 * 24 * 3600_000L + 3600_000L))
    }

    @Test fun reassureLines_arePolite() {
        assertTrue(KiriniGrowth.REASSURE_LINES.isNotEmpty())
        for (line in KiriniGrowth.REASSURE_LINES) {
            assertTrue("안심 문구는 입니다 체여야 합니다: $line", line.endsWith("니다.") || line.endsWith("습니다."))
            assertFalse("공포 문구 금지: $line", line.contains("위험"))
        }
        assertNotEquals(KiriniGrowth.reassureLine(0), KiriniGrowth.reassureLine(1))
    }
}
