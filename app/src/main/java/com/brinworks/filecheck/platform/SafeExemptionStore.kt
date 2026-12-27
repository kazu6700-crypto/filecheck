package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.engine.ExemptionEntry
import com.brinworks.filecheck.engine.ExemptionKind
import com.brinworks.filecheck.engine.SafeExemption

/**
 * V7.0 '이 앱은 안전해요(다시 안 띄우기)' 예외 목록 저장소.
 * 기기 안 SharedPreferences에만 저장하며 서버로 보내지 않는다.
 */
object SafeExemptionStore {
    private const val PREFS = "filecheck_safe_exemptions"
    private const val KEY_ENTRIES = "entries"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    @Synchronized
    fun load(context: Context): List<ExemptionEntry> =
        SafeExemption.decode(prefs(context).getString(KEY_ENTRIES, null))

    @Synchronized
    fun add(
        context: Context,
        kind: ExemptionKind,
        key: String,
        label: String,
        atMillis: Long = System.currentTimeMillis()
    ): List<ExemptionEntry> {
        val next = SafeExemption.add(
            load(context),
            ExemptionEntry(kind = kind, key = key, label = label.ifBlank { key }, addedAtMillis = atMillis)
        )
        prefs(context).edit().putString(KEY_ENTRIES, SafeExemption.encode(next)).apply()
        return next
    }

    @Synchronized
    fun remove(context: Context, kind: ExemptionKind, key: String): List<ExemptionEntry> {
        val next = SafeExemption.remove(load(context), kind, key)
        prefs(context).edit().putString(KEY_ENTRIES, SafeExemption.encode(next)).apply()
        return next
    }

    @Synchronized
    fun clear(context: Context) {
        prefs(context).edit().remove(KEY_ENTRIES).apply()
    }

    /** 어플 패키지명 목록(주기 검사 등 건수 계산에 쓴다). */
    fun appKeys(context: Context): Set<String> =
        load(context).filter { it.kind == ExemptionKind.APP }.map { it.key }.toSet()
}
