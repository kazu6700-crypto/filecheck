package com.brinworks.filecheck.engine

/**
 * V6.3 — 가디언 키리니 키우기(성장·먹이·가챠) 규칙입니다. 서버 없이 기기 안에서만 계산합니다.
 *
 * 원칙:
 * - 레벨 숫자·등급명은 화면에 표시하지 않습니다. 화면 문구는 "성장 중" 하나와 숫자 없는 성장 막대뿐입니다.
 * - 유료 상자·과금·확률 표는 없습니다. 가챠 결과는 문구와 반짝 연출로만 보여 줍니다.
 * - 먹이 지급은 하루 1회씩으로 제한해 반복 파밍(같은 날 같은 검사를 되풀이해 먹이를 무한히 얻는 것)을 막습니다.
 *   · 전체 검사 완료: 보통 먹이 3개 — 하루 1회만 지급 (lastFullGrantDay 기록, 같은 날 두 번째 전체 검사는 0개)
 *   · 부분 검사 완료(어플·APK·문자 감시 등 단독 검사): 보통 먹이 1개 — 하루 1회만 지급
 *     (전체 검사를 이미 하신 날에는 전체 검사에 포함된 것으로 보고 부분 검사 먹이는 따로 지급하지 않습니다)
 *   · 실시간 감시 유지: 24시간을 채울 때마다 보통 먹이 1개 (감시를 끄면 24시간 타이머는 초기화됩니다)
 * - 가챠(황금 먹이): 위협 0으로 깨끗하게 끝난 검사에 먹이를 지급할 때, 약 10% 확률로 보통 먹이에 더해
 *   황금 먹이 1개가 나옵니다. 황금 먹이 1개는 보통 먹이 4~5개만큼(5칸) 성장 막대를 올립니다.
 */
enum class KiriniStage(val key: String) {
    BABY("baby"),
    YOUTH("youth"),
    ADULT("adult");

    companion object {
        fun fromKey(key: String?): KiriniStage =
            entries.firstOrNull { it.key == key } ?: BABY
    }
}

/** 기기에 저장하는 키리니 성장 상태. growthPoints·단계는 내부 계산용이며 화면에 숫자로 보여 주지 않습니다. */
data class KiriniGrowthState(
    val normalFood: Int = 0,
    val goldenFood: Int = 0,
    /** 누적 성장 포인트(내부 값). 화면에는 막대 길이로만 보여 줍니다. */
    val growthPoints: Int = 0,
    val stage: KiriniStage = KiriniStage.BABY,
    /** 전체 검사 먹이를 마지막으로 받은 날(epochDay). -1이면 아직 받은 적 없음. */
    val lastFullGrantDay: Long = -1L,
    /** 부분 검사 먹이를 마지막으로 받은 날(epochDay). -1이면 아직 받은 적 없음. */
    val lastPartialGrantDay: Long = -1L,
    /** 실시간 감시 24시간 타이머의 시작 시각(ms). 0이면 타이머 꺼짐. */
    val watchAnchorAt: Long = 0L
) {
    val totalFood: Int get() = normalFood + goldenFood
}

/** 검사 완료 뒤 지급 결과. 화면에는 message만 보여 줍니다. */
data class ScanReward(
    val normalFood: Int,
    val goldenFood: Int,
    val message: String,
    val granted: Boolean
)

/** 실시간 감시 24시간 유지 보상 결과. */
data class WatchGrant(
    val state: KiriniGrowthState,
    val granted: Boolean,
    val message: String
)

/** 먹이 주기 결과. */
data class FeedOutcome(
    val state: KiriniGrowthState,
    val fedGolden: Boolean,
    val fed: Boolean,
    val stageUp: Boolean,
    val maxed: Boolean,
    val message: String
)

object KiriniGrowth {

    // ---- 내부 수치(화면에 숫자·확률을 노출하지 않습니다) ----
    const val NORMAL_FOOD_POINTS = 1
    const val GOLDEN_FOOD_POINTS = 5
    const val POINTS_PER_STAGE = 10
    const val TOTAL_POINTS = POINTS_PER_STAGE * 2

    /** 전체 검사 완료 보상: 보통 먹이 3개, 하루 1회(반복 파밍 방지). */
    const val FULL_SCAN_FOOD = 3
    /** 부분 검사 완료 보상: 보통 먹이 1개, 하루 1회(반복 파밍 방지). */
    const val PARTIAL_SCAN_FOOD = 1
    /** 깨끗한 검사(위협 0)에 황금 먹이가 나올 확률(약 10%). 화면에 표시하지 않습니다. */
    const val GOLDEN_CHANCE = 0.10f
    /** 실시간 감시 유지 보상 주기: 24시간마다 1개. */
    const val WATCH_GRANT_INTERVAL_MS = 24L * 60L * 60L * 1000L

