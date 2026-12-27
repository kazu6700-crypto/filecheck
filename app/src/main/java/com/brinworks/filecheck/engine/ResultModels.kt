package com.brinworks.filecheck.engine

enum class StepKind { APP, APK, LINK, FILE }

val StepKind.title: String
    get() = when (this) {
        StepKind.APP -> "어플 검사"
        StepKind.APK -> "APK 검사"
        StepKind.LINK -> "문자 감시"
        StepKind.FILE -> "파일 검사"
    }

enum class ResultCategory(val label: String) {
    THREAT("확인된 위협"),
    CAUTION("주의"),
    INFO("참고"),
    NORMAL("일반")
}

data class ResultLine(val label: String, val text: String)

/** 결과 목록의 한 항목(어플·파일·APK·문자 링크 공통). */
data class ResultItem(
    val id: String,
    val kind: StepKind,
    val title: String,
    /** 접힌 상태에서 보여 주는 짧은 메타 한 줄(설치 시각·설치 경로 등). 경로(파일 전체 경로)는 넣지 않는다. */
    val subtitle: String,
    /** 접힌 상태에서 보여 주는 한 줄 판정. */
    val verdictShort: String,
    val threat: Boolean,
    val caution: Boolean,
    val info: Boolean,
    /** 펼쳤을 때 보여 주는 근거 전문. 내보내기에도 이 내용이 들어간다(파일 경로 제외). */
    val details: List<ResultLine>,
    /** V7.0: '이 앱은 안전해요(다시 안 띄우기)'로 무시할 수 있는 항목이면 그 종류. 확인된 위협·참고·일반 항목은 null. */
    val exemptionKind: ExemptionKind? = null,
    /** V7.0: 예외 키(어플은 패키지명, 링크는 호스트). */
    val exemptionKey: String? = null,
    /** V7.0: 예외 목록에 있어 주의에서 참고로 내려온 항목. */
    val exempted: Boolean = false
) {
    /** 예외는 '주의'만 참고로 내린다. 확인된 위협(THREAT)은 예외가 있어도 절대 바뀌지 않는다. */
    val category: ResultCategory
        get() = SafeExemption.applyExemption(
            when {
                threat -> ResultCategory.THREAT
                caution -> ResultCategory.CAUTION
                info -> ResultCategory.INFO
                else -> ResultCategory.NORMAL
            },
            exempted && exemptionKind != null
        )

    /** 카드에 보여 주는 한 줄 판정. 무시된 항목은 '무시됨(다시 안 띄우기)' 표시를 붙인다. */
    val displayVerdict: String
        get() = if (exempted && exemptionKind != null && category == ResultCategory.INFO) {
            "${SafeExemption.EXEMPTED_MARK} · $verdictShort"
        } else verdictShort
}

/** 단계 하나의 결과 묶음. */
data class StepOutcome(
    val kind: StepKind,
    val executed: Boolean,
    val skippedNote: String? = null,
    val items: List<ResultItem> = emptyList(),
    val incomplete: Boolean = false,
    val firstRunSnapshot: Boolean = false
) {
    val threatCount: Int get() = items.count { it.threat }
    val cautionCount: Int get() = items.count { it.category == ResultCategory.CAUTION }
    val infoCount: Int get() = items.count { it.category == ResultCategory.INFO }
    val totalCount: Int get() = items.size

    /** 예: "어플: 확인된 위협 0 · 주의 3" / "APK: 건너뜀" */
    fun summaryLine(): String {
        val name = when (kind) {
            StepKind.APP -> "어플"
            StepKind.APK -> "APK"
            StepKind.LINK -> "문자"
            StepKind.FILE -> "파일"
        }
        if (!executed) return "$name: 건너뜀"
        val base = "$name: 확인된 위협 ${threatCount} · 주의 ${cautionCount}"
        return if (incomplete) "$base (일부만 확인)" else base
    }
}

object ResultSummary {
    /** 맨 위 큰 제목. 해시 일치만 "확인된 위협"이다. */
    fun headline(threats: Int, incomplete: Boolean): String = when {
        threats > 0 -> "확인된 위협 ${threats}개"
        incomplete -> "검사 못 함"
        else -> "확인된 위협 없음"
    }

