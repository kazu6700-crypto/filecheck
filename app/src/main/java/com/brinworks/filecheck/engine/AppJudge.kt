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
    val signerSha256: String?,
    /** API 30+ getInstallSourceInfo 결과. null이면 legacy installer로 판단한다. */
    val installSource: InstallSourceInfo? = null,
    /** 설치된 APK 파일 경로(해시 대조용, 표시·내보내기에는 쓰지 않는다). */
    val sourceDir: String? = null,
    val apkSha256: String? = null,
    val apkSizeBytes: Long? = null,
    val hashChecked: Boolean = false,
    val hashMatch: Boolean = false
)

data class AppEvidence(val code: String, val text: String)

data class AppFinding(
    val packageName: String,
    val label: String,
    val isSystem: Boolean,
    val installerLabel: String,
    val firstInstallTime: Long,
    val evidence: List<AppEvidence>,
    /**
     * 주의 신호가 있는지(접근성 서비스 사용 중 등). "위험" 단정은 아니다.
     * 확인된 위협은 [confirmedThreat]로 따로 표시한다(알려진 악성코드 해시 일치만).
     */
    val flagged: Boolean,
    val skipReason: String? = null,
    val requestedPermissions: List<String> = emptyList(),
    val hasSignature: Boolean = false,
    /** AI 추정 주의 한 줄 이유. null이면 AI 주의 없음. */
    val aiCaution: String? = null,
    /** AI 주의 출처: 온디바이스 모델이면 [AppJudge.BASIS_ON_DEVICE], 온라인 AI는 빈 문자열. */
    val aiCautionBasis: String = "",
    /** 온디바이스 APK 모델이 뽑은 근거 문장(최대 3개). */
    val aiCautionReasons: List<String> = emptyList(),
    val lastUpdateTime: Long = 0L,
    val installPathLabel: String = "",
    val installPathKind: String = "",
    val installPathSentence: String = "",
    val installPathDetail: String? = null,
    val reasonSentence: String = "",
    /** 알려진 악성코드 목록의 해시와 일치(확인된 위협). 앱 스캔에서는 APK 해시 일치만. */
    val confirmedThreat: Boolean = false,
    /** 신뢰 게시자(삼성·구글·카카오·네이버 등) 또는 브린웍스 자사 브랜드. */
    val trustedPublisher: String? = null,
    val trustedBrand: String? = null,
    /** 접근성 사용 중 + 문자·통화 권한(진짜 보이스피싱 패턴) — 주의 목록 맨 위로. */
    val strongCombo: Boolean = false
) {
    /** 결과 목록 분류: 확인된 위협 > 주의 > 참고 > 일반 */
    val category: ResultCategory
        get() = when {
            confirmedThreat -> ResultCategory.THREAT
            flagged || aiCaution != null -> ResultCategory.CAUTION
            evidence.isNotEmpty() || trustedBrand != null || installPathKind == InstallSourceResolver.KIND_UNAVAILABLE -> ResultCategory.INFO
            else -> ResultCategory.NORMAL
        }
}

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
 * 앱 내부 파일이나 APK 바이트는 읽지 않는다(해시 대조는 AppInventory가 별도로 계산).
 *
 * 판정 원칙:
 * - 확인된 위협은 알려진 악성코드 목록의 해시와 일치하는 경우뿐이다.
 * - 권한 보유·오버레이·화면 캡처·스토어 밖 설치·민감 권한 조합은 "근거(참고)"로만 보여 준다.
 * - "주의"는 접근성 서비스가 켜져 있는 경우(특히 문자·통화 권한 조합)만이다.
 * - V8.0: 온디바이스 APK 권한 모델(`OnDeviceApkModel`)이 기본 임계값 이상이면 '주의(AI 보조 판정 · 오프라인 추정)'를
 *   보조 신호로 보태고 근거 Top 3를 보여 준다(오탐 방지: 시스템 앱·자사 서명·신뢰 게시자·해시 일치·신뢰 설치자 앱 면제).
 * - 삼성·구글·카카오·네이버 등 신뢰 게시자와 브린웍스 자사 서명 앱은 주의에서 제외한다.
 */
object AppJudge {
    const val RECENT_DAYS = 30L
    private const val DAY_MS = 24L * 60 * 60 * 1000

