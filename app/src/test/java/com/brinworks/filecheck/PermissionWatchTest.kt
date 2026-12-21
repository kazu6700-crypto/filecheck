package com.brinworks.filecheck

import com.brinworks.filecheck.engine.AppRecord
import com.brinworks.filecheck.engine.PermissionIncrease
import com.brinworks.filecheck.engine.PermissionLabels
import com.brinworks.filecheck.engine.PermissionSnapshot
import com.brinworks.filecheck.engine.PermissionWatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionWatchTest {

    private val now = 1_800_000_000_000L

    private fun rec(
        pkg: String = "com.example.app",
        label: String = "Example",
        system: Boolean = false,
        perms: List<String> = listOf("android.permission.CAMERA"),
        lastUpdate: Long = now
    ) = AppRecord(
        packageName = pkg, label = label, versionName = "1.0", isSystem = system,
        installer = "com.android.vending", firstInstallTime = now - 100_000,
        lastUpdateTime = lastUpdate, requestedPermissions = perms,
        accessibilityDeclared = false, accessibilityEnabled = false,
        overlayGranted = false, signerSha256 = "aa".repeat(32)
    )

    @Test
    fun firstRunOnlyStoresBaselineWithoutIncreases() {
        val (inc, snap) = PermissionWatch.compareAndUpdate(null, listOf(rec()), now)
        assertTrue(inc.isEmpty())
        assertEquals(1, snap.packages.size)
        assertEquals(listOf("android.permission.CAMERA"), snap.packages["com.example.app"]!!.permissions)
        assertEquals(now, snap.createdAt)
    }

    @Test
    fun detectsAddedPermissionsAndSentence() {
        val (_, baseline) = PermissionWatch.compareAndUpdate(null, listOf(rec()), now)
        val current = listOf(
            rec(
                perms = listOf(
                    "android.permission.CAMERA",
                    "android.permission.READ_CONTACTS",
                    "android.permission.RECORD_AUDIO"
                )
            )
        )
        val (inc, next) = PermissionWatch.compareAndUpdate(baseline, current, now + 1000)
        assertEquals(1, inc.size)
        val i = inc.first()
        assertEquals("com.example.app", i.packageName)
        assertEquals(listOf("마이크", "연락처"), i.addedLabels.sorted())
        assertTrue(i.addedPermissions.contains("android.permission.READ_CONTACTS"))
        assertTrue(i.addedPermissions.contains("android.permission.RECORD_AUDIO"))
        assertFalse(i.addedPermissions.contains("android.permission.CAMERA"))
        assertTrue(i.sentence.startsWith("이 앱은 업데이트하면서 "))
        assertTrue(i.sentence.contains("연락처"))
        assertTrue(i.sentence.contains("마이크"))
        assertTrue(i.sentence.endsWith("권한이 늘었습니다."))
        // 늘어난 앱은 기준선을 유지해 다음 검사에서도 계속 보인다.
        val (again, _) = PermissionWatch.compareAndUpdate(next, current, now + 2000)
        assertEquals(1, again.size)
    }

    @Test
    fun removedOrUnchangedPermissionsAreNotIncreases() {
        val (_, baseline) = PermissionWatch.compareAndUpdate(
            null,
            listOf(rec(perms = listOf("android.permission.CAMERA", "android.permission.RECORD_AUDIO"))),
            now
        )
        val current = listOf(rec(perms = listOf("android.permission.CAMERA")))
        val (inc, next) = PermissionWatch.compareAndUpdate(baseline, current, now + 1000)
        assertTrue(inc.isEmpty())
        assertEquals(listOf("android.permission.CAMERA"), next.packages["com.example.app"]!!.permissions)
    }

    @Test
    fun newlyInstalledAppIsNotAnIncrease() {
        val (_, baseline) = PermissionWatch.compareAndUpdate(null, listOf(rec(pkg = "com.a")), now)
        val current = listOf(
            rec(pkg = "com.a"),
            rec(pkg = "com.b", perms = listOf("android.permission.READ_SMS"))
        )
        val (inc, next) = PermissionWatch.compareAndUpdate(baseline, current, now + 1000)
        assertTrue(inc.isEmpty())
        assertTrue(next.packages.containsKey("com.b"))
    }

    @Test
    fun systemAppsAreExcludedFromSnapshot() {
        val (_, snap) = PermissionWatch.compareAndUpdate(
            null,
            listOf(rec(pkg = "com.android.systemui", system = true), rec(pkg = "com.example.user")),
            now
        )
        assertFalse(snap.packages.containsKey("com.android.systemui"))
        assertTrue(snap.packages.containsKey("com.example.user"))
    }

    @Test
    fun snapshotJsonRoundTrip() {
        val (_, snap) = PermissionWatch.compareAndUpdate(null, listOf(rec()), now)
        val json = snap.toJson()
        val parsed = PermissionSnapshot.fromJson(json)
        assertNotNull(parsed)
        assertEquals(snap.createdAt, parsed!!.createdAt)
        assertEquals(snap.packages["com.example.app"]!!.permissions, parsed.packages["com.example.app"]!!.permissions)
        assertNull(PermissionSnapshot.fromJson("not json"))
        assertNull(PermissionSnapshot.fromJson("""{"schema":"other/1"}"""))
    }

    @Test
    fun singlePackageCheckForRealtimeUpdate() {
        val (_, baseline) = PermissionWatch.compareAndUpdate(null, listOf(rec()), now)
        val updated = rec(perms = listOf("android.permission.CAMERA", "android.permission.READ_SMS"), lastUpdate = now + 5000)
        val (inc, next) = PermissionWatch.checkSingle(baseline, updated, now + 6000)
        assertNotNull(inc)
        assertTrue(inc!!.sentence.contains("문자"))
        assertEquals(listOf("android.permission.CAMERA"), next.packages["com.example.app"]!!.permissions)
        // 새 앱은 기준선에 추가만 하고 늘어난 것으로 보지 않는다.
        val (incNew, nextNew) = PermissionWatch.checkSingle(baseline, rec(pkg = "com.new"), now + 7000)
        assertNull(incNew)
        assertTrue(nextNew.packages.containsKey("com.new"))
    }

    @Test
    fun permissionLabelsTranslateCommonPermissions() {
        assertEquals("카메라", PermissionLabels.label("android.permission.CAMERA"))
        assertEquals("연락처", PermissionLabels.label("android.permission.READ_CONTACTS"))
        assertEquals("문자", PermissionLabels.label("android.permission.READ_SMS"))
        assertEquals("위치", PermissionLabels.label("android.permission.ACCESS_FINE_LOCATION"))
        assertEquals("SOMETHING_CUSTOM", PermissionLabels.label("android.permission.SOMETHING_CUSTOM"))
        assertEquals("이 앱은 업데이트하면서 카메라·연락처 권한이 늘었습니다.", PermissionLabels.sentence(listOf("카메라", "연락처")))
    }
}
