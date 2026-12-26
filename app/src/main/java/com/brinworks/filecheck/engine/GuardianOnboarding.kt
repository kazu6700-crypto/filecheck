package com.brinworks.filecheck.engine

/**
 * V6.6 권한 온보딩의 행 5개(알림 · 문자 읽기 · 알림 접근 · 사용 정보 접근 · 모든 파일 액세스).
 * `runtime`은 런타임 권한 대화상자로 요청하는 권한인지 여부입니다.
 * 알림 접근(NotificationListenerService) · 사용 정보 접근(PACKAGE_USAGE_STATS) ·
 * 모든 파일 액세스(MANAGE_EXTERNAL_STORAGE)는 시스템 설정 화면에서만 켤 수 있습니다.
 * (Android 10 이하에서는 모든 파일 액세스 대신 READ_EXTERNAL_STORAGE 런타임 권한을 씁니다.)
 */
enum class OnboardingPermission(
    val key: String,
    val androidPermission: String?,
    val runtime: Boolean
) {
    POST_NOTIFICATIONS("notifications", "android.permission.POST_NOTIFICATIONS", true),
    READ_SMS("read_sms", "android.permission.READ_SMS", true),
    NOTIFICATION_LISTENER("notification_listener", null, false),
    USAGE_ACCESS("usage_access", "android.permission.PACKAGE_USAGE_STATS", false),
    ALL_FILES_ACCESS("all_files", "android.permission.MANAGE_EXTERNAL_STORAGE", false)
}

/**
 * V6.5 권한 상태 머신.
 *
 * - GRANTED: 허용됨
 * - REQUESTABLE: 아직 묻지 않았거나 1차 거부(다시 요청 가능)
 * - PERMANENT: 두 번째 거부로 시스템에서 막힘(앱 설정으로 안내)
 * - RESTRICTED: 설정 화면에 다녀왔는데도 여전히 미허용(‘제한된 설정’ 안내 + 앱 정보 열기)
 */
enum class PermState { GRANTED, REQUESTABLE, PERMANENT, RESTRICTED }

/** 온보딩 행 한 줄. 긴 설명은 `detail`로 옮겨 ⓘ 버튼을 눌렀을 때만 보여 줍니다. */
data class PermissionRow(
    val permission: OnboardingPermission,
    val title: String,
    val desc: String,
    val detail: String
)

/**
 * V6.5 권한 온보딩 문구 · 상태 판별입니다(모두 ~입니다/~습니다 체).
 *
 * 런타임 권한(알림 · 문자 읽기)은 `asked`(요청 전 SharedPreferences 저장)와
 * `shouldShowRequestPermissionRationale`을 조합해 요청 전/1차 거부(REQUESTABLE)와
 * 2차 거부(영구 차단, PERMANENT)를 구분합니다. 설정 화면에 다녀왔는데도 여전히
 * 미허용이면 RESTRICTED로 보고 ‘제한된 설정’ 안내와 「앱 정보 열기」 버튼을 보여 줍니다.
 */
object GuardianOnboarding {

    const val TITLE_FIRST = "권한 안내"
    const val TITLE_SETTINGS = "권한 설정"
    const val LOCATION_FIRST = "처음 시작 › 권한 설정"
    const val LOCATION_SETTINGS = "설정 › 권한 설정"

    const val HEADER = "기본 보호를 준비합니다"
    const val HEADER_NOTE = "허용하지 않으셔도 기본 검사는 바로 사용하실 수 있습니다."
    const val GROUP = "감시 · 정리 기능"
    const val FOOTER = "권한 없이 동작합니다: 어플 검사 · 폴더 정리 · 주기 백그라운드 검사"

    /** V6.8: 각 권한 행에 ‘왜 필요한지’ 한 줄을 기본으로 보여 줍니다(ⓘ 안에만 숨기지 않음). */
    const val WHY_LEAD = "브린가드를 설치하고 검사를 하려면 아래 권한이 필요합니다. 각 권한이 왜 필요한지 먼저 알려 드립니다."

    const val BADGE_GRANTED = "✓ 허용됨"
    const val BADGE_ALLOW = "허용"
    const val BADGE_SETTINGS = "설정 열기"
    const val ALLOW = "허용"

    const val DENIED_NOTE = "시스템에서 차단되었습니다. 앱 설정에서 허용하실 수 있습니다."
    const val RESTRICTED_NOTE = "제한된 설정으로 막혀 있으면 앱 정보 오른쪽 위 ⋮ → '제한된 설정 허용'을 먼저 누르신 뒤 허용해 주세요."
    const val RESTRICTED_ONELINE = "오른쪽 위 ⋮ → '제한된 설정 허용'을 먼저 누르신 뒤 허용해 주세요."
    const val SMS_NO_SEND = "문자를 보내지는 않으며, 최근 문자에서 링크만 확인합니다."
    const val ALL_FILES_TITLE = "모든 파일 액세스"
    const val ALL_FILES_DETAIL = "저장공간 전체에서 임시·오래된·중복 파일과 설치 파일을 찾습니다. 삭제는 고른 항목만 확인 후 진행합니다."
    const val ALL_FILES_SAFETY_NOTE = "Android 11 이상의 보호 영역(Android/data, Android/obb)과 시스템·숨김 중요 파일은 건드리지 않습니다."

    const val START = "시작하기"
    const val SKIP = "나중에 설정하기"
    const val CLOSE = "닫기"
    const val SKIP_NOTE = "나중에 설정에서 다시 허용하실 수 있습니다."

