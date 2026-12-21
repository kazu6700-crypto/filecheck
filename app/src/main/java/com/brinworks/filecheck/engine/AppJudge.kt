package com.brinworks.filecheck.engine

data class AppRecord(
    val packageName: String,
    val label: String,
    val versionName: String?,
    val isSystem: Boolean,
    val installer: String?,
    val firstInstallTime: Long,
    val lastUpdateTime: Long,
    val requestedPermissions: List<String>,
    val accessibilityDeclared: Boolean,
    val accessibilityEnabled: Boolean,
    val overlayGranted: Boolean,
    val signerSha256: String?
)

data class AppEvidence(val code: String, val text: String)

data class AppFinding(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val installerLabel: String,
    val firstInstallTime: Long,
    val evidence: List<AppEvidence>,
    val flagged: Boolean,
    val skipReason: String? = null,
    val requestedPermissions: List<String> = emptyList(),
    val hasSignature: Boolean = false,
    /** AI 추정 주의 한 줄 이유. null이면 AI 주의 없음. */
    val aiCaution: String? = null
)

data class VoicePhishingSummary(
    val accessibilityEnabled: Int,
    val screenCapture: Int,
    val recentSideload: Int,
    val sensitiveCombo: Int,
    val flaggedApps: Int
)

data class AppReport(
    val totalCount: Int,
    val thirdPartyCount: Int,
    val systemSkippedCount: Int,
    val judgedCount: Int,
    val flaggedCount: Int,
    val findings: List<AppFinding>,
    val vp: VoicePhishingSummary
)

/**
 * PackageManager로 얻은 설치 앱 정보만으로 판정 근거를 만든다.
 * 앱 내부 파일이나 APK 바이트는 읽지 않는다.
 */
object AppJudge {
    const val RECENT_DAYS = 30L
    private const val DAY_MS = 24L * 60 * 60 * 1000

    const val KIND_ACCESSIBILITY_ENABLED = "ACCESSIBILITY_ENABLED"
    const val KIND_ACCESSIBILITY_DECLARED = "ACCESSIBILITY_DECLARED"
    const val KIND_OVERLAY = "OVERLAY"
    const val KIND_SCREEN_CAPTURE = "SCREEN_CAPTURE"
    const val KIND_SENSITIVE_SMS = "SENSITIVE_SMS"
    const val KIND_SENSITIVE_CALL = "SENSITIVE_CALL"
    const val KIND_SENSITIVE_AUDIO = "SENSITIVE_AUDIO"
    const val KIND_COMBO_ACCESSIBILITY = "COMBO_ACCESSIBILITY"
    const val KIND_COMBO_SMS_CALL = "COMBO_SMS_CALL"
    const val KIND_SIDELOAD = "SIDELOAD"
    const val KIND_SIDELOAD_RECENT = "SIDELOAD_RECENT"

    private val KNOWN_STORES = mapOf(
        "com.android.vending" to "Google Play",
        "com.sec.android.app.samsungapps" to "Galaxy Store",
        "com.amazon.venezia" to "Amazon Appstore",
        "com.huawei.appmarket" to "HUAWEI AppGallery",
        "com.xiaomi.market" to "Xiaomi GetApps",
        "com.oneplus.appstore" to "OnePlus Store"
    )

    private val PACKAGE_INSTALLERS = setOf(
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.shell"
    )

    private val SMS_PERMS = setOf(
        "android.permission.READ_SMS",
        "android.permission.RECEIVE_SMS",
        "android.permission.SEND_SMS"
    )

    private val CALL_PERMS = setOf(
        "android.permission.READ_CALL_LOG",
        "android.permission.WRITE_CALL_LOG",
        "android.permission.CALL_PHONE",
        "android.permission.ANSWER_PHONE_CALLS",
        "android.permission.PROCESS_OUTGOING_CALLS"
    )

    private val FLAG_CODES = setOf(
        KIND_ACCESSIBILITY_ENABLED,
        KIND_OVERLAY,
        KIND_SCREEN_CAPTURE,
        KIND_COMBO_ACCESSIBILITY,
        KIND_COMBO_SMS_CALL,
        KIND_SIDELOAD,
        KIND_SIDELOAD_RECENT
    )

    fun sourceLabel(installer: String?): String {
        val ins = installer?.trim().orEmpty()
        return when {
            ins.isEmpty() -> "출처 정보 없음(직접 설치)"
            KNOWN_STORES.containsKey(ins) -> KNOWN_STORES.getValue(ins)
            PACKAGE_INSTALLERS.contains(ins) -> "알 수 없는 출처(패키지 설치 관리자)"
            else -> "확인되지 않은 설치자($ins)"
        }
    }

    fun isSideload(installer: String?): Boolean {
        val ins = installer?.trim().orEmpty()
        if (ins.isEmpty()) return true
        if (PACKAGE_INSTALLERS.contains(ins)) return true
        return !KNOWN_STORES.containsKey(ins)
    }

