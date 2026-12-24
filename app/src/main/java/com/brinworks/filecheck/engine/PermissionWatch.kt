package com.brinworks.filecheck.engine

import org.json.JSONArray
import org.json.JSONObject

/** 한 앱의 권한 기준선. */
data class PermissionSnapshotEntry(
    val permissions: List<String>,
    val lastUpdateTime: Long = 0L
)

/**
 * 처음 관찰한 설치 앱들의 권한 기준선. 기기 내부에만 저장한다.
 * (SharedPreferences에 JSON 문자열로 보관)
 */
data class PermissionSnapshot(
    val packages: Map<String, PermissionSnapshotEntry>,
    val createdAt: Long
) {
    fun toJson(): String {
        val root = JSONObject()
        root.put("schema", SCHEMA)
        root.put("created_at", createdAt)
        val arr = JSONArray()
        for ((pkg, e) in packages) {
            val o = JSONObject()
            o.put("package", pkg)
            o.put("last_update_time", e.lastUpdateTime)
            o.put("permissions", JSONArray(e.permissions))
            arr.put(o)
        }
        root.put("packages", arr)
        return root.toString()
    }

    companion object {
        const val SCHEMA = "brinworks.permission_snapshot/1"

        /** 잘못된 JSON이면 null. */
        fun fromJson(text: String?): PermissionSnapshot? {
            if (text.isNullOrBlank()) return null
            return try {
                val root = JSONObject(text)
                if (root.optString("schema", "") != SCHEMA) return null
                val createdAt = root.optLong("created_at", 0L)
                val arr = root.optJSONArray("packages") ?: return null
                val map = HashMap<String, PermissionSnapshotEntry>()
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val pkg = o.optString("package", "").trim()
                    if (pkg.isEmpty()) continue
                    val pa = o.optJSONArray("permissions") ?: JSONArray()
                    val perms = ArrayList<String>(pa.length())
                    for (j in 0 until pa.length()) {
                        val p = pa.optString(j, "").trim()
                        if (p.isNotEmpty()) perms.add(p)
                    }
                    map[pkg] = PermissionSnapshotEntry(perms.distinct().sorted(), o.optLong("last_update_time", 0L))
                }
                PermissionSnapshot(map, createdAt)
            } catch (_: Exception) {
                null
            }
        }
    }
}

data class PermissionIncrease(
    val packageName: String,
    val label: String,
    val addedPermissions: List<String>,
    val addedLabels: List<String>,
    val sentence: String,
    val lastUpdateTime: Long,
    /** TrustGuard.detectAddedPermissions 교차 확인에서도 같은 추가 권한이 나왔는지(참고). */
    val crossChecked: Boolean = false
)

object PermissionLabels {
    private val LABELS = mapOf(
        "android.permission.CAMERA" to "카메라",
        "android.permission.RECORD_AUDIO" to "마이크",
        "android.permission.READ_CONTACTS" to "연락처",
        "android.permission.WRITE_CONTACTS" to "연락처",
        "android.permission.GET_ACCOUNTS" to "계정",
        "android.permission.READ_SMS" to "문자",
        "android.permission.RECEIVE_SMS" to "문자",
        "android.permission.SEND_SMS" to "문자",
        "android.permission.RECEIVE_MMS" to "문자",
        "android.permission.READ_CALL_LOG" to "통화 기록",
        "android.permission.WRITE_CALL_LOG" to "통화 기록",
        "android.permission.CALL_PHONE" to "전화 걸기",
        "android.permission.ANSWER_PHONE_CALLS" to "전화 받기",
        "android.permission.PROCESS_OUTGOING_CALLS" to "전화 걸기",
        "android.permission.READ_PHONE_STATE" to "기기 정보",
        "android.permission.READ_PHONE_NUMBERS" to "전화번호",
        "android.permission.ACCESS_FINE_LOCATION" to "위치",
        "android.permission.ACCESS_COARSE_LOCATION" to "위치",
        "android.permission.ACCESS_BACKGROUND_LOCATION" to "백그라운드 위치",
        "android.permission.READ_EXTERNAL_STORAGE" to "저장소",
        "android.permission.WRITE_EXTERNAL_STORAGE" to "저장소",
        "android.permission.MANAGE_EXTERNAL_STORAGE" to "모든 파일",
        "android.permission.READ_MEDIA_IMAGES" to "사진",
        "android.permission.READ_MEDIA_VIDEO" to "동영상",
        "android.permission.READ_MEDIA_AUDIO" to "음성 파일",
        "android.permission.READ_MEDIA_VISUAL_USER_SELECTED" to "사진",
        "android.permission.SYSTEM_ALERT_WINDOW" to "다른 앱 위에 표시",
        "android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION" to "화면 캡처",
        "android.permission.POST_NOTIFICATIONS" to "알림",
        "android.permission.BODY_SENSORS" to "신체 센서",
        "android.permission.BODY_SENSORS_BACKGROUND" to "신체 센서",
        "android.permission.ACTIVITY_RECOGNITION" to "활동 인식",
        "android.permission.BLUETOOTH_CONNECT" to "블루투스",
        "android.permission.BLUETOOTH_SCAN" to "블루투스",
        "android.permission.NEARBY_WIFI_DEVICES" to "근처 기기",
        "android.permission.CALENDAR" to "캘린더",
        "android.permission.READ_CALENDAR" to "캘린더",
        "android.permission.WRITE_CALENDAR" to "캘린더"
    )

