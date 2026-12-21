package com.brinworks.filecheck.ui

import com.brinworks.filecheck.engine.Ev
import com.brinworks.filecheck.engine.FileResult
import com.brinworks.filecheck.engine.FileState
import com.brinworks.filecheck.engine.Reason

object Labels {

    fun reasonLabel(code: String?): String = when (code) {
        Reason.OPEN_FAILED -> "파일을 열지 못함"
        Reason.READ_FAILED -> "읽는 중 오류"
        Reason.PERMISSION_REVOKED -> "권한 없음"
        Reason.VIRTUAL_DOCUMENT -> "가상 문서라 읽지 못함"
        Reason.USER_CANCELLED -> "사용자 중단"
        Reason.EMPTY_FILE -> "빈 파일"
        else -> code ?: "알 수 없음"
    }

    fun stateLabel(state: FileState): String = when (state) {
        FileState.CHECKED -> "확인함"
        FileState.NOT_CHECKED -> "확인 못함"
        FileState.PENDING -> "미처리"
    }

    fun evidenceLabel(code: String): String = when (code) {
        Ev.EMPTY_FILE -> "빈 파일"
        Ev.FORMAT_MATCH -> "형식 일치"
        Ev.FORMAT_MISMATCH -> "형식 불일치"
        Ev.FORMAT_UNKNOWN -> "형식 식별 안 됨"
        Ev.SIGNATURE_MATCH -> "알려진 위협 목록과 일치"
        Ev.SIGNATURE_SKIPPED_SIZE -> "해시 대조 생략(큰 파일)"
        Ev.APK_SIGNED -> "APK 서명 정보 있음"
        Ev.APK_UNSIGNED -> "APK 서명 정보 없음"
        else -> code
    }

    fun skipReasonLabel(code: String): String = when (code) {
        Ev.SIGNATURE_SKIPPED_SIZE -> "큰 파일 해시 대조 생략"
        "FOLDER_LIST_FAILED" -> "폴더 목록 읽기 실패"
        "MAX_DEPTH_REACHED" -> "폴더 깊이 한도 초과"
        "RESTRICTED_SKIPPED" -> "시스템 제한 영역(Android/data, Android/obb)"
        else -> code
    }

    fun tagSummary(f: FileResult): String {
        if (f.state == FileState.NOT_CHECKED) {
            return "확인 못함 · " + reasonLabel(f.reasonCode)
        }
        if (f.state == FileState.PENDING) {
            return "미처리(검사 중단)"
        }
        val parts = f.evidence.map { evidenceLabel(it.code) }.distinct()
        return if (parts.isEmpty()) "확인함" else parts.joinToString(" · ")
    }
}
