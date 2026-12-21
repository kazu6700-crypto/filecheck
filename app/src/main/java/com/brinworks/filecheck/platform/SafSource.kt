package com.brinworks.filecheck.platform

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.brinworks.filecheck.engine.IssueCode
import com.brinworks.filecheck.engine.Reason
import com.brinworks.filecheck.engine.ScanSource
import com.brinworks.filecheck.engine.SourceException
import com.brinworks.filecheck.engine.SourceItem
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream

/** 보조 옵션: SAF로 고른 폴더 하나만 읽기 전용으로 훑는 소스. */
class SafSource(private val context: Context, private val treeUri: Uri) : ScanSource {

    private val resolver = context.contentResolver
    private val rootDocId: String = DocumentsContract.getTreeDocumentId(treeUri)

    override fun roots(): List<SourceItem> {
        val name = queryDisplayName() ?: "선택한 폴더"
        return listOf(SourceItem(id = rootDocId, name = name, isDirectory = true))
    }

    private fun queryDisplayName(): String? {
        return try {
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            resolver.query(docUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        } catch (_: Exception) {
            null
        }
    }

    override fun listChildren(dir: SourceItem): List<SourceItem> {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, dir.id)
        val out = ArrayList<SourceItem>()
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_FLAGS
        )
        try {
            val cursor = resolver.query(childrenUri, projection, null, null, null)
                ?: throw SourceException(IssueCode.FOLDER_LIST_FAILED)
            cursor.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0) ?: continue
                    val name = c.getString(1) ?: continue
                    val mime = c.getString(2) ?: ""
                    val size = if (c.isNull(3)) null else c.getLong(3)
                    val flags = if (c.isNull(4)) 0 else c.getInt(4)
                    val isDir = mime == DocumentsContract.Document.MIME_TYPE_DIR
                    val virtual = !isDir && (flags and FLAG_VIRTUAL_DOCUMENT) != 0
                    out.add(
                        SourceItem(
                            id = id,
                            name = name,
                            isDirectory = isDir,
                            sizeBytes = size,
                            restrictedReason = if (virtual) Reason.VIRTUAL_DOCUMENT else null
                        )
                    )
                }
            }
        } catch (e: SourceException) {
            throw e
        } catch (e: SecurityException) {
            throw SourceException(Reason.PERMISSION_REVOKED, cause = e)
        } catch (e: Exception) {
            throw SourceException(IssueCode.FOLDER_LIST_FAILED, cause = e)
        }
        return out
    }

    override fun readPrefix(item: SourceItem, maxBytes: Int): ByteArray {
        try {
            val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, item.id)
            resolver.openInputStream(uri).use { ins ->
                if (ins == null) throw SourceException(Reason.OPEN_FAILED)
                val out = ByteArray(maxBytes)
                var off = 0
                while (off < maxBytes) {
                    val n = ins.read(out, off, maxBytes - off)
                    if (n < 0) break
                    off += n
                }
                return if (off == out.size) out else out.copyOf(off)
            }
        } catch (e: SourceException) {
            throw e
        } catch (e: SecurityException) {
            throw SourceException(Reason.PERMISSION_REVOKED, cause = e)
        } catch (e: FileNotFoundException) {
            throw SourceException(Reason.OPEN_FAILED, cause = e)
        } catch (e: IOException) {
            throw SourceException(Reason.READ_FAILED, cause = e)
        }
    }

    override fun openStream(item: SourceItem): InputStream {
        try {
            val uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, item.id)
            return resolver.openInputStream(uri) ?: throw SourceException(Reason.OPEN_FAILED)
        } catch (e: SourceException) {
            throw e
        } catch (e: SecurityException) {
            throw SourceException(Reason.PERMISSION_REVOKED, cause = e)
        } catch (e: FileNotFoundException) {
            throw SourceException(Reason.OPEN_FAILED, cause = e)
        } catch (e: IOException) {
            throw SourceException(Reason.READ_FAILED, cause = e)
        }
    }

    companion object {
        private const val FLAG_VIRTUAL_DOCUMENT = 0x200
        const val SUPPORTED_AUTHORITY = "com.android.externalstorage.documents"
    }
}
