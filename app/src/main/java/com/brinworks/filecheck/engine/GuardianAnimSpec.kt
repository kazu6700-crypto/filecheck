package com.brinworks.filecheck.engine

import kotlin.math.PI
import kotlin.math.sin

/** V6 가디언 히어로 애니메이션의 상태입니다. */
enum class GuardianAnimState(val assetKey: String) {
    /** 대기: 잔잔한 호흡과 드문 눈 깜빡임. */
    IDLE("idle"),

    /** 검사 중: 조금 빠른 호흡·떠오름, 발광 펄스, 회전하는 스캔 호. */
    SCANNING("scan"),

    /** 완료: 한 번 반갑게 뛰었다가 대기로 돌아가는 동작. */
    DONE("done")
}

/** 상태별 애니메이션 값. 모든 움직임은 서로 다른 주기의 완만한 왕복(사인)입니다. */
data class GuardianAnimProfile(
    val breathPeriod: Float,
    val bobPeriod: Float,
    val swayPeriod: Float,
    val blinkPeriod: Float,
    val blinkLength: Float,
    val glowPeriod: Float,
    val breathScaleY: Float,
    val breathScaleX: Float,
    val bobDp: Float,
    val swayDegrees: Float,
    val glowMin: Float,
    val glowMax: Float,
    val sparkleSpeed: Float,
    val scanArcSpeed: Float
)

/**
 * 브린가드 V6 가디언 애니메이션의 순수 계산기입니다.
 *
 * V5의 "등간격으로 위아래로 흔드는" 진동식 움직임을 버리고,
 * 호흡·떠오름(bob)·좌우 기울기(sway)·눈 깜빡임을 **각각 다른 주기**의 완만한 사인 곡선으로 계산합니다.
 * 화면(GuardianHeroView)은 여기서 받은 값만 그립니다.
 *
 * - 진동(등간격 왕복·각도 스냅) 금지: 모든 곡선은 연속이며 0을 부드럽게 지나갑니다.
 * - 주기(초): 대기 호흡 3.6 / 검사 중 호흡 2.4 · 눈 깜빡임 4.4 / 3.0 …
 * - 뮤린 3D 렌더링 프레임 시퀀스가 오면 Guardian3dAssetSpec 경로로 갈아 끼우고, 이 계산기는 예비 동작으로 남습니다.
 */
object GuardianAnimSpec {

    private const val TAU = (2.0 * PI).toFloat()

    /** 대기 — 잔잔함. */
    val IDLE_PROFILE = GuardianAnimProfile(
        breathPeriod = 3.6f,
        bobPeriod = 2.9f,
        swayPeriod = 5.2f,
        blinkPeriod = 4.4f,
        blinkLength = 0.26f,
        glowPeriod = 3.2f,
        breathScaleY = 0.016f,
        breathScaleX = 0.006f,
        bobDp = 5f,
        swayDegrees = 0.7f,
        glowMin = 0.10f,
        glowMax = 0.22f,
        sparkleSpeed = 1.0f,
        scanArcSpeed = 0f
    )

    /** 검사 중 — 집중. 호흡이 빨라지고 조금 더 떠오르며, 스캔 호가 돕니다. */
    val SCANNING_PROFILE = GuardianAnimProfile(
        breathPeriod = 2.4f,
        bobPeriod = 1.9f,
        swayPeriod = 4.0f,
        blinkPeriod = 3.0f,
        blinkLength = 0.22f,
        glowPeriod = 1.3f,
        breathScaleY = 0.014f,
        breathScaleX = 0.005f,
        bobDp = 8f,
        swayDegrees = 0.5f,
        glowMin = 0.18f,
        glowMax = 0.42f,
        sparkleSpeed = 1.7f,
        scanArcSpeed = 46f
    )

    /** 완료 동작(한 번 뛰는 동작) 길이(초)와 크기. */
    const val DONE_DURATION = 1.1f
    const val DONE_HOP_DP = 16f
    const val DONE_SCALE = 0.06f

    /** 반짝이 개수. */
    const val SPARKLE_COUNT = 7

    fun profile(state: GuardianAnimState): GuardianAnimProfile = when (state) {
        GuardianAnimState.IDLE -> IDLE_PROFILE
        GuardianAnimState.SCANNING -> SCANNING_PROFILE
        // 완료 동작이 끝나면 대기 리듬으로 돌아갑니다.
        GuardianAnimState.DONE -> IDLE_PROFILE
    }

    /** 호흡 값(-1..1). 양(+)이면 들이마셔 살짝 커집니다. */
    fun breath(t: Float, state: GuardianAnimState): Float {
        val p = profile(state)
        return sin((TAU * t / p.breathPeriod).toDouble()).toFloat()
    }

    /** 떠오름 값(-1..1). 위상(0.9rad)을 호흡과 어긋나게 둡니다. */
    fun bob(t: Float, state: GuardianAnimState): Float {
        val p = profile(state)
        return sin((TAU * t / p.bobPeriod + 0.9f).toDouble()).toFloat()
    }

