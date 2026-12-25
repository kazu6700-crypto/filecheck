package com.brinworks.filecheck.engine

/**
 * BRINGUARD V4 파일 관리 백엔드 공용 모델.
 *
 * Android 의존성이 없는 순수 Kotlin 데이터입니다. 실제 파일 열거
 * (MediaStore·SAF·File)는 통합 쪽에서 수행해 이 모델로 넘기고,
 * 엔진은 분류·판정·보고 문장만 담당합니다. 읽기 전용이며
 * 삭제·격리·치료 동작은 포함하지 않습니다.
 */

/** 파일 한 건의 메타데이터입니다. 내용은 포함하지 않습니다. */
data class FileEntry(
    val path: String,
    val name: String,
    val sizeBytes: Long,
    val modifiedAtMillis: Long,
    val isDirectory: Boolean = false
) {
    /** 확장자(소문자, 점 제외). 없으면 빈 문자열입니다. */
    val extension: String
        get() = name.substringAfterLast('.', "").lowercase()

    /** 부모 폴더 경로입니다. */
    val parentPath: String
        get() = path.substringBeforeLast('/', "")
}

/** 용량 표시 문장입니다. 예: "12.3 MB입니다." */
object ByteFormat {
    fun human(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val units = listOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = "B"
        for (u in units) {
            value /= 1024.0
            unit = u
            if (value < 1024.0) break
        }
        val rounded = Math.round(value * 10) / 10.0
        return if (rounded == rounded.toLong().toDouble()) {
            "${rounded.toLong()} $unit"
        } else {
            "$rounded $unit"
        }
    }
}
