package com.brinworks.filecheck.engine

/**
 * BRINGUARD V4 중복 파일 감지 엔진.
 *
 * 1단계 크기 비교로 후보를 좁히고, 2단계 SHA-256 해시가 같은
 * 파일만 중복으로 보고합니다. 해시 계산은 통합 쪽이 람다로
 * 주입합니다(엔진은 파일을 직접 읽지 않습니다).
 * 원본을 자동 삭제하지 않으며, 후보 목록만 반환합니다.
 * 정리(삭제)는 사용자가 항목을 선택해 확인한 경우에만
 * FileManagerBackend의 안전 삭제 계획을 거쳐 수행합니다.
 */

/** 해시가 같은 중복 파일 묶음입니다. */
data class DuplicateGroup(
    val sha256: String,
    val sizeBytes: Long,
    val files: List<FileEntry>,
    /** 남겨 두기를 권하는 파일입니다. 가장 먼저 수정된 파일입니다. */
    val suggestedKeep: FileEntry,
    /** 나머지를 정리하면 확보되는 용량입니다. */
    val reclaimableBytes: Long,
    val sentence: String
)

data class DuplicateReport(
    val groups: List<DuplicateGroup>,
    val totalReclaimableBytes: Long,
    val sentence: String
)

object DuplicateFinder {

    /**
     * 중복 묶음을 찾습니다.
     * @param entries 검사할 파일 목록입니다. 폴더와 0바이트 파일은 제외합니다.
     * @param sha256Of 경로의 SHA-256 해시를 반환하는 함수입니다.
     *                 읽을 수 없으면 null을 반환하면 그 파일은 제외합니다.
     */
    fun find(
        entries: List<FileEntry>,
        sha256Of: (String) -> String?
    ): DuplicateReport {
        // 1단계: 크기 비교. 같은 크기가 2개 이상인 것만 해시를 계산합니다.
        val sizeGroups = entries
            .filter { !it.isDirectory && it.sizeBytes > 0 }
            .groupBy { it.sizeBytes }
            .filterValues { it.size >= 2 }

        // 2단계: SHA-256 해시 비교.
        val groups = mutableListOf<DuplicateGroup>()
        for ((size, sameSize) in sizeGroups) {
            val byHash = sameSize
                .mapNotNull { entry ->
                    val hash = sha256Of(entry.path)?.lowercase()
                        ?.replace(":", "")?.replace("-", "")?.trim()
                    if (hash.isNullOrEmpty()) null else hash to entry
                }
                .groupBy({ it.first }, { it.second })
                .filterValues { it.size >= 2 }
            for ((hash, files) in byHash) {
                val sorted = files.sortedWith(
                    compareBy<FileEntry> { it.modifiedAtMillis }.thenBy { it.path }
                )
                val reclaimable = size * (sorted.size - 1)
                groups += DuplicateGroup(
                    sha256 = hash,
                    sizeBytes = size,
                    files = sorted,
                    suggestedKeep = sorted.first(),
                    reclaimableBytes = reclaimable,
                    sentence = "같은 내용의 파일이 ${sorted.size}개 있습니다. " +
                        "하나만 남기면 ${ByteFormat.human(reclaimable)}를 확보할 수 있습니다."
                )
            }
        }
        val sortedGroups = groups.sortedByDescending { it.reclaimableBytes }
        val total = sortedGroups.sumOf { it.reclaimableBytes }
        val sentence = if (sortedGroups.isEmpty()) {
            "중복 파일이 없습니다."
        } else {
            "중복 묶음이 ${sortedGroups.size}개 있습니다. " +
                "정리하면 ${ByteFormat.human(total)}를 확보할 수 있습니다."
        }
        return DuplicateReport(sortedGroups, total, sentence)
    }
}
