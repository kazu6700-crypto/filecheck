package com.brinworks.filecheck

import com.brinworks.filecheck.engine.GuardianOnboarding
import com.brinworks.filecheck.engine.OnboardingPermission
import com.brinworks.filecheck.engine.PermState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V6.5 권한 온보딩 개편 검증.
 * - 상태 머신: GRANTED / REQUESTABLE / PERMANENT / RESTRICTED
 * - 리스트형 행 4개(알림 · 문자 읽기 · 알림 접근 · 사용 정보 접근) 문구
 * - 설정 대화상자 닫힘 · onResume 즉시 갱신 · 설정/앱 정보 인텐트 배선
 */
class GuardianOnboardingTest {

    private val strings = File("src/main/res/values/strings.xml").readText()
    private val layout = File("src/main/res/layout/activity_main.xml").readText()
    private val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
    private val manifest = File("src/main/AndroidManifest.xml").readText()

    private fun stringValue(name: String): String? {
        val m = Regex("<string name=\"$name\">([^<]*)</string>").find(strings) ?: return null
        return m.groupValues[1]
    }

    private fun onResumeBlock(): String {
        val start = main.indexOf("override fun onResume()")
        val end = main.indexOf("private fun syncBackgroundState()")
        assertTrue("onResume 블록을 찾지 못했습니다", start > 0 && end > start)
        return main.substring(start, end)
    }

    private fun showSettingsDialogBlock(): String {
        val start = main.indexOf("private fun showSettingsDialog()")
        val end = main.indexOf("private fun showGuardianSettingsDialog()")
        assertTrue("showSettingsDialog 블록을 찾지 못했습니다", start > 0 && end > start)
        return main.substring(start, end)
    }

    // ---- 상태 머신 ----

    @Test fun runtimeStateMachine_distinguishesRequestablePermanentRestricted() {
        // 요청 전: asked=false, rationale=false → 아직 물어볼 수 있음(REQUESTABLE)
        assertEquals(PermState.REQUESTABLE, GuardianOnboarding.runtimeState(granted = false, asked = false, showRationale = false, settingsOpened = false))
        // 1차 거부: asked=true, rationale=true → 다시 요청 가능(REQUESTABLE)
        assertEquals(PermState.REQUESTABLE, GuardianOnboarding.runtimeState(granted = false, asked = true, showRationale = true, settingsOpened = false))
        // 2차 거부(다시 묻지 않음): asked=true, rationale=false → 영구 차단(PERMANENT)
        assertEquals(PermState.PERMANENT, GuardianOnboarding.runtimeState(granted = false, asked = true, showRationale = false, settingsOpened = false))
        // 설정에 다녀왔는데도 여전히 미허용 → RESTRICTED
        assertEquals(PermState.RESTRICTED, GuardianOnboarding.runtimeState(granted = false, asked = true, showRationale = false, settingsOpened = true))
        assertEquals(PermState.RESTRICTED, GuardianOnboarding.runtimeState(granted = false, asked = true, showRationale = true, settingsOpened = true))
        // 허용되면 다른 조건과 무관하게 GRANTED
        assertEquals(PermState.GRANTED, GuardianOnboarding.runtimeState(granted = true, asked = true, showRationale = false, settingsOpened = true))
    }

    @Test fun settingsOnlyStateMachine_forListenerAndUsage() {
        // 알림 접근 · 사용 정보 접근은 런타임 대화상자가 없고 설정 화면에서만 켭니다.
        assertEquals(PermState.REQUESTABLE, GuardianOnboarding.settingsOnlyState(granted = false, settingsOpened = false))
        assertEquals(PermState.RESTRICTED, GuardianOnboarding.settingsOnlyState(granted = false, settingsOpened = true))
        assertEquals(PermState.GRANTED, GuardianOnboarding.settingsOnlyState(granted = true, settingsOpened = true))
        assertEquals(PermState.GRANTED, GuardianOnboarding.settingsOnlyState(granted = true, settingsOpened = false))
    }

