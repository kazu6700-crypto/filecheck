package com.brinworks.filecheck

import com.brinworks.filecheck.engine.FullFolderScanner
import com.brinworks.filecheck.engine.JunkCategory
import com.brinworks.filecheck.engine.JunkScanConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.After
import org.junit.Test
import java.io.File

/**
 * V6.6 클리너 '전체 폴더 정리 후보 찾기' 스캐너 검증.
 *
 * - 기존 클리너 분류 기준(JunkScanner) 그대로 임시·오래된 다운로드·대용량·오래된·빈·설치 파일 분류
 * - SHA-256 중복 파일 묶음
 * - Android/data · Android/obb · .thumbnails · 숨김 폴더/파일 제외, Android/media 는 포함
 * - 삭제 금지 경로(보호 영역 · 시스템 경로 · 루트 밖 · 숨김 경로)
 * - 최대 파일 수(안전 상한) · 최대 깊이 · 취소 · 진행 콜백
 */
class FullFolderScannerTest {

    // JUnit TemporaryFolder(/tmp/...) 아래에서는 JunkScanner의 '/tmp/' 경로 단서에 걸리므로
    // 프로젝트 build 폴더 안에 시험용 저장소 루트를 따로 만듭니다.
    private val root: File = File("build/v66-scan-test-${System.nanoTime()}").absoluteFile.apply { mkdirs() }

    @After
    fun cleanup() {
        root.deleteRecursively()
    }

    private val now = System.currentTimeMillis()
    private val sha: (String) -> String? = { path -> FullFolderScanner.sha256OfFile(File(path)) }

    private fun write(path: String, bytes: ByteArray, ageDays: Long = 0): File {
        val f = File(root, path)
        f.parentFile?.mkdirs()
        f.writeBytes(bytes)
        if (ageDays > 0) {
            f.setLastModified(now - ageDays * 24L * 60 * 60 * 1000)
        }
        return f
    }

    @Test
    fun scan_classifiesJunkWithExistingCleanerRules() {
        write("Download/old.pdf", ByteArray(2048) { 1 }, ageDays = 120)
        write("misc/scratch.tmp", ByteArray(16), ageDays = 0)
        write("misc/app.apk", ByteArray(1024) { 2 }, ageDays = 0)
        write("misc/empty.txt", ByteArray(0), ageDays = 0)
        write("misc/ancient.dat", ByteArray(300) { 3 }, ageDays = 200)
        write("misc/keep.jpg", ByteArray(100) { 4 }, ageDays = 5)

        val config = FullFolderScanner.Config(
            junk = JunkScanConfig(
                largeThresholdBytes = 1000,
                oldThresholdMillis = 180L * 24 * 60 * 60 * 1000,
                downloadOldThresholdMillis = 90L * 24 * 60 * 60 * 1000
            )
        )
        val res = FullFolderScanner.scan(root.absolutePath, now, config, sha)
        assertFalse("취소되지 않아야 합니다", res.cancelled)
        assertFalse("상한에 닿지 않아야 합니다", res.truncated)
        assertEquals(6, res.visitedFiles)
        assertEquals(6, res.entries.size)

        val byName = res.junk.items.associateBy { it.entry.name }
        assertTrue(
            "오래된 다운로드 + 대용량",
            byName["old.pdf"]!!.categories.containsAll(setOf(JunkCategory.DOWNLOAD_OLD, JunkCategory.LARGE))
        )
        assertTrue("임시 확장자", byName["scratch.tmp"]!!.categories.contains(JunkCategory.TEMP))
        assertTrue("설치 파일", byName["app.apk"]!!.categories.contains(JunkCategory.INSTALLER))
        assertTrue("빈 파일", byName["empty.txt"]!!.categories.contains(JunkCategory.EMPTY))
        assertTrue("오래된 파일", byName["ancient.dat"]!!.categories.contains(JunkCategory.OLD))
        assertFalse("최근 파일은 정리 후보가 아닙니다", byName.containsKey("keep.jpg"))
        assertTrue("결과 경로는 절대 경로", res.entries.all { it.path.startsWith(root.absolutePath) })
    }

