package com.brinworks.filecheck.engine

import java.io.InputStream

/** 파일별 근거 코드. */
object Ev {
    const val EMPTY_FILE = "EMPTY_FILE"
    const val FORMAT_MATCH = "FORMAT_MATCH"
    const val FORMAT_MISMATCH = "FORMAT_MISMATCH"
    const val FORMAT_UNKNOWN = "FORMAT_UNKNOWN"
    const val SIGNATURE_MATCH = "SIGNATURE_MATCH"
    const val SIGNATURE_SKIPPED_SIZE = "SIGNATURE_SKIPPED_SIZE"
    const val APK_SIGNED = "APK_SIGNED"
    const val APK_UNSIGNED = "APK_UNSIGNED"
}

/** 파일을 확인하지 못한 사유 코드. */
object Reason {
    const val OPEN_FAILED = "OPEN_FAILED"
    const val READ_FAILED = "READ_FAILED"
    const val PERMISSION_REVOKED = "PERMISSION_REVOKED"
    const val VIRTUAL_DOCUMENT = "VIRTUAL_DOCUMENT"
    const val EMPTY_FILE = Ev.EMPTY_FILE
    const val FORMAT_MATCH = Ev.FORMAT_MATCH
    const val FORMAT_MISMATCH = Ev.FORMAT_MISMATCH
    const val FORMAT_UNKNOWN = Ev.FORMAT_UNKNOWN
    const val USER_CANCELLED = "USER_CANCELLED"
}

/** 보고서 전체에 남기는 문제·생략 코드. */
object IssueCode {
    const val ROOT_UNAVAILABLE = "ROOT_UNAVAILABLE"
    const val FOLDER_LIST_FAILED = "FOLDER_LIST_FAILED"
    const val PERMISSION_REVOKED = "PERMISSION_REVOKED"
    const val LIMIT_REACHED = "LIMIT_REACHED"
    const val MAX_DEPTH_REACHED = "MAX_DEPTH_REACHED"
    const val RESTRICTED_SKIPPED = "RESTRICTED_SKIPPED"
    const val USER_CANCELLED = "USER_CANCELLED"
}

enum class FileState { CHECKED, NOT_CHECKED, PENDING }

enum class ScanStatus { COMPLETED, PARTIAL, EMPTY, CANCELLED, FAILED }

data class Evidence(val code: String, val detail: String? = null)

data class FileResult(
    val rowId: String,
    val displayPath: String,
    val sizeBytes: Long?,
    val state: FileState,
    val bytesExamined: Int,
    val evidence: List<Evidence>,
    val reasonCode: String? = null,
    val detectedLabel: String? = null,
    val expectedLabel: String? = null,
    val matchedFormat: Boolean? = null,
    val hashChecked: Boolean = false,
    val signatureMatch: Boolean = false,
    val matchedHashPrefix: String? = null,
    val apkSigned: Boolean? = null,
    /** AI 추정 주의 한 줄 이유. null이면 AI 주의 없음. */
    val aiCaution: String? = null
) {
    val fileName: String get() = displayPath.substringAfterLast('/')
    val hasMismatch: Boolean get() = evidence.any { it.code == Ev.FORMAT_MISMATCH }
    val hasUnknownFormat: Boolean get() = evidence.any { it.code == Ev.FORMAT_UNKNOWN }
    val isEmptyFile: Boolean get() = evidence.any { it.code == Ev.EMPTY_FILE }
    val isApkUnsigned: Boolean get() = evidence.any { it.code == Ev.APK_UNSIGNED }
    val isFlagged: Boolean get() = signatureMatch || isApkUnsigned
}

data class Issue(val code: String, val message: String, val count: Int = 1)

data class Coverage(
    val discovered: Int,
    val checked: Int,
    val notChecked: Int,
    val pending: Int,
    val enumerationComplete: Boolean
)

data class ScanReport(
    val schemaVersion: Int = 1,
    val status: ScanStatus,
    val coverage: Coverage,
    val files: List<FileResult>,
    val issues: List<Issue>,
    val startedAtMillis: Long,
    val finishedAtMillis: Long,
    val rootLabels: List<String>,
    val signatureVersion: String?,
    val signatureGeneratedAt: String?,
    val signatureCount: Int,
    val skippedByReason: Map<String, Int>,
    val limits: Limits = Limits()
)

data class Limits(
    val maxNodes: Int = 50_000,
    val maxDepth: Int = 64,
    val prefixBytes: Int = 4096,
    val maxHashBytes: Long = 200L * 1024 * 1024
)

data class ScanProgress(
    val phase: String,
    val discovered: Int,
    val checked: Int,
    val notChecked: Int,
    val skipped: Int,
    val currentPath: String?,
    val currentBytes: Long = 0
)

interface ScanCancellation {
    val isCancelled: Boolean
}

class AtomicCancellation : ScanCancellation {
    @Volatile
    override var isCancelled: Boolean = false
}

object NoCancellation : ScanCancellation {
    override val isCancelled: Boolean = false
}

data class SourceItem(
    val id: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long? = null,
    val restrictedReason: String? = null
)

class SourceException(val code: String, message: String? = null, cause: Throwable? = null) :
    Exception(message, cause)

/** 검사 엔진이 읽기 전용으로 사용하는 소스. Android 의존이 없다. */
interface ScanSource {
    fun roots(): List<SourceItem>
    fun listChildren(dir: SourceItem): List<SourceItem>
    fun readPrefix(item: SourceItem, maxBytes: Int): ByteArray
    fun openStream(item: SourceItem): InputStream
    fun randomAccess(item: SourceItem): RandomAccess? = null
    fun rootLabel(root: SourceItem): String = root.name
}

interface RandomAccess {
    fun length(): Long
    fun read(offset: Long, length: Int): ByteArray
    fun close()
}