    /** 제목 아래 한 줄. 주의는 단정이 아니라고 밝힌다. */
    fun secondary(cautions: Int, kind: StepKind, skippedAny: Boolean = false): String {
        val noun = if (kind == StepKind.APP) "주의 앱" else "주의"
        return when {
            cautions > 0 -> "$noun ${cautions}개 · 단정이 아닌 주의 신호입니다. 아래 목록에서 근거를 확인하시면 됩니다."
            skippedAny -> "일부 단계는 건너뛰었습니다. 확인된 위협은 없습니다."
            kind == StepKind.APP -> "해시 목록에 없는 앱은 ‘위험’으로 단정하지 않습니다. 확인된 위협은 없습니다."
            else -> "확인된 위협은 없습니다. 알려진 목록에서 일치한 항목이 없습니다."
        }
    }

    /** 필터 탭별 개수. */
    fun countByCategory(items: List<ResultItem>, category: ResultCategory?): Int =
        if (category == null) items.size else items.count { it.category == category }
}

/** 전체 결과를 텍스트로 내보낸다. 파일 경로는 넣지 않는다. */
object ReportExporter {
    fun build(
        title: String,
        generatedAt: String,
        headline: String,
        secondary: String,
        steps: List<StepOutcome>,
        items: List<ResultItem>,
        increases: List<PermissionIncrease>,
        notes: List<String>
    ): String {
        val sb = StringBuilder()
        sb.append("■ ").append(title).append("\n")
        sb.append("생성: ").append(generatedAt).append("\n")
        sb.append("판정: ").append(headline).append("\n")
        sb.append(secondary).append("\n\n")

        sb.append("■ 단계별 요약\n")
        for (s in steps) {
            sb.append("· ").append(s.summaryLine())
            s.skippedNote?.let { sb.append(" — ").append(it) }
            sb.append("\n")
        }
        if (notes.isNotEmpty()) {
            sb.append("\n■ 참고\n")
            notes.forEach { sb.append("· ").append(it).append("\n") }
        }
        if (increases.isNotEmpty()) {
            sb.append("\n■ 권한이 늘어난 앱\n")
            for (inc in increases) {
                sb.append("· ").append(inc.label).append(" (").append(inc.packageName).append("): ")
                    .append(inc.sentence).append("\n")
                if (inc.lastUpdateTime > 0) sb.append("  최근 업데이트 ").append(formatDateTime(inc.lastUpdateTime)).append("\n")
            }
        }

        sb.append("\n■ 항목별 결과 (").append(items.size).append("개)\n")
        val kindName = mapOf(
            StepKind.APP to "어플",
            StepKind.APK to "APK",
            StepKind.LINK to "문자 링크",
            StepKind.FILE to "파일"
        )
        for (it in items) {
            sb.append("\n[").append(it.category.label).append(" · ").append(kindName[it.kind] ?: it.kind.name).append("] ")
                .append(it.title).append("\n")
            if (it.subtitle.isNotBlank()) sb.append("  ").append(it.subtitle).append("\n")
            sb.append("  판정: ").append(it.verdictShort).append("\n")
            for (d in it.details) {
                sb.append("  - ").append(d.label).append(": ").append(d.text).append("\n")
            }
        }
        sb.append("\n※ 파일 경로와 문자 본문 원문은 내보내기에 포함하지 않았습니다.\n")
        sb.append("※ 이 보고서는 읽기 전용이며 파일·앱·문자를 삭제하거나 차단하지 않습니다.\n")
        return sb.toString()
    }
}

/** 설치 전 APK 파일 검사의 순수 판정 로직. */
data class ApkInspectInput(
    val fileName: String,
    val packageName: String?,
    val label: String?,
    val versionName: String?,
    val signerSha256: String?,
    val requestedPermissions: List<String>,
    val apkSha256: String?,
    val hashMatch: Boolean,
    val signaturePresent: Boolean?,
    val sizeBytes: Long?
)