    @Test
    fun scan_findsDuplicatesBySha256() {
        write("a/one.bin", "same-content".toByteArray(), ageDays = 10)
        write("b/two.bin", "same-content".toByteArray(), ageDays = 5)
        write("c/three.bin", "same-content".toByteArray(), ageDays = 1)
        write("d/other.bin", "other-conten".toByteArray(), ageDays = 2)

        val res = FullFolderScanner.scan(root.absolutePath, now, sha256Of = sha)
        assertEquals(1, res.duplicates.groups.size)
        val g = res.duplicates.groups.first()
        assertEquals(3, g.files.size)
        assertEquals("가장 먼저 수정된 파일을 남기기로 권합니다", "one.bin", g.suggestedKeep.name)
        assertEquals(2 * "same-content".toByteArray().size.toLong(), g.reclaimableBytes)
        assertTrue("크기만 같고 내용이 다르면 중복이 아닙니다", g.files.none { it.name == "other.bin" })
    }

    @Test
    fun scan_skipsProtectedAreasAndHiddenFiles() {
        write("Android/data/com.example/cache.tmp", ByteArray(10), ageDays = 1)
        write("Android/obb/com.example/game.apk", ByteArray(10), ageDays = 1)
        write("Android/media/com.example/keep.tmp", ByteArray(10), ageDays = 1)
        write("DCIM/.thumbnails/thumb.jpg", ByteArray(10), ageDays = 1)
        write(".hidden/secret.tmp", ByteArray(10), ageDays = 1)
        write("Download/.nomedia", ByteArray(0), ageDays = 1)
        write("Download/visible.tmp", ByteArray(10), ageDays = 1)

        val res = FullFolderScanner.scan(root.absolutePath, now, sha256Of = sha)
        val names = res.entries.map { it.name }.toSet()
        assertTrue("Android/media 는 검사합니다", names.contains("keep.tmp"))
        assertTrue("일반 폴더 파일은 검사합니다", names.contains("visible.tmp"))
        assertFalse("Android/data 는 건너뜁니다", names.contains("cache.tmp"))
        assertFalse("Android/obb 는 건너뜁니다", names.contains("game.apk"))
        assertFalse(".thumbnails 는 건너뜁니다", names.contains("thumb.jpg"))
        assertFalse("숨김 폴더는 건너뜁니다", names.contains("secret.tmp"))
        assertFalse("숨김 파일은 건너뜁니다", names.contains(".nomedia"))
        assertTrue("Android/data · Android/obb 두 폴더를 건너뜁니다", res.skippedDirs >= 2)
        assertTrue("숨김 폴더·파일을 건너뜁니다", res.skippedHidden >= 2)
    }