    @Test fun stateFor_picksMachineByPermissionType() {
        assertEquals(
            PermState.PERMANENT,
            GuardianOnboarding.stateFor(OnboardingPermission.READ_SMS, granted = false, asked = true, showRationale = false, settingsOpened = false)
        )
        assertEquals(
            PermState.RESTRICTED,
            GuardianOnboarding.stateFor(OnboardingPermission.USAGE_ACCESS, granted = false, asked = false, showRationale = false, settingsOpened = true)
        )
        assertEquals(
            PermState.REQUESTABLE,
            GuardianOnboarding.stateFor(OnboardingPermission.NOTIFICATION_LISTENER, granted = false, asked = false, showRationale = false, settingsOpened = false)
        )
        assertEquals(
            PermState.GRANTED,
            GuardianOnboarding.stateFor(OnboardingPermission.POST_NOTIFICATIONS, granted = true, asked = true, showRationale = false, settingsOpened = true)
        )
    }

    @Test fun badgesAndNotes_matchStateMatrix() {
        assertEquals("✓ 허용됨", GuardianOnboarding.badgeLabel(PermState.GRANTED))
        assertEquals("허용", GuardianOnboarding.badgeLabel(PermState.REQUESTABLE))
        assertEquals("설정 열기", GuardianOnboarding.badgeLabel(PermState.PERMANENT))
        assertEquals("설정 열기", GuardianOnboarding.badgeLabel(PermState.RESTRICTED))

        assertNull(GuardianOnboarding.stateNote(PermState.GRANTED))
        assertNull(GuardianOnboarding.stateNote(PermState.REQUESTABLE))
        assertTrue(GuardianOnboarding.stateNote(PermState.PERMANENT)!!.contains("앱 설정에서 허용"))
        val restricted = GuardianOnboarding.stateNote(PermState.RESTRICTED)!!
        assertTrue("제한된 설정 안내가 있어야 합니다", restricted.contains("제한된 설정"))
        assertTrue("⋮ 메뉴 경로를 알려야 합니다", restricted.contains("⋮"))
        assertTrue("앱 정보 위치를 알려야 합니다", restricted.contains("앱 정보"))
        assertTrue(GuardianOnboarding.RESTRICTED_ONELINE.contains("제한된 설정 허용"))

        assertFalse(GuardianOnboarding.isActionable(PermState.GRANTED))
        assertTrue(GuardianOnboarding.isActionable(PermState.REQUESTABLE))
        assertTrue(GuardianOnboarding.isActionable(PermState.PERMANENT))
        assertTrue(GuardianOnboarding.isActionable(PermState.RESTRICTED))

        assertFalse(GuardianOnboarding.showsAppInfoButton(PermState.GRANTED))
        assertFalse(GuardianOnboarding.showsAppInfoButton(PermState.REQUESTABLE))
        assertFalse(GuardianOnboarding.showsAppInfoButton(PermState.PERMANENT))
        assertTrue(GuardianOnboarding.showsAppInfoButton(PermState.RESTRICTED))

        assertTrue(GuardianOnboarding.badgeContentDescription("문자 읽기", PermState.GRANTED).contains("문자 읽기"))
        assertTrue(GuardianOnboarding.badgeContentDescription("문자 읽기", PermState.GRANTED).contains("허용됨"))
    }

    // ---- 문구 · 행 구성 ----

