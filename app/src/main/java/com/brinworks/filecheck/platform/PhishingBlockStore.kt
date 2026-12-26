package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.engine.PhishingBlockCodec
import com.brinworks.filecheck.engine.PhishingBlockRecord

/**
 * V6.8 피싱 문자 차단 기록 저장소(기기 안 SharedPreferences에만 저장, 서버 없음).
 * ‘로그 보기’의 「피싱 차단 기록」 카드에서 확인합니다.
 */
object PhishingBlockStore {
    private const val PREFS = "filecheck_phishing_block"
    private const val KEY_RECORDS = "records"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun load(context: Context): List<PhishingBlockRecord> =
        PhishingBlockCodec.decode(prefs(context).getString(KEY_RECORDS, null))

    @Synchronized
    fun add(context: Context, record: PhishingBlockRecord): List<PhishingBlockRecord> {
        val next = PhishingBlockCodec.add(load(context), record)
        prefs(context).edit().putString(KEY_RECORDS, PhishingBlockCodec.encode(next)).apply()
        return next
    }

    @Synchronized
    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_RECORDS).apply()
    }
}
