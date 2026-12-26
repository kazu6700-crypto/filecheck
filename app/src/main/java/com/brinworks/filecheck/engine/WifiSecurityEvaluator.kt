package com.brinworks.filecheck.engine

/** 기기가 어느 망에 붙어 있는지 구분합니다. */
enum class WifiTransport { WIFI, CELLULAR, OFFLINE, OTHER }

/** Wi-Fi 암호화 방식. 확인하지 못하면 UNKNOWN입니다. */
enum class WifiCipher(val label: String) {
    WPA3("WPA3"),
    WPA2("WPA2"),
    WPA("WPA"),
    WEP("WEP"),
    OPEN("개방형"),
    UNKNOWN("확인 불가")
}

/** 점검 결과 등급. */
enum class WifiSecurityLevel { PROTECTED, CAUTION, UNKNOWN }

/** 기기에서 읽은 Wi-Fi 상태 원본(가공 전). */
data class WifiSnapshot(
    val transport: WifiTransport,
    val rawSsid: String? = null,
    val cipher: WifiCipher = WifiCipher.UNKNOWN,
    val validated: Boolean = false
)

/** 화면에 그대로 쓸 수 있는 점검 결과. */
data class WifiAssessment(
    val level: WifiSecurityLevel,
    val headline: String,
    val shortLabel: String,
    val detail: String,
    val networkName: String,
    val cipher: WifiCipher,
    val isWifi: Boolean
) {
    val needsCaution: Boolean get() = level == WifiSecurityLevel.CAUTION
}

/**
 * 기기 안에서 읽은 Wi-Fi 연결 정보만으로 암호화 상태를 평가합니다.
 * VPN 서버나 외부 조회는 쓰지 않으며, VPN 보호를 제공한다고 안내하지 않습니다.
 * 확인하지 못한 값은 단정하지 않고 "연결 확인 불가"로 표시합니다.
 */
object WifiSecurityEvaluator {

    const val UNKNOWN_SSID = "<unknown ssid>"

    /**
     * android.net.wifi.WifiInfo.SECURITY_TYPE_* 값(API 31+)과 같은 숫자입니다.
     * 순수 JVM 테스트에서도 쓸 수 있도록 상수로 옮겨 두었습니다.
     */
    const val SECURITY_TYPE_UNKNOWN = -1
    const val SECURITY_TYPE_OPEN = 0
    const val SECURITY_TYPE_WEP = 1
    const val SECURITY_TYPE_PSK = 2
    const val SECURITY_TYPE_EAP = 3
    const val SECURITY_TYPE_SAE = 4
    const val SECURITY_TYPE_EAP_WPA3_ENTERPRISE_192_BIT = 5
    const val SECURITY_TYPE_OWE = 6
    const val SECURITY_TYPE_WAPI_PSK = 7
    const val SECURITY_TYPE_WAPI_CERT = 8
    const val SECURITY_TYPE_EAP_WPA3_ENTERPRISE = 9
    const val SECURITY_TYPE_OSEN = 10
    const val SECURITY_TYPE_PASSPOINT_R1_R2 = 11
    const val SECURITY_TYPE_PASSPOINT_R3 = 12
    const val SECURITY_TYPE_DPP = 13

    /** SSID를 읽지 못했을 때(위치 권한 없음 등) 쓰는 대체 이름입니다. V6.4부터 홈 알약은 이 이름에 ‘Wi-Fi · ’ 접두를 붙이지 않습니다. */
    const val FALLBACK_WIFI_NAME = "Wi-Fi 연결됨"
    private const val UNKNOWN_CIPHER_LABEL = "연결 확인 불가"

    /** WifiInfo.currentSecurityType(정수)을 암호화 방식으로 바꿉니다. */
    fun cipherFromSecurityType(type: Int?): WifiCipher = when (type) {
        SECURITY_TYPE_OPEN -> WifiCipher.OPEN
        SECURITY_TYPE_WEP -> WifiCipher.WEP
        SECURITY_TYPE_PSK -> WifiCipher.WPA2
        SECURITY_TYPE_SAE,
        SECURITY_TYPE_OWE,
        SECURITY_TYPE_DPP -> WifiCipher.WPA3
        SECURITY_TYPE_EAP,
        SECURITY_TYPE_EAP_WPA3_ENTERPRISE,
        SECURITY_TYPE_EAP_WPA3_ENTERPRISE_192_BIT,
        SECURITY_TYPE_WAPI_PSK,
        SECURITY_TYPE_WAPI_CERT,
        SECURITY_TYPE_PASSPOINT_R1_R2,
        SECURITY_TYPE_PASSPOINT_R3 -> WifiCipher.WPA2
        else -> WifiCipher.UNKNOWN
    }

    /**
     * 스캔 결과의 capabilities 문자열(예: "[WPA3-SAE-CCMP][WPA2-PSK-CCMP][ESS]")을 해석합니다.
     * 위치 권한이 이미 허용되어 스캔 결과를 읽을 수 있을 때만 보조로 씁니다.
     */
    fun cipherFromCapabilities(capabilities: String?): WifiCipher {
        val cap = capabilities?.uppercase().orEmpty().trim()
        if (cap.isEmpty()) return WifiCipher.UNKNOWN
        return when {
            cap.contains("WPA3") || cap.contains("SAE") || cap.contains("OWE") -> WifiCipher.WPA3
            cap.contains("WPA2") || cap.contains("RSN") -> WifiCipher.WPA2
            cap.contains("WPA") -> WifiCipher.WPA
            cap.contains("WEP") -> WifiCipher.WEP
            cap.contains("ESS") || cap.contains("IBSS") -> WifiCipher.OPEN
            else -> WifiCipher.UNKNOWN
        }
    }

