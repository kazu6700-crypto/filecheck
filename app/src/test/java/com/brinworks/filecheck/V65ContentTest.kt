package com.brinworks.filecheck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V6.5 권한 온보딩 개편 · 배포 검증.
 *
 * - 버전 6.5.0 (versionCode 12) · 설치 페이지 V6.5 · ?v=65
 * - P1-1 설정 → 「권한 설정」 대화상자 닫힘(GuardianOnboardingTest에서 함께 확인)
 * - P1-2/P1-3 상태 머신 · 제한된 설정 안내(GuardianOnboardingTest)
 * - P2 홈 백그라운드 감시 카드의 알림 권한 칩 · 문자 감시 안내 1단계화
 * - P2 클리너 탭 안내 대화상자 좌측 버튼 중복(닫기 / 닫기) 제거
 * - ‘치료’→‘보호’ 3곳은 대표님 확인 대기라 이번에도 그대로 둡니다
 */
class V65ContentTest {

    private val strings = File("src/main/res/values/strings.xml").readText()
    private val layout = File("src/main/res/layout/activity_main.xml").readText()
    private val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
    private val messages = File("src/main/java/com/brinworks/filecheck/engine/GuardianMessages.kt").readText()
    private val gradle = File("build.gradle.kts").readText()

    private fun stringValue(name: String): String? {
        val m = Regex("<string name=\"$name\">([^<]*)</string>").find(strings) ?: return null
        return m.groupValues[1]
    }

    private fun block(startMarker: String, endMarker: String): String {
        val s = main.indexOf(startMarker)
        val e = main.indexOf(endMarker, s)
        assertTrue("블록을 찾지 못했습니다: $startMarker", s >= 0 && e > s)
        return main.substring(s, e)
    }

    @Test fun versionIs65() {
        assertEquals("6.5.0", stringValue("app_version"))
        assertTrue(gradle.contains("versionCode = 12"))
        assertTrue(gradle.contains("versionName = \"6.5.0\""))
    }

    @Test fun docsPage_usesV65And65CacheBust() {
        val html = File("../docs/index.html").readText()
        assertTrue("설치 페이지에 V6.5가 있어야 합니다", html.contains("V6.5"))
        assertTrue("설치 페이지 버전 표기", html.contains("6.5.0 (versionCode 12)"))
        assertTrue("캐시버스트 ?v=65", html.contains("bringuard_banner.jpg?v=65"))
        assertTrue("캐시버스트 ?v=65", html.contains("kirin_badge.png?v=65"))
        assertTrue("가디언 키리니 소개", html.contains("가디언 키리니"))
        assertFalse("옛 강아지 문구가 남으면 안 됩니다", html.contains("강아지"))
        assertFalse("옛 로봇 가디언 문구가 남으면 안 됩니다", html.contains("로봇 가디언"))
    }

    @Test fun cleanerIntroDialog_hasNoDuplicateCloseButton() {
        val b = block("private fun showCleanerPickIntro(", "// ---------- V6.5 권한 상태 머신")
        assertFalse("좌측 중립 버튼을 ‘닫기’로 덮어쓰던 코드가 남으면 안 됩니다", b.contains("if (!viewCleaner) b.setNeutralButton(R.string.dialog_close, null)"))
        assertFalse("중립 버튼을 닫기로 바꾸면 안 됩니다", b.contains(".setNeutralButton(R.string.dialog_close"))
        assertTrue("‘정리 화면 보기’ 중립 버튼은 홈 카드에서만 보여 줍니다", b.contains("if (viewCleaner) {"))
        val idxIf = b.indexOf("if (viewCleaner) {")
        val idxNeutral = b.indexOf(".setNeutralButton(R.string.cleaner_pick_intro_view)")
        assertTrue("중립 버튼은 if (viewCleaner) 안에 있어야 합니다", idxIf in 0 until idxNeutral)
        assertTrue("버튼은 [닫기][폴더 고르기] 두 개만", b.contains(".setPositiveButton(R.string.cleaner_pick_intro_btn)"))
        assertTrue(b.contains(".setNegativeButton(R.string.dialog_close, null)"))
    }

    @Test fun homeWatchCard_showsNotificationPermissionChip() {
        assertTrue(layout.contains("android:id=\"@+id/tvHomeRealtimePermChip\""))
        assertTrue(layout.contains("@string/home_notif_perm_chip"))
        assertEquals("알림 권한 필요 · 허용", stringValue("home_notif_perm_chip"))
        assertTrue(main.contains("tvHomeRealtimePermChip = findViewById(R.id.tvHomeRealtimePermChip)"))
        assertTrue(main.contains("tvHomeRealtimePermChip.setOnClickListener { requestNotifFromHomeChip() }"))
        assertTrue(main.contains("private fun updateNotifPermChip()"))
        assertTrue(main.contains("tvHomeRealtimePermChip.visibility = if (Notifications.canPost(this)) View.GONE else View.VISIBLE"))
        assertTrue("updateHomeWatchUi에서 칩 갱신", block("private fun updateHomeWatchUi()", "private fun updateHomeMeta()").contains("updateNotifPermChip()"))
        assertTrue("refreshWatchUi에서 칩 갱신", block("private fun refreshWatchUi()", "private fun tickWatchGrant()").contains("updateNotifPermChip()"))
        // 토글에서 영구 거부면 그 자리에서 설정 열기로 유도
        assertTrue(main.contains("if (notifPermanent) showPermBlockedDialog(OnboardingPermission.POST_NOTIFICATIONS)"))
        assertTrue(main.contains("private fun requestNotifFromHomeChip()"))
    }