    @Test
    fun policy_blocksSystemProtectedHiddenAndOutsidePaths() {
        val root = "/storage/emulated/0"
        assertFalse(FullFolderScanner.isProtectedPath("/storage/emulated/0/Download/a.pdf", root))
        assertFalse(FullFolderScanner.isProtectedPath("/storage/emulated/0/DCIM/photo.jpg", root))
        assertFalse(FullFolderScanner.isProtectedPath("/storage/emulated/0/Android/media/com.app/a.mp4", root))
        assertTrue(FullFolderScanner.isProtectedPath("/storage/emulated/0/Android/data/com.app/cache.tmp", root))
        assertTrue(FullFolderScanner.isProtectedPath("/storage/emulated/0/Android/obb/com.app/game.apk", root))
        assertTrue(FullFolderScanner.isProtectedPath("/storage/emulated/0/DCIM/.thumbnails/t.jpg", root))
        assertTrue(FullFolderScanner.isProtectedPath("/storage/emulated/0/.secret/x", root))
        assertTrue(FullFolderScanner.isProtectedPath("/system/etc/hosts", root))
        assertTrue(FullFolderScanner.isProtectedPath("/storage/emulated/0/../0/Download/x", root))
        assertTrue(FullFolderScanner.isProtectedPath("/sdcard/Download/a.pdf", root))
        assertTrue(FullFolderScanner.isProtectedPath(root, root))
        assertTrue(FullFolderScanner.isProtectedPath("", root))

        assertTrue(FullFolderScanner.shouldSkipDirectory("data", "Android/data"))
        assertTrue(FullFolderScanner.shouldSkipDirectory("obb", "Android/obb"))
        assertTrue(FullFolderScanner.shouldSkipDirectory(".thumbnails", "DCIM/.thumbnails"))
        assertTrue(FullFolderScanner.shouldSkipDirectory(".hidden", ".hidden"))
        assertFalse(FullFolderScanner.shouldSkipDirectory("media", "Android/media"))
        assertFalse(FullFolderScanner.shouldSkipDirectory("Download", "Download"))
        assertTrue(FullFolderScanner.shouldSkipFile(".nomedia", "Download/.nomedia"))
        assertFalse(FullFolderScanner.shouldSkipFile("photo.jpg", "DCIM/photo.jpg"))
    }

    @Test
    fun scan_respectsFileCapAndReportsTruncated() {
        for (i in 1..5) write("files/f$i.tmp", ByteArray(10))

        val res = FullFolderScanner.scan(root.absolutePath, now, FullFolderScanner.Config(maxFiles = 3), sha)
        assertTrue("상한에 닿으면 truncated", res.truncated)
        assertEquals(3, res.visitedFiles)
        assertEquals(3, res.entries.size)
        assertEquals(3, res.junk.items.size)
        assertTrue(res.sentence.contains("안전 상한"))
    }

    @Test
    fun scan_canBeCancelledAndHonorsMaxDepth() {
        for (i in 1..3) write("files/f$i.tmp", ByteArray(10))
        val cancelled = FullFolderScanner.scan(root.absolutePath, now, isCancelled = { true }, sha256Of = sha)
        assertTrue("취소되면 cancelled", cancelled.cancelled)
        assertTrue(cancelled.entries.isEmpty())
        assertTrue(cancelled.junk.items.isEmpty())
        assertEquals("전체 폴더 검사를 중단했습니다.", cancelled.sentence)

        // root(0) > d1(1) > d2(2) > d3(3) > deep.tmp : maxDepth=2 이면 d3 아래는 건너뜁니다.
        write("d1/d2/d3/deep.tmp", ByteArray(10))
        write("d1/shallow.tmp", ByteArray(10))
        val depth = FullFolderScanner.scan(root.absolutePath, now, FullFolderScanner.Config(maxDepth = 2), sha)
        val names = depth.entries.map { it.name }.toSet()
        assertTrue(names.contains("shallow.tmp"))
        assertFalse("최대 깊이를 넘는 파일은 건너뜁니다", names.contains("deep.tmp"))
        assertTrue(names.contains("f1.tmp"))
    }

    @Test
    fun scan_reportsProgressEveryNFiles() {
        for (i in 1..6) write("p/f$i.tmp", ByteArray(10))
        val seen = ArrayList<Int>()
        FullFolderScanner.scan(
            root.absolutePath,
            now,
            FullFolderScanner.Config(progressEveryFiles = 2),
            sha256Of = sha,
            onProgress = { count -> seen.add(count) }
        )
        assertEquals(listOf(2, 4, 6), seen)
    }

    @Test
    fun sha256OfFile_matchesKnownDigestAndCancels() {
        val f = write("hash/hello.txt", "hello".toByteArray())
        assertEquals(
            "2cf24dba5fb0a30e26e83b2ac5b9e29e1b161e5c1fa7425e73043362938b9824",
            FullFolderScanner.sha256OfFile(f)
        )
        assertNull("취소하면 null", FullFolderScanner.sha256OfFile(f, cancelled = { true }))
    }
}