    @Test fun rows_coverFivePermissionsInOrder_withOneLineDescriptions() {
        val rows = GuardianOnboarding.rows
        assertEquals(
            listOf(
                OnboardingPermission.POST_NOTIFICATIONS,
                OnboardingPermission.READ_SMS,
                OnboardingPermission.NOTIFICATION_LISTENER,
                OnboardingPermission.USAGE_ACCESS,
                OnboardingPermission.ALL_FILES_ACCESS
            ),
            rows.map { it.permission }
        )
        assertEquals(listOf("알림", "문자 읽기", "알림 접근", "사용 정보 접근", "모든 파일 액세스"), rows.map { it.title })
        for (p in OnboardingPermission.entries) {
            val perm = p.androidPermission ?: continue
            assertTrue("매니페스트에 선언된 권한이어야 합니다: $perm", manifest.contains(perm.removePrefix("android.permission.")))
        }
        for (row in rows) {
            assertTrue("설명이 있어야 합니다: ${row.title}", row.desc.length > 10)
            assertTrue("설명은 입니다/습니다 체여야 합니다: ${row.title} → ${row.desc}", row.desc.endsWith("니다.") || row.desc.endsWith("습니다."))
            assertTrue("긴 설명이 있어야 합니다: ${row.title}", row.detail.length > 30)
            assertTrue("긴 설명은 입니다/습니다 체여야 합니다: ${row.title}", row.detail.endsWith("니다.") || row.detail.endsWith("습니다."))
        }
        val sms = GuardianOnboarding.row(OnboardingPermission.READ_SMS)
        assertTrue("문자를 보내지 않는다는 안내가 있어야 합니다", sms.detail.contains("문자를 보내지는 않으며"))
        // V6.8: 각 행의 한 줄 설명은 대표님이 정한 ‘왜 필요한지’ 문구로 바뀌었습니다(기본 노출 · ⓘ 안에만 숨기지 않음).
        assertEquals("스미싱·보이스피싱 문자 링크를 검사하기 위해 필요합니다.", sms.desc)
        assertEquals("문자를 보내지는 않으며, 최근 문자에서 링크만 확인합니다.", GuardianOnboarding.SMS_NO_SEND)
        assertTrue("알림 접근 행은 위험한 문자 알림을 가리고 경고하는 이유를 설명합니다", GuardianOnboarding.row(OnboardingPermission.NOTIFICATION_LISTENER).desc.contains("가리고 경고"))
        assertTrue("사용 정보 접근 행은 오래 안 쓴 앱 정리 이유를 설명합니다", GuardianOnboarding.row(OnboardingPermission.USAGE_ACCESS).desc.contains("오래 안 쓴 앱"))
        // V6.6: 5번째 행 '모든 파일 액세스' — ⓘ 설명은 대표님이 정한 문구와 안전 안내를 담습니다.
        val allFiles = GuardianOnboarding.row(OnboardingPermission.ALL_FILES_ACCESS)
        assertEquals("모든 파일 액세스", allFiles.title)
        assertEquals(GuardianOnboarding.ALL_FILES_TITLE, allFiles.title)
        assertEquals(
            "저장공간 전체에서 임시·오래된·중복 파일과 설치 파일을 찾습니다. 삭제는 고른 항목만 확인 후 진행합니다.",
            GuardianOnboarding.ALL_FILES_DETAIL
        )
        assertTrue("ⓘ 설명은 정해진 문구로 시작해야 합니다", allFiles.detail.startsWith(GuardianOnboarding.ALL_FILES_DETAIL))
        assertTrue("보호 영역·숨김 파일 안내가 있어야 합니다", allFiles.detail.contains("Android/data"))
        assertTrue("Android/obb 안내", allFiles.detail.contains("Android/obb"))
        assertTrue("숨김 중요 파일 안내", allFiles.detail.contains("숨김"))
        assertTrue("보호 영역 안내는 입니다/습니다 체", GuardianOnboarding.ALL_FILES_SAFETY_NOTE.endsWith("습니다."))
        // '모든 파일 액세스'는 Android 11+ 설정 전용 권한(런타임 대화상자 없음)입니다.
        assertFalse(OnboardingPermission.ALL_FILES_ACCESS.runtime)
        assertEquals(
            PermState.REQUESTABLE,
            GuardianOnboarding.stateFor(OnboardingPermission.ALL_FILES_ACCESS, granted = false, asked = false, showRationale = false, settingsOpened = false)
        )
        assertEquals(
            PermState.GRANTED,
            GuardianOnboarding.stateFor(OnboardingPermission.ALL_FILES_ACCESS, granted = true, asked = false, showRationale = false, settingsOpened = true)
        )
    }