    @Test fun smsWatchDialog_isOneStepToListenerSettings() {
        val b = block("private fun showSmsWatchDialog()", "private fun showSmsDialog()")
        assertTrue("알림 접근이 없으면 한 번의 대화상자에서 바로 설정으로", b.contains("!listenerReady -> b.setPositiveButton(R.string.sms_need_access_open) { _, _ -> openSmsListenerSettingsFromHome() }"))
        assertFalse("2단계로 이어지던 onSmsToggled(!smsOn) 호출은 없어야 합니다", b.contains("onSmsToggled(!smsOn)"))
        assertTrue(b.contains(".setNeutralButton(R.string.sms_watch_dialog_scan)"))
        assertTrue(main.contains("private fun openSmsListenerSettingsFromHome()"))
        val open = block("private fun openNotificationListenerSettings(): Boolean", "private fun openSmsListenerSettingsFromHome()")
        assertTrue("API 30+ 상세 화면", open.contains("Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS"))
        assertTrue("컴포넌트 이름을 넘깁니다", open.contains("Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME"))
        assertTrue(open.contains("SmsLinkListenerService::class.java"))
        assertTrue("그 아래는 목록 화면 폴백", open.contains("Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
    }

    @Test fun onboardingListenerRow_doesNotTurnOnSmsWatchAutomatically() {
        val b = block("private fun openOnboardingListenerSettings()", "private fun openOnboardingUsageSettings()")
        assertTrue(b.contains("markPermSettingsOpened(OnboardingPermission.NOTIFICATION_LISTENER)"))
        assertFalse("온보딩에서 알림 접근을 허용해도 문자 감시 스위치는 자동으로 켜지 않습니다", b.contains("pendingSmsSettings = true"))
        assertFalse(b.contains("setSmsWatchEnabled"))
    }

    @Test fun newStrings_arePoliteAndPresent() {
        for (n in listOf("perm_denied_toast", "perm_notif_denied_toast")) {
            val v = stringValue(n)
            assertTrue("문구가 있어야 합니다: $n", v != null)
            assertTrue("입니다/습니다 체가 아닙니다: $n → $v", v!!.endsWith("니다.") || v.endsWith("습니다."))
        }
        for (n in listOf("perm_header_count", "perm_open_app_info", "home_notif_perm_chip", "perm_info_desc")) {
            assertTrue("문구가 있어야 합니다: $n", stringValue(n) != null)
        }
        assertTrue(main.contains("R.string.perm_header_count"))
        assertTrue(main.contains("R.string.perm_open_app_info"))
        assertTrue(main.contains("R.string.perm_info_desc"))
    }

    @Test fun treatmentWording_stillUntouchedPendingDecision() {
        assertTrue(strings.contains("name=\"dash_heal_note\">버튼 하나로 어플·APK·문자 링크를 한 번에 살펴보고 치료합니다.<"))
        assertTrue(strings.contains("name=\"heal_scanning\">가디언 키리니가 기기를 꼼꼼히 살피고 치료하는 중입니다.<"))
        assertTrue(messages.contains("const val HEAL_FINISHING = \"기기 치료를 마무리하는 중입니다.\""))
        assertEquals("문자열 리소스의 ‘치료’ 문구는 dash_heal_note · heal_scanning 두 곳 그대로", 2, Regex("치료").findAll(strings).count())
    }

    @Test fun smsDeniedFromResultAndRecent_guidesToSettings() {
        assertTrue(main.contains("private fun onSmsPermissionDenied()"))
        val b = block("private fun onSmsPermissionDenied()", "private fun showPermBlockedDialog(")
        assertTrue(b.contains("R.string.perm_open_app_info"))
        assertTrue(b.contains("openPermAppDetails(OnboardingPermission.READ_SMS)"))
        assertTrue(b.contains("GuardianOnboarding.DENIED_NOTE"))
        assertTrue("smsPermLauncher 거부 시 안내", block("private val smsPermLauncher =", "private val onboardNotifLauncher =").contains("onSmsPermissionDenied()"))
        assertTrue("skippedSmsPermLauncher 거부 시 안내", block("private val skippedSmsPermLauncher =", "private val exportLauncher =").contains("onSmsPermissionDenied()"))
    }
}