    /** 좌우 기울기 값(-1..1). 위상(2.1rad)을 더 어긋나게 둡니다. */
    fun sway(t: Float, state: GuardianAnimState): Float {
        val p = profile(state)
        return sin((TAU * t / p.swayPeriod + 2.1f).toDouble()).toFloat()
    }

    /** 발광 펄스(0..1). */
    fun glow(t: Float, state: GuardianAnimState): Float {
        val p = profile(state)
        val s = sin((TAU * t / p.glowPeriod).toDouble()).toFloat()
        return (0.5f + 0.5f * s).coerceIn(0f, 1f)
    }

    /**
     * 눈 깜빡임(0 = 뜸, 1 = 완전히 감음).
     * 각 주기의 시작(0초)에서 잠깐 닫혔다가 부드럽게 열리며, 나머지 구간은 0입니다.
     */
    fun blink(t: Float, state: GuardianAnimState): Float {
        val p = profile(state)
        if (p.blinkPeriod <= 0f || p.blinkLength <= 0f) return 0f
        val phase = positiveMod(t, p.blinkPeriod)
        if (phase >= p.blinkLength) return 0f
        val x = phase / p.blinkLength
        return sin((PI * x).toDouble()).toFloat().coerceIn(0f, 1f)
    }

    fun scaleY(t: Float, state: GuardianAnimState): Float {
        val p = profile(state)
        return 1f + p.breathScaleY * breath(t, state)
    }

    fun scaleX(t: Float, state: GuardianAnimState): Float {
        val p = profile(state)
        return 1f - p.breathScaleX * breath(t, state)
    }

    /** 위로(+) 떠오르는 정도(dp). */
    fun bobDp(t: Float, state: GuardianAnimState): Float {
        val p = profile(state)
        return -p.bobDp * bob(t, state)
    }

    fun swayDegrees(t: Float, state: GuardianAnimState): Float {
        val p = profile(state)
        return p.swayDegrees * sway(t, state)
    }

    fun glowAlpha(t: Float, state: GuardianAnimState): Float {
        val p = profile(state)
        val g = glow(t, state)
        return p.glowMin + (p.glowMax - p.glowMin) * g
    }

    /** 검사 중 회전하는 스캔 호의 각도(도). lane 0·1 두 가닥이 서로 반대 방향으로 돕니다. */
    fun scanArcAngle(t: Float, state: GuardianAnimState, lane: Int): Float {
        val speed = profile(state).scanArcSpeed
        if (speed <= 0f) return 0f
        val dir = if (lane % 2 == 0) 1f else -1f
        val offset = if (lane % 2 == 0) 0f else 140f
        return positiveMod(dir * speed * t + offset, 360f)
    }

    // ---------- 완료(반가운 동작 한 번) ----------

    /** 0..1 진행에서 위로 뛰는 정도(0 → 1 → 0). */
    fun doneHop(elapsed: Float): Float {
        val p = (elapsed / DONE_DURATION).coerceIn(0f, 1f)
        if (p >= 1f) return 0f
        return sin((PI * p).toDouble()).toFloat()
    }

    /** 완료 순간 살짝 커지는 정도(0..1). */
    fun doneScale(elapsed: Float): Float {
        val p = (elapsed / DONE_DURATION).coerceIn(0f, 1f)
        if (p >= 1f) return 0f
        return sin((PI * p).toDouble()).toFloat()
    }

    /** 완료 순간 반짝이가 퍼지는 정도(0..1, 끝나면 0). */
    fun doneBurst(elapsed: Float): Float {
        val p = (elapsed / DONE_DURATION).coerceIn(0f, 1f)
        if (p >= 1f) return 0f
        return sin((PI * p).toDouble()).toFloat()
    }

    fun doneFinished(elapsed: Float): Boolean = elapsed >= DONE_DURATION

    // ---------- 반짝이 ----------

    fun sparklePeriod(index: Int): Float = 2.8f + (index % 3) * 0.55f

    fun sparklePhase(index: Int): Float = positiveMod(index * 0.37f + 0.11f, 1f)

    /** 반짝이 알파(0..1). index마다 주기·위상이 달라 동시에 깜빡이지 않습니다. */
    fun sparkleAlpha(t: Float, index: Int, state: GuardianAnimState): Float {
        val speed = profile(state).sparkleSpeed
        val period = sparklePeriod(index) / speed
        val phase = positiveMod(t / period + sparklePhase(index), 1f)
        return sin((PI * phase).toDouble()).toFloat().coerceIn(0f, 1f)
    }

    /** 반짝이가 아래에서 위로 오르는 진행(0..1). */
    fun sparkleRise(t: Float, index: Int, state: GuardianAnimState): Float {
        val speed = profile(state).sparkleSpeed
        val period = sparklePeriod(index) / speed
        return positiveMod(t / period + sparklePhase(index), 1f)
    }

    /** 반짝이의 가로 위치(-1..1, 결정적). */
    fun sparkleDx(index: Int): Float {
        val seq = intArrayOf(-7, 6, -3, 8, -8, 4, 1)
        return seq[index % seq.size] / 8f
    }

    private fun positiveMod(value: Float, mod: Float): Float {
        if (mod <= 0f) return 0f
        val r = value % mod
        return if (r < 0f) r + mod else r
    }
}