    fun label(permission: String): String = LABELS[permission] ?: permission.substringAfterLast('.')

    fun labels(permissions: List<String>): List<String> =
        permissions.map { label(it) }.map { it.trim() }.filter { it.isNotEmpty() }.distinct()

    fun sentence(labels: List<String>): String =
        if (labels.isEmpty()) "이 앱은 업데이트하면서 권한이 늘었습니다."
        else "이 앱은 업데이트하면서 ${labels.joinToString("·")} 권한이 늘었습니다."
}

/**
 * 권한 스냅샷 비교. 안드로이드는 과거 권한 기록을 남기지 않으므로
 * 처음 관찰한 권한을 기준선으로 저장하고, 뒤에 늘어난 권한만 찾는다.
 */
object PermissionWatch {

    /**
     * 기준선과 현재 목록을 비교한다.
     * - 첫 관찰(previous == null): 기준선만 만들고 늘어난 앱은 없다.
     * - 앱이 새로 깔렸으면 기준선에 추가하고 늘어난 것 아님.
     * - 권한이 늘어난 앱은 기준선을 그대로 둬 다음 검사에도 계속 보여 준다.
     * - 권한이 그대로거나 줄었으면 기준선을 현재로 갱신한다.
     */
    fun compareAndUpdate(
        previous: PermissionSnapshot?,
        records: List<AppRecord>,
        nowMillis: Long
    ): Pair<List<PermissionIncrease>, PermissionSnapshot> {
        val thirdParty = records.filter { !it.isSystem }
        val current = HashMap<String, List<String>>()
        for (r in thirdParty) {
            current[r.packageName] = r.requestedPermissions.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        }
        if (previous == null) {
            val map = HashMap<String, PermissionSnapshotEntry>()
            for (r in thirdParty) {
                map[r.packageName] = PermissionSnapshotEntry(current[r.packageName] ?: emptyList(), r.lastUpdateTime)
            }
            return Pair(emptyList(), PermissionSnapshot(map, nowMillis))
        }
        val increases = ArrayList<PermissionIncrease>()
        val newMap = HashMap<String, PermissionSnapshotEntry>()
        for (r in thirdParty) {
            val cur = current[r.packageName] ?: emptyList()
            val curSet = cur.toSet()
            val prev = previous.packages[r.packageName]
            if (prev == null) {
                newMap[r.packageName] = PermissionSnapshotEntry(cur, r.lastUpdateTime)
                continue
            }
            val prevSet = prev.permissions.toSet()
            val added = cur.filter { it !in prevSet }
            if (added.isNotEmpty()) {
                val labels = PermissionLabels.labels(added)
                val crossChecked = TrustGuardBridge.crossCheckAdded(
                    packageName = r.packageName,
                    currentPermissions = curSet,
                    baselinePermissions = prevSet,
                    baselineLastUpdateTime = prev.lastUpdateTime
                ) == added
                increases.add(
                    PermissionIncrease(
                        packageName = r.packageName,
                        label = r.label,
                        addedPermissions = added,
                        addedLabels = labels,
                        sentence = PermissionLabels.sentence(labels),
                        lastUpdateTime = r.lastUpdateTime,
                        crossChecked = crossChecked
                    )
                )
                // 늘어난 사실을 계속 보여 주려고 기준선은 그대로 유지한다.
                newMap[r.packageName] = prev
            } else {
                newMap[r.packageName] = PermissionSnapshotEntry(cur, r.lastUpdateTime)
            }
        }
        return Pair(increases, PermissionSnapshot(newMap, previous.createdAt))
    }

    /** 실시간 감시에서 한 앱(업데이트)만 비교하고 기준선을 갱신한다. */
    fun checkSingle(
        previous: PermissionSnapshot,
        record: AppRecord,
        nowMillis: Long
    ): Pair<PermissionIncrease?, PermissionSnapshot> {
        if (record.isSystem) return Pair(null, previous)
        val cur = record.requestedPermissions.map { it.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
        val prev = previous.packages[record.packageName]
        if (prev == null) {
            val map = HashMap(previous.packages)
            map[record.packageName] = PermissionSnapshotEntry(cur, record.lastUpdateTime)
            return Pair(null, previous.copy(packages = map))
        }
        val prevSet = prev.permissions.toSet()
        val added = cur.filter { it !in prevSet }
        if (added.isEmpty()) {
            val map = HashMap(previous.packages)
            map[record.packageName] = PermissionSnapshotEntry(cur, record.lastUpdateTime)
            return Pair(null, previous.copy(packages = map))
        }
        val labels = PermissionLabels.labels(added)
        val crossChecked = TrustGuardBridge.crossCheckAdded(
            packageName = record.packageName,
            currentPermissions = cur.toSet(),
            baselinePermissions = prevSet,
            baselineLastUpdateTime = prev.lastUpdateTime
        ) == added
        val inc = PermissionIncrease(
            packageName = record.packageName,
            label = record.label,
            addedPermissions = added,
            addedLabels = labels,
            sentence = PermissionLabels.sentence(labels),
            lastUpdateTime = record.lastUpdateTime,
            crossChecked = crossChecked
        )
        // 늘어난 앱은 기준선을 유지한다.
        return Pair(inc, previous)
    }
}
