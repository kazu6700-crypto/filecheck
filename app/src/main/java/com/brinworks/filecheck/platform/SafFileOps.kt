package com.brinworks.filecheck.platform

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.brinworks.filecheck.engine.FileEntry

/**
 * V4 클리너·파일 탭에서 쓰는 SAF 기반 파일 열거·해시·삭제 도우미입니다.
 * 모두 사용자가 폴더를 직접 고른 뒤 그 안에서만 동작하며, 삭제는
 * 사용자가 항목을 골라 확인한 경우에만 호출됩니다.
 */
object SafFileOps {

    private const val FLAG_VIRTUAL_DOCUMENT = 0x200

    /** 고른 폴더(트리)의 최상위 문서 id입니다. 예: "primary:Download" */
    fun treeRootDocId(treeUri: Uri): String = DocumentsContract.getTreeDocumentId(treeUri)

    /** 고른 폴더의 최상위 경로 표기입니다. 예: "/primary/Download" */
    fun rootPath(treeUri: Uri): String = "/" + treeRootDocId(treeUri).replace(':', '/')

    /** 고른 폴더의 표시 이름입니다. 예: "Download" */
    fun treeRootName(treeUri: Uri): String {
        val id = treeRootDocId(treeUri)
        return id.substringAfter(':', id).substringAfterLast('/').ifBlank { id }
    }

    /** 폴더 하나의 바로 아래 자식(폴더 포함)을 돌려줍니다. */
    fun listChildren(
        context: Context,
        treeUri: Uri,
        dirDocId: String
    ): List<Pair<FileEntry, String>> {
        val out = ArrayList<Pair<FileEntry, String>>()
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_FLAGS
        )
        try {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2) ?: ""
                    val size = if (c.isNull(3)) 0L else c.getLong(3)
                    val modified = if (c.isNull(4)) 0L else c.getLong(4)
                    val flags = if (c.isNull(5)) 0 else c.getInt(5)
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    if (!isDir && (flags and FLAG_VIRTUAL_DOCUMENT) != 0) continue
                    out.add(
                        FileEntry(
                            path = pathOf(id, name),
                            name = name,
                            sizeBytes = size,
                            modifiedAtMillis = modified,
                            isDirectory = isDir
                        ) to id
                    )
                }
            }
        } catch (_: Exception) {
            // 읽지 못한 폴더는 빈 목록으로 둡니다.
        }
        return out
    }

    /**
     * 폴더 하나를 재귀로 훑어 파일(폴더 제외) FileEntry 목록과 문서 id 표를 돌려줍니다.
     * startDocId를 주면 그 폴더 아래만 훑습니다(파일 탭 검색에 사용).
     */
    fun listEntries(
        context: Context,
        treeUri: Uri,
        maxNodes: Int = 3000,
        startDocId: String = treeRootDocId(treeUri)
    ): List<Pair<FileEntry, String>> {
        val out = ArrayList<Pair<FileEntry, String>>()
        val queue = ArrayDeque<String>()
        queue.add(startDocId)
        var visited = 0
        while (queue.isNotEmpty() && visited < maxNodes) {
            val dirId = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dirId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE,
                DocumentsContract.Document.COLUMN_LAST_MODIFIED,
                DocumentsContract.Document.COLUMN_FLAGS
            )
            try {
                context.contentResolver.query(childrenUri, projection, null, null, null)?.use { c ->
                    while (c.moveToNext() && visited < maxNodes) {
                        val id = c.getString(0) ?: continue
                        val name = c.getString(1) ?: continue
                        val mime = c.getString(2) ?: ""
                        val size = if (c.isNull(3)) 0L else c.getLong(3)
                        val modified = if (c.isNull(4)) 0L else c.getLong(4)
                        val flags = if (c.isNull(5)) 0 else c.getInt(5)
                        val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                        if (isDir) {
                            queue.add(id)
                        } else if ((flags and FLAG_VIRTUAL_DOCUMENT) == 0) {
                            out.add(
                                FileEntry(
                                    path = pathOf(id, name),
                                    name = name,
                                    sizeBytes = size,
                                    modifiedAtMillis = modified,
                                    isDirectory = false
                                ) to id
                            )
                        }
                        visited++
                    }
                }
            } catch (_: Exception) {
                // 읽지 못한 폴더는 건너뜁니다.
            }
        }
        return out
    }

    private fun pathOf(docId: String, name: String): String {
        val rel = docId.replace(':', '/')
        return if (rel.endsWith("/$name")) "/$rel" else "/$rel/$name"
    }

    /** 문서의 SHA-256 해시입니다. 읽지 못하면 null입니다. */
    fun sha256(context: Context, treeUri: Uri, docId: String): String? {
        return try {
            val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.openInputStream(uri)?.use { ins ->
                FileHashing.sha256Stream(ins)
            }
        } catch (_: Exception) {
            null
        }
    }

    /** 사용자가 확인한 문서 하나를 삭제합니다. */
    fun delete(context: Context, treeUri: Uri, docId: String): Boolean {
        return try {
            val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            DocumentsContract.deleteDocument(context.contentResolver, uri)
        } catch (_: Exception) {
            false
        }
    }
}
