package com.brinworks.filecheck.platform

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.brinworks.filecheck.engine.FileEntry
import com.brinworks.filecheck.platform.FileHashing
import java.io.FileInputStream

/**
 * V4 클리너·파일 탭에서 쓰는 SAF 기반 파일 열거·해시·삭제 도우미입니다.
 * 모두 사용자가 폴더를 직접 고른 뒤 그 안에서만 동작하며, 삭제는
 * 사용자가 항목을 골라 확인한 경우에만 호출됩니다.
 */
object SafFileOps {

    private const val FLAG_VIRTUAL_DOCUMENT = 0x200
    private const val FLAG_SUPPORTS_DELETE = 0x40

    /** 폴더 하나를 재귀로 훑어 FileEntry 목록과 문서 id 표를 돌려줍니다. */
    fun listEntries(
        context: Context,
        treeUri: Uri,
        maxNodes: Int = 3000
    ): List<Pair<FileEntry, String>> {
        val resolver = context.contentResolver
        val rootId = DocumentsContract.getTreeDocumentId(treeUri)
        val out = ArrayList<Pair<FileEntry, String>>()
        val queue = ArrayDeque<String>()
        queue.add(rootId)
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
                resolver.query(childrenUri, projection, null, null, null)?.use { c ->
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
