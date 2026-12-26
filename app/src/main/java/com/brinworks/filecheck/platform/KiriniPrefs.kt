package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.engine.KiriniGrowthState
import com.brinworks.filecheck.engine.KiriniStage

/**
 * 가디언 키리니 키우기 상태(먹이·성장 포인트·단계·지급일·감시 타이머)를 기기 안에만 저장합니다.
 * 서버는 쓰지 않으며 앱을 지우면 함께 사라집니다(유지비 0원 원칙).
 */
object KiriniPrefs {
    private const val PREFS = "filecheck_kirini"
    private const val KEY_NORMAL = "normal_food"
    private const val KEY_GOLDEN = "golden_food"
    private const val KEY_POINTS = "growth_points"
    private const val KEY_STAGE = "stage"
    private const val KEY_LAST_FULL_DAY = "last_full_grant_day"
    private const val KEY_LAST_PARTIAL_DAY = "last_partial_grant_day"
    private const val KEY_WATCH_ANCHOR = "watch_anchor_at"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun load(context: Context): KiriniGrowthState {
        val p = prefs(context)
        return KiriniGrowthState(
            normalFood = p.getInt(KEY_NORMAL, 0).coerceAtLeast(0),
            goldenFood = p.getInt(KEY_GOLDEN, 0).coerceAtLeast(0),
            growthPoints = p.getInt(KEY_POINTS, 0).coerceAtLeast(0),
            stage = KiriniStage.fromKey(p.getString(KEY_STAGE, null)),
            lastFullGrantDay = p.getLong(KEY_LAST_FULL_DAY, -1L),
            lastPartialGrantDay = p.getLong(KEY_LAST_PARTIAL_DAY, -1L),
            watchAnchorAt = p.getLong(KEY_WATCH_ANCHOR, 0L)
        )
    }

    @Synchronized
    fun save(context: Context, state: KiriniGrowthState) {
        prefs(context).edit()
            .putInt(KEY_NORMAL, state.normalFood.coerceAtLeast(0))
            .putInt(KEY_GOLDEN, state.goldenFood.coerceAtLeast(0))
            .putInt(KEY_POINTS, state.growthPoints.coerceAtLeast(0))
            .putString(KEY_STAGE, state.stage.key)
            .putLong(KEY_LAST_FULL_DAY, state.lastFullGrantDay)
            .putLong(KEY_LAST_PARTIAL_DAY, state.lastPartialGrantDay)
            .putLong(KEY_WATCH_ANCHOR, state.watchAnchorAt)
            .apply()
    }
}

/** 첫 실행 권한 온보딩을 마쳤는지(또는 ‘나중에 설정하기’를 누르셨는지) 기록합니다. */
object OnboardingPrefs {
    private const val PREFS = "filecheck_onboarding"
    private const val KEY_DONE = "done"
    private const val KEY_LAST_RESULT_JSON = "last_result_json"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun isDone(context: Context): Boolean = prefs(context).getBoolean(KEY_DONE, false)

    fun setDone(context: Context, done: Boolean) {
        prefs(context).edit().putBoolean(KEY_DONE, done).apply()
    }

    /** ‘로그 보기 → 마지막 검사’에 다시 보여 줄 마지막 결과 요약(JSON). */
    fun lastResultJson(context: Context): String? = prefs(context).getString(KEY_LAST_RESULT_JSON, null)

    fun setLastResultJson(context: Context, json: String?) {
        prefs(context).edit().putString(KEY_LAST_RESULT_JSON, json).apply()
    }
}
