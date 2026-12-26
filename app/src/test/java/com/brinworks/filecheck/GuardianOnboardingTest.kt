package com.brinworks.filecheck

import com.brinworks.filecheck.engine.GuardianOnboarding
import com.brinworks.filecheck.engine.OnboardingPermission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** V6.3 첫 설치·첫 실행 권한 온보딩 검증(문구·실제 권한·화면 배선). */
class GuardianOnboardingTest {

    private val strings = File("src/main/res/values/strings.xml").readText()
    private val layout = File("src/main/res/layout/activity_main.xml").readText()
    private val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
    private val manifest = File("src/main/AndroidManifest.xml").readText()

    @Test fun cards_coverRealPermissionsWithReasons() {
        val cards = GuardianOnboarding.cards
        assertTrue("온보딩 카드는 3장 이상이어야 합니다", cards.size >= 3)
        val perms = cards.mapNotNull { it.permission }.toSet()
        assertEquals(setOf(OnboardingPermission.POST_NOTIFICATIONS, OnboardingPermission.READ_SMS), perms)
        for (p in OnboardingPermission.entries) {
            assertTrue("매니페스트에 선언된 권한이어야 합니다: ${p.androidPermission}", manifest.contains(p.androidPermission.removePrefix("android.permission.")))
        }
        for (c in cards) {
            assertTrue("제목이 있어야 합니다", c.title.isNotBlank())
            assertTrue("설명이 있어야 합니다: ${c.title}", c.body.length > 15)
            assertTrue("설명은 입니다/습니다 체여야 합니다: ${c.title}", c.body.endsWith("니다.") || c.body.endsWith("습니다."))
        }
        val text = cards.joinToString(" ") { it.title + " " + it.body }
        assertTrue("알림 이유를 설명해야 합니다", text.contains("알림"))
        assertTrue("문자 읽기 이유를 설명해야 합니다", text.contains("문자 읽기 권한"))
        assertTrue("저장공간·폴더 접근 설명이 있어야 합니다", text.contains("폴더"))
        assertTrue("실시간 감시·백그라운드 설명이 있어야 합니다", text.contains("실시간 감시"))
    }

    @Test fun skip_andDenyAreSafe() {
        assertTrue(GuardianOnboarding.SKIP.contains("나중에"))
        assertTrue(GuardianOnboarding.INTRO.contains("허용하지 않으셔도"))
        assertTrue(GuardianOnboarding.INTRO.contains("나중에 설정에서"))
        for (p in OnboardingPermission.entries) {
            val denied = GuardianOnboarding.stateLine(p, false)
            assertTrue(denied.contains("허용하지 않으셔도"))
            val granted = GuardianOnboarding.stateLine(p, true)
            assertTrue(granted.contains("허용됨"))
        }
        // 앱이 죽지 않고 홈으로 넘어가는 코드가 있어야 합니다.
        assertTrue(main.contains("OnboardingPrefs.setDone(this, true)"))
        assertTrue(main.contains("showScreen(Screen.DASHBOARD)"))
        assertTrue(main.contains("fun finishOnboarding(skipped: Boolean)"))
    }

    @Test fun onboardingShownOnFirstRunByFlag() {
        assertTrue("첫 실행 플래그 검사가 있어야 합니다", main.contains("if (!OnboardingPrefs.isDone(this)) showScreen(Screen.ONBOARDING)"))
        assertTrue("온보딩 화면이 레이아웃에 있어야 합니다", layout.contains("android:id=\"@+id/sectionOnboarding\""))
        assertTrue(layout.contains("android:id=\"@+id/onboardingBox\""))
        assertTrue("온보딩 빌더가 있어야 합니다", main.contains("buildOnboarding()"))
        assertTrue("onboardingBuilt 가드", main.contains("onboardingBuilt"))
    }

    @Test fun permissionsCanBeRequestedAgainFromSettings() {
        assertTrue(strings.contains("name=\"settings_btn_permissions\""))
        assertTrue(main.contains("settings_btn_permissions"))
        assertTrue(main.contains("onboardNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)"))
        assertTrue(main.contains("onboardSmsLauncher.launch(Manifest.permission.READ_SMS)"))
        // 온보딩에서 거부해도 다시 물을 수 있으므로 첫 실행 플래그를 되돌리지 않습니다.
        assertFalse(main.contains("OnboardingPrefs.setDone(this, false)"))
    }

    @Test fun readSmsRationaleStringIsActuallyUsed() {
        // V6.2에서 정의만 되고 쓰이지 않던 read_sms_rationale을 결과 화면 바로가기에서 사용합니다.
        assertTrue(main.contains("R.string.read_sms_rationale"))
        assertTrue(main.contains("skippedSmsPermLauncher.launch(Manifest.permission.READ_SMS)"))
    }

    @Test fun grantedPermissionButtonLabelChangesAndIsDisabled() {
        // V6.4 P3-1: 알림·문자를 허용한 뒤에는 버튼이 ‘허용하기’ 그대로 남지 않고 ‘알림 허용됨’ · ‘문자 허용됨’으로 바뀝니다.
        assertEquals("알림 허용하기", GuardianOnboarding.actionLabel(OnboardingPermission.POST_NOTIFICATIONS, false))
        assertEquals("문자 허용하기", GuardianOnboarding.actionLabel(OnboardingPermission.READ_SMS, false))
        assertEquals("알림 허용됨", GuardianOnboarding.actionLabel(OnboardingPermission.POST_NOTIFICATIONS, true))
        assertEquals("문자 허용됨", GuardianOnboarding.actionLabel(OnboardingPermission.READ_SMS, true))
        for (p in OnboardingPermission.entries) {
            assertFalse("허용된 권한에 ‘허용하기’가 남으면 안 됩니다", GuardianOnboarding.actionLabel(p, true).endsWith("허용하기"))
        }
        // 화면 배선: 온보딩 버튼을 기억해 두고 상태 갱신 때 문구·활성 상태를 바꿉니다.
        assertTrue(main.contains("GuardianOnboarding.actionLabel(OnboardingPermission.POST_NOTIFICATIONS, notifGranted)"))
        assertTrue(main.contains("GuardianOnboarding.actionLabel(OnboardingPermission.READ_SMS, smsGranted)"))
        assertTrue(main.contains("it.isEnabled = !notifGranted"))
        assertTrue(main.contains("it.isEnabled = !smsGranted"))
    }
}