    @Test fun headerFooterAndTitles_matchNewCopy() {
        assertEquals("권한 안내", GuardianOnboarding.TITLE_FIRST)
        assertEquals("권한 설정", GuardianOnboarding.TITLE_SETTINGS)
        assertTrue(GuardianOnboarding.LOCATION_FIRST.startsWith("처음 시작"))
        assertTrue(GuardianOnboarding.LOCATION_SETTINGS.startsWith("설정 ›"))
        assertEquals("기본 보호를 준비합니다", GuardianOnboarding.HEADER)
        assertTrue(GuardianOnboarding.HEADER_NOTE.endsWith("습니다."))
        assertTrue(GuardianOnboarding.HEADER_NOTE.contains("허용하지 않으셔도"))
        val footer = GuardianOnboarding.FOOTER
        assertTrue(footer.contains("어플 검사"))
        assertTrue(footer.contains("폴더 정리"))
        assertTrue(footer.contains("주기 백그라운드 검사"))
        assertEquals("시작하기", GuardianOnboarding.START)
        assertEquals("나중에 설정하기", GuardianOnboarding.SKIP)
        assertEquals("닫기", GuardianOnboarding.CLOSE)

        // strings.xml — 헤더 카운트 · 앱 정보 열기 · 설정 버튼 라벨
        assertEquals("허용한 항목 %1\$d / %2\$d", stringValue("perm_header_count"))
        assertEquals("앱 정보 열기", stringValue("perm_open_app_info"))
        assertEquals("권한 설정", stringValue("settings_btn_permissions"))
        assertEquals("앱 설정에서 허용하실 수 있습니다.", stringValue("perm_denied_toast"))
        assertTrue(stringValue("perm_notif_denied_toast")!!.endsWith("습니다."))
    }

    // ---- 화면 배선 ----

    @Test fun skipAndBackAreSafe() {
        assertTrue(main.contains("OnboardingPrefs.setDone(this, true)"))
        assertTrue(main.contains("showScreen(Screen.DASHBOARD)"))
        assertTrue(main.contains("fun finishOnboarding(skipped: Boolean)"))
        assertTrue(main.contains("fun onOnboardingPermResult("))
        // 온보딩에서 뒤로가기 · 나중에 설정하기를 눌러도 앱이 죽지 않고 홈으로 갑니다.
        assertFalse("첫 실행 플래그를 되돌리면 안 됩니다", main.contains("OnboardingPrefs.setDone(this, false)"))
        assertTrue(main.contains("if (!OnboardingPrefs.isDone(this@MainActivity) && !onboardingFromSettings) finishOnboarding(skipped = true) else showScreen(Screen.DASHBOARD)"))
    }

    @Test fun onboardingIsBuiltAsListWithFixedCtaBar() {
        assertTrue("첫 실행 플래그 검사가 있어야 합니다", main.contains("if (!OnboardingPrefs.isDone(this)) showScreen(Screen.ONBOARDING) else showScreen(Screen.DASHBOARD)"))
        assertTrue(layout.contains("android:id=\"@+id/sectionOnboarding\""))
        assertTrue(layout.contains("android:id=\"@+id/onboardingBox\""))
        assertTrue(layout.contains("android:id=\"@+id/onboardingScroll\""))
        assertTrue(layout.contains("android:id=\"@+id/onboardingCtaBar\""))
        // 하단 CTA 줄은 스크롤 영역 밖(아래)에 고정
        val secStart = layout.indexOf("android:id=\"@+id/sectionOnboarding\"")
        val secEnd = layout.indexOf("android:id=\"@+id/sectionDashboard\"")
        assertTrue(secStart > 0 && secEnd > secStart)
        val sec = layout.substring(secStart, secEnd)
        val scrollEnd = sec.indexOf("</ScrollView>")
        val cta = sec.indexOf("android:id=\"@+id/onboardingCtaBar\"")
        val box = sec.indexOf("android:id=\"@+id/onboardingBox\"")
        assertTrue("onboardingBox는 스크롤 안", box in 0 until scrollEnd)
        assertTrue("CTA 줄은 스크롤 밖 아래에 고정", scrollEnd > 0 && cta > scrollEnd)

        assertTrue(main.contains("fun buildOnboarding()"))
        assertTrue(main.contains("onboardingBuilt"))
        assertTrue(main.contains("fun buildPermRow("))
        assertTrue(main.contains("GuardianOnboarding.rows.forEachIndexed"))
        assertTrue(main.contains("permRowViews["))
        assertTrue(main.contains("progressOnboard?.progress"))
        assertTrue(main.contains("\"ⓘ\""))
        assertTrue(main.contains("R.string.perm_info_desc"))
        // 상태 배지 · 보조 안내 · 앱 정보 버튼을 상태 머신 값으로 갱신
        assertTrue(main.contains("GuardianOnboarding.badgeLabel(state)"))
        assertTrue(main.contains("GuardianOnboarding.stateNote(state)"))
        assertTrue(main.contains("GuardianOnboarding.showsAppInfoButton(state)"))
        assertTrue(main.contains("GuardianOnboarding.TITLE_FIRST"))
        assertTrue(main.contains("GuardianOnboarding.TITLE_SETTINGS"))
        assertTrue(main.contains("R.string.perm_header_count"))
        assertTrue(main.contains("GuardianOnboarding.FOOTER"))
    }

