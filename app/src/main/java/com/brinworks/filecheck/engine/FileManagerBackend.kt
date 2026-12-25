package com.brinworks.filecheck.engine

/**
 * BRINGUARD V4 파일 관리 백엔드(탐색·정렬·안전 삭제 계획).
 *
 * 탐색·정렬·검색은 순수 로직입니다. 삭제는 계획을 먼저 만들고
 * (보호 경로 차단), 사용자가 확인한 경우에만 통합 쪽이 주입한
 * 삭제 함수로 실행합니다. 엔진 자체는 파일을 지우지 않습니다.
 * 악성코드 판정은 읽기 전용 보고서이며, 여기서 다루는 삭제는
 * 정크·중복 등 사용자가 고른 정리 항목 전용입니다.
 */

enum class FileSort(val label: String) {
    NAME_ASC("이름 ↑"), NAME_DESC("이름 ↓"),
    SIZE_DESC("크기 ↓"), SIZE_ASC("크기 ↑"),
    MODIFIED_DESC("수정 최신"), MODIFIED_ASC("수정 오래됨");

    /** 정렬 버튼을 누를 때 다음 기준으로 돌아갑니다. */
    fun next(): FileSort {
        val all = values()
        return all[(ordinal + 1) % all.size]
    }
}

enum class FileKind(val label: String) {
    IMAGE("이미지"), VIDEO("동영상"), AUDIO("오디오"),
    DOCUMENT("문서"), ARCHIVE("압축 파일"), INSTALLER("설치 파일"),
    OTHER("기타 파일")
}

data class BlockedItem(val entry: FileEntry, val reason: String)

data class DeletePlan(
    val allowed: List<FileEntry>,
    val blocked: List<BlockedItem>,
    val totalBytes: Long,
    val sentence: String
)

data class DeleteResult(
    val deletedPaths: List<String>,
    val failedPaths: List<String>,
    val sentence: String
)

object FileManagerBackend {

    /** 삭제 계획에서 항상 차단하는 시스템 경로 접두사입니다. */
    private val PROTECTED_PREFIXES = listOf(
        "/system", "/vendor", "/proc", "/sys", "/dev",
        "/data/data", "/data/user/0"
    )

    fun kindOf(entry: FileEntry): FileKind = when (entry.extension) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic" -> FileKind.IMAGE
        "mp4", "mkv", "avi", "mov", "webm" -> FileKind.VIDEO
        "mp3", "wav", "flac", "ogg", "m4a" -> FileKind.AUDIO
        "pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx",
        "txt", "hwp", "hwpx" -> FileKind.DOCUMENT
        "zip", "rar", "7z", "tar", "gz" -> FileKind.ARCHIVE
        "apk" -> FileKind.INSTALLER
        else -> FileKind.OTHER
    }

    /** 폴더를 먼저 두고, 지정한 기준으로 정렬합니다. */
    fun sort(entries: List<FileEntry>, sort: FileSort): List<FileEntry> {
        val comparator = when (sort) {
            FileSort.NAME_ASC -> compareBy<FileEntry> { it.name.lowercase() }
            FileSort.NAME_DESC -> compareByDescending<FileEntry> { it.name.lowercase() }
            FileSort.SIZE_DESC -> compareByDescending<FileEntry> { it.sizeBytes }
            FileSort.SIZE_ASC -> compareBy<FileEntry> { it.sizeBytes }
            FileSort.MODIFIED_DESC -> compareByDescending<FileEntry> { it.modifiedAtMillis }
            FileSort.MODIFIED_ASC -> compareBy<FileEntry> { it.modifiedAtMillis }
        }
        return entries.sortedWith(
            compareByDescending<FileEntry> { it.isDirectory }.then(comparator)
        )
    }

    /** 이름 부분 일치 검색입니다. 대소문자를 구분하지 않습니다. */
    fun search(entries: List<FileEntry>, query: String): List<FileEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return entries
        return entries.filter { it.name.lowercase().contains(q) }
    }

    /** 종류별 필터입니다. */
    fun filterByKind(entries: List<FileEntry>, kind: FileKind): List<FileEntry> =
        entries.filter { !it.isDirectory && kindOf(it) == kind }

    /** 종류별 합계 용량입니다. 저장공간 게이지 표시용입니다. */
    fun bytesByKind(entries: List<FileEntry>): Map<FileKind, Long> =
        entries.filter { !it.isDirectory }
            .groupBy { kindOf(it) }
            .mapValues { (_, list) -> list.sumOf { it.sizeBytes } }

    /**
     * 안전 삭제 계획을 만듭니다.
     * - 시스템 경로와 루트("/")는 차단합니다.
     * - 폴더는 allowDirectories가 true일 때만 허용합니다.
     * - allowedRoots가 비어 있지 않으면 그 아래 경로만 허용합니다.
     */
    fun planDelete(
        selected: List<FileEntry>,
        allowedRoots: List<String> = emptyList(),
        allowDirectories: Boolean = false
    ): DeletePlan {
        val allowed = mutableListOf<FileEntry>()
        val blocked = mutableListOf<BlockedItem>()
        for (entry in selected.distinctBy { it.path }) {
            val path = entry.path
            val reason = when {
                path.isBlank() || path == "/" ->
                    "루트 경로는 삭제할 수 없습니다."
                PROTECTED_PREFIXES.any { path == it || path.startsWith("$it/") } ->
                    "시스템 경로는 삭제할 수 없습니다."
                entry.isDirectory && !allowDirectories ->
                    "폴더는 항목별로 확인한 뒤 삭제할 수 있습니다."
                allowedRoots.isNotEmpty() &&
                    allowedRoots.none { root ->
                        path == root || path.startsWith(root.trimEnd('/') + "/")
                    } ->
                    "허용된 폴더 밖의 파일입니다."
                else -> null
            }
            if (reason == null) allowed += entry
            else blocked += BlockedItem(entry, reason)
        }
        val total = allowed.sumOf { it.sizeBytes }
        val sentence = buildString {
            append("삭제 후보가 ${allowed.size}개 있습니다. ")
            append("합계는 ${ByteFormat.human(total)}입니다.")
            if (blocked.isNotEmpty()) {
                append(" 보호 대상 ${blocked.size}개는 제외했습니다.")
            }
            append(" 확인 후에만 삭제가 진행됩니다.")
        }
        return DeletePlan(allowed, blocked, total, sentence)
    }

    /**
     * 삭제 계획을 실행합니다. userConfirmed가 false이면 아무것도
     * 지우지 않습니다. 실제 삭제는 통합 쪽 deleter가 수행합니다.
     */
    fun executeDeletePlan(
        plan: DeletePlan,
        userConfirmed: Boolean,
        deleter: (String) -> Boolean
    ): DeleteResult {
        if (!userConfirmed) {
            return DeleteResult(
                deletedPaths = emptyList(),
                failedPaths = emptyList(),
                sentence = "사용자 확인 전이라 삭제하지 않았습니다."
            )
        }
        val deleted = mutableListOf<String>()
        val failed = mutableListOf<String>()
        for (entry in plan.allowed) {
            if (deleter(entry.path)) deleted += entry.path else failed += entry.path
        }
        val sentence = buildString {
            append("${deleted.size}개를 삭제했습니다.")
            if (failed.isNotEmpty()) {
                append(" ${failed.size}개는 삭제하지 못했습니다.")
            }
        }
        return DeleteResult(deleted, failed, sentence)
    }
}
