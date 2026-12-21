package com.brinworks.filecheck.engine

import java.io.InputStream
import java.security.MessageDigest
import java.util.ArrayDeque

/**
 * 읽기 전용 검사 엔진.
 * Android 화면·네트워크·파일 쓰기에 의존하지 않는다. 테스트에서는 가짜 ScanSource를 넣는다.
 */
object ScanEngine {

    private class IssueAcc {
        var count = 0
        var message = ""
    }

    private data class DirTask(val item: SourceItem, val depth: Int, val displayPath: String)

    private val HEX_CHARS = "0123456789abcdef".toCharArray()

    fun scan(
        source: ScanSource,
        limits: Limits = Limits(),
        cancel: ScanCancellation = NoCancellation,
        signatures: SignatureSet? = null,
        onProgress: (ScanProgress) -> Unit = {},
        onFileResult: (FileResult) -> Unit = {},
        clock: () -> Long = System::currentTimeMillis
    ): ScanReport {
        val startedAt = clock()
        val issues = LinkedHashMap<String, IssueAcc>()
        val skipped = LinkedHashMap<String, Int>()

        fun addIssue(code: String, message: String) {
            val a = issues.getOrPut(code) { IssueAcc() }
            if (a.count == 0) a.message = message
            a.count++
        }

        fun addSkip(reason: String) {
            skipped[reason] = (skipped[reason] ?: 0) + 1
        }

        fun skipTotal(): Int = skipped.values.sum()

        val roots: List<SourceItem> = try {
            source.roots()
        } catch (e: SourceException) {
            emptyList()
        } catch (e: Exception) {
            emptyList()
        }
        if (roots.isEmpty()) {
            addIssue(IssueCode.ROOT_UNAVAILABLE, "저장소 위치를 열 수 없습니다.")
            return ScanReport(
                status = ScanStatus.FAILED,
                coverage = Coverage(0, 0, 0, 0, false),
                files = emptyList(),
                issues = issues.map { Issue(it.key, it.value.message, it.value.count) },
                startedAtMillis = startedAt,
                finishedAtMillis = clock(),
                rootLabels = emptyList(),
                signatureVersion = signatures?.version,
                signatureGeneratedAt = signatures?.generatedAt,
                signatureCount = signatures?.count ?: 0,
                skippedByReason = skipped,
                limits = limits
            )
        }

        val rootLabels = roots.map { source.rootLabel(it) }
        val queue = ArrayDeque<DirTask>()
        val visitedDirs = HashSet<String>()
        val seenFiles = HashSet<String>()
        for (r in roots) {
            if (visitedDirs.add(r.id)) queue.add(DirTask(r, 0, source.rootLabel(r)))
        }

        val files = ArrayList<FileResult>()
        var discovered = 0
        var checked = 0
        var notChecked = 0
        var pending = 0
        var nodesSeen = 0
        var enumerationComplete = true
        var cancelled = false
        var rootFailed = 0
        var rowCounter = 0

        fun progress(phase: String, path: String?, bytes: Long = 0) {
            onProgress(ScanProgress(phase, discovered, checked, notChecked, skipTotal(), path, bytes))
        }

        fun notCheckedResult(displayPath: String, item: SourceItem, reason: String, bytes: Int): FileResult =
            FileResult(
                rowId = "f-${rowCounter++}",
                displayPath = displayPath,
                sizeBytes = item.sizeBytes,
                state = FileState.NOT_CHECKED,
                bytesExamined = bytes,
                evidence = emptyList(),
                reasonCode = reason
            )

        fun processFile(item: SourceItem, displayPath: String): FileResult {
            val prefix: ByteArray = try {
                source.readPrefix(item, limits.prefixBytes)
            } catch (e: SourceException) {
                return notCheckedResult(displayPath, item, e.code, 0)
            } catch (e: SecurityException) {
                return notCheckedResult(displayPath, item, Reason.PERMISSION_REVOKED, 0)
            } catch (e: Exception) {
                return notCheckedResult(displayPath, item, Reason.OPEN_FAILED, 0)
            }

            val assessment = FormatDetector.assess(item.name, prefix)
            val evidence = mutableListOf(Evidence(assessment.evidenceCode, assessment.detail))
            var hashChecked = false
            var sigMatch = false
            var hashPrefix: String? = null
            var apkSigned: Boolean? = null

            if (assessment.evidenceCode != Ev.EMPTY_FILE) {
                if (signatures != null && signatures.count > 0) {
                    val size = item.sizeBytes
                    if (size != null && size > limits.maxHashBytes) {
                        evidence.add(
                            Evidence(
                                Ev.SIGNATURE_SKIPPED_SIZE,
                                "파일 크기 ${formatByteSize(size)}가 대조 한도 ${formatByteSize(limits.maxHashBytes)}를 넘어 SHA-256 대조를 건너뜁니다."
                            )
                        )
                        addSkip(Ev.SIGNATURE_SKIPPED_SIZE)
                    } else {
                        val stream: InputStream = try {
                            source.openStream(item)
                        } catch (e: SourceException) {
                            return notCheckedResult(displayPath, item, e.code, prefix.size)
                        } catch (e: SecurityException) {
                            return notCheckedResult(displayPath, item, Reason.PERMISSION_REVOKED, prefix.size)
                        } catch (e: Exception) {
                            return notCheckedResult(displayPath, item, Reason.OPEN_FAILED, prefix.size)
                        }
                        val hash: String? = try {
                            stream.use {
                                sha256Hex(it, cancel) { bytes -> progress("HASHING", displayPath, bytes) }
                            }
                        } catch (e: SecurityException) {
                            return notCheckedResult(displayPath, item, Reason.PERMISSION_REVOKED, prefix.size)
                        } catch (e: Exception) {
                            return notCheckedResult(displayPath, item, Reason.READ_FAILED, prefix.size)
                        }
                        if (hash == null) {
                            return FileResult(
                                rowId = "f-${rowCounter++}",
                                displayPath = displayPath,
                                sizeBytes = item.sizeBytes,
                                state = FileState.PENDING,
                                bytesExamined = prefix.size,
                                evidence = evidence,
                                reasonCode = Reason.USER_CANCELLED,
                                detectedLabel = assessment.detectedLabel,
                                expectedLabel = assessment.expectedLabel,
                                matchedFormat = assessment.matched
                            )
                        }
                        hashChecked = true
                        if (signatures.contains(hash)) {
                            sigMatch = true
                            hashPrefix = hash.take(12)
                            evidence.add(
                                Evidence(
                                    Ev.SIGNATURE_MATCH,
                                    "SHA-256 ${hash.take(16)}… 이 목록(${signatures.version}, 생성 ${signatures.generatedAt})과 일치합니다."
                                )
                            )
                        }
                    }
                }

                if (item.name.endsWith(".apk", ignoreCase = true)) {
                    val ra = try {
                        source.randomAccess(item)
                    } catch (e: Exception) {
                        null
                    }
                    if (ra != null) {
                        try {
                            val (res, detail) = ApkInspector.inspect(ra)
                            when (res) {
                                ApkInspector.Result.SIGNED -> {
                                    apkSigned = true
                                    evidence.add(Evidence(Ev.APK_SIGNED, detail))
                                }

                                ApkInspector.Result.UNSIGNED -> {
                                    apkSigned = false
                                    evidence.add(Evidence(Ev.APK_UNSIGNED, detail))
                                }

                                ApkInspector.Result.UNKNOWN -> Unit
                            }
                        } catch (_: Exception) {
                            // 서명 확인 불가: 근거를 남기지 않는다.
                        } finally {
                            try {
                                ra.close()
                            } catch (_: Exception) {
                            }
                        }
                    }
                }
            }

            return FileResult(
                rowId = "f-${rowCounter++}",
                displayPath = displayPath,
                sizeBytes = item.sizeBytes,
                state = FileState.CHECKED,
                bytesExamined = prefix.size,
                evidence = evidence,
                reasonCode = assessment.reasonCode,
                detectedLabel = assessment.detectedLabel,
                expectedLabel = assessment.expectedLabel,
                matchedFormat = assessment.matched,
                hashChecked = hashChecked,
                signatureMatch = sigMatch,
                matchedHashPrefix = hashPrefix,
                apkSigned = apkSigned
            )
        }

        loop@ while (queue.isNotEmpty()) {
            if (cancel.isCancelled) {
                cancelled = true
                break
            }
            val task = queue.removeFirst()
            val children: List<SourceItem> = try {
                source.listChildren(task.item)
            } catch (e: SourceException) {
                if (task.depth == 0) rootFailed++
                addIssue(
                    if (e.code == Reason.PERMISSION_REVOKED) IssueCode.PERMISSION_REVOKED else IssueCode.FOLDER_LIST_FAILED,
                    if (task.depth == 0) "저장소 목록을 읽지 못했습니다: ${task.displayPath}"
                    else "폴더 목록을 읽지 못했습니다: ${task.displayPath}"
                )
                addSkip(IssueCode.FOLDER_LIST_FAILED)
                continue
            } catch (e: SecurityException) {
                if (task.depth == 0) rootFailed++
                addIssue(
                    IssueCode.PERMISSION_REVOKED,
                    if (task.depth == 0) "권한이 없어 저장소 목록을 읽지 못했습니다: ${task.displayPath}"
                    else "권한이 없어 폴더를 읽지 못했습니다: ${task.displayPath}"
                )
                addSkip(IssueCode.FOLDER_LIST_FAILED)
                continue
            } catch (e: Exception) {
                if (task.depth == 0) rootFailed++
                addIssue(IssueCode.FOLDER_LIST_FAILED, "폴더 목록을 읽지 못했습니다: ${task.displayPath}")
                addSkip(IssueCode.FOLDER_LIST_FAILED)
                continue
            }

            val sorted = children.sortedWith(compareBy<SourceItem> { !it.isDirectory }.thenBy { it.name.lowercase() })
            for (child in sorted) {
                if (cancel.isCancelled) {
                    cancelled = true
                    break@loop
                }
                val childPath = task.displayPath + "/" + child.name
                if (nodesSeen >= limits.maxNodes) {
                    enumerationComplete = false
                    addIssue(IssueCode.LIMIT_REACHED, "항목 수 한도(${limits.maxNodes}개)에 도달해 남은 항목을 확인하지 못했습니다.")
                    break@loop
                }
                if (child.isDirectory) {
                    if (child.restrictedReason != null) {
                        addIssue(IssueCode.RESTRICTED_SKIPPED, "시스템 제한 영역(Android/data, Android/obb)은 검사하지 않습니다.")
                        addSkip(IssueCode.RESTRICTED_SKIPPED)
                        continue
                    }
                    if (task.depth + 1 > limits.maxDepth) {
                        enumerationComplete = false
                        addIssue(IssueCode.MAX_DEPTH_REACHED, "폴더 깊이 한도(${limits.maxDepth}단계)를 넘어 하위 폴더를 확인하지 못했습니다.")
                        addSkip(IssueCode.MAX_DEPTH_REACHED)
                        continue
                    }
                    if (!visitedDirs.add(child.id)) continue
                    nodesSeen++
                    queue.add(DirTask(child, task.depth + 1, childPath))
                } else {
                    if (!seenFiles.add(child.id)) continue
                    nodesSeen++
                    discovered++
                    val result = if (child.restrictedReason != null) {
                        notCheckedResult(childPath, child, child.restrictedReason, 0)
                    } else {
                        processFile(child, childPath)
                    }
                    files.add(result)
                    try {
                        onFileResult(result)
                    } catch (_: Exception) {
                    }
                    when (result.state) {
                        FileState.CHECKED -> checked++
                        FileState.NOT_CHECKED -> notChecked++
                        FileState.PENDING -> pending++
                    }
                    progress("FILES", childPath)
                }
            }
        }

        if (cancelled) {
            addIssue(IssueCode.USER_CANCELLED, "사용자가 검사를 중단했습니다.")
            enumerationComplete = false
        }

        val allRootsFailed = roots.isNotEmpty() && rootFailed >= roots.size && files.isEmpty()
        val hardIssue = issues.keys.any {
            it == IssueCode.FOLDER_LIST_FAILED || it == IssueCode.PERMISSION_REVOKED ||
                it == IssueCode.LIMIT_REACHED || it == IssueCode.MAX_DEPTH_REACHED ||
                it == IssueCode.ROOT_UNAVAILABLE
        }
        val status = when {
            cancelled -> ScanStatus.CANCELLED
            allRootsFailed -> ScanStatus.FAILED
            !enumerationComplete || notChecked > 0 || hardIssue -> ScanStatus.PARTIAL
            discovered == 0 -> ScanStatus.EMPTY
            else -> ScanStatus.COMPLETED
        }
        val pendingCount = maxOf(pending, discovered - checked - notChecked)

        return ScanReport(
            status = status,
            coverage = Coverage(discovered, checked, notChecked, pendingCount, enumerationComplete),
            files = files,
            issues = issues.map { Issue(it.key, it.value.message, it.value.count) },
            startedAtMillis = startedAt,
            finishedAtMillis = clock(),
            rootLabels = rootLabels,
            signatureVersion = signatures?.version,
            signatureGeneratedAt = signatures?.generatedAt,
            signatureCount = signatures?.count ?: 0,
            skippedByReason = skipped,
            limits = limits
        )
    }

    /** 스트림 전체의 SHA-256을 계산한다. 취소되면 null. 파일 내용은 보관하지 않는다. */
    fun sha256Hex(stream: InputStream, cancel: ScanCancellation, onBytes: (Long) -> Unit = {}): String? {
        val md = MessageDigest.getInstance("SHA-256")
        val buf = ByteArray(64 * 1024)
        var total = 0L
        var lastReport = 0L
        while (true) {
            if (cancel.isCancelled) return null
            val n = stream.read(buf)
            if (n < 0) break
            if (n == 0) continue
            md.update(buf, 0, n)
            total += n
            if (total - lastReport >= 1024L * 1024L) {
                lastReport = total
                onBytes(total)
            }
        }
        val digest = md.digest()
        val sb = StringBuilder(64)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4]).append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }
}