    val rows: List<PermissionRow> = listOf(
        PermissionRow(
            permission = OnboardingPermission.POST_NOTIFICATIONS,
            title = "알림",
            desc = "실시간 검사 결과와 위험 알림을 띄우기 위해 필요합니다.",
            detail = "실시간 감시가 켜져 있는 동안 알림창에 상태를 표시하고, 새로 설치된 어플이나 문자 링크에서 확인할 항목이 있을 때 알려 드립니다."
        ),
        PermissionRow(
            permission = OnboardingPermission.READ_SMS,
            title = "문자 읽기",
            desc = "스미싱·보이스피싱 문자 링크를 검사하기 위해 필요합니다.",
            detail = "최근 문자에서 링크를 뽑으려면 문자 읽기 권한이 필요합니다. 문자 내용은 저장하거나 외부로 보내지 않으며, 링크의 호스트와 경로만 확인합니다. $SMS_NO_SEND"
        ),
        PermissionRow(
            permission = OnboardingPermission.NOTIFICATION_LISTENER,
            title = "알림 접근",
            desc = "위험한 문자 알림이 뜨는 순간 가리고 경고하기 위해 필요합니다.",
            detail = "문자로 온 링크를 알림에서 자동으로 확인하려면 알림 접근을 허용하시면 됩니다. 문자 내용은 저장하거나 외부로 보내지 않습니다. 이 항목을 허용하셔도 문자 감시 스위치는 홈에서 직접 켜시게 됩니다. 문자 감시를 켜고 「피싱 알림 자동 가리기」가 켜져 있으면 위험한 문자 알림을 가리고 경고합니다. 안드로이드 정책상 문자 원본은 삭제하지 않습니다."
        ),
        PermissionRow(
            permission = OnboardingPermission.USAGE_ACCESS,
            title = "사용 정보 접근",
            desc = "오래 안 쓴 앱을 찾아 정리하기 위해 필요합니다.",
            detail = "90일 넘게 사용하지 않은 어플을 찾아 드립니다(시스템 앱 · 설치 14일 미만 제외, 사용 기록이 없는 어플은 설치 이후 쓰지 않은 것으로 봅니다). 사용 기록은 이 기기 밖으로 나가지 않습니다."
        ),
        PermissionRow(
            permission = OnboardingPermission.ALL_FILES_ACCESS,
            title = ALL_FILES_TITLE,
            desc = "저장공간 전체에서 임시·중복·설치 파일을 한 번에 찾기 위해 필요합니다.",
            detail = "$ALL_FILES_DETAIL $ALL_FILES_SAFETY_NOTE"
        )
    )

    fun row(permission: OnboardingPermission): PermissionRow =
        rows.first { it.permission == permission }

    /**
     * 런타임 권한(알림 · 문자 읽기)의 상태를 판별합니다.
     * 설정 화면에 다녀왔는데도 여전히 미허용이면(settingsOpened) RESTRICTED입니다.
     */
    fun runtimeState(
        granted: Boolean,
        asked: Boolean,
        showRationale: Boolean,
        settingsOpened: Boolean
    ): PermState = when {
        granted -> PermState.GRANTED
        settingsOpened -> PermState.RESTRICTED
        asked && !showRationale -> PermState.PERMANENT
        else -> PermState.REQUESTABLE
    }

    /** 시스템 설정 화면에서만 켜는 접근(알림 접근 · 사용 정보 접근)의 상태를 판별합니다. */
    fun settingsOnlyState(granted: Boolean, settingsOpened: Boolean): PermState = when {
        granted -> PermState.GRANTED
        settingsOpened -> PermState.RESTRICTED
        else -> PermState.REQUESTABLE
    }

    fun stateFor(
        permission: OnboardingPermission,
        granted: Boolean,
        asked: Boolean,
        showRationale: Boolean,
        settingsOpened: Boolean
    ): PermState =
        if (permission.runtime) runtimeState(granted, asked, showRationale, settingsOpened)
        else settingsOnlyState(granted, settingsOpened)

    /** 오른쪽 배지 문구: ✓ 허용됨(초록) · 허용 · 설정 열기(앰버). */
    fun badgeLabel(state: PermState): String = when (state) {
        PermState.GRANTED -> BADGE_GRANTED
        PermState.REQUESTABLE -> BADGE_ALLOW
        PermState.PERMANENT, PermState.RESTRICTED -> BADGE_SETTINGS
    }

    /** 행 아래 보조 안내(필요할 때만). */
    fun stateNote(state: PermState): String? = when (state) {
        PermState.PERMANENT -> DENIED_NOTE
        PermState.RESTRICTED -> RESTRICTED_NOTE
        else -> null
    }

    /** RESTRICTED에서 함께 보여 주는 「앱 정보 열기」 버튼을 띄울지. */
    fun showsAppInfoButton(state: PermState): Boolean = state == PermState.RESTRICTED

    /** 행 탭이 실제로 동작하는지(허용된 행은 비활성 느낌). */
    fun isActionable(state: PermState): Boolean = state != PermState.GRANTED

    /** 접근성용 설명: 예) “문자 읽기 권한 허용”. */
    fun badgeContentDescription(title: String, state: PermState): String =
        "$title 권한 ${when (state) {
            PermState.GRANTED -> "허용됨"
            PermState.REQUESTABLE -> "허용"
            PermState.PERMANENT, PermState.RESTRICTED -> "설정에서 허용"
        }}"
}