data class ApkJudgement(
    val parseOk: Boolean,
    val threat: Boolean,
    val caution: Boolean,
    val info: Boolean,
    val trustedBrand: String?,
    val trustedPublisher: String?,
    val verdictShort: String,
    val reasonSentence: String,
    val details: List<ResultLine>
)

object ApkPrecheck {
    private val SENSITIVE = mapOf(
        "android.permission.SYSTEM_ALERT_WINDOW" to "다른 앱 위에 표시",
        "android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION" to "화면 캡처",
        "android.permission.READ_SMS" to "문자 읽기",
        "android.permission.RECEIVE_SMS" to "문자 수신",
        "android.permission.SEND_SMS" to "문자 보내기",
        "android.permission.READ_CALL_LOG" to "통화 기록",
        "android.permission.WRITE_CALL_LOG" to "통화 기록",
        "android.permission.CALL_PHONE" to "전화 걸기",
        "android.permission.ANSWER_PHONE_CALLS" to "전화 받기",
        "android.permission.RECORD_AUDIO" to "마이크",
        "android.permission.READ_CONTACTS" to "연락처",
        "android.permission.ACCESS_FINE_LOCATION" to "위치",
        "android.permission.CAMERA" to "카메라"
    )

    fun evaluate(input: ApkInspectInput): ApkJudgement {
        val parseOk = !input.packageName.isNullOrBlank()
        val brand = TrustedSigners.ownBrandName(input.signerSha256)
        val publisher = AppJudge.trustedPublisherOf(input.packageName)
        val threat = input.hashMatch
        val unsigned = input.signaturePresent == false && brand == null && !input.hashMatch
        val caution = unsigned
        val sensitivePerms = input.requestedPermissions.filter { SENSITIVE.containsKey(it) }

        val lines = ArrayList<ResultLine>()
        lines.add(
            ResultLine(
                "해시 대조",
                when {
                    input.hashMatch -> "알려진 악성코드 목록의 해시와 일치합니다."
                    input.apkSha256 != null -> "SHA-256 ${input.apkSha256.take(16)}… 계산함 · 목록에서 일치하는 항목 없음"
                    else -> "파일 해시를 계산하지 못했습니다."
                }
            )
        )
        lines.add(
            ResultLine(
                "서명",
                when {
                    brand != null -> "브린웍스 자사 서명을 확인했습니다(${brand})."
                    !input.signerSha256.isNullOrBlank() -> "서명 인증서 SHA-256 ${input.signerSha256.take(16)}… · 서명 정보 있음(유효성 검증은 하지 않음)"
                    input.signaturePresent == false -> "APK에 서명 정보가 없습니다."
                    else -> "서명 정보를 확인하지 못했습니다."
                }
            )
        )
        lines.add(ResultLine("설치 출처", "설치 전 APK 파일입니다. 설치는 직접 하시면 됩니다(앱은 설치하지 않습니다)."))
        if (publisher != null) lines.add(ResultLine("신뢰 게시자", "${publisher} 패키지입니다."))
        if (sensitivePerms.isNotEmpty()) {
            lines.add(ResultLine("요청 권한(참고)", sensitivePerms.joinToString(", ") { SENSITIVE.getValue(it) }))
        }
        lines.add(ResultLine("요청 권한 수", "${input.requestedPermissions.size}개"))

        val reason = when {
            threat -> "알려진 악성코드 목록의 해시와 일치합니다."
            caution -> "APK에 서명 정보가 없습니다."
            else -> ""
        }
        val short = when {
            threat -> "확인된 위협 · 알려진 악성코드 목록의 해시와 일치합니다."
            caution -> "주의 · APK에 서명 정보가 없습니다."
            brand != null -> "참고 · 브린웍스 자사 서명 확인(${brand})"
            else -> "확인된 위협 없음 · 알려진 악성코드 목록과 일치하지 않습니다."
        }
        return ApkJudgement(
            parseOk = parseOk,
            threat = threat,
            caution = caution,
            info = lines.any { it.label == "요청 권한(참고)" } || brand != null || publisher != null || (!parseOk),
            trustedBrand = brand,
            trustedPublisher = publisher,
            verdictShort = short,
            reasonSentence = reason,
            details = lines
        )
    }
}
