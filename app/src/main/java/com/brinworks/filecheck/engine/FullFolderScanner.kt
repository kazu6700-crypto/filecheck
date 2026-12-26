package com.brinworks.filecheck.engine

import java.io.File
import java.io.FileInputStream
import java.nio.file.Files
import java.security.MessageDigest

/**
 * BRINGUARD V6.6 클리너 '전체 폴더 정리 후보 찾기' 스캐너.
 *
 * Environment.getExternalStorageDirectory() 전체를 읽기 전용으로 훑어 기존 클리너 기준
 * (JunkScanner · DuplicateFinder) 그대로 정리 후보와 중복 파일을 모읍니다. 삭제는 하지 않습니다.
 *
 * 안전 규칙:
 * - Android 11+ 보호 영역(Android/data · Android/obb)과 .thumbnails 는 건너뜁니다.
 * - 이름이 '.'로 시작하는 숨김 폴더·숨김 파일(.nomedia 등)은 건드리지 않습니다.
 * - 심볼릭 링크와 읽을 수 없는 폴더는 건너뜁니다.
 * - 최대 깊이(기본 12) · 최대 파일 수(기본 40,000) 안전 상한과 진행 콜백 · 취소를 지원합니다.
 * - 삭제 전 isProtectedPath()로 시스템 경로 · 보호 영역 · 루트 밖 경로를 다시 막습니다.
 */
object FullFolderScanner {

    const val MAX_DEPTH = 12
    const val MAX_FILES = 40_000

    /** 숨김 폴더처럼 이름만으로 건너뛰는 폴더 이름입니다. */
    private val EXCLUDED_DIR_NAMES = setOf(".thumbnails", ".android_secure")

    /** 저장소 루트 기준 상대 경로로 건너뛰는 보호 영역입니다. */
    private val EXCLUDED_RELATIVE_DIRS = setOf("Android/data", "Android/obb")

    /** 삭제 계획에서도 항상 막는 시스템 경로입니다. */
    private val PROTECTED_ROOTS = listOf(
        "/system", "/vendor", "/proc", "/sys", "/dev", "/data", "/product", "/odm"
    )

    fun isHiddenName(name: String): Boolean = name.startsWith(".")

    fun normalizeRelative(path: String, rootPath: String): String {
        val root = rootPath.replace('\\', '/').trimEnd('/')
        val p = path.replace('\\', '/')
        return when {
            p == root -> ""
            root.isNotEmpty() && p.startsWith("$root/") -> p.substring(root.length + 1)
            else -> p.trimStart('/')
        }
    }

    /** 폴더 안으로 내려갈지 판단합니다. 숨김 폴더 · Android/data · Android/obb 는 false입니다. */
    fun shouldSkipDirectory(name: String, relativePath: String): Boolean {
        if (isHiddenName(name)) return true
        if (name in EXCLUDED_DIR_NAMES) return true
        val rel = relativePath.replace('\\', '/').trim('/')
        return rel in EXCLUDED_RELATIVE_DIRS
    }

    /** 스캔 결과에 넣지 않을 파일인지 판단합니다. 숨김 파일 · 보호 영역 안 파일은 true입니다. */
    fun shouldSkipFile(name: String, relativePath: String): Boolean {
        if (isHiddenName(name)) return true
        return isProtectedRelative(relativePath)
    }

    private fun isProtectedRelative(relativePath: String): Boolean {
        val rel = relativePath.replace('\\', '/').trim('/')
        if (rel.isEmpty()) return true
        val parts = rel.split('/')
        if (parts.any { it.startsWith(".") }) return true
        if (parts.any { it in EXCLUDED_DIR_NAMES }) return true
        if (rel == "Android/data" || rel.startsWith("Android/data/")) return true
        if (rel == "Android/obb" || rel.startsWith("Android/obb/")) return true
        return false
    }

    /** 삭제 전 안전 확인입니다. 루트 밖 · 시스템 경로 · 보호 영역 · 숨김 경로면 true(삭제 금지)입니다. */
    fun isProtectedPath(path: String, rootPath: String): Boolean {
        val p = path.replace('\\', '/')
        val root = rootPath.replace('\\', '/').trimEnd('/')
        if (p.isBlank() || p == "/" || root.isEmpty()) return true
        if (p == root || !p.startsWith("$root/")) return true
        if (PROTECTED_ROOTS.any { p == it || p.startsWith("$it/") }) return true
        return isProtectedRelative(normalizeRelative(p, root))
    }

    data class Config(
        val maxDepth: Int = MAX_DEPTH,
        val maxFiles: Int = MAX_FILES,
        val progressEveryFiles: Int = 250,
        val junk: JunkScanConfig = JunkScanConfig()
    )

    data class ScanResult(
        val entries: List<FileEntry>,
        val junk: JunkReport,
        val duplicates: DuplicateReport,
        val visitedFiles: Int,
        val visitedDirs: Int,
        val skippedDirs: Int,
        val skippedHidden: Int,
        val truncated: Boolean,
        val cancelled: Boolean,
        val totalBytes: Long,
        val sentence: String
    )