    /** V8.0 온디바이스 AI 보조 판정의 출처 표기. */
    const val BASIS_ON_DEVICE = "AI 보조 판정(오프라인)"
    const val KIND_AI_ON_DEVICE = "AI_ON_DEVICE"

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
    const val KIND_TRUSTED_PUBLISHER = "TRUSTED_PUBLISHER"
    const val KIND_TRUSTED_BRAND = "TRUSTED_BRAND"
    const val KIND_TRUST_GUARD = TrustGuardBridge.KIND_TRUST_GUARD

    /** 주의 신호로 보는 코드. 권한 보유·사이드로드·조합은 여기 들어가지 않는다. */
    private val CAUTION_CODES = setOf(KIND_ACCESSIBILITY_ENABLED)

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

    /** 신뢰 게시자 패키지 접두어. */
    private val TRUSTED_PUBLISHERS = listOf(
        "com.sec." to "삼성",
        "com.samsung." to "삼성",
        "com.google." to "Google",
        "com.android." to "Android",
        "com.kakao." to "카카오",
        "com.nhn." to "네이버",
        "com.naver." to "네이버",
        "com.brinworks." to "브린웍스",
        "com.lintrio." to "브린웍스",
        "com.microsoft." to "Microsoft"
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

    /** 신뢰 게시자 이름(삼성·Google·카카오·네이버 등). 아니면 null. */
    fun trustedPublisherOf(pkg: String?): String? {
        val p = pkg?.trim().orEmpty()
        if (p.isEmpty()) return null
        for ((prefix, name) in TRUSTED_PUBLISHERS) {
            if (p.startsWith(prefix)) return name
        }
        return null
    }

    fun sourceLabel(installer: String?): String {
        val ins = installer?.trim().orEmpty()
        return when {
            ins.isEmpty() -> "출처 정보 없음(직접 설치)"
            KNOWN_STORES.containsKey(ins) -> KNOWN_STORES.getValue(ins)
            PACKAGE_INSTALLERS.contains(ins) -> "알 수 없는 출처(패키지 설치 관리자)"
            trustedPublisherOf(ins) != null -> "${trustedPublisherOf(ins)} 앱이 설치함(신뢰 게시자)"
            else -> "확인되지 않은 설치자($ins)"
        }
    }

    fun isSideload(installer: String?): Boolean {
        val ins = installer?.trim().orEmpty()
        if (ins.isEmpty()) return true
        if (KNOWN_STORES.containsKey(ins)) return false
        if (PACKAGE_INSTALLERS.contains(ins)) return true
        if (trustedPublisherOf(ins) != null) return false
        return true
    }

    private fun installPathFor(r: AppRecord): InstallPath =
        r.installSource?.let { InstallSourceResolver.resolve(it) } ?: InstallSourceResolver.resolveLegacy(r.installer)

    fun judge(r: AppRecord, nowMillis: Long, apkModel: OnDeviceApkModel? = null): AppFinding {
        val source = sourceLabel(r.installer)
        val path = installPathFor(r)
        val ownBrand = TrustedSigners.ownBrandName(r.signerSha256)
        val insTrim = r.installer?.trim().orEmpty()
        val installerPublisher = trustedPublisherOf(r.installer)
        val installerPublisherValid = if (PACKAGE_INSTALLERS.contains(insTrim)) null else installerPublisher
        val fromKnownStore = KNOWN_STORES.containsKey(insTrim)
        // 신뢰 게시자 패키지라도 스토어 또는 신뢰 게시자 앱이 설치한 경우에만 신뢰한다.
        // (임의의 사이드로드 앱이 com.google.* 같은 이름을 흉내 내는 것을 막기 위함)
        val pkgPublisher = if (fromKnownStore || installerPublisherValid != null) trustedPublisherOf(r.packageName) else null

        if (r.isSystem) {
            return AppFinding(
                packageName = r.packageName, label = r.label, isSystem = true,
                installerLabel = source, firstInstallTime = r.firstInstallTime,
                evidence = emptyList(), flagged = false, skipReason = "시스템 앱 제외",
                requestedPermissions = emptyList(), hasSignature = r.signerSha256 != null,
                lastUpdateTime = r.lastUpdateTime,
                installPathLabel = path.label, installPathKind = path.kind,
                installPathSentence = path.sentence, installPathDetail = path.sourcePackage,
                confirmedThreat = false, trustedPublisher = pkgPublisher ?: installerPublisher,
                trustedBrand = ownBrand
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
        val strongCombo = r.accessibilityEnabled && (sms || call)

        val ev = mutableListOf<AppEvidence>()
        if (r.accessibilityEnabled) {
            ev.add(AppEvidence(KIND_ACCESSIBILITY_ENABLED, "접근성 서비스가 켜져 있음(화면 내용 읽기·동작 제어 가능)"))
        } else if (r.accessibilityDeclared) {
            ev.add(AppEvidence(KIND_ACCESSIBILITY_DECLARED, "접근성 서비스 선언(현재 꺼짐)"))
        }
        if (overlay) ev.add(AppEvidence(KIND_OVERLAY, "다른 앱 위에 표시 권한 보유(참고)"))
        if (capture) ev.add(AppEvidence(KIND_SCREEN_CAPTURE, "화면 캡처(MediaProjection) 권한 선언(참고)"))
        if (sms) {
            val names = perms.filter { it in SMS_PERMS }.sorted().joinToString(", ") { it.substringAfterLast('.') }
            ev.add(AppEvidence(KIND_SENSITIVE_SMS, "문자 권한 보유: $names(참고)"))
        }
        if (call) {
            val names = perms.filter { it in CALL_PERMS }.sorted().joinToString(", ") { it.substringAfterLast('.') }
            ev.add(AppEvidence(KIND_SENSITIVE_CALL, "통화·통화 기록 권한 보유: $names(참고)"))
        }
        if (audio) ev.add(AppEvidence(KIND_SENSITIVE_AUDIO, "마이크 녹음 권한 보유: RECORD_AUDIO(참고)"))
        if ((r.accessibilityEnabled || overlay) && (sms || call || capture || audio)) {
            val parts = listOfNotNull(
                if (r.accessibilityEnabled) "접근성 사용 중" else null,
                if (overlay) "다른 앱 위에 표시" else null,
                if (capture) "화면 캡처" else null,
                if (sms) "문자 접근" else null,
                if (call) "통화 접근" else null,
                if (audio) "마이크 녹음" else null
            ).joinToString(" + ")
            ev.add(AppEvidence(KIND_COMBO_ACCESSIBILITY, "민감 권한 조합: $parts(참고)"))
        }
        if (sms && call) ev.add(AppEvidence(KIND_COMBO_SMS_CALL, "문자·통화 권한을 함께 보유(참고)"))

        if (ownBrand != null) {
            ev.add(AppEvidence(KIND_TRUSTED_BRAND, "브린웍스 자사 서명을 확인했습니다(${ownBrand})"))
        }
        // TrustGuard(뮤린 모듈) 교차 확인 — 자사 서명 목록에만 쓴다. 참고 근거일 뿐 flagged·confirmedThreat는 바꾸지 않는다.
        TrustGuardBridge.evidenceFor(r)?.let { ev.add(it) }
        if (installerPublisherValid != null && !KNOWN_STORES.containsKey(insTrim)) {
            // 신뢰 게시자 앱이 설치한 경우(예: 갤럭시 웨어러블이 워치 매니저 설치) — 사이드로드로 보지 않는다.
            ev.add(AppEvidence(KIND_TRUSTED_PUBLISHER, "신뢰 게시자인 ${installerPublisherValid} 앱이 설치함"))
        } else if (sideload) {
            if (pkgPublisher != null) {
                // 스토어·신뢰 게시자가 설치한 신뢰 게시자 패키지 — '알 수 없는 출처'로 표기하지 않는다.
                ev.add(AppEvidence(KIND_TRUSTED_PUBLISHER, "신뢰 게시자(${pkgPublisher}) 앱입니다"))
            } else if (ownBrand == null) {
                ev.add(AppEvidence(KIND_SIDELOAD, "스토어 밖에서 설치됨 — $source"))
                if (recent) {
                    ev.add(AppEvidence(KIND_SIDELOAD_RECENT, "최근 ${RECENT_DAYS}일 내 스토어 밖에서 설치됨(${formatDate(r.firstInstallTime)})"))
                }
            }
        }

        val exemptFromCaution = ownBrand != null || pkgPublisher != null
        val flagged = r.accessibilityEnabled && !exemptFromCaution

        // V8.0 온디바이스 APK 권한 모델 — '주의' 보조 신호. 오탐 방지 면제를 먼저 적용한다:
        //  ① 시스템 앱(위에서 이미 반환) ② 자사 서명(TrustedSigners) ③ 신뢰 게시자(패키지) ④ 신뢰 게시자 앱이 설치
        //  ⑤ 해시 일치(확인된 위협 — 약화 금지) ⑥ TrustGuard 신뢰(패키지+서명 일치)
        val trustedGuard = TrustGuardBridge.evaluate(r.packageName, r.signerSha256).verdict == TrustVerdict.TRUSTED
        // 스토어(com.android.vending 등)는 com.android.* 접두어라 installerPublisherValid가 'Android'로 잡히므로,
        // 신뢰 설치자 면제는 스토어가 아닌 신뢰 게시자 앱이 설치한 경우에만 적용한다.
        val trustedInstaller = if (fromKnownStore) null else installerPublisherValid
        val aiExempt = ownBrand != null || pkgPublisher != null || trustedInstaller != null || r.hashMatch || trustedGuard
        var aiCaution: String? = null
        var aiCautionBasis = ""
        var aiCautionReasons: List<String> = emptyList()
        if (apkModel != null && !aiExempt) {
            val modelResult = try {
                apkModel.score(r.requestedPermissions)
            } catch (_: Exception) {
                null
            }
            if (modelResult != null && modelResult.flagged) {
                aiCautionReasons = modelResult.topReasons.map { it.text.trim() }.filter { it.isNotEmpty() }.take(3)
                aiCaution = if (aiCautionReasons.isEmpty()) "권한 조합에서 주의 단서가 나왔습니다." else aiCautionReasons.joinToString(" · ")
                aiCautionBasis = BASIS_ON_DEVICE
            }
        }

        val reason = when {
            flagged && strongCombo -> "접근성 서비스가 켜져 있고 문자·통화 권한을 함께 갖고 있어 보이스피싱에 악용될 수 있는 조합입니다."
            flagged -> "접근성 서비스가 켜져 있어 화면 내용을 읽고 조작할 수 있습니다."
            else -> ""
        }

        return AppFinding(
            packageName = r.packageName, label = r.label, isSystem = false,
            installerLabel = source, firstInstallTime = r.firstInstallTime,
            evidence = ev, flagged = flagged,
            requestedPermissions = r.requestedPermissions.distinct().sorted(),
            hasSignature = r.signerSha256 != null,
            lastUpdateTime = r.lastUpdateTime,
            installPathLabel = path.label, installPathKind = path.kind,
            installPathSentence = path.sentence, installPathDetail = path.sourcePackage,
            reasonSentence = reason,
            confirmedThreat = r.hashMatch,
            trustedPublisher = pkgPublisher ?: installerPublisherValid,
            trustedBrand = ownBrand,
            strongCombo = strongCombo,
            aiCaution = aiCaution,
            aiCautionBasis = aiCautionBasis,
            aiCautionReasons = aiCautionReasons
        )
    }

    fun assess(records: List<AppRecord>, nowMillis: Long, apkModel: OnDeviceApkModel? = null): AppReport {
        val all = records.map { judge(it, nowMillis, apkModel) }
        val third = all.filter { !it.isSystem }
        val sorted = third.sortedWith(
            compareBy<AppFinding> { !it.flagged }
                .thenByDescending { it.strongCombo }
                .thenByDescending { it.confirmedThreat }
                .thenByDescending { f -> f.evidence.count { it.code in CAUTION_CODES } }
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

    /** 결과 목록 항목으로 바꾼다. 파일 경로는 넣지 않는다. */
    fun toResultItems(
        findings: List<AppFinding>,
        increases: List<PermissionIncrease> = emptyList(),
        /** V7.0: '이 앱은 안전해요' 예외 목록에 있는 패키지명(소문자). 주의 항목만 참고로 내린다. */
        exemptPackages: Set<String> = emptySet()
    ): List<ResultItem> {
        val incByPkg = increases.associateBy { it.packageName }
        return findings.filter { !it.isSystem }.map { f ->
            val threat = f.confirmedThreat
            val caution = !threat && (f.flagged || f.aiCaution != null)
            val info = !threat && !caution && (
                f.evidence.isNotEmpty() || f.trustedBrand != null ||
                    f.installPathKind == InstallSourceResolver.KIND_UNAVAILABLE
                )
            // V7.0/V8.0: 예외는 주의(접근성 사용 중 · AI 보조 판정 · 온라인 AI 추정)에만 준다. 확인된 위협은 예외 대상이 아니다.
            val exemptionKey = if (caution) SafeExemption.appKey(f.packageName) else null
            val exempted = exemptionKey != null && exemptPackages.contains(exemptionKey)
            val onDevice = f.aiCautionBasis == BASIS_ON_DEVICE
            val aiLabel = if (onDevice) "AI 보조 판정(오프라인, 추정)" else "AI 추정"
            val lines = ArrayList<ResultLine>()
            lines.add(ResultLine("패키지", f.packageName))
            lines.add(ResultLine("설치 시각", if (f.firstInstallTime > 0) formatDateTime(f.firstInstallTime) else "알 수 없음"))
            lines.add(ResultLine("최근 업데이트", if (f.lastUpdateTime > 0) formatDateTime(f.lastUpdateTime) else "알 수 없음"))
            lines.add(ResultLine("설치 경로", "${f.installPathLabel} — ${f.installPathSentence}"))
            if (!f.installPathDetail.isNullOrBlank()) {
                lines.add(ResultLine("설치 출처 패키지", f.installPathDetail))
            }
            lines.add(
                ResultLine(
                    "판정",
                    when {
                        threat -> "확인된 위협 — 알려진 악성코드 목록의 해시와 일치합니다."
                        exempted -> "참고 — 사용자가 안전하다고 확인한 앱(다시 안 띄우기)."
                        f.flagged -> "주의 — ${f.reasonSentence}"
                        f.aiCaution != null -> "주의 — $aiLabel: ${f.aiCaution}"
                        f.trustedBrand != null -> "브린웍스 자사 서명 확인(${f.trustedBrand}) — 주의 대상에서 제외합니다."
                        f.trustedPublisher != null -> "신뢰 게시자(${f.trustedPublisher}) — 주의 대상에서 제외합니다."
                        else -> "확인된 주의 신호 없음"
                    }
                )
            )
            if (f.reasonSentence.isNotBlank() && !threat && !exempted) lines.add(ResultLine("근거", f.reasonSentence))
            if (f.aiCaution != null && f.aiCaution.isNotBlank()) {
                if (exempted) {
                    lines.add(ResultLine(aiLabel, "사용자 확인으로 예외됨(다시 안 띄우기)"))
                } else if (f.aiCautionReasons.isNotEmpty()) {
                    lines.add(
                        ResultLine(
                            "$aiLabel · 근거 Top ${f.aiCautionReasons.size}",
                            f.aiCautionReasons.mapIndexed { i, t -> "${i + 1}. $t" }.joinToString("\n    ")
                        )
                    )
                    lines.add(ResultLine("안내", "기기 안에서 권한 목록만으로 계산한 추정이며 확정된 위협이 아닙니다."))
                } else {
                    lines.add(ResultLine(aiLabel, f.aiCaution))
                }
            }
            lines.add(ResultLine("서명 정보", if (f.hasSignature) "있음" else "없음"))
            if (f.evidence.isNotEmpty()) {
                lines.add(ResultLine("근거 목록", f.evidence.joinToString("\n    ") { "· ${it.text}" }))
            }
            if (f.requestedPermissions.isNotEmpty()) {
                val labeled = f.requestedPermissions.joinToString(", ") { p ->
                    "${PermissionLabels.label(p)}(${p.removePrefix("android.permission.")})"
                }
                lines.add(ResultLine("요청 권한(${f.requestedPermissions.size}개)", labeled))
            }
            val inc = incByPkg[f.packageName]
            if (inc != null) {
                lines.add(ResultLine("권한 증가", "${inc.sentence} (${inc.addedPermissions.joinToString(", ") { it.removePrefix("android.permission.") }})"))
            }
            val subtitle = buildString {
                append(if (f.firstInstallTime > 0) "${formatDate(f.firstInstallTime)} 설치" else "설치 시각 알 수 없음")
                append(" · 설치 경로: ").append(f.installPathLabel)
            }
            val verdictShort = when {
                threat -> "확인된 위협 · 알려진 악성코드 목록의 해시와 일치합니다."
                exempted -> "참고 · 사용자가 안전하다고 확인한 앱"
                f.aiCaution != null && f.flagged -> "주의 · ${f.reasonSentence} · $aiLabel: ${f.aiCaution}"
                f.flagged -> "주의 · ${f.reasonSentence}"
                f.aiCaution != null -> "주의 · $aiLabel: ${f.aiCaution}"
                f.trustedBrand != null -> "참고 · 브린웍스 자사 서명 확인(${f.trustedBrand})"
                f.evidence.isNotEmpty() -> "참고 · ${f.evidence.first().text}"
                else -> "확인된 주의 신호 없음"
            }
            ResultItem(
                id = "app:" + f.packageName,
                kind = StepKind.APP,
                title = f.label,
                subtitle = subtitle,
                verdictShort = verdictShort,
                threat = threat,
                caution = caution,
                info = info,
                details = lines,
                exemptionKind = if (exemptionKey != null) ExemptionKind.APP else null,
                exemptionKey = exemptionKey,
                exempted = exempted
            )
        }
    }
}
