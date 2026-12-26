package com.brinworks.filecheck.platform

import android.content.Context

/** 실시간 감시·문자 감시의 켜짐/꺼짐 상태(기본 꺼짐·기기 내부 저장). */
object WatchPrefs {
    private const val PREFS = "filecheck_watch"
    private const val KEY_REALTIME = "realtime_enabled"
    private const val KEY_SMS_WATCH = "sms_link_watch_enabled"
    private const val KEY_LAST_APK_URI = "last_apk_uri"
    private const val KEY_SCAN_DONE = "last_scan_done"
    private const val KEY_SCAN_AT = "last_scan_at"
    private const val KEY_SCAN_THREATS = "last_scan_threats"
    private const val KEY_SCAN_CAUTIONS = "last_scan_cautions"
    private const val KEY_PERIODIC = "periodic_scan_enabled"
    private const val KEY_PERIODIC_LAST_RUN = "periodic_last_run_at"
    private const val KEY_PHISHING_BLOCK = "phishing_notif_block_enabled"
    private const val KEY_FAMILY_ALERT_NUMBER = "family_alert_number"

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

    /** 마지막 검사 결과 요약입니다. 값이 없으면 False입니다. */
    fun scanDone(context: Context): Boolean = prefs(context).getBoolean(KEY_SCAN_DONE, false)

    fun lastScanAt(context: Context): Long = prefs(context).getLong(KEY_SCAN_AT, 0L)

    fun lastScanThreats(context: Context): Int = prefs(context).getInt(KEY_SCAN_THREATS, 0)

    fun lastScanCautions(context: Context): Int = prefs(context).getInt(KEY_SCAN_CAUTIONS, 0)

    fun setLastScan(context: Context, atMillis: Long, threats: Int, cautions: Int) {
        prefs(context).edit()
            .putBoolean(KEY_SCAN_DONE, true)
            .putLong(KEY_SCAN_AT, atMillis)
            .putInt(KEY_SCAN_THREATS, threats)
            .putInt(KEY_SCAN_CAUTIONS, cautions)
            .apply()
    }

    /** V6.3 주기 백그라운드 검사(WorkManager 하루 1회) 켜짐/꺼짐. 기본 꺼짐. */
    fun periodicScanEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_PERIODIC, false)

    fun setPeriodicScanEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PERIODIC, enabled).apply()
    }

    fun periodicLastRunAt(context: Context): Long = prefs(context).getLong(KEY_PERIODIC_LAST_RUN, 0L)

    fun setPeriodicLastRunAt(context: Context, atMillis: Long) {
        prefs(context).edit().putLong(KEY_PERIODIC_LAST_RUN, atMillis).apply()
    }

    /**
     * V6.8 ‘피싱 알림 자동 가리기’ 토글. 기본값은 켜짐(ON)입니다.
     * 알림 접근 권한이 허용되고 문자 감시가 켜져 있을 때만 실제로 문자 알림을 가립니다.
     */
    fun phishingBlockEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_PHISHING_BLOCK, true)

    fun setPhishingBlockEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_PHISHING_BLOCK, enabled).apply()
    }

    /** V6.8 가족 위험 알림 번호(선택). 비어 있으면 가족 알림 동작이 나타나지 않습니다. */
    fun familyAlertNumber(context: Context): String = prefs(context).getString(KEY_FAMILY_ALERT_NUMBER, "").orEmpty()

    fun setFamilyAlertNumber(context: Context, number: String) {
        prefs(context).edit().putString(KEY_FAMILY_ALERT_NUMBER, number.trim()).apply()
    }
}
