package com.brinworks.filecheck.engine

/** 결과 화면·내보내기에 쓰는 한 줄 근거 문장. */
object ReasonText {

    fun fileReason(f: FileResult): String = when {
        f.signatureMatch -> "알려진 악성코드 목록의 해시와 일치합니다."
        f.aiCaution != null -> "AI 추정: ${f.aiCaution}"
        f.isApkUnsigned -> "APK에 서명 정보가 없습니다."
        f.hasMismatch -> {
            val expected = f.expectedLabel ?: "확장자"
            val detected = f.detectedLabel ?: "다른 형식"
            "확장자는 ${expected}이지만 실제 내용은 ${detected}입니다."
        }
        f.isEmptyFile -> "빈 파일입니다."
        f.hasUnknownFormat -> "형식 단서를 찾지 못했습니다."
        f.state == FileState.NOT_CHECKED -> "확인하지 못했습니다: ${f.reasonCode ?: "이유 없음"}"
        f.state == FileState.PENDING -> "검사가 중단되어 확인하지 못했습니다."
        else -> "확장자와 실제 형식이 일치합니다."
    }

    /** 파일의 한 줄 판정(목록 접힌 상태에 표시). */
    fun fileVerdictShort(f: FileResult): String = when {
        f.signatureMatch -> "확인된 위협 · 알려진 악성코드 목록의 해시와 일치합니다."
        f.aiCaution != null -> "주의 · AI 추정: ${f.aiCaution}"
        f.isApkUnsigned -> "주의 · APK에 서명 정보가 없습니다."
        f.hasMismatch -> "참고 · ${fileReason(f)}"
        f.state == FileState.NOT_CHECKED -> "참고 · 확인하지 못했습니다."
        f.isEmptyFile -> "참고 · 빈 파일입니다."
        f.hasUnknownFormat -> "참고 · 형식 단서를 찾지 못했습니다."
        else -> "확인됨 · 형식 일치"
    }

    /** 앱의 한 줄 판정. */
    fun appVerdictShort(a: AppFinding): String = when {
        a.aiCaution != null && a.flagged -> "주의 · ${a.reasonSentence} · AI 추정: ${a.aiCaution}"
        a.flagged -> "주의 · ${a.reasonSentence}"
        a.aiCaution != null -> "주의 · AI 추정: ${a.aiCaution}"
        a.trustedBrand != null -> "참고 · 브린웍스 자사 서명 확인(${a.trustedBrand})"
        a.evidence.isNotEmpty() -> "참고 · ${a.evidence.first().text}"
        else -> "확인된 주의 신호 없음"
    }
}
