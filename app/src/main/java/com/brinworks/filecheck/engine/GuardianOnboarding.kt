package com.brinworks.filecheck.engine

/** 첫 실행 권한 온보딩에서 실제로 요청하는 런타임 권한. */
enum class OnboardingPermission(val key: String, val androidPermission: String) {
    POST_NOTIFICATIONS("notifications", "android.permission.POST_NOTIFICATIONS"),
    READ_SMS("read_sms", "android.permission.READ_SMS")
}

/** 온보딩 카드 한 장. permission이 null이면 설명만 하고 권한은 요청하지 않습니다. */
data class OnboardingCard(
    val title: String,
    val body: String,
    val permission: OnboardingPermission? = null,
    val actionLabel: String? = null
)

/**
 * V6.3 첫 설치·첫 실행 권한 온보딩 문구입니다(모두 ~입니다/~습니다 체).
 * 실제 앱이 선언·사용하는 권한만 다룹니다:
 * - POST_NOTIFICATIONS: 실시간 감시 상태 알림, 새 앱·문자 링크 경고 알림
 * - READ_SMS: 문자 감시 > 최근 문자 확인
 * - 저장공간: SAF 폴더 선택기로 이용자가 고른 폴더만 접근(별도 저장소 권한 없음)
 * - 알림 접근(문자 감시): 시스템 설정에서 ‘브린가드’를 허용(온보딩에서는 설명만)
 * - PACKAGE_USAGE_STATS(정리 > 미사용 앱): 필요할 때 설정에서 허용(온보딩에서는 설명만)
 */
object GuardianOnboarding {

    const val TITLE = "브린가드를 처음 시작합니다"
    const val INTRO = "가디언 키리니가 기기를 살펴보는 데 필요한 권한을 하나씩 알려 드립니다. 허용하지 않으셔도 앱은 그대로 사용하실 수 있고, 나중에 설정에서 다시 허용하실 수 있습니다."
    const val START = "시작하기"
    const val SKIP = "나중에 설정하기"
    const val SKIP_NOTE = "나중에 설정에서 다시 허용하실 수 있습니다."
    const val ALLOW = "허용하기"
    const val ALLOWED = "허용됨"
    const val NOT_ALLOWED = "아직 허용하지 않았습니다. 허용하지 않으셔도 이 화면을 넘어가실 수 있습니다."
    const val OPEN_SETTINGS = "설정에서 다시 보기"
    const val REOPEN_TITLE = "권한 안내"

    val cards: List<OnboardingCard> = listOf(
        OnboardingCard(
            title = "어플 검사 · 권한 없이 바로 됩니다",
            body = "설치된 어플의 이름·설치 경로·요청 권한·서명을 기기 안에서 확인합니다. 확인 결과는 외부로 보내지 않습니다."
        ),
        OnboardingCard(
            title = "알림",
            body = "실시간 감시가 켜져 있는 동안 알림창에 상태를 표시하고, 새로 설치된 앱이나 문자 링크에서 확인할 항목이 있을 때 알려 드립니다.",
            permission = OnboardingPermission.POST_NOTIFICATIONS,
            actionLabel = "알림 허용하기"
        ),
        OnboardingCard(
            title = "문자 감시 · 최근 문자 확인",
            body = "최근 문자에서 링크를 뽑으려면 문자 읽기 권한이 필요합니다. 문자 내용은 저장하거나 외부로 보내지 않으며, 링크의 호스트와 경로만 확인합니다. 문자로 온 링크를 자동으로 감시하려면 문자 감시를 켜실 때 알림 접근을 허용하시면 됩니다.",
            permission = OnboardingPermission.READ_SMS,
            actionLabel = "문자 허용하기"
        ),
        OnboardingCard(
            title = "정리 · 파일 접근",
            body = "정리와 파일 기능은 이용자가 직접 고른 폴더에만 접근합니다. 안드로이드 저장소 권한을 따로 요청하지 않으며, 고른 폴더 밖의 파일은 읽지 않습니다. 미사용 앱 찾기는 필요하실 때 ‘사용 정보 접근’을 설정에서 허용하시면 됩니다."
        ),
        OnboardingCard(
            title = "실시간 감시 · 백그라운드 검사",
            body = "실시간 감시를 켜시면 알림창에 ‘실시간 감시 중’이 표시되고 새 앱을 바로 확인합니다. 주기 백그라운드 검사는 충전 중이거나 배터리가 넉넉할 때 하루에 한 번 어플을 다시 확인합니다. 안드로이드 절전 정책에 따라 늦어지거나 건너뛸 수 있습니다."
        )
    )

    fun stateLine(permission: OnboardingPermission, granted: Boolean): String = when {
        granted -> when (permission) {
            OnboardingPermission.POST_NOTIFICATIONS -> "$ALLOWED · 알림창에 감시 상태와 경고를 표시합니다."
            OnboardingPermission.READ_SMS -> "$ALLOWED · 전체 검사에서 최근 문자도 함께 확인합니다."
        }
        else -> NOT_ALLOWED
    }

    /**
     * V6.4: 권한을 허용한 뒤에도 버튼이 ‘허용하기’ 그대로 남아 오해를 주지 않도록
     * 허용된 권한의 버튼 문구를 ‘알림 허용됨’ · ‘문자 허용됨’으로 바꿔 보여 줍니다(버튼은 비활성).
     */
    fun actionLabel(permission: OnboardingPermission, granted: Boolean): String {
        if (!granted) {
            return cards.firstOrNull { it.permission == permission }?.actionLabel ?: ALLOW
        }
        return when (permission) {
            OnboardingPermission.POST_NOTIFICATIONS -> "알림 $ALLOWED"
            OnboardingPermission.READ_SMS -> "문자 $ALLOWED"
        }
    }
}