    const val GROWTH_PHRASE = "성장 중"

    const val MSG_FULL_FOOD = "가디언 키리니에게 먹이 3개가 도착했습니다. 키리니를 누르시면 먹이를 주실 수 있습니다."
    const val MSG_PARTIAL_FOOD = "가디언 키리니에게 먹이 1개가 도착했습니다. 키리니를 누르시면 먹이를 주실 수 있습니다."
    const val MSG_GOLDEN_FOOD = "어! 오늘은 큰 먹이가 나왔습니다! 가디언 키리니에게 황금 먹이 1개가 함께 도착했습니다."
    const val MSG_ALREADY_TODAY = "오늘의 먹이는 이미 받으셨습니다. 내일 다시 받으실 수 있습니다."
    const val MSG_WATCH_GRANT = "실시간 감시를 24시간 이어 주셔서 가디언 키리니에게 먹이 1개가 도착했습니다."

    const val MSG_FED_NORMAL = "먹이 1개를 먹었습니다. 성장 막대가 조금 올랐습니다."
    const val MSG_FED_GOLDEN = "황금 먹이를 먹었습니다. 성장 막대가 크게 올랐습니다."
    const val MSG_STAGE_UP = "가디언 키리니가 한 단계 더 자랐습니다."
    const val MSG_MAXED = "가디언 키리니가 다 자랐습니다. 지금처럼 함께 지켜 드리겠습니다."
    const val MSG_NO_FOOD = "지금은 먹을 수 있는 먹이가 없습니다. 전체 검사로 먹이를 모아 보시면 됩니다."

    /** 탭했을 때 보여 주는 안심 한 줄 문구(입니다 체). */
    val REASSURE_LINES = listOf(
        "오늘도 제가 곁에서 지키고 있습니다.",
        "걱정하지 않으셔도 됩니다. 함께 살피고 있습니다.",
        "필요하실 때 언제든 불러 주시면 됩니다.",
        "기기가 잠잠합니다. 편안히 사용하셔도 됩니다."
    )

    fun reassureLine(index: Int): String {
        val n = REASSURE_LINES.size
        return REASSURE_LINES[((index % n) + n) % n]
    }

    fun stageFor(points: Int): KiriniStage = when {
        points >= TOTAL_POINTS -> KiriniStage.ADULT
        points >= POINTS_PER_STAGE -> KiriniStage.YOUTH
        else -> KiriniStage.BABY
    }

    /** 현재 단계 안에서의 성장 막대 비율(0..1). 다 자라면 1입니다. */
    fun progressFraction(state: KiriniGrowthState): Float {
        val pts = state.growthPoints.coerceIn(0, TOTAL_POINTS)
        return when (stageFor(pts)) {
            KiriniStage.BABY -> pts.toFloat() / POINTS_PER_STAGE
            KiriniStage.YOUTH -> (pts - POINTS_PER_STAGE).toFloat() / POINTS_PER_STAGE
            KiriniStage.ADULT -> 1f
        }
    }

    /** 홈에 작게 표시하는 한 줄: "성장 중 · 먹이 N개" (레벨 숫자·등급명 없음). */
    fun homeLine(state: KiriniGrowthState): String = "$GROWTH_PHRASE · 먹이 ${state.totalFood}개"

    /** 키리니 방에 표시하는 보유 먹이 문구. */
    fun foodLine(state: KiriniGrowthState): String =
        if (state.goldenFood > 0) "보통 먹이 ${state.normalFood}개 · 황금 먹이 ${state.goldenFood}개"
        else "보유 먹이 ${state.normalFood}개"

    /**
     * 검사 완료 보상 계산(순수 함수).
     * @param roll 0 이상 1 미만의 난수(가챠 판정용). 화면 밖에서 주입해 테스트합니다.
     */
    fun grantForScan(
        state: KiriniGrowthState,
        isFullScan: Boolean,
        executedSteps: Int,
        threats: Int,
        cancelled: Boolean,
        todayEpochDay: Long,
        roll: Float
    ): Pair<KiriniGrowthState, ScanReward> {
        if (cancelled || executedSteps <= 0) {
            return state to ScanReward(0, 0, "", false)
        }
        if (isFullScan) {
            if (state.lastFullGrantDay == todayEpochDay) {
                return state to ScanReward(0, 0, MSG_ALREADY_TODAY, false)
            }
        } else {
            if (state.lastFullGrantDay == todayEpochDay || state.lastPartialGrantDay == todayEpochDay) {
                return state to ScanReward(0, 0, MSG_ALREADY_TODAY, false)
            }
        }
        val normal = if (isFullScan) FULL_SCAN_FOOD else PARTIAL_SCAN_FOOD
        // 위협 0으로 깨끗하게 끝난 검사에만 가챠를 굴립니다. 검사마다 한 번만 굴려 재시도 파밍을 막습니다.
        val golden = if (threats <= 0 && roll >= 0f && roll < GOLDEN_CHANCE) 1 else 0
        var next = state.copy(
            normalFood = state.normalFood + normal,
            goldenFood = state.goldenFood + golden
        )
        next = if (isFullScan) {
            next.copy(lastFullGrantDay = todayEpochDay, lastPartialGrantDay = todayEpochDay)
        } else {
            next.copy(lastPartialGrantDay = todayEpochDay)
        }
        val base = if (isFullScan) MSG_FULL_FOOD else MSG_PARTIAL_FOOD
        val message = if (golden > 0) "$MSG_GOLDEN_FOOD\n$base" else base
        return next to ScanReward(normal, golden, message, true)
    }

