package com.brinworks.filecheck.engine

/** 홈 상단 상태 알약과 말풍선의 기준 상태입니다. */
enum class ProtectionState { PROTECTED, CAUTION, NEEDS_SCAN }

/** 홈 화면 가디언 영역을 그리는 데 필요한 실제 상태 값입니다. */
data class GuardianHomeState(
    val scanned: Boolean,
    val threats: Int,
    val cautions: Int,
    val wifi: WifiAssessment,
    val smsAlert: Boolean = false
)

/** 화면에 그대로 표시하는 문구 묶음(모두 ~입니다/~습니다 체). */
data class GuardianHomeCopy(
    val state: ProtectionState,
    val pillTitle: String,
    val pillWifiLine: String,
    val speech: String,
    val heroBadge: String
)

/**
 * 가디언 키리니(브린가드 공식 마스코트)의 말투를 한 곳에서 만듭니다.
 * 실제 상태(마지막 검사 결과·Wi-Fi 점검 결과·문자 경고)만 반영하고,
 * 하지 않은 점검을 했다고 말하지 않습니다.
 */
object GuardianMessages {

    /** 가디언을 부르는 이름입니다. V6.2부터 가디언 키리니 하나로 단순화했습니다. */
    const val GUARDIAN_NAME = "가디언 키리니"

    const val HEAL_SCANNING = "가디언 키리니가 기기를 꼼꼼히 살피고 치료하는 중입니다."
    const val HEAL_FOUND = "의심 항목을 발견했습니다. 바로 정리하실 수 있습니다."
    const val HEAL_FINISHING = "기기 치료를 마무리하는 중입니다."
    const val HEAL_CLEAN = "위험 요소 없이 깨끗하게 보호 중입니다."
    const val HEAL_CANCELLING = "점검을 멈추고 있습니다."

    fun stateOf(scanned: Boolean, threats: Int, cautions: Int, wifi: WifiAssessment): ProtectionState = when {
        !scanned -> ProtectionState.NEEDS_SCAN
        threats > 0 || cautions > 0 || wifi.needsCaution -> ProtectionState.CAUTION
        else -> ProtectionState.PROTECTED
    }

    fun pillTitle(state: ProtectionState): String = when (state) {
        ProtectionState.PROTECTED -> "보호 중입니다"
        ProtectionState.CAUTION -> "주의가 필요합니다"
        ProtectionState.NEEDS_SCAN -> "검사가 필요합니다"
    }

    /**
     * 상단 알약 아래 줄: 실제 Wi-Fi 이름 또는 연결 상태.
     * V6.4: SSID를 읽지 못해 대체 이름(WifiSecurityEvaluator.FALLBACK_WIFI_NAME = “Wi-Fi 연결됨”)을 쓰는
     * 경우에는 ‘Wi-Fi · ’ 접두를 또 붙이지 않아 “Wi-Fi · Wi-Fi 연결됨” 처럼 중복되지 않게 합니다.
     */
    fun pillWifiLine(wifi: WifiAssessment): String {
        if (!wifi.isWifi) return wifi.networkName
        val fallback = wifi.networkName == WifiSecurityEvaluator.FALLBACK_WIFI_NAME
        return if (fallback) wifi.networkName else "Wi-Fi · ${wifi.networkName}"
    }

    fun heroBadge(state: ProtectionState): String = when (state) {
        ProtectionState.PROTECTED -> "가디언 키리니 보호 중"
        ProtectionState.CAUTION -> "확인 필요"
        ProtectionState.NEEDS_SCAN -> "검사 대기 중"
    }

    fun homeCopy(state: GuardianHomeState, lastScanLabel: String): GuardianHomeCopy {
        val protection = stateOf(state.scanned, state.threats, state.cautions, state.wifi)
        val speech = when {
            state.smsAlert ->
                "의심스러운 문자 링크가 감지되었습니다. 열기 전에 꼭 확인하시면 됩니다."
            !state.scanned ->
                "안녕하세요, 가디언 키리니입니다. 아직 기기를 검사하지 않았습니다. 가운데 ‘전체 검사’ 버튼 하나로 한 번에 살펴보시면 됩니다."
            state.threats > 0 ->
                "위협 ${state.threats}건이 발견되었습니다. 어떤 항목인지 ‘로그 보기’의 ‘마지막 검사’에서 확인하실 수 있습니다."
            state.cautions > 0 ->
                "주의가 필요한 항목이 ${state.cautions}건 있습니다. 어떤 항목인지 ‘로그 보기’의 ‘마지막 검사’에서 확인하실 수 있습니다."
            state.wifi.needsCaution ->
                "연결된 Wi-Fi가 암호화되어 있지 않습니다. 공공 Wi-Fi에서는 결제나 로그인을 삼가시면 됩니다."
            else ->
                "가디언 키리니가 기기를 깨끗하게 보호하고 있습니다. 마지막 검사는 ${lastScanLabel}입니다."
        }
        return GuardianHomeCopy(
            state = protection,
            pillTitle = pillTitle(protection),
            pillWifiLine = pillWifiLine(state.wifi),
            speech = speech,
            heroBadge = heroBadge(protection)
        )
    }

    /** 홈 아래 작게 보여 주는 마지막 검사 시각과 안전하게 지킨 기간 한 줄. */
    fun homeMeta(lastScanLabel: String, safeDays: Int): String =
        if (lastScanLabel == "-" || safeDays <= 0) "아직 검사 기록이 없습니다. 전체 검사로 가디언 키리니와 함께 시작해 보시면 됩니다."
        else "마지막 검사 ${lastScanLabel} · 안전하게 지킨 기간 ${safeDays}일"

    /** 검사 중 치료 문구: 의심 항목을 찾았는지에 따라 달라집니다. */
    fun healingLine(foundSomething: Boolean, finishing: Boolean = false, cancelled: Boolean = false): String = when {
        cancelled -> HEAL_CANCELLING
        finishing -> HEAL_FINISHING
        foundSomething -> HEAL_FOUND
        else -> HEAL_SCANNING
    }
}