    /** 파일 하나의 SHA-256입니다. 읽기 전용 · 최대 200MB · 취소하면 null입니다. */
    fun sha256OfFile(file: File, cancelled: () -> Boolean = { false }): String? {
        return try {
            if (!file.isFile || file.length() > 200L * 1024 * 1024) return null
            FileInputStream(file).use { ins ->
                val md = MessageDigest.getInstance("SHA-256")
                val buf = ByteArray(64 * 1024)
                while (true) {
                    if (cancelled()) return null
                    val n = ins.read(buf)
                    if (n < 0) break
                    if (n > 0) md.update(buf, 0, n)
                }
                val digest = md.digest()
                val chars = "0123456789abcdef".toCharArray()
                val sb = StringBuilder(digest.size * 2)
                for (b in digest) {
                    val v = b.toInt() and 0xFF
                    sb.append(chars[v ushr 4]).append(chars[v and 0x0F])
                }
                sb.toString()
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun isSymlink(file: File): Boolean = try {
        Files.isSymbolicLink(file.toPath())
    } catch (_: Exception) {
        false
    }

    private fun staysUnderRoot(file: File, canonicalRoot: String): Boolean = try {
        val c = file.canonicalPath
        c == canonicalRoot || c.startsWith(canonicalRoot.trimEnd('/') + "/")
    } catch (_: Exception) {
        false
    }

    private fun listChildren(dir: File): Array<File>? = try {
        dir.listFiles()
    } catch (_: Exception) {
        null
    }

    /**
     * rootPath 아래를 읽기 전용으로 훑습니다.
     * @param sha256Of 중복 후보 파일의 SHA-256을 돌려주는 함수입니다(읽지 못하면 null).
     * @param isCancelled true를 돌려주면 그 자리에서 멈추고 cancelled=true로 결과를 돌려줍니다.
     * @param onProgress progressEveryFiles개 파일마다 지금까지 확인한 파일 수를 알립니다.
     */
    fun scan(
        rootPath: String,
        nowMillis: Long,
        config: Config = Config(),
        sha256Of: (String) -> String? = { path -> sha256OfFile(File(path)) },
        isCancelled: () -> Boolean = { false },
        onProgress: (Int) -> Unit = {}
    ): ScanResult {
        val root = File(rootPath)
        val canonicalRoot = try {
            root.canonicalPath
        } catch (_: Exception) {
            root.absolutePath
        }
        val entries = ArrayList<FileEntry>()
        var visitedFiles = 0
        var visitedDirs = 0
        var skippedDirs = 0
        var skippedHidden = 0
        var truncated = false
        var cancelled = false

        val stack = ArrayDeque<Pair<File, Int>>()
        if (root.isDirectory && root.exists()) stack.addLast(root to 0)

        loop@ while (stack.isNotEmpty()) {
            if (isCancelled()) {
                cancelled = true
                break
            }
            val (dir, depth) = stack.removeLast()
            visitedDirs++
            val children = listChildren(dir)
            if (children == null) {
                skippedDirs++
                continue
            }
            val sorted = try {
                children.sortedBy { it.name }
            } catch (_: Exception) {
                children.toList()
            }
            val dirRel = normalizeRelative(dir.absolutePath, rootPath)
            val dirRelPrefix = if (dirRel.isEmpty()) "" else "$dirRel/"
            for (child in sorted) {
                if (isCancelled()) {
                    cancelled = true
                    break@loop
                }
                val name = child.name
                if (isHiddenName(name)) {
                    skippedHidden++
                    continue
                }
                val rel = dirRelPrefix + name
                val isDir = try {
                    child.isDirectory
                } catch (_: Exception) {
                    false
                }
                if (isDir) {
                    if (shouldSkipDirectory(name, rel)) {
                        skippedDirs++
                        continue
                    }
                    if (isSymlink(child) || !staysUnderRoot(child, canonicalRoot)) {
                        skippedDirs++
                        continue
                    }
                    if (depth + 1 > config.maxDepth) {
                        skippedDirs++
                        continue
                    }
                    stack.addLast(child to depth + 1)
                } else {
                    if (shouldSkipFile(name, rel)) {
                        skippedHidden++
                        continue
                    }
                    if (isSymlink(child) || !staysUnderRoot(child, canonicalRoot)) continue
                    if (visitedFiles >= config.maxFiles) {
                        truncated = true
                        break@loop
                    }
                    val size = try {
                        child.length()
                    } catch (_: Exception) {
                        0L
                    }
                    val modified = try {
                        child.lastModified()
                    } catch (_: Exception) {
                        0L
                    }
                    entries.add(FileEntry(child.absolutePath, name, size, modified, isDirectory = false))
                    visitedFiles++
                    if (config.progressEveryFiles > 0 && visitedFiles % config.progressEveryFiles == 0) {
                        onProgress(visitedFiles)
                    }
                }
            }
        }

        val stopped = "전체 폴더 검사를 중단했습니다."
        val junk = if (cancelled) {
            JunkReport(emptyList(), 0L, emptyMap(), stopped)
        } else {
            JunkScanner.scan(entries, nowMillis, config.junk)
        }
        val duplicates = if (cancelled) {
            DuplicateReport(emptyList(), 0L, stopped)
        } else {
            DuplicateFinder.find(entries) { path -> if (isCancelled()) null else sha256Of(path) }
        }
        val totalBytes = entries.sumOf { it.sizeBytes }
        val sentence = when {
            cancelled -> stopped
            truncated -> "전체 폴더에서 파일 $visitedFiles" + "개까지 확인했습니다(안전 상한 ${config.maxFiles}개)."
            else -> "전체 폴더에서 파일 $visitedFiles" + "개를 확인했습니다."
        }
        return ScanResult(
            entries = entries,
            junk = junk,
            duplicates = duplicates,
            visitedFiles = visitedFiles,
            visitedDirs = visitedDirs,
            skippedDirs = skippedDirs,
            skippedHidden = skippedHidden,
            truncated = truncated,
            cancelled = cancelled,
            totalBytes = totalBytes,
            sentence = sentence
        )
    }
}
