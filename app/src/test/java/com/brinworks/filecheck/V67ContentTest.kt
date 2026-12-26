package com.brinworks.filecheck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V6.7 클리너 원클릭 검사 · 배포 검증.
 *
 * 대표님 지적(2026-12-27 04:39): “폴더 검사도 원클릭으로 되게 만들어야지.”
 * - 메인 버튼 하나 「정리 후보 찾기」(btnCleanerFullScan) · SAF 보조 아웃라인 버튼 유지
 * - 이미 허용: 대화상자 없이 즉시 runFullCleanerScan()
 * - 미허용(첫 1회): 대화상자 없이 AllFilesAccess.openSettings() 직행 + pendingFullCleanerScan=true
 * - onResume 복귀: 허용이면 자동 스캔, 거부면 토스트 1회 + 재탭 시 설정 반복 대신 SAF 폴더 선택 제안
 * - 권한 설정 5번째 행 경로도 pendingFullCleanerScan으로 자동 스캔
 * - 즉각 피드백(버튼 비활성 · 진행 문구 · 중단 버튼) · 0건 결과 문구
 * - 버전 6.7.0 (versionCode 14) · 설치 페이지 V6.7 · ?v=67
 */
class V67ContentTest {

    private val strings = File("src/main/res/values/strings.xml").readText()
    private val layout = File("src/main/res/layout/activity_main.xml").readText()
    private val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
    private val messages = File("src/main/java/com/brinworks/filecheck/engine/GuardianMessages.kt").readText()
    private val gradle = File("build.gradle.kts").readText()
    private val html = File("../docs/index.html").readText()
    private val readme = File("../README.md").readText()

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

    private fun layoutBlock(id: String): String {
        val i = layout.indexOf("android:id=\"@+id/$id\"")
        assertTrue("레이아웃에 $id 가 있어야 합니다", i >= 0)
        val open = layout.lastIndexOf('<', i)
        val close = layout.indexOf("/>", i)
        val end = layout.indexOf("</", i)
        val stop = listOf(close, end).filter { it > i }.minOrNull() ?: layout.length
        return layout.substring(open, stop)
    }

    @Test
    fun versionIs67_andDocsUpdated() {
        assertEquals("6.7.0", stringValue("app_version"))
        assertTrue(gradle.contains("versionCode = 14"))
        assertTrue(gradle.contains("versionName = \"6.7.0\""))
        assertFalse("6.6.0이 남으면 안 됩니다", gradle.contains("\"6.6.0\""))
        assertTrue("설치 페이지 V6.7", html.contains("V6.7"))
        assertTrue("설치 페이지 버전 표기", html.contains("6.7.0 (versionCode 14)"))
        assertTrue("푸터 버전", html.contains("v6.7.0 (versionCode 14)"))
        assertTrue("캐시버스트 ?v=67 배너", html.contains("bringuard_banner.jpg?v=67"))
        assertTrue("캐시버스트 ?v=67 키리니", html.contains("kirin_badge.png?v=67"))
        assertTrue("캐시버스트 ?v=67 베이비", html.contains("kirin_baby.png?v=67"))
        assertTrue("캐시버스트 ?v=67 청년기", html.contains("kirin_youth.png?v=67"))
        assertFalse("옛 ?v=66 캐시버스트가 남으면 안 됩니다", html.contains("?v=66"))
        assertTrue("설치 페이지 V6.7 변경 카드", html.contains("V6.7에서 바뀐 점"))
        assertTrue("설치 페이지 원클릭 소개", html.contains("정리 후보 찾기"))
        assertFalse("테스트 개수 자리표시자가 남으면 안 됩니다", html.contains("__TEST_COUNT__"))
        assertFalse("README 테스트 개수 자리표시자가 남으면 안 됩니다", readme.contains("__TEST_COUNT__"))
        assertTrue("README 버전", readme.contains("V6.7 (versionCode 14, versionName 6.7.0)"))
        assertTrue("README V6.7 절", readme.contains("## V6.7에서 바뀐 점"))
    }