    @Test fun settingsDialogDismissesBeforeOpeningPermissions() {
        val block = showSettingsDialogBlock()
        val dismissIdx = block.indexOf("settingsDialog?.dismiss()")
        val showIdx = block.indexOf("showScreen(Screen.ONBOARDING)", dismissIdx)
        assertTrue("설정 대화상자를 변수에 담아야 합니다", block.contains("var settingsDialog: AlertDialog? = null"))
        assertTrue("권한 설정 버튼은 대화상자를 먼저 닫아야 합니다", dismissIdx > 0 && showIdx > dismissIdx)
        assertTrue("설정에서 열면 제목을 ‘권한 설정’으로 구분합니다", block.contains("onboardingFromSettings = true"))
        assertTrue("설정 버튼 라벨 리소스 사용", block.contains("R.string.settings_btn_permissions"))
    }

    @Test fun settingsIntentsAndRestrictedGuideAreWired() {
        assertTrue(main.contains("Settings.ACTION_APPLICATION_DETAILS_SETTINGS"))
        assertTrue(main.contains("Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS"))
        assertTrue(main.contains("Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME"))
        assertTrue(main.contains("SmsLinkListenerService::class.java"))
        assertTrue(main.contains("Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
        assertTrue(main.contains("Settings.ACTION_USAGE_ACCESS_SETTINGS"))
        assertTrue(main.contains("shouldShowRequestPermissionRationale(Manifest.permission.READ_SMS)"))
        assertTrue(main.contains("shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)"))
        assertTrue(main.contains("GuardianOnboarding.RESTRICTED_ONELINE"))
        assertTrue(main.contains("R.string.perm_open_app_info"))
        assertTrue(main.contains("fun openPermAppDetails("))
        assertTrue(main.contains("fun showPermBlockedDialog("))
    }

    @Test fun permissionLaunchersRecordAskedAndHandleDenial() {
        assertTrue(main.contains("onboardNotifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)"))
        assertTrue(main.contains("onboardSmsLauncher.launch(Manifest.permission.READ_SMS)"))
        assertTrue(main.contains("onOnboardingPermResult(OnboardingPermission.POST_NOTIFICATIONS, granted)"))
        assertTrue(main.contains("onOnboardingPermResult(OnboardingPermission.READ_SMS, granted)"))
        assertTrue(main.contains("markPermAsked(OnboardingPermission.POST_NOTIFICATIONS)"))
        assertTrue(main.contains("markPermAsked(OnboardingPermission.READ_SMS)"))
        assertTrue(main.contains("R.string.perm_denied_toast"))
        // 결과 화면 · 최근 문자 경로도 거부 시 설정 열기로 유도
        assertTrue(main.contains("skippedSmsPermLauncher.launch(Manifest.permission.READ_SMS)"))
        assertTrue(main.contains("smsPermLauncher.launch(Manifest.permission.READ_SMS)"))
        assertTrue(main.contains("fun onSmsPermissionDenied()"))
        assertTrue(main.contains("onSmsPermissionDenied()"))
    }

    @Test fun onResumeRefreshesOnboardingStatesImmediately() {
        val block = onResumeBlock()
        assertTrue(
            "onResume에서 온보딩 화면이면 refreshOnboardingStates()를 호출해야 합니다",
            block.contains("if (currentScreen == Screen.ONBOARDING) refreshOnboardingStates()")
        )
        // 권한 결과 콜백에서도 즉시 갱신
        assertTrue(main.contains("fun onOnboardingPermResult("))
    }
}
