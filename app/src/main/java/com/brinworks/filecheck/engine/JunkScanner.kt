package com.brinworks.filecheck.engine

/**
 * BRINGUARD V4 다운로드·임시·대용량·오래된 파일 스캐너.
 *
 * 읽기 전용 분류만 수행합니다. 삭제는 사용자가 항목을 선택해
 * 확인한 경우에만 FileManagerBackend의 안전 삭제 계획을 거쳐
 * 수행합니다. 공포 마케팅 문구는 사용하지 않습니다.
 */

enum class JunkCategory(val label: String) {
    TEMP("임시 파일"),
    DOWNLOAD_OLD("오래된 다운로드 파일"),
    LARGE("대용량 파일"),
    OLD("오래된 파일"),
    EMPTY("빈 파일"),
    INSTALLER("설치 파일")
}

data class JunkItem(
    val entry: FileEntry,
    val categories: Set<JunkCategory>,
    val sentence: String
)

data class JunkScanConfig(
    /** 대용량 기준입니다. 기본 100MB입니다. */
    val largeThresholdBytes: Long = 100L * 1024 * 1024,
    /** 오래된 파일 기준입니다. 기본 180일입니다. */
    val oldThresholdMillis: Long = 180L * 24 * 60 * 60 * 1000,
    /** 오래된 다운로드 파일 기준입니다. 기본 90일입니다. */
    val downloadOldThresholdMillis: Long = 90L * 24 * 60 * 60 * 1000
)

data class JunkReport(
    val items: List<JunkItem>,
    val totalBytes: Long,
    val bytesByCategory: Map<JunkCategory, Long>,
    val sentence: String
)

object JunkScanner {

    private val TEMP_EXTENSIONS = setOf(
        "tmp", "temp", "cache", "log", "part", "crdownload",
        "download", "partial", "bak", "old", "dmp"
    )

    private val TEMP_PATH_HINTS = listOf(
        "/cache/", "/.cache/", "/tmp/", "/temp/", "/.trash/"
    )

    private val DOWNLOAD_PATH_HINTS = listOf(
        "/download/", "/downloads/"
    )

    /** 파일 한 건을 분류합니다. 해당 없으면 빈 집합입니다. */
    fun classify(
        entry: FileEntry,
        nowMillis: Long,
        config: JunkScanConfig = JunkScanConfig()
    ): Set<JunkCategory> {
        if (entry.isDirectory) return emptySet()
        val categories = mutableSetOf<JunkCategory>()
        val pathLower = entry.path.lowercase()
        val age = nowMillis - entry.modifiedAtMillis

        if (entry.extension in TEMP_EXTENSIONS ||
            TEMP_PATH_HINTS.any { pathLower.contains(it) }
        ) {
            categories += JunkCategory.TEMP
        }
        if (DOWNLOAD_PATH_HINTS.any { pathLower.contains(it) } &&
            age >= config.downloadOldThresholdMillis
        ) {
            categories += JunkCategory.DOWNLOAD_OLD
        }
        if (entry.sizeBytes >= config.largeThresholdBytes) {
            categories += JunkCategory.LARGE
        }
        if (age >= config.oldThresholdMillis) {
            categories += JunkCategory.OLD
        }
        if (entry.sizeBytes == 0L) {
            categories += JunkCategory.EMPTY
        }
        if (entry.extension == "apk") {
            categories += JunkCategory.INSTALLER
        }
        return categories
    }

    /** 목록 전체를 분류해 보고서로 반환합니다. */
    fun scan(
        entries: List<FileEntry>,
        nowMillis: Long,
        config: JunkScanConfig = JunkScanConfig()
    ): JunkReport {
        val items = entries.mapNotNull { entry ->
            val categories = classify(entry, nowMillis, config)
            if (categories.isEmpty()) null else JunkItem(
                entry = entry,
                categories = categories,
                sentence = categories.joinToString(", ") { it.label } +
                    "입니다. 크기는 ${ByteFormat.human(entry.sizeBytes)}입니다."
            )
        }.sortedByDescending { it.entry.sizeBytes }

        val byCategory = mutableMapOf<JunkCategory, Long>()
        for (item in items) {
            for (category in item.categories) {
                byCategory[category] =
                    (byCategory[category] ?: 0L) + item.entry.sizeBytes
            }
        }
        val total = items.sumOf { it.entry.sizeBytes }
        val sentence = if (items.isEmpty()) {
            "정리 후보 파일이 없습니다."
        } else {
            "정리 후보가 ${items.size}개 있습니다. " +
                "합계는 ${ByteFormat.human(total)}입니다. " +
                "삭제는 직접 고른 항목만 확인 후 진행됩니다."
        }
        return JunkReport(items, total, byCategory, sentence)
    }
}
