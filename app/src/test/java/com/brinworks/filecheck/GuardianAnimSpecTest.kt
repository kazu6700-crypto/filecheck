package com.brinworks.filecheck

import com.brinworks.filecheck.engine.GuardianAnimSpec
import com.brinworks.filecheck.engine.GuardianAnimState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class GuardianAnimSpecTest {

    private val states = GuardianAnimState.entries

    @Test fun profiles_haveDifferentPeriodsForEachMotion() {
        for (state in states) {
            val p = GuardianAnimSpec.profile(state)
            // 호흡·bob·sway·깜빡임 주기가 서로 달라야 한 리듬으로 튀지 않습니다.
            val periods = listOf(p.breathPeriod, p.bobPeriod, p.swayPeriod, p.blinkPeriod)
            assertEquals(periods.size, periods.toSet().size)
            assertTrue(p.breathPeriod > 0f)
            assertTrue(p.bobPeriod > 0f)
            assertTrue(p.swayPeriod > 0f)
            assertTrue(p.blinkPeriod > 0f)
        }
    }

    @Test fun scanning_isMoreAlertThanIdle() {
        val idle = GuardianAnimSpec.IDLE_PROFILE
        val scan = GuardianAnimSpec.SCANNING_PROFILE
        assertTrue("검사 중 호흡이 더 빨라야 합니다", scan.breathPeriod < idle.breathPeriod)
        assertTrue("검사 중 떠오름이 더 커야 합니다", scan.bobDp > idle.bobDp)
        assertTrue("검사 중 발광이 더 밝아야 합니다", scan.glowMax > idle.glowMax)
        assertTrue("검사 중에만 스캔 호가 돕니다", scan.scanArcSpeed > 0f && idle.scanArcSpeed == 0f)
    }

    @Test fun motionValues_stayInRange() {
        var t = 0f
        while (t < 30f) {
            for (state in states) {
                val breath = GuardianAnimSpec.breath(t, state)
                val bob = GuardianAnimSpec.bob(t, state)
                val sway = GuardianAnimSpec.sway(t, state)
                val blink = GuardianAnimSpec.blink(t, state)
                val glow = GuardianAnimSpec.glow(t, state)
                assertTrue(breath in -1.001f..1.001f)
                assertTrue(bob in -1.001f..1.001f)
                assertTrue(sway in -1.001f..1.001f)
                assertTrue(blink in 0f..1f)
                assertTrue(glow in 0f..1f)
                val sy = GuardianAnimSpec.scaleY(t, state)
                val sx = GuardianAnimSpec.scaleX(t, state)
                assertTrue(sy in 0.97f..1.03f)
                assertTrue(sx in 0.97f..1.03f)
                assertTrue(abs(GuardianAnimSpec.swayDegrees(t, state)) <= 1.0f)
            }
            t += 0.05f
        }
    }

    @Test fun motions_areContinuous_noVibrationSnap() {
        // 등간격 진동이라면 값이 순간적으로 튀지만, 완만한 사인 곡선은 프레임 간 차이가 작습니다.
        var prev = Triple(GuardianAnimSpec.breath(0f, GuardianAnimState.IDLE), GuardianAnimSpec.bob(0f, GuardianAnimState.IDLE), GuardianAnimSpec.sway(0f, GuardianAnimState.IDLE))
        var t = 0.016f
        while (t < 12f) {
            val cur = Triple(GuardianAnimSpec.breath(t, GuardianAnimState.IDLE), GuardianAnimSpec.bob(t, GuardianAnimState.IDLE), GuardianAnimSpec.sway(t, GuardianAnimState.IDLE))
            assertTrue(abs(cur.first - prev.first) < 0.06f)
            assertTrue(abs(cur.second - prev.second) < 0.06f)
            assertTrue(abs(cur.third - prev.third) < 0.06f)
            prev = cur
            t += 0.016f
        }
    }

    @Test fun breathAndBob_areOutOfPhase() {
        // 두 값이 같은 순간에 꼭대기·바닥이 되지 않도록 위상을 어긋나게 둡니다.
        var sameSignRatio = 0
        var samples = 0
        var t = 0f
        while (t < 20f) {
            if (GuardianAnimSpec.breath(t, GuardianAnimState.IDLE) * GuardianAnimSpec.bob(t, GuardianAnimState.IDLE) > 0f) sameSignRatio++
            samples++
            t += 0.1f
        }
        assertTrue(sameSignRatio > 0 && sameSignRatio < samples) // 같은 부호인 구간이 있지만 전체는 아닙니다.
    }

    @Test fun blink_isClosedOnlyInShortWindowAtStartOfPeriod() {
        val state = GuardianAnimState.IDLE
        val period = GuardianAnimSpec.profile(state).blinkPeriod
        assertEquals(0f, GuardianAnimSpec.blink(0f, state), 0.0001f)
        val peak = GuardianAnimSpec.blink(GuardianAnimSpec.profile(state).blinkLength / 2f, state)
        assertTrue("깜빡임 한가운데는 완전히 감겨야 합니다", peak > 0.99f)
        assertEquals(0f, GuardianAnimSpec.blink(period * 0.5f, state), 0.0001f)
        // 주기가 반복됩니다.
        assertEquals(
            GuardianAnimSpec.blink(GuardianAnimSpec.profile(state).blinkLength / 2f, state),
            GuardianAnimSpec.blink(period + GuardianAnimSpec.profile(state).blinkLength / 2f, state),
            0.0001f
        )
    }

    @Test fun blink_neverDependsOnNegativeTimeCrashing() {
        for (state in states) {
            val v = GuardianAnimSpec.blink(-0.05f, state)
            assertTrue(v in 0f..1f)
        }
    }

    @Test fun scanArcAngles_rotateOnlyWhileScanning() {
        assertEquals(0f, GuardianAnimSpec.scanArcAngle(1.3f, GuardianAnimState.IDLE, 0), 0.0001f)
        val a0 = GuardianAnimSpec.scanArcAngle(0f, GuardianAnimState.SCANNING, 0)
        val a1 = GuardianAnimSpec.scanArcAngle(1f, GuardianAnimState.SCANNING, 0)
        assertNotEquals(a0, a1)
        // 두 가닥은 반대 방향으로 돕니다.
        val b0 = GuardianAnimSpec.scanArcAngle(0f, GuardianAnimState.SCANNING, 1)
        val b1 = GuardianAnimSpec.scanArcAngle(1f, GuardianAnimState.SCANNING, 1)
        val deltaA = ((a1 - a0) % 360f + 360f) % 360f
        val deltaB = ((b1 - b0) % 360f + 360f) % 360f
        assertTrue(deltaA < 180f)
        assertTrue(deltaB > 180f)
    }

    @Test fun done_hopIsOneShotBounce() {
        assertEquals(0f, GuardianAnimSpec.doneHop(0f), 0.0001f)
        assertTrue(GuardianAnimSpec.doneHop(GuardianAnimSpec.DONE_DURATION / 2f) > 0.99f)
        assertEquals(0f, GuardianAnimSpec.doneHop(GuardianAnimSpec.DONE_DURATION), 0.0001f)
        assertEquals(0f, GuardianAnimSpec.doneHop(GuardianAnimSpec.DONE_DURATION + 2f), 0.0001f)
        assertTrue(GuardianAnimSpec.doneFinished(GuardianAnimSpec.DONE_DURATION))
        assertFalse(GuardianAnimSpec.doneFinished(0.2f))
        assertEquals(GuardianAnimSpec.doneHop(0.3f), GuardianAnimSpec.doneBurst(0.3f), 0.0001f)
        assertEquals(GuardianAnimSpec.doneHop(0.3f), GuardianAnimSpec.doneScale(0.3f), 0.0001f)
    }

    @Test fun sparkles_haveStaggeredPeriodsAndPhases() {
        val periods = (0 until GuardianAnimSpec.SPARKLE_COUNT).map { GuardianAnimSpec.sparklePeriod(it) }.toSet()
        assertTrue("반짝이 주기가 최소 2가지 이상이어야 동시에 깜빡이지 않습니다", periods.size >= 2)
        val phases = (0 until GuardianAnimSpec.SPARKLE_COUNT).map { GuardianAnimSpec.sparklePhase(it) }.toSet()
        assertEquals(GuardianAnimSpec.SPARKLE_COUNT, phases.size)
        for (i in 0 until GuardianAnimSpec.SPARKLE_COUNT) {
            val a = GuardianAnimSpec.sparkleAlpha(0.4f, i, GuardianAnimState.IDLE)
            assertTrue(a in 0f..1f)
            val r = GuardianAnimSpec.sparkleRise(0.4f, i, GuardianAnimState.IDLE)
            assertTrue(r in 0f..1f)
            assertTrue(abs(GuardianAnimSpec.sparkleDx(i)) <= 1f)
        }
    }

    @Test fun doneProfileFallsBackToIdleRhythm() {
        assertEquals(GuardianAnimSpec.IDLE_PROFILE, GuardianAnimSpec.profile(GuardianAnimState.DONE))
    }
}