    @Test
    fun cleanerLayout_oneMainButtonAndSafSecondary() {
        assertEquals("정리 후보 찾기", stringValue("cleaner_btn_full"))
        assertEquals("폴더 골라 정리 후보 찾기", stringValue("cleaner_btn_pick"))
        assertTrue(layout.contains("android:id=\"@+id/btnCleanerFullScan\""))
        assertTrue(layout.contains("android:text=\"@string/cleaner_btn_full\""))
        assertTrue("전체 폴더 버튼이 폴더 선택 버튼보다 위(메인)", layout.indexOf("@+id/btnCleanerFullScan") < layout.indexOf("@+id/btnCleanerPick"))
        val full = layoutBlock("btnCleanerFullScan")
        assertTrue("메인 버튼은 채운 강조 버튼", full.contains("android:backgroundTint=\"?attr/g_navy\""))
        val pick = layoutBlock("btnCleanerPick")
        assertTrue("SAF 버튼은 보조 아웃라인 유지", pick.contains("style=\"?attr/materialButtonOutlinedStyle\""))
        assertTrue("SAF 버튼 투명 배경", pick.contains("app:backgroundTint=\"@android:color/transparent\""))
        assertTrue(main.contains("btnCleanerFullScan = findViewById(R.id.btnCleanerFullScan)"))
        assertTrue(main.contains("btnCleanerFullScan.setOnClickListener { onFullCleanerClicked() }"))
        assertTrue("SAF 보조 버튼 유지", main.contains("btnCleanerPick = findViewById(R.id.btnCleanerPick)"))
        assertTrue(main.contains("btnCleanerPick.setOnClickListener {"))
        assertTrue(main.contains("showCleanerPickIntro(viewCleaner = false)"))
        assertTrue("취소 버튼 유지", main.contains("btnCleanerCancel.setOnClickListener { cancelFullCleanerScan() }"))
        assertTrue(layoutBlock("btnCleanerCancel").contains("android:visibility=\"gone\""))
        // 기존 5줄 장문 설명은 한 줄로 축소
        assertEquals(
            "저장공간 전체에서 임시·오래된·대용량·설치 파일과 중복 파일을 찾습니다. 삭제는 고른 항목만 확인 후 진행합니다.",
            stringValue("cleaner_desc")
        )
        assertEquals(
            "정리 후보 찾기 · 폴더 선택",
            stringValue("cleaner_btn_full_denied")
        )
    }

    @Test
    fun click_whenGranted_scansImmediatelyWithoutDialog() {
        val b = block("private fun onFullCleanerClicked()", "private fun requestAllFilesForCleaner(")
        assertTrue("허용 여부를 먼저 확인", b.contains("if (AllFilesAccess.isGranted(this)) {"))
        assertTrue("허용됐으면 그 자리에서 바로 스캔", b.contains("runFullCleanerScan()"))
        assertTrue("허용 상태면 거부 잠금을 풉니다", b.contains("setFullCleanerDenied(false)"))
        assertFalse("안내 대화상자가 뜨면 안 됩니다", b.contains("AlertDialog"))
        assertFalse("권한 안내 문구 참조가 남으면 안 됩니다", main.contains("cleaner_full_perm_"))
        val grantedAt = b.indexOf("if (AllFilesAccess.isGranted(this)) {")
        val scanAt = b.indexOf("runFullCleanerScan()")
        val deniedAt = b.indexOf("isFullCleanerDenied()")
        val requestAt = b.indexOf("requestAllFilesForCleaner(fromCleanerButton = true)")
        assertTrue("허용 → 즉시 스캔이 가장 먼저", grantedAt in 0 until scanAt)
        assertTrue("미허용이고 거부 이력이 없을 때만 설정으로", scanAt < deniedAt && deniedAt < requestAt)
    }

    @Test
    fun firstTapNotGranted_opensSettingsDirectly_marksPending() {
        val b = block("private fun requestAllFilesForCleaner(", "private fun handleFullCleanerPermissionReturn(")
        assertTrue(b.contains("pendingFullCleanerScan = true"))
        assertTrue("버튼에서 온 것임을 구분", b.contains("pendingFromCleanerButton = fromCleanerButton"))
        assertTrue("대화상자 없이 시스템 설정으로 직행", b.contains("AllFilesAccess.openSettings(this)"))
        assertFalse("대화상자가 뜨면 안 됩니다", b.contains("AlertDialog"))
        assertTrue("Android 10 이하는 저장소 읽기 권한 요청", b.contains("storagePermLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)"))
        assertFalse("Android 10 이하 폴백을 지우면 안 됩니다", b.contains("openPermAppDetails"))
    }

