package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.R
import com.brinworks.filecheck.engine.ActivityEvent
import com.brinworks.filecheck.engine.GuardianCharacter
import com.brinworks.filecheck.engine.GuardianHistory
import com.brinworks.filecheck.engine.GuardianHistoryCodec
import com.brinworks.filecheck.engine.GuardianTheme
import com.brinworks.filecheck.engine.ScanTrendAggregator

/** 가디언 캐릭터 선택(기본 남자 · 차니, 기기 내부에만 저장). */
object CharacterPrefs {
    private const val PREFS = "filecheck_guardian"
    private const val KEY_CHARACTER = "character"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun character(context: Context): GuardianCharacter =
        GuardianCharacter.fromKey(prefs(context).getString(KEY_CHARACTER, null))

    fun setCharacter(context: Context, character: GuardianCharacter) {
        prefs(context).edit().putString(KEY_CHARACTER, character.key).apply()
    }
}

/** 테마 색상 선택(기본 민트, 기기 내부에만 저장). */
object ThemePrefs {
    private const val KEY_THEME = "theme"

    private fun prefs(context: Context) = context.getSharedPreferences("filecheck_guardian", Context.MODE_PRIVATE)

    fun theme(context: Context): GuardianTheme =
        GuardianTheme.fromKey(prefs(context).getString(KEY_THEME, null))

    fun setTheme(context: Context, theme: GuardianTheme) {
        prefs(context).edit().putString(KEY_THEME, theme.key).apply()
    }

    fun themeRes(context: Context): Int = themeResFor(theme(context))

    fun themeResFor(theme: GuardianTheme): Int = when (theme) {
        GuardianTheme.MINT -> R.style.Theme_FileCheck
        GuardianTheme.DARK_NAVY -> R.style.Theme_FileCheck_DarkNavy
        GuardianTheme.ORANGE -> R.style.Theme_FileCheck_Orange
        GuardianTheme.SKY_BLUE -> R.style.Theme_FileCheck_SkyBlue
    }
}

/**
 * 검사 횟수·첫 검사 시각·최근 7일 기록·오늘의 활동을 기기 안에만 저장합니다.
 * 서버로 보내지 않으며, 앱을 지우면 함께 사라집니다.
 */
object GuardianHistoryStore {
    private const val PREFS = "filecheck_guardian_history"
    private const val KEY_HISTORY = "history"
    private const val KEY_WIFI_HEADLINE = "last_wifi_headline"
    private const val KEY_WIFI_AT = "last_wifi_at"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun load(context: Context): GuardianHistory =
        GuardianHistoryCodec.decode(prefs(context).getString(KEY_HISTORY, null))

    @Synchronized
    fun save(context: Context, history: GuardianHistory) {
        prefs(context).edit().putString(KEY_HISTORY, GuardianHistoryCodec.encode(history)).apply()
    }

    @Synchronized
    fun recordScan(context: Context, atMillis: Long, threats: Int, cautions: Int, note: String) {
        val today = ScanTrendAggregator.epochDayOf(atMillis)
        save(context, load(context).recordScan(atMillis, today, threats, cautions, note))
    }

    @Synchronized
    fun addEvent(context: Context, event: ActivityEvent) {
        save(context, load(context).addEvent(event))
    }

    fun lastWifiHeadline(context: Context): String? = prefs(context).getString(KEY_WIFI_HEADLINE, null)

    fun lastWifiCheckedAt(context: Context): Long = prefs(context).getLong(KEY_WIFI_AT, 0L)

    fun setLastWifiCheck(context: Context, headline: String, atMillis: Long) {
        prefs(context).edit()
            .putString(KEY_WIFI_HEADLINE, headline)
            .putLong(KEY_WIFI_AT, atMillis)
            .apply()
    }
}
