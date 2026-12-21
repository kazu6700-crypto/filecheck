package com.brinworks.filecheck.platform

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.storage.StorageManager
import com.brinworks.filecheck.engine.IssueCode
import com.brinworks.filecheck.engine.RandomAccess
import com.brinworks.filecheck.engine.Reason
import com.brinworks.filecheck.engine.ScanSource
import com.brinworks.filecheck.engine.SourceException
import com.brinworks.filecheck.engine.SourceItem
import java.io.File
import java.io.FileInputStream
import java.io.FileNotFoundException
import java.io.IOException
import java.io.InputStream
import java.io.RandomAccessFile

/** 폰 저장소 전체를 읽기 전용으로 훑는 소스. MANAGE_EXTERNAL_STORAGE(또는 API 29 이하 저장소 권한)가 필요하다. */
class StorageSource(private val context: Context) : ScanSource {

    override fun roots(): List<SourceItem> {
        val list = mutableListOf<SourceItem>()
        val primary = Environment.getExternalStorageDirectory()
        if (primary != null && primary.exists()) {
            list.add(SourceItem(id = primary.absolutePath, name = "내 저장소", isDirectory = true))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                val sm = context.getSystemService(StorageManager::class.java)
                sm?.storageVolumes?.forEach { vol ->
                    if (!vol.isPrimary && vol.state == Environment.MEDIA_MOUNTED) {
                        val dir = vol.directory
                        if (dir != null && dir.exists() && list.none { it.id == dir.absolutePath }) {
                            list.add(SourceItem(id = dir.absolutePath, name = "SD 카드", isDirectory = true))
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        if (list.isEmpty()) throw SourceException(IssueCode.ROOT_UNAVAILABLE)
        return list
    }

    override fun listChildren(dir: SourceItem): List<SourceItem> {
        val f = File(dir.id)
        val arr: Array<File>? = try {
            f.listFiles()
        } catch (e: SecurityException) {
            throw SourceException(Reason.PERMISSION_REVOKED, cause = e)
        }
        if (arr == null) throw SourceException(IssueCode.FOLDER_LIST_FAILED)
        val result = ArrayList<SourceItem>(arr.size)
        for (c in arr) {
            val isDir = try {
                c.isDirectory
            } catch (_: Exception) {
                false
            }
            val restricted = isDir && isRestricted(c.absolutePath)
            result.add(
                SourceItem(
                    id = c.absolutePath,
                    name = c.name,
                    isDirectory = isDir,
                    sizeBytes = if (isDir) null else try {
                        c.length()
                    } catch (_: Exception) {
                        null
                    },
                    restrictedReason = if (restricted) "시스템 제한 영역" else null
                )
            )
        }
        return result
    }

    private fun isRestricted(path: String): Boolean {
        val p = path.replace('\\', '/')
        return p.endsWith("/Android/data") || p.endsWith("/Android/obb") ||
            p.contains("/Android/data/") || p.contains("/Android/obb/")
    }

    override fun readPrefix(item: SourceItem, maxBytes: Int): ByteArray {
        try {
            FileInputStream(item.id).use { ins ->
                val out = ByteArray(maxBytes)
                var off = 0
                while (off < maxBytes) {
                    val n = ins.read(out, off, maxBytes - off)
                    if (n < 0) break
                    off += n
                }
                return if (off == out.size) out else out.copyOf(off)
            }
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
            return FileInputStream(item.id)
        } catch (e: SecurityException) {
            throw SourceException(Reason.PERMISSION_REVOKED, cause = e)
        } catch (e: FileNotFoundException) {
            throw SourceException(Reason.OPEN_FAILED, cause = e)
        }
    }

    override fun randomAccess(item: SourceItem): RandomAccess? {
        val raf = try {
            RandomAccessFile(item.id, "r")
        } catch (_: Exception) {
            return null
        }
        return object : RandomAccess {
            override fun length(): Long = raf.length()
            override fun read(offset: Long, length: Int): ByteArray {
                if (offset < 0 || length <= 0) return ByteArray(0)
                raf.seek(offset)
                val buf = ByteArray(length)
                var off = 0
                while (off < length) {
                    val n = raf.read(buf, off, length - off)
                    if (n < 0) break
                    off += n
                }
                return if (off == buf.size) buf else buf.copyOf(off)
            }

            override fun close() {
                try {
                    raf.close()
                } catch (_: Exception) {
                }
            }
        }
    }
}