    @Test
    fun onResume_grantedAutoScans_deniedToastsOnce() {
        val resume = block("override fun onResume()", "private fun syncBackgroundState()")
        assertTrue("복귀 시 대기 중이던 전체 검사 처리", resume.contains("if (pendingFullCleanerScan)"))
        assertTrue(resume.contains("val fromCleanerButton = pendingFromCleanerButton"))
        assertTrue(resume.contains("pendingFromCleanerButton = false"))
        assertTrue("허용 여부 확인", resume.contains("handleFullCleanerPermissionReturn(AllFilesAccess.isGranted(this), fromCleanerButton)"))
        assertTrue(resume.contains("applyFullCleanerButtonLabel()"))

        val h = block("private fun handleFullCleanerPermissionReturn(", "private fun isFullCleanerDenied()")
        assertTrue("복귀 시 허용 여부 재확인", h.contains("if (granted || AllFilesAccess.isGranted(this))"))
        assertTrue("허용됐으면 자동 스캔", h.contains("runFullCleanerScan()"))
        assertTrue("거부 시 토스트 1회", h.contains("toast(getString(R.string.cleaner_full_permission_denied))"))
        assertTrue("버튼에서 거부한 경우에만 재요청 잠금", h.contains("if (fromCleanerButton) setFullCleanerDenied(true)"))
        val ok = h.indexOf("runFullCleanerScan()")
        val deny = h.indexOf("toast(getString(R.string.cleaner_full_permission_denied))")
        assertTrue("허용 분기와 거부 분기가 서로 다른 길", ok in 0 until deny)

        val denied = stringValue("cleaner_full_permission_denied")!!
        assertTrue("거부 안내 문구", denied.contains("모든 파일 액세스 없이 검사하려면 폴더를 골라 주세요"))
        assertEquals("모든 파일 액세스 없이 검사하려면 폴더를 골라 주세요.", denied)
    }

    @Test
    fun permissionSettingsRow_alsoTriggersAutoScan() {
        val open = block("private fun openOnboardingAllFilesSettings()", "/** 배지 탭 동작:")
        assertTrue("권한 행 경로도 pendingFullCleanerScan을 세팅", open.contains("pendingFullCleanerScan = true"))
        assertTrue("권한 행 경로는 버튼 출발이 아님", open.contains("pendingFromCleanerButton = false"))
        assertTrue(open.contains("AllFilesAccess.openSettings(this)"))
        assertTrue("Android 10 이하 폴백", open.contains("onboardStorageLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)"))
        assertTrue("설정 열기 실패 시 pending 해제", open.contains("pendingFullCleanerScan = false"))
        val click = block("private fun onPermRowClicked(permission: OnboardingPermission)", "private fun pillBackground(")
        assertTrue("5번째 행 배지 탭 → openOnboardingAllFilesSettings", click.contains("openOnboardingAllFilesSettings()"))
        val launcher = block("private val onboardStorageLauncher =", "private val skippedSmsPermLauncher =")
        assertTrue("Android 10 이하 결과에서도 자동 스캔", launcher.contains("pendingFullCleanerScan && !pendingFromCleanerButton"))
        assertTrue(launcher.contains("handleFullCleanerPermissionReturn(true, fromCleanerButton = false)"))
    }

    @Test
    fun deniedRetap_suggestsSafPick_insteadOfSettingsLoop() {
        val b = block("private fun onFullCleanerClicked()", "private fun requestAllFilesForCleaner(")
        assertTrue("거부 이력이 있으면 설정으로 또 보내지 않습니다", b.contains("if (isFullCleanerDenied()) {"))
        assertTrue(b.contains("toast(getString(R.string.cleaner_full_suggest_pick))"))
        val deniedBranch = b.substring(b.indexOf("if (isFullCleanerDenied()) {"), b.indexOf("requestAllFilesForCleaner(fromCleanerButton = true)"))
        assertFalse("재탭 시 설정 열기를 다시 호출하지 않습니다", deniedBranch.contains("openSettings"))
        assertFalse("재탭 시 대화상자를 띄우지 않습니다", deniedBranch.contains("AlertDialog"))
        val suggest = stringValue("cleaner_full_suggest_pick")!!
        assertTrue(suggest.contains("폴더 골라 정리 후보 찾기"))
        assertTrue(suggest.endsWith("주세요."))

        val label = block("private fun applyFullCleanerButtonLabel()", "private fun setCleanerButtonsEnabled(")
        assertTrue("허용 상태면 기본 라벨", label.contains("R.string.cleaner_btn_full"))
        assertTrue("거부하고 돌아온 경우에만 버튼 라벨 보조", label.contains("R.string.cleaner_btn_full_denied"))
        assertTrue(label.contains("isFullCleanerDenied() && !AllFilesAccess.isGranted(this)"))

        val mark = block("private fun setFullCleanerDenied(", "private fun applyFullCleanerButtonLabel()")
        assertTrue("거부 상태를 기기에 저장", mark.contains("permPrefs().edit().putBoolean(\"full_cleaner_denied\", denied)"))
        val read = block("private fun isFullCleanerDenied()", "private fun setFullCleanerDenied(")
        assertTrue(read.contains("permPrefs().getBoolean(\"full_cleaner_denied\", false)"))
        assertTrue("같은 허용 상태에서는 두 번 다시 묻지 않음", main.contains("if (AllFilesAccess.isGranted(this)) {"))
    }

