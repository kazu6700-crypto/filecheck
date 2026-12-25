package com.brinworks.filecheck.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanerBackendTest {

    private val now = 1_800_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    private fun file(
        path: String, size: Long, ageDays: Long = 0, isDirectory: Boolean = false
    ) = FileEntry(
        path = path,
        name = path.substringAfterLast('/'),
        sizeBytes = size,
        modifiedAtMillis = now - ageDays * day,
        isDirectory = isDirectory
    )

    // --- DuplicateFinder ---

    @Test fun duplicate_sameSizeSameHashGrouped() {
        val entries = listOf(
            file("/sdcard/DCIM/a.jpg", 1000, ageDays = 10),
            file("/sdcard/Download/a.jpg", 1000, ageDays = 1),
            file("/sdcard/DCIM/b.jpg", 2000)
        )
        val hashes = mapOf(
            "/sdcard/DCIM/a.jpg" to "AA:BB",
            "/sdcard/Download/a.jpg" to "aabb",
            "/sdcard/DCIM/b.jpg" to "ccdd"
        )
        val report = DuplicateFinder.find(entries) { hashes[it] }
        assertEquals(1, report.groups.size)
        assertEquals(1000L, report.totalReclaimableBytes)
        assertEquals("/sdcard/DCIM/a.jpg", report.groups[0].suggestedKeep.path)
    }

    @Test fun duplicate_sameSizeDifferentHashNotGrouped() {
        val entries = listOf(
            file("/sdcard/a.bin", 500), file("/sdcard/b.bin", 500)
        )
        val report = DuplicateFinder.find(entries) { path ->
            if (path.endsWith("a.bin")) "1111" else "2222"
        }
        assertTrue(report.groups.isEmpty())
    }

    @Test fun duplicate_unreadableAndZeroByteExcluded() {
        val entries = listOf(
            file("/sdcard/a.bin", 500), file("/sdcard/b.bin", 500),
            file("/sdcard/c.bin", 0), file("/sdcard/d.bin", 0)
        )
        val report = DuplicateFinder.find(entries) { null }
        assertTrue(report.groups.isEmpty())
    }

    // --- JunkScanner ---

    @Test fun junk_classifiesCategories() {
        val config = JunkScanConfig()
        assertTrue(
            JunkCategory.TEMP in JunkScanner.classify(
                file("/sdcard/Android/data/x/cache/a.tmp", 10), now, config
            )
        )
        assertTrue(
            JunkCategory.DOWNLOAD_OLD in JunkScanner.classify(
                file("/sdcard/Download/old.pdf", 10, ageDays = 100), now, config
            )
        )
        assertTrue(
            JunkCategory.LARGE in JunkScanner.classify(
                file("/sdcard/Movies/big.mp4", 200L * 1024 * 1024), now, config
            )
        )
        assertTrue(
            JunkCategory.INSTALLER in JunkScanner.classify(
                file("/sdcard/Download/app.apk", 10), now, config
            )
        )
        assertTrue(
            JunkScanner.classify(
                file("/sdcard/DCIM/new.jpg", 10, ageDays = 1), now, config
            ).isEmpty()
        )
    }

    @Test fun junk_scanTotals() {
        val report = JunkScanner.scan(
            listOf(
                file("/sdcard/Download/a.apk", 300, ageDays = 100),
                file("/sdcard/DCIM/new.jpg", 100, ageDays = 1)
            ), now
        )
        assertEquals(1, report.items.size)
        assertEquals(300L, report.totalBytes)
        assertEquals(300L, report.bytesByCategory[JunkCategory.INSTALLER])
    }

    // --- UnusedAppHelper ---

    @Test fun unused_excludesSystemAndRecentInstall() {
        val apps = listOf(
            AppUsageEntry("com.old.app", "오래된 앱", now - 120 * day, now - 200 * day),
            AppUsageEntry("com.sys.app", "시스템 앱", now - 120 * day, now - 200 * day, isSystemApp = true),
            AppUsageEntry("com.new.app", "새 앱", now - 120 * day, now - 3 * day),
            AppUsageEntry("com.used.app", "쓰는 앱", now - 1 * day, now - 200 * day)
        )
        val unused = UnusedAppHelper.findUnused(apps, now)
        assertEquals(1, unused.size)
        assertEquals("com.old.app", unused[0].app.packageName)
        assertEquals(120L, unused[0].unusedDays)
    }

    @Test fun unused_intentSpecs() {
        val uninstall = UnusedAppHelper.uninstallIntent("com.old.app")
        assertEquals("android.intent.action.DELETE", uninstall.action)
        assertEquals("package:com.old.app", uninstall.dataUri)
        val settings = UnusedAppHelper.appSettingsIntent("com.old.app")
        assertEquals(
            "android.settings.APPLICATION_DETAILS_SETTINGS", settings.action
        )
    }

    // --- FileManagerBackend ---

    @Test fun backend_sortDirsFirstAndSearch() {
        val entries = listOf(
            file("/sdcard/b.jpg", 10),
            file("/sdcard/Photos", 0, isDirectory = true),
            file("/sdcard/a.jpg", 20)
        )
        val sorted = FileManagerBackend.sort(entries, FileSort.NAME_ASC)
        assertEquals("Photos", sorted[0].name)
        assertEquals("a.jpg", sorted[1].name)
        assertEquals(2, FileManagerBackend.search(entries, "JPG").size)
        assertEquals(
            2, FileManagerBackend.filterByKind(entries, FileKind.IMAGE).size
        )
    }

    @Test fun backend_deletePlanBlocksProtected() {
        val plan = FileManagerBackend.planDelete(
            listOf(
                file("/sdcard/Download/a.apk", 100),
                file("/system/app/x.apk", 100),
                file("/sdcard/Photos", 0, isDirectory = true)
            ),
            allowedRoots = listOf("/sdcard")
        )
        assertEquals(1, plan.allowed.size)
        assertEquals(2, plan.blocked.size)
        assertEquals(100L, plan.totalBytes)
    }

    @Test fun backend_deleteRequiresConfirmation() {
        val plan = FileManagerBackend.planDelete(
            listOf(file("/sdcard/Download/a.apk", 100))
        )
        var calls = 0
        val notConfirmed = FileManagerBackend.executeDeletePlan(plan, false) {
            calls++; true
        }
        assertEquals(0, calls)
        assertTrue(notConfirmed.deletedPaths.isEmpty())
        val confirmed = FileManagerBackend.executeDeletePlan(plan, true) { true }
        assertEquals(1, confirmed.deletedPaths.size)
        assertFalse(confirmed.sentence.isEmpty())
    }

    @Test fun backend_deletePlanRespectsAllowedRoots() {
        val plan = FileManagerBackend.planDelete(
            listOf(
                file("/primary/Download/in.txt", 10),
                file("/primary/DCIM/out.jpg", 10)
            ),
            allowedRoots = listOf("/primary/Download")
        )
        assertEquals(1, plan.allowed.size)
        assertEquals("/primary/Download/in.txt", plan.allowed[0].path)
        assertEquals(1, plan.blocked.size)
    }

    @Test fun backend_sortCycleCoversAllOrdersWithLabels() {
        var sort = FileSort.NAME_ASC
        val seen = LinkedHashSet<FileSort>()
        repeat(FileSort.values().size) {
            seen.add(sort)
            sort = sort.next()
        }
        assertEquals(FileSort.values().toSet(), seen)
        assertEquals(FileSort.NAME_ASC, sort)
        assertTrue(FileSort.values().all { it.label.isNotBlank() })
    }

    @Test fun backend_sortBySizeModifiedAndBytesByKind() {
        val entries = listOf(
            file("/sdcard/a.jpg", 10, ageDays = 5),
            file("/sdcard/b.mp4", 30, ageDays = 1),
            file("/sdcard/c.pdf", 20, ageDays = 10),
            file("/sdcard/d.jpg", 5, ageDays = 1)
        )
        assertEquals("b.mp4", FileManagerBackend.sort(entries, FileSort.SIZE_DESC)[0].name)
        assertEquals("d.jpg", FileManagerBackend.sort(entries, FileSort.SIZE_ASC)[0].name)
        assertEquals("b.mp4", FileManagerBackend.sort(entries, FileSort.MODIFIED_DESC)[0].name)
        assertEquals("c.pdf", FileManagerBackend.sort(entries, FileSort.MODIFIED_ASC)[0].name)
        val byKind = FileManagerBackend.bytesByKind(entries)
        assertEquals(15L, byKind[FileKind.IMAGE])
        assertEquals(30L, byKind[FileKind.VIDEO])
        assertEquals(20L, byKind[FileKind.DOCUMENT])
    }
}
