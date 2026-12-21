package com.brinworks.filecheck

import com.brinworks.filecheck.engine.AppJudge
import com.brinworks.filecheck.engine.AppRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AppJudgeTest {

    private val now = 1_800_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    private fun rec(
        pkg: String = "com.example.app",
        system: Boolean = false,
        installer: String? = "com.android.vending",
        firstInstall: Long = now - 400 * day,
        perms: List<String> = emptyList(),
        accEnabled: Boolean = false,
        accDeclared: Boolean = false,
        overlay: Boolean = false,
        signer: String? = "aa".repeat(32)
    ) = AppRecord(pkg, "Example", "1.0", system, installer, firstInstall, firstInstall, perms, accDeclared, accEnabled, overlay, signer)

    @Test
    fun playStoreAppWithoutIssuesIsNotFlagged() {
        val f = AppJudge.judge(rec(), now)
        assertFalse(f.flagged)
        assertTrue(f.evidence.isEmpty())
        assertEquals("Google Play", f.installerLabel)
    }

    @Test
    fun systemAppIsSkipped() {
        val r = AppJudge.assess(listOf(rec(pkg = "com.android.systemui", system = true, installer = null)), now)
        assertEquals(0, r.thirdPartyCount)
        assertEquals(1, r.systemSkippedCount)
        assertEquals(0, r.flaggedCount)
    }

    @Test
    fun sideloadRecentIsFlaggedWithSource() {
        val r = AppJudge.assess(listOf(rec(installer = null, firstInstall = now - 3 * day)), now)
        val f = r.findings.first()
        assertTrue(f.flagged)
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_SIDELOAD })
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_SIDELOAD_RECENT })
        assertEquals(1, r.vp.recentSideload)
    }

    @Test
    fun accessibilityAndSensitiveComboIsFlagged() {
        val perms = listOf(
            "android.permission.READ_SMS",
            "android.permission.RECORD_AUDIO",
            "android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION"
        )
        val r = AppJudge.assess(listOf(rec(accEnabled = true, perms = perms)), now)
        val f = r.findings.first()
        assertTrue(f.flagged)
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_ACCESSIBILITY_ENABLED })
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_SCREEN_CAPTURE })
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_COMBO_ACCESSIBILITY })
        assertEquals(1, r.vp.accessibilityEnabled)
        assertEquals(1, r.vp.screenCapture)
        assertEquals(1, r.vp.sensitiveCombo)
    }

    @Test
    fun declaredOnlyAccessibilityIsNotFlagged() {
        val f = AppJudge.judge(rec(accDeclared = true), now)
        assertFalse(f.flagged)
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_ACCESSIBILITY_DECLARED })
    }

    @Test
    fun overlayAndSmsCallComboFlagged() {
        val perms = listOf(
            "android.permission.READ_CALL_LOG",
            "android.permission.READ_SMS",
            "android.permission.CALL_PHONE"
        )
        val r = AppJudge.assess(listOf(rec(overlay = true, perms = perms)), now)
        val f = r.findings.first()
        assertTrue(f.flagged)
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_OVERLAY })
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_COMBO_SMS_CALL })
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_COMBO_ACCESSIBILITY })
    }

    @Test
    fun unknownInstallerIsSideload() {
        val f = AppJudge.judge(rec(installer = "com.some.unknown.store"), now)
        assertTrue(f.flagged)
        assertTrue(f.installerLabel.contains("확인되지 않은 설치자"))
    }

    @Test
    fun galaxyStoreIsKnownStore() {
        val f = AppJudge.judge(rec(installer = "com.sec.android.app.samsungapps"), now)
        assertFalse(f.flagged)
        assertEquals("Galaxy Store", f.installerLabel)
    }
}