    @Test
    fun scanFeedback_disablesButtonsImmediately_andZeroResultMessage() {
        val b = block("private fun runFullCleanerScan()", "private fun renderCleaner(")
        val disableAt = b.indexOf("setCleanerButtonsEnabled(false)")
        val launchAt = b.indexOf("scope.launch")
        assertTrue("코루틴을 띄우기 전에 동기적으로 버튼을 잠급니다(0.2초 안 즉각 피드백)", disableAt in 0 until launchAt)
        assertTrue("끝나면 버튼을 다시 풉니다", b.contains("setCleanerButtonsEnabled(true)"))
        assertTrue("끝난 뒤 버튼 복구는 cleanerBusy=false 다음", b.indexOf("cleanerBusy = false") < b.indexOf("setCleanerButtonsEnabled(true)"))
        assertTrue("진행 문구를 즉시 표시", b.contains("tvCleanerNote.text = getString(R.string.cleaner_full_scanning, 0)"))
        assertTrue("중단 버튼 즉시 표시", b.contains("btnCleanerCancel.visibility = View.VISIBLE"))
        assertTrue("진행 파일 수 갱신", b.contains("R.string.cleaner_full_scanning, count"))

        val helper = block("private fun setCleanerButtonsEnabled(enabled: Boolean)", "private fun cancelFullCleanerScan()")
        assertTrue("메인 버튼 비활성", helper.contains("btnCleanerFullScan.isEnabled = enabled"))
        assertTrue("보조 버튼 비활성", helper.contains("btnCleanerPick.isEnabled = enabled"))
        assertEquals("정리 후보를 찾는 중입니다. %1\$d개 확인", stringValue("cleaner_full_scanning"))

        assertEquals("정리할 파일을 찾지 못했습니다.", stringValue("cleaner_none_found"))
        val render = block("private fun renderCleaner(", "private fun cleanerHeader(")
        assertTrue("0건일 때 명확한 안내", render.contains("tvCleanerNote.text = getString(R.string.cleaner_none_found)"))
    }

    @Test
    fun oldPermissionDialogStringsRemoved_andPoliteNewStrings() {
        for (n in listOf("cleaner_full_perm_title", "cleaner_full_perm_msg", "cleaner_full_perm_open", "cleaner_full_perm_pick")) {
            assertFalse("권한 안내 대화상자 문구가 남으면 안 됩니다: $n", strings.contains("name=\"$n\""))
        }
        for (n in listOf("cleaner_btn_full", "cleaner_btn_full_denied", "cleaner_full_suggest_pick", "cleaner_full_auto_start", "cleaner_full_permission_denied")) {
            val v = stringValue(n)
            assertTrue("문구가 있어야 합니다: $n", v != null && v.isNotBlank())
        }
        assertTrue(stringValue("cleaner_full_auto_start")!!.endsWith("니다."))
        assertTrue(stringValue("cleaner_btn_pick") == "폴더 골라 정리 후보 찾기")
    }

    @Test
    fun treatmentWording_stillUntouchedPendingDecision() {
        assertTrue(strings.contains("name=\"dash_heal_note\">버튼 하나로 어플·APK·문자 링크를 한 번에 살펴보고 치료합니다.<"))
        assertTrue(strings.contains("name=\"heal_scanning\">가디언 키리니가 기기를 꼼꼼히 살피고 치료하는 중입니다.<"))
        assertTrue(messages.contains("const val HEAL_FINISHING = \"기기 치료를 마무리하는 중입니다.\""))
        assertEquals("문자열 리소스의 ‘치료’ 문구는 dash_heal_note · heal_scanning 두 곳 그대로", 2, Regex("치료").findAll(strings).count())
    }
}
