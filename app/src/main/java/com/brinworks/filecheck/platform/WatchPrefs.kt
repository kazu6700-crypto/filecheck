package com.brinworks.filecheck.platform

import android.content.Context

/** 실시간 감시·문자 링크 감시의 켜짐/꺼짐 상태(기본 꺼짐·기기 내부 저장). */
object WatchPrefs {
    private const val PREFS = "filecheck_watch"
    private const val KEY_REALTIME = "realtime_enabled"
    private const val KEY_SMS_WATCH = "sms_link_watch_enabled"
    private const val KEY_LAST_APK_URI = "last_apk_uri"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun realtimeEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_REALTIME, false)

    fun setRealtimeEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_REALTIME, enabled).apply()
    }

    fun smsWatchEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_SMS_WATCH, false)

    fun setSmsWatchEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_SMS_WATCH, enabled).apply()
    }

    fun lastApkUri(context: Context): String? = prefs(context).getString(KEY_LAST_APK_URI, null)

    fun setLastApkUri(context: Context, uri: String?) {
        prefs(context).edit().putString(KEY_LAST_APK_URI, uri).apply()
    }
}