    /**
     * 실시간 감시 24시간 유지 보상(순수 함수).
     * - 감시가 꺼지면 타이머를 초기화합니다.
     * - 감시가 처음 켜지면 지금 시각을 타이머 시작으로 저장합니다.
     * - 24시간을 채우면 보통 먹이 1개를 주고 타이머를 다시 시작합니다.
     */
    fun tickWatch(state: KiriniGrowthState, enabled: Boolean, nowMillis: Long): WatchGrant {
        if (!enabled) {
            return WatchGrant(state.copy(watchAnchorAt = 0L), false, "")
        }
        if (state.watchAnchorAt <= 0L || nowMillis < state.watchAnchorAt) {
            return WatchGrant(state.copy(watchAnchorAt = nowMillis), false, "")
        }
        if (nowMillis - state.watchAnchorAt >= WATCH_GRANT_INTERVAL_MS) {
            val next = state.copy(
                normalFood = state.normalFood + 1,
                watchAnchorAt = nowMillis
            )
            return WatchGrant(next, true, MSG_WATCH_GRANT)
        }
        return WatchGrant(state, false, "")
    }

    fun canFeed(state: KiriniGrowthState): Boolean = state.normalFood > 0 && state.growthPoints < TOTAL_POINTS
    fun canFeedGolden(state: KiriniGrowthState): Boolean = state.goldenFood > 0 && state.growthPoints < TOTAL_POINTS

    /** 먹이 1개를 먹입니다. golden=true면 황금 먹이를 먹입니다(보유 없으면 아무 일도 없음). */
    fun feed(state: KiriniGrowthState, golden: Boolean): FeedOutcome {
        val have = if (golden) state.goldenFood else state.normalFood
        if (have <= 0) {
            return FeedOutcome(state, fedGolden = false, fed = false, stageUp = false, maxed = false, message = MSG_NO_FOOD)
        }
        if (state.growthPoints >= TOTAL_POINTS) {
            val next = if (golden) state.copy(goldenFood = state.goldenFood - 1) else state.copy(normalFood = state.normalFood - 1)
            return FeedOutcome(next, fedGolden = golden, fed = true, stageUp = false, maxed = true, message = MSG_MAXED)
        }
        val before = stageFor(state.growthPoints)
        val add = if (golden) GOLDEN_FOOD_POINTS else NORMAL_FOOD_POINTS
        val pts = (state.growthPoints + add).coerceAtMost(TOTAL_POINTS)
        val after = stageFor(pts)
        val next = if (golden) {
            state.copy(goldenFood = state.goldenFood - 1, growthPoints = pts, stage = after)
        } else {
            state.copy(normalFood = state.normalFood - 1, growthPoints = pts, stage = after)
        }
        val stageUp = after.ordinal > before.ordinal
        val maxed = after == KiriniStage.ADULT && pts >= TOTAL_POINTS
        val message = when {
            stageUp && maxed -> "$MSG_STAGE_UP $MSG_MAXED"
            stageUp -> MSG_STAGE_UP
            maxed && pts == TOTAL_POINTS -> MSG_MAXED
            golden -> MSG_FED_GOLDEN
            else -> MSG_FED_NORMAL
        }
        return FeedOutcome(next, fedGolden = golden, fed = true, stageUp = stageUp, maxed = maxed, message = message)
    }

    /** 첫 검사일부터 오늘까지 "안전하게 지킨 기간"(일). 첫날은 1일로 셉니다. 검사 전이면 0. */
    fun safeDays(firstScanAtMillis: Long, nowMillis: Long): Int {
        if (firstScanAtMillis <= 0L || nowMillis <= 0L) return 0
        return ProtectionMedal.daysBetween(firstScanAtMillis, nowMillis) + 1
    }
}
