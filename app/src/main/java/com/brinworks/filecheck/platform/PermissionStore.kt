package com.brinworks.filecheck.platform

import android.content.Context
import com.brinworks.filecheck.engine.PermissionSnapshot

/** 권한 기준선을 기기 내부 SharedPreferences에만 저장한다. 외부로 보내지 않는다. */
class PermissionStore(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(): PermissionSnapshot? = PermissionSnapshot.fromJson(prefs.getString(KEY_SNAPSHOT, null))

    fun save(snapshot: PermissionSnapshot) {
        prefs.edit().putString(KEY_SNAPSHOT, snapshot.toJson()).apply()
    }

    fun hasSnapshot(): Boolean = prefs.contains(KEY_SNAPSHOT)

    companion object {
        private const val PREFS = "filecheck_permwatch"
        private const val KEY_SNAPSHOT = "snapshot"
    }
}