    /** SSID가 실제 이름인지 확인합니다. 숨김·미확인 값은 null입니다. */
    fun displaySsid(rawSsid: String?): String? {
        val s = rawSsid?.trim()?.trim('"')?.trim()
        if (s.isNullOrEmpty()) return null
        if (s.equals(UNKNOWN_SSID, ignoreCase = true)) return null
        if (s == "0x" || s == "02:00:00:00:00:00") return null
        if (s.contains("unknown", ignoreCase = true)) return null
        return s
    }

    fun assess(snapshot: WifiSnapshot): WifiAssessment {
        return when (snapshot.transport) {
            WifiTransport.OFFLINE -> WifiAssessment(
                level = WifiSecurityLevel.UNKNOWN,
                headline = "오프라인",
                shortLabel = "오프라인",
                detail = "네트워크에 연결되어 있지 않습니다. 연결된 뒤 다시 점검하시면 됩니다.",
                networkName = "오프라인",
                cipher = WifiCipher.UNKNOWN,
                isWifi = false
            )

            WifiTransport.CELLULAR -> WifiAssessment(
                level = WifiSecurityLevel.UNKNOWN,
                headline = "모바일 데이터",
                shortLabel = "모바일 데이터 · 점검 대상 아님",
                detail = "이동통신망에 연결되어 있어 Wi-Fi 암호화 점검 대상이 아닙니다.",
                networkName = "모바일 데이터",
                cipher = WifiCipher.UNKNOWN,
                isWifi = false
            )

            WifiTransport.OTHER -> WifiAssessment(
                level = WifiSecurityLevel.UNKNOWN,
                headline = UNKNOWN_CIPHER_LABEL,
                shortLabel = UNKNOWN_CIPHER_LABEL,
                detail = "연결된 네트워크 종류를 확인하지 못했습니다. 기기 설정에서 직접 확인하시면 됩니다.",
                networkName = "네트워크 확인 불가",
                cipher = WifiCipher.UNKNOWN,
                isWifi = false
            )

            WifiTransport.WIFI -> assessWifi(snapshot)
        }
    }

    private fun assessWifi(snapshot: WifiSnapshot): WifiAssessment {
        val name = displaySsid(snapshot.rawSsid) ?: FALLBACK_WIFI_NAME
        return when (snapshot.cipher) {
            WifiCipher.WPA3 -> WifiAssessment(
                level = WifiSecurityLevel.PROTECTED,
                headline = "WPA3 보안",
                shortLabel = "WPA3 보안",
                detail = "연결된 Wi-Fi가 WPA3로 암호화되어 있습니다. 이 기기에서 직접 확인한 결과입니다.",
                networkName = name,
                cipher = WifiCipher.WPA3,
                isWifi = true
            )

            WifiCipher.WPA2 -> WifiAssessment(
                level = WifiSecurityLevel.PROTECTED,
                headline = "WPA2/WPA3 보안",
                shortLabel = "WPA2/WPA3 보안",
                detail = "연결된 Wi-Fi가 WPA2 이상으로 암호화되어 있습니다. 이 기기에서 직접 확인한 결과입니다.",
                networkName = name,
                cipher = WifiCipher.WPA2,
                isWifi = true
            )

            WifiCipher.WPA -> WifiAssessment(
                level = WifiSecurityLevel.PROTECTED,
                headline = "WPA 보안",
                shortLabel = "WPA 보안",
                detail = "연결된 Wi-Fi가 WPA로 암호화되어 있습니다. 가능하면 WPA2 이상인지 확인하시면 좋습니다.",
                networkName = name,
                cipher = WifiCipher.WPA,
                isWifi = true
            )

            WifiCipher.OPEN -> WifiAssessment(
                level = WifiSecurityLevel.CAUTION,
                headline = "개방형 Wi-Fi 주의",
                shortLabel = "개방형 Wi-Fi 주의",
                detail = "암호화되지 않은 Wi-Fi입니다. 공공 Wi-Fi에서는 결제나 로그인을 삼가시면 됩니다.",
                networkName = name,
                cipher = WifiCipher.OPEN,
                isWifi = true
            )

            WifiCipher.WEP -> WifiAssessment(
                level = WifiSecurityLevel.CAUTION,
                headline = "WEP 보안 주의",
                shortLabel = "WEP 보안 주의",
                detail = "오래된 WEP 방식은 안전하지 않습니다. 가능하면 다른 Wi-Fi를 사용하시면 됩니다.",
                networkName = name,
                cipher = WifiCipher.WEP,
                isWifi = true
            )

            WifiCipher.UNKNOWN -> WifiAssessment(
                level = WifiSecurityLevel.UNKNOWN,
                headline = UNKNOWN_CIPHER_LABEL,
                shortLabel = UNKNOWN_CIPHER_LABEL,
                detail = "Wi-Fi 암호화 방식을 확인하지 못했습니다. 기기 설정에서 직접 확인하시면 됩니다.",
                networkName = name,
                cipher = WifiCipher.UNKNOWN,
                isWifi = true
            )
        }
    }
}