    fun judge(r: AppRecord, nowMillis: Long): AppFinding {
        val source = sourceLabel(r.installer)
        if (r.isSystem) {
            return AppFinding(
                packageName = r.packageName, label = r.label, isSystem = true,
                installerLabel = source, firstInstallTime = r.firstInstallTime,
                evidence = emptyList(), flagged = false, skipReason = "시스템 앱 제외",
                requestedPermissions = emptyList(), hasSignature = r.signerSha256 != null
            )
        }

        val perms = r.requestedPermissions.toSet()
        val sms = perms.any { it in SMS_PERMS }
        val call = perms.any { it in CALL_PERMS }
        val audio = perms.contains("android.permission.RECORD_AUDIO")
        val capture = perms.contains("android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION")
        val overlay = r.overlayGranted
        val sideload = isSideload(r.installer)
        val age = nowMillis - r.firstInstallTime
        val recent = r.firstInstallTime > 0 && age in 0..(RECENT_DAYS * DAY_MS)

        val ev = mutableListOf<AppEvidence>()
        if (r.accessibilityEnabled) {
            ev.add(AppEvidence(KIND_ACCESSIBILITY_ENABLED, "접근성 서비스가 켜져 있음(화면 내용 읽기·동작 제어 가능)"))
        } else if (r.accessibilityDeclared) {
            ev.add(AppEvidence(KIND_ACCESSIBILITY_DECLARED, "접근성 서비스 선언(현재 꺼짐)"))
        }
        if (overlay) ev.add(AppEvidence(KIND_OVERLAY, "다른 앱 위에 표시 권한 보유"))
        if (capture) ev.add(AppEvidence(KIND_SCREEN_CAPTURE, "화면 캡처(MediaProjection) 권한 선언"))
        if (sms) {
            val names = perms.filter { it in SMS_PERMS }.sorted().joinToString(", ") { it.substringAfterLast('.') }
            ev.add(AppEvidence(KIND_SENSITIVE_SMS, "문자 권한 보유: $names"))
        }
        if (call) {
            val names = perms.filter { it in CALL_PERMS }.sorted().joinToString(", ") { it.substringAfterLast('.') }
            ev.add(AppEvidence(KIND_SENSITIVE_CALL, "통화·통화 기록 권한 보유: $names"))
        }
        if (audio) ev.add(AppEvidence(KIND_SENSITIVE_AUDIO, "마이크 녹음 권한 보유: RECORD_AUDIO"))
        if ((r.accessibilityEnabled || overlay) && (sms || call || capture || audio)) {
            val parts = listOfNotNull(
                if (r.accessibilityEnabled) "접근성 사용 중" else null,
                if (overlay) "다른 앱 위에 표시" else null,
                if (capture) "화면 캡처" else null,
                if (sms) "문자 접근" else null,
                if (call) "통화 접근" else null,
                if (audio) "마이크 녹음" else null
            ).joinToString(" + ")
            ev.add(AppEvidence(KIND_COMBO_ACCESSIBILITY, "민감 권한 조합: $parts"))
        }
        if (sms && call) ev.add(AppEvidence(KIND_COMBO_SMS_CALL, "문자·통화 권한을 함께 보유"))
        if (sideload) {
            ev.add(AppEvidence(KIND_SIDELOAD, "알 수 없는 출처에서 설치됨 — $source"))
            if (recent) ev.add(AppEvidence(KIND_SIDELOAD_RECENT, "최근 ${RECENT_DAYS}일 내 설치(${formatDate(r.firstInstallTime)})"))
        }

        val flagged = ev.any { it.code in FLAG_CODES }
        return AppFinding(
            packageName = r.packageName, label = r.label, isSystem = false,
            installerLabel = source, firstInstallTime = r.firstInstallTime,
            evidence = ev, flagged = flagged,
            requestedPermissions = r.requestedPermissions.distinct().sorted(),
            hasSignature = r.signerSha256 != null
        )
    }

    fun assess(records: List<AppRecord>, nowMillis: Long): AppReport {
        val all = records.map { judge(it, nowMillis) }
        val third = all.filter { !it.isSystem }
        val sorted = third.sortedWith(
            compareBy<AppFinding> { !it.flagged }
                .thenByDescending { f -> f.evidence.count { it.code in FLAG_CODES } }
                .thenBy { it.label.lowercase() }
        )
        val flagged = third.count { it.flagged }
        val vp = VoicePhishingSummary(
            accessibilityEnabled = third.count { f -> f.evidence.any { it.code == KIND_ACCESSIBILITY_ENABLED } },
            screenCapture = third.count { f -> f.evidence.any { it.code == KIND_SCREEN_CAPTURE } },
            recentSideload = third.count { f -> f.evidence.any { it.code == KIND_SIDELOAD_RECENT } },
            sensitiveCombo = third.count { f -> f.evidence.any { it.code == KIND_COMBO_ACCESSIBILITY || it.code == KIND_COMBO_SMS_CALL } },
            flaggedApps = flagged
        )
        return AppReport(
            totalCount = records.size,
            thirdPartyCount = third.size,
            systemSkippedCount = all.count { it.isSystem },
            judgedCount = third.size,
            flaggedCount = flagged,
            findings = sorted,
            vp = vp
        )
    }
}
