package com.brinworks.filecheck.engine

/**
 * BRINGUARD V4 미사용 앱 목록·제거 인텐트 헬퍼.
 *
 * 목록 판정과 인텐트 데이터(IntentSpec)만 제공합니다. 실제
 * Intent 생성·실행은 통합 쪽에서 하며, 강제 삭제는 하지
 * 않습니다. 제거와 캐시 정리는 시스템 설정 화면으로 넘겨
 * 사용자가 직접 확인하고 진행합니다. AccessibilityService로
 * 캐시를 강제 삭제하는 방식은 사용하지 않습니다.
 */

/** 앱 한 건의 사용 정보입니다. UsageStats 조회는 통합 쪽 담당입니다. */
data class AppUsageEntry(
    val packageName: String,
    val label: String,
    val lastUsedAtMillis: Long,
    val installedAtMillis: Long,
    val sizeBytes: Long = 0L,
    val isSystemApp: Boolean = false
)

data class UnusedAppItem(
    val app: AppUsageEntry,
    val unusedDays: Long,
    val sentence: String
)

/**
 * 인텐트 데이터입니다. 통합 쪽에서 android.content.Intent로
 * 변환합니다. action과 dataUri는 Android 표준 값입니다.
 */
data class IntentSpec(
    val action: String,
    val dataUri: String,
    val sentence: String
)

object UnusedAppHelper {

    /**
     * 미사용 앱을 찾습니다.
     * @param unusedThresholdMillis 미사용 기준입니다. 기본 90일입니다.
     * @param installGraceMillis 설치 직후 유예 기간입니다. 기본 14일입니다.
     * 시스템 앱과 유예 기간 안의 앱은 제외합니다.
     */
    fun findUnused(
        apps: List<AppUsageEntry>,
        nowMillis: Long,
        unusedThresholdMillis: Long = 90L * 24 * 60 * 60 * 1000,
        installGraceMillis: Long = 14L * 24 * 60 * 60 * 1000
    ): List<UnusedAppItem> =
        apps.filter { app ->
            !app.isSystemApp &&
                nowMillis - app.installedAtMillis >= installGraceMillis &&
                nowMillis - app.lastUsedAtMillis >= unusedThresholdMillis
        }.map { app ->
            val days = (nowMillis - app.lastUsedAtMillis) / (24L * 60 * 60 * 1000)
            UnusedAppItem(
                app = app,
                unusedDays = days,
                sentence = "${app.label}은(는) ${days}일 동안 사용하지 않은 앱입니다."
            )
        }.sortedByDescending { it.unusedDays }

    /**
     * 제거 인텐트 데이터입니다. 시스템 제거 확인 화면이 열리며,
     * 최종 결정은 사용자가 합니다.
     */
    fun uninstallIntent(packageName: String): IntentSpec = IntentSpec(
        action = "android.intent.action.DELETE",
        dataUri = "package:$packageName",
        sentence = "시스템 제거 확인 화면을 여는 인텐트입니다."
    )

    /**
     * 앱 정보 설정 인텐트 데이터입니다. 캐시 정리는 이 화면에서
     * 사용자가 직접 진행합니다.
     */
    fun appSettingsIntent(packageName: String): IntentSpec = IntentSpec(
        action = "android.settings.APPLICATION_DETAILS_SETTINGS",
        dataUri = "package:$packageName",
        sentence = "앱 정보 설정 화면을 여는 인텐트입니다. " +
            "캐시 정리는 이 화면에서 직접 하실 수 있습니다."
    )
}
