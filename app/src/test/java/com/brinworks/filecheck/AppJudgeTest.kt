package com.brinworks.filecheck

import com.brinworks.filecheck.engine.AppJudge
import com.brinworks.filecheck.engine.AppRecord
import com.brinworks.filecheck.engine.InstallSourceInfo
import com.brinworks.filecheck.engine.InstallSourceResolver
import com.brinworks.filecheck.engine.ResultCategory
import com.brinworks.filecheck.engine.ResultSummary
import com.brinworks.filecheck.engine.TrustedSigners
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppJudgeTest {

    private val now = 1_800_000_000_000L
    private val day = 24L * 60 * 60 * 1000

    private fun rec(
        pkg: String = "com.example.app",
        label: String = "Example",
        system: Boolean = false,
        installer: String? = "com.android.vending",
        firstInstall: Long = now - 400 * day,
        lastUpdate: Long = firstInstall,
        perms: List<String> = emptyList(),
        accEnabled: Boolean = false,
        accDeclared: Boolean = false,
        overlay: Boolean = false,
        signer: String? = "aa".repeat(32),
        installSource: InstallSourceInfo? = null,
        hashMatch: Boolean = false
    ) = AppRecord(
        packageName = pkg, label = label, versionName = "1.0", isSystem = system,
        installer = installer, firstInstallTime = firstInstall, lastUpdateTime = lastUpdate,
        requestedPermissions = perms, accessibilityDeclared = accDeclared,
        accessibilityEnabled = accEnabled, overlayGranted = overlay,
        signerSha256 = signer, installSource = installSource, hashMatch = hashMatch
    )

    @Test
    fun playStoreAppWithoutIssuesIsNotFlagged() {
        val f = AppJudge.judge(rec(), now)
        assertFalse(f.flagged)
        assertFalse(f.confirmedThreat)
        assertTrue(f.evidence.isEmpty())
        assertEquals("Google Play", f.installerLabel)
        assertEquals("Google Play 스토어", f.installPathLabel)
        assertEquals(ResultCategory.NORMAL, f.category)
    }

    @Test
    fun systemAppIsSkipped() {
        val r = AppJudge.assess(listOf(rec(pkg = "com.android.systemui", system = true, installer = null)), now)
        assertEquals(0, r.thirdPartyCount)
        assertEquals(1, r.systemSkippedCount)
        assertEquals(0, r.flaggedCount)
    }

    @Test
    fun sideloadRecentIsInfoNotFlaggedWithSource() {
        val r = AppJudge.assess(listOf(rec(installer = null, firstInstall = now - 3 * day)), now)
        val f = r.findings.first()
        // 사이드로드는 이제 "위험"이 아니라 참고 정보다.
        assertFalse(f.flagged)
        assertFalse(f.confirmedThreat)
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_SIDELOAD })
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_SIDELOAD_RECENT })
        assertEquals(1, r.vp.recentSideload)
        assertEquals(ResultCategory.INFO, f.category)
    }

    @Test
    fun sideloadWithMicPermissionIsNotFlagged() {
        // 개발 하우스 앱이 흔히 갖는 사이드로드 + 마이크 조합은 위험이 아니다.
        val f = AppJudge.judge(
            rec(installer = "com.google.android.packageinstaller", firstInstall = now - 2 * day, perms = listOf("android.permission.RECORD_AUDIO")),
            now
        )
        assertFalse(f.flagged)
        assertFalse(f.confirmedThreat)
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_SENSITIVE_AUDIO })
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_SIDELOAD })
    }

    @Test
    fun accessibilityAndSensitiveComboIsFlaggedAsCaution() {
        val perms = listOf(
            "android.permission.READ_SMS",
            "android.permission.CALL_PHONE",
            "android.permission.RECORD_AUDIO",
            "android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION"
        )
        val r = AppJudge.assess(listOf(rec(accEnabled = true, perms = perms)), now)
        val f = r.findings.first()
        assertTrue(f.flagged)
        assertTrue(f.strongCombo)
        assertFalse(f.confirmedThreat)
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_ACCESSIBILITY_ENABLED })
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_SCREEN_CAPTURE })
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_COMBO_ACCESSIBILITY })
        assertTrue(f.reasonSentence.contains("보이스피싱"))
        assertEquals(ResultCategory.CAUTION, f.category)
        assertEquals(1, r.vp.accessibilityEnabled)
        assertEquals(1, r.vp.screenCapture)
        assertEquals(1, r.vp.sensitiveCombo)
        assertEquals(1, r.flaggedCount)
    }

    @Test
    fun declaredOnlyAccessibilityIsNotFlagged() {
        val f = AppJudge.judge(rec(accDeclared = true), now)
        assertFalse(f.flagged)
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_ACCESSIBILITY_DECLARED })
    }

    @Test
    fun overlayAndSmsCallComboIsEvidenceOnlyNotFlagged() {
        val perms = listOf(
            "android.permission.READ_CALL_LOG",
            "android.permission.READ_SMS",
            "android.permission.CALL_PHONE"
        )
        val r = AppJudge.assess(listOf(rec(overlay = true, perms = perms)), now)
        val f = r.findings.first()
        assertFalse(f.flagged)
        assertFalse(f.confirmedThreat)
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_OVERLAY })
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_COMBO_SMS_CALL })
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_COMBO_ACCESSIBILITY })
        assertEquals(ResultCategory.INFO, f.category)
    }

    @Test
    fun unknownInstallerIsInfoNotFlagged() {
        val f = AppJudge.judge(rec(installer = "com.some.unknown.store"), now)
        assertFalse(f.flagged)
        assertTrue(f.installerLabel.contains("확인되지 않은 설치자"))
    }

    @Test
    fun galaxyStoreIsKnownStore() {
        val f = AppJudge.judge(rec(installer = "com.sec.android.app.samsungapps"), now)
        assertFalse(f.flagged)
        assertEquals("Galaxy Store", f.installerLabel)
        assertEquals("Galaxy Store", f.installPathLabel)
    }

    // ---- 화이트리스트: 정상 삼성·구글·브린웍스 앱이 주의에서 빠지는지 ----

    private val samsungWatchPerms = listOf(
        "android.permission.READ_SMS",
        "android.permission.RECEIVE_SMS",
        "android.permission.SEND_SMS",
        "android.permission.ANSWER_PHONE_CALLS",
        "android.permission.CALL_PHONE",
        "android.permission.PROCESS_OUTGOING_CALLS",
        "android.permission.READ_CALL_LOG",
        "android.permission.WRITE_CALL_LOG",
        "android.permission.SYSTEM_ALERT_WINDOW"
    )

    @Test
    fun galaxyWatch6ManagerIsNotFlagged() {
        val r = AppJudge.assess(
            listOf(
                rec(
                    pkg = "com.samsung.android.samsungpay.gear",
                    label = "Galaxy Watch6 Manager",
                    installer = "com.samsung.android.app.watchmanager",
                    firstInstall = now - 5 * day,
                    perms = samsungWatchPerms,
                    overlay = true
                )
            ),
            now
        )
        val f = r.findings.first()
        assertFalse(f.flagged)
        assertFalse(f.confirmedThreat)
        assertFalse(f.evidence.any { it.code == AppJudge.KIND_SIDELOAD })
        assertFalse(f.installerLabel.contains("알 수 없는 출처"))
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_TRUSTED_PUBLISHER })
        assertEquals("삼성", f.trustedPublisher)
        assertEquals(0, r.flaggedCount)
        assertEquals("확인된 위협 없음", ResultSummary.headline(0, false))
    }

    @Test
    fun galaxyWearableIsNotFlagged() {
        val f = AppJudge.judge(
            rec(
                pkg = "com.samsung.android.app.watchmanager",
                label = "Galaxy Wearable",
                installer = "com.sec.android.app.samsungapps",
                perms = samsungWatchPerms,
                overlay = true
            ),
            now
        )
        assertFalse(f.flagged)
        assertFalse(f.confirmedThreat)
        assertEquals("Galaxy Store", f.installerLabel)
        assertEquals("삼성", f.trustedPublisher)
    }

    @Test
    fun youtubeMorpheIsNotFlagged() {
        val f = AppJudge.judge(
            rec(
                pkg = "app.morphe.manager",
                label = "YouTube Morphe",
                installer = "app.morphe.manager",
                firstInstall = now - 10 * day,
                perms = listOf(
                    "android.permission.FOREGROUND_SERVICE_MEDIA_PROJECTION",
                    "android.permission.RECORD_AUDIO"
                ),
                overlay = true
            ),
            now
        )
        assertFalse(f.flagged)
        assertFalse(f.confirmedThreat)
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_OVERLAY })
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_SCREEN_CAPTURE })
        assertEquals(ResultCategory.INFO, f.category)
    }

    @Test
    fun chulgeunonRealSignerIsWhitelistedAndNotFlagged() {
        val f = AppJudge.judge(
            rec(
                pkg = "com.lintrio.chulgeunwang",
                label = "출근온",
                installer = "com.google.android.packageinstaller",
                firstInstall = now - 2 * day,
                perms = listOf("android.permission.CAMERA", "android.permission.INTERNET"),
                signer = TrustedSigners.BRINWORKS_CHULGEUNON
            ),
            now
        )
        assertFalse(f.flagged)
        assertFalse(f.confirmedThreat)
        assertEquals("출근온", f.trustedBrand)
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_TRUSTED_BRAND })
        assertFalse(f.evidence.any { it.code == AppJudge.KIND_SIDELOAD })
        assertEquals(ResultCategory.INFO, f.category)
    }

    @Test
    fun ownBrandWithAccessibilityIsStillExcludedFromCaution() {
        val f = AppJudge.judge(
            rec(
                pkg = "com.lintrio.chulgeunwang",
                label = "출근온",
                installer = null,
                accEnabled = true,
                perms = listOf("android.permission.READ_SMS"),
                signer = TrustedSigners.BRINWORKS_CHULGEUNON
            ),
            now
        )
        assertFalse(f.flagged)
        assertEquals("출근온", f.trustedBrand)
    }

    @Test
    fun spoofedTrustedPrefixSideloadedIsNotTrusted() {
        // 신뢰 게시자 접두어를 흉내 낸 사이드로드 앱은 신뢰하지 않고 접근성 사용 시 주의로 잡는다.
        val f = AppJudge.judge(
            rec(
                pkg = "com.google.fake.security",
                label = "가짜 보안",
                installer = "com.google.android.packageinstaller",
                firstInstall = now - 2 * day,
                accEnabled = true,
                perms = listOf("android.permission.READ_SMS")
            ),
            now
        )
        assertTrue(f.flagged)
        assertTrue(f.strongCombo)
        assertEquals(null, f.trustedPublisher)
        assertTrue(f.evidence.any { it.code == AppJudge.KIND_SIDELOAD })
    }

    @Test
    fun hashMatchIsConfirmedThreatAndHeadline() {
        val f = AppJudge.judge(rec(pkg = "com.evil.dummy", label = "더미 앱", hashMatch = true), now)
        assertTrue(f.confirmedThreat)
        assertEquals(ResultCategory.THREAT, f.category)
        assertEquals("확인된 위협 1개", ResultSummary.headline(1, false))
        assertEquals("확인된 위협 없음", ResultSummary.headline(0, false))
        assertEquals("검사 못 함", ResultSummary.headline(0, true))
    }

    @Test
    fun installSourcePathAndUnavailableAreHonest() {
        val chrome = AppJudge.judge(
            rec(
                pkg = "com.example.fromchrome",
                installer = "com.google.android.packageinstaller",
                installSource = InstallSourceInfo(
                    initiatingPackageName = "com.android.chrome",
                    installingPackageName = "com.google.android.packageinstaller",
                    originatingPackageName = null
                )
            ),
            now
        )
        assertEquals("Chrome 브라우저", chrome.installPathLabel)
        assertEquals(InstallSourceResolver.KIND_BROWSER, chrome.installPathKind)
        assertTrue(chrome.installPathSentence.contains("Chrome 브라우저"))

        val unreadable = AppJudge.judge(
            rec(pkg = "com.example.unreadable", installSource = InstallSourceInfo(readable = false)),
            now
        )
        assertEquals("확인 불가", unreadable.installPathLabel)
        assertEquals(InstallSourceResolver.KIND_UNAVAILABLE, unreadable.installPathKind)

        val unknown = AppJudge.judge(
            rec(
                pkg = "com.example.unknown",
                installer = null,
                installSource = InstallSourceInfo(
                    installingPackageName = "com.google.android.packageinstaller"
                )
            ),
            now
        )
        assertEquals("출처 확인 불가", unknown.installPathLabel)
        assertEquals(InstallSourceResolver.KIND_UNKNOWN, unknown.installPathKind)
        assertNotNull(unknown.installPathSentence)
    }

    @Test
    fun installPathResolverHandlesStoresBrowsersFileManagersAndOtherApps() {
        assertEquals("Google Play 스토어", InstallSourceResolver.resolve(InstallSourceInfo(initiatingPackageName = "com.android.vending")).label)
        assertEquals("Samsung Internet", InstallSourceResolver.resolve(InstallSourceInfo(initiatingPackageName = "com.sec.android.app.sbrowser")).label)
        assertEquals("기기의 파일 관리자", InstallSourceResolver.resolve(InstallSourceInfo(initiatingPackageName = "com.google.android.documentsui")).label)
        assertEquals("개발 도구(ADB)", InstallSourceResolver.resolve(InstallSourceInfo(installingPackageName = "com.android.shell")).label)
        assertEquals("카카오톡", InstallSourceResolver.resolve(InstallSourceInfo(initiatingPackageName = "com.kakao.talk")).label)
        val unknownApp = InstallSourceResolver.resolve(InstallSourceInfo(initiatingPackageName = "com.unknown.pkg"))
        assertEquals("알 수 없는 앱(com.unknown.pkg)", unknownApp.label)
        assertTrue(unknownApp.kind == InstallSourceResolver.KIND_OTHER_APP)
        assertEquals("출처 확인 불가", InstallSourceResolver.resolve(null).label)
        assertEquals("출처 확인 불가", InstallSourceResolver.resolve(InstallSourceInfo()).label)
        // 접두어가 다르면 신뢰 게시자로 보지 않는다.
        assertEquals(null, AppJudge.trustedPublisherOf("com.example.sec.app"))
        assertEquals(null, AppJudge.trustedPublisherOf("org.notgoogle.app"))
        assertEquals("삼성", AppJudge.trustedPublisherOf("com.sec.android.app.sbrowser"))
    }

    @Test
    fun lastUpdateTimeAndFirstInstallTimeAreCarried() {
        val f = AppJudge.judge(rec(firstInstall = now - 100 * day, lastUpdate = now - 2 * day), now)
        assertEquals(now - 100 * day, f.firstInstallTime)
        assertEquals(now - 2 * day, f.lastUpdateTime)
    }
}
