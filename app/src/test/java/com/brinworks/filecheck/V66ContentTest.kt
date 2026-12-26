package com.brinworks.filecheck

import com.brinworks.filecheck.engine.GuardianOnboarding
import com.brinworks.filecheck.engine.OnboardingPermission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V6.6 클리너 전체 폴더 검사('모든 파일 액세스') · 배포 검증.
 *
 * - 버전 6.6.0 (versionCode 13) · 설치 페이지 V6.6 · ?v=66
 * - 매니페스트 MANAGE_EXTERNAL_STORAGE + Android 10 이하 READ_EXTERNAL_STORAGE 폴백
 * - AllFilesAccess 유틸(Environment.isExternalStorageManager · ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION → 폴백)
 * - 클리너 탭 메인 「전체 폴더 정리 후보 찾기」 · 보조 아웃라인 「폴더 골라 정리 후보 찾기」 · 「중단」
 * - 권한 안내 대화상자 → 권한 설정 열기 → onResume 자동 시작 · 백그라운드 코루틴 · 안전 상한/취소
 * - 직접 삭제 실패 건수 정직 표시 · 보호 경로 재확인
 * - 온보딩 5번째 행 '모든 파일 액세스' · N/5
 * - README Google Play 심사용 메모
 */
class V66ContentTest {

    private val strings = File("src/main/res/values/strings.xml").readText()
    private val layout = File("src/main/res/layout/activity_main.xml").readText()
    private val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
    private val messages = File("src/main/java/com/brinworks/filecheck/engine/GuardianMessages.kt").readText()
    private val onboarding = File("src/main/java/com/brinworks/filecheck/engine/GuardianOnboarding.kt").readText()
    private val manifest = File("src/main/AndroidManifest.xml").readText()
    private val gradle = File("build.gradle.kts").readText()
    private val allFiles = File("src/main/java/com/brinworks/filecheck/platform/AllFilesAccess.kt").readText()
    private val scanner = File("src/main/java/com/brinworks/filecheck/engine/FullFolderScanner.kt").readText()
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
    fun versionIs66_andDocsUpdated() {
        assertEquals("6.6.0", stringValue("app_version"))
        assertTrue(gradle.contains("versionCode = 13"))
        assertTrue(gradle.contains("versionName = \"6.6.0\""))
        assertFalse("6.5.0이 남으면 안 됩니다", gradle.contains("\"6.5.0\""))
        assertTrue("설치 페이지 V6.6", html.contains("V6.6"))
        assertTrue("설치 페이지 버전 표기", html.contains("6.6.0 (versionCode 13)"))
        assertTrue("푸터 버전", html.contains("v6.6.0 (versionCode 13)"))
        assertTrue("캐시버스트 ?v=66 배너", html.contains("bringuard_banner.jpg?v=66"))
        assertTrue("캐시버스트 ?v=66 키리니", html.contains("kirin_badge.png?v=66"))
        assertTrue("캐시버스트 ?v=66 베이비", html.contains("kirin_baby.png?v=66"))
        assertTrue("캐시버스트 ?v=66 청년기", html.contains("kirin_youth.png?v=66"))
        assertFalse("옛 ?v=65 캐시버스트가 남으면 안 됩니다", html.contains("?v=65"))
        assertTrue("설치 페이지 소개", html.contains("전체 폴더 정리 후보 찾기"))
        assertTrue("설치 페이지 권한 소개", html.contains("모든 파일 액세스"))
        assertFalse("테스트 개수 자리표시자가 남으면 안 됩니다", html.contains("__TEST_COUNT__"))
        assertFalse("README 테스트 개수 자리표시자가 남으면 안 됩니다", readme.contains("__TEST_COUNT__"))
    }

    @Test
    fun manifestDeclaresAllFilesAccessAndLegacyStorageFallback() {
        assertTrue(
            "매니페스트에 MANAGE_EXTERNAL_STORAGE 선언",
            manifest.contains("<uses-permission android:name=\"android.permission.MANAGE_EXTERNAL_STORAGE\" tools:ignore=\"ScopedStorage\" />")
        )
        assertTrue("Android 10 이하 폴백 권한", manifest.contains("android.permission.READ_EXTERNAL_STORAGE"))
        assertTrue("폴백 권한은 API 29 이하로 제한", manifest.contains("android:maxSdkVersion=\"29\""))
        assertTrue("권한 설명 주석", manifest.contains("Android/data") && manifest.contains("Android/obb"))
    }

    @Test
    fun allFilesAccessHelper_checksAndOpensSettingsWithFallback() {
        assertTrue(allFiles.contains("Environment.isExternalStorageManager()"))
        assertTrue(allFiles.contains("Build.VERSION_CODES.R"))
        assertTrue("API 29 이하 폴백", allFiles.contains("android.Manifest.permission.READ_EXTERNAL_STORAGE"))
        assertTrue(allFiles.contains("Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION"))
        assertTrue("package:<패키지명> URI", allFiles.contains("package:\${activity.packageName}"))
        assertTrue("전체 목록 폴백", allFiles.contains("Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION"))
        val openStart = allFiles.indexOf("fun openSettings(")
        val openBlock = allFiles.substring(openStart)
        val appIntent = openBlock.indexOf("ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION")
        val fallback = openBlock.indexOf("ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION")
        assertTrue("앱 전용 화면을 먼저 시도하고 실패 시 전체 목록으로 폴백", appIntent in 0 until fallback)
        assertTrue("실패는 예외를 잡아 다음 후보로", openBlock.contains("catch (_: Exception)"))
        assertTrue("MainActivity가 AllFilesAccess 사용", main.contains("AllFilesAccess.isGranted(this)"))
        assertTrue(main.contains("AllFilesAccess.openSettings(this)"))
    }

    @Test
    fun cleanerLayout_hasFullScanPrimaryAndSafSecondaryAndCancel() {
        assertTrue(layout.contains("android:id=\"@+id/btnCleanerFullScan\""))
        assertTrue(layout.contains("android:text=\"@string/cleaner_btn_full\""))
        assertTrue(layout.contains("android:id=\"@+id/btnCleanerPick\""))
        assertTrue(layout.contains("android:id=\"@+id/btnCleanerCancel\""))
        assertTrue("전체 폴더 버튼이 폴더 선택 버튼보다 위(메인)", layout.indexOf("@+id/btnCleanerFullScan") < layout.indexOf("@+id/btnCleanerPick"))
        val full = layoutBlock("btnCleanerFullScan")
        assertTrue("메인 버튼은 채운 강조 버튼", full.contains("android:backgroundTint=\"?attr/g_navy\""))
        val pick = layoutBlock("btnCleanerPick")
        assertTrue("기존 폴더 버튼은 보조 아웃라인 스타일", pick.contains("style=\"?attr/materialButtonOutlinedStyle\""))
        assertTrue("보조 버튼 투명 배경", pick.contains("app:backgroundTint=\"@android:color/transparent\""))
        assertEquals("전체 폴더 정리 후보 찾기", stringValue("cleaner_btn_full"))
        assertEquals("폴더 골라 정리 후보 찾기", stringValue("cleaner_btn_pick"))
        assertEquals("중단", stringValue("cleaner_cancel"))
        assertTrue("취소 버튼은 평소 숨김", layoutBlock("btnCleanerCancel").contains("android:visibility=\"gone\""))
        assertTrue(main.contains("btnCleanerFullScan = findViewById(R.id.btnCleanerFullScan)"))
        assertTrue(main.contains("btnCleanerCancel = findViewById(R.id.btnCleanerCancel)"))
        assertTrue(main.contains("btnCleanerFullScan.setOnClickListener { onFullCleanerClicked() }"))
        assertTrue(main.contains("btnCleanerCancel.setOnClickListener { cancelFullCleanerScan() }"))
        // 기존 SAF 폴더 버튼은 그대로 설명 대화상자를 거칩니다(V6.4 회귀 방지).
        assertTrue(main.contains("btnCleanerPick.setOnClickListener {"))
        assertTrue(main.contains("showCleanerPickIntro(viewCleaner = false)"))
    }

    @Test
    fun cleanerFullScanFlow_permissionDialogAndResumeAutoScan() {
        val b = block("private fun onFullCleanerClicked()", "private fun requestAllFilesForCleaner()")
        assertTrue("이미 허용되면 바로 검사", b.contains("if (AllFilesAccess.isGranted(this))"))
        assertTrue(b.contains("runFullCleanerScan()"))
        assertTrue("권한 안내 대화상자 제목", b.contains("R.string.cleaner_full_perm_title"))
        assertTrue("권한 안내 대화상자 문구", b.contains("R.string.cleaner_full_perm_msg"))
        assertTrue("「권한 설정 열기」", b.contains(".setPositiveButton(R.string.cleaner_full_perm_open)"))
        assertTrue("「폴더 하나씩 고르기」", b.contains(".setNegativeButton(R.string.cleaner_full_perm_pick)"))
        assertTrue("보조 흐름은 기존 SAF 폴더 선택", b.contains("launchCleanerTreePicker()"))

        assertEquals("모든 파일 액세스", stringValue("cleaner_full_perm_title"))
        assertEquals("권한 설정 열기", stringValue("cleaner_full_perm_open"))
        assertEquals("폴더 하나씩 고르기", stringValue("cleaner_full_perm_pick"))
        val msg = stringValue("cleaner_full_perm_msg")!!.replace("\\'", "'")
        assertEquals(
            "전체 폴더를 한 번에 검사하려면 '모든 파일 액세스' 권한이 필요합니다. 삭제는 직접 고른 항목만 진행합니다.",
            msg
        )

        val req = block("private fun requestAllFilesForCleaner()", "private fun cancelFullCleanerScan()")
        assertTrue(req.contains("pendingFullCleanerScan = true"))
        assertTrue(req.contains("AllFilesAccess.openSettings(this)"))
        assertTrue("Android 10 이하는 저장소 읽기 권한 요청", req.contains("storagePermLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)"))

        val resume = block("override fun onResume()", "private fun syncBackgroundState()")
        assertTrue("복귀 시 대기 중이던 전체 검사 시작", resume.contains("if (pendingFullCleanerScan)"))
        assertTrue(resume.contains("AllFilesAccess.isGranted(this)"))
        assertTrue(resume.contains("runFullCleanerScan()"))
        assertTrue("미허용 시 안내", resume.contains("R.string.cleaner_full_permission_denied"))
    }

    @Test
    fun fullScanRunsOffMainThreadWithCapAndCancel() {
        val b = block("private fun runFullCleanerScan()", "private fun renderCleaner(")
        assertTrue("저장소 루트", b.contains("Environment.getExternalStorageDirectory()"))
        assertTrue("백그라운드 코루틴 IO", b.contains("withContext(Dispatchers.IO)"))
        assertTrue("FullFolderScanner 사용", b.contains("FullFolderScanner.scan("))
        assertTrue("취소 플래그", b.contains("isCancelled = { cleanerFullCancelRequested }"))
        assertTrue("진행 파일 수 표시", b.contains("R.string.cleaner_full_scanning, count"))
        assertTrue("결과는 기존 클리너 렌더러로", b.contains("renderCleaner(result.junk.items, result.duplicates.groups)"))
        assertTrue("보고 문구 요약", b.contains("R.string.cleaner_full_summary"))
        assertTrue("중단 결과 안내", b.contains("R.string.cleaner_full_cancelled"))
        assertTrue(b.contains("btnCleanerCancel.visibility = View.VISIBLE"))
        assertTrue(b.contains("btnCleanerCancel.visibility = View.GONE"))
        assertTrue(main.contains("cleanerFullCancelRequested = true"))

        val cancel = block("private fun cancelFullCleanerScan()", "private fun runFullCleanerScan()")
        assertTrue(cancel.contains("cleanerFullCancelRequested = true"))
        assertTrue(cancel.contains("R.string.cleaner_full_cancelling"))

        assertTrue("엔진 기본 상한 40,000개", scanner.contains("const val MAX_FILES = 40_000"))
        assertTrue("엔진 기본 깊이 12", scanner.contains("const val MAX_DEPTH = 12"))
        assertTrue("진행 콜백", scanner.contains("onProgress"))
        assertTrue("취소 콜백", scanner.contains("isCancelled"))
    }

    @Test
    fun fullScanDeleteHonestlyReportsFailuresAndGuardsProtected() {
        val b = block("private fun executeCleanerDelete(", "private fun directDeleteFile(")
        assertTrue("SAF 모드 유지", b.contains("CleanerMode.SAF"))
        assertTrue("전체 폴더 모드", b.contains("CleanerMode.FULL"))
        assertTrue("안전 삭제 계획 재사용", b.contains("FileManagerBackend.planDelete("))
        assertTrue(b.contains("FileManagerBackend.executeDeletePlan(plan, userConfirmed = true)"))
        assertTrue("직접 삭제", b.contains("directDeleteFile(path, fullRoot)"))
        val full = b.substring(b.indexOf("CleanerMode.FULL"))
        assertTrue("허용 루트는 저장소 루트", full.contains("allowedRoots = listOf(fullRoot)"))
        assertTrue("삭제 후 같은 방식으로 다시 검사", main.contains("CleanerMode.FULL -> runFullCleanerScan()"))

        val d = block("private fun directDeleteFile(", "// ---------- V4 미사용 앱 ----------")
        assertTrue("삭제 전 보호 경로 재확인", d.contains("FullFolderScanner.isProtectedPath(path, fullRoot)"))
        assertTrue("실제 파일 삭제", d.contains("f.delete()"))
        assertTrue("실패는 false로", d.contains("catch (_: Exception)") && d.contains("false"))

        // 실패 건수는 executeDeletePlan 문장으로 그대로 표시됩니다.
        val backend = File("src/main/java/com/brinworks/filecheck/engine/FileManagerBackend.kt").readText()
        assertTrue(backend.contains("개는 삭제하지 못했습니다."))
        assertTrue(main.contains("toast(sentence)"))
    }

    @Test
    fun onboardingFifthRow_allFilesAccess() {
        assertEquals(5, GuardianOnboarding.rows.size)
        assertEquals(5, OnboardingPermission.entries.size)
        val row = GuardianOnboarding.row(OnboardingPermission.ALL_FILES_ACCESS)
        assertEquals("모든 파일 액세스", row.title)
        assertEquals("모든 파일 액세스", GuardianOnboarding.ALL_FILES_TITLE)
        assertEquals(
            "저장공간 전체에서 임시·오래된·중복 파일과 설치 파일을 찾습니다. 삭제는 고른 항목만 확인 후 진행합니다.",
            GuardianOnboarding.ALL_FILES_DETAIL
        )
        assertTrue(row.detail.startsWith(GuardianOnboarding.ALL_FILES_DETAIL))
        assertTrue(row.detail.contains(GuardianOnboarding.ALL_FILES_SAFETY_NOTE))
        assertTrue(onboarding.contains("ALL_FILES_ACCESS(\"all_files\", \"android.permission.MANAGE_EXTERNAL_STORAGE\", false)"))
        assertFalse(OnboardingPermission.ALL_FILES_ACCESS.runtime)
        // 5번째 행 추가 후 진행률은 N/5 (OnboardingPermission.entries.size = 5).
        assertTrue(main.contains("OnboardingPermission.entries.count { onboardingPermState(it) == PermState.GRANTED }"))
        assertTrue(main.contains("OnboardingPermission.entries.size"))
        assertTrue("헤더 카운트는 항목 수를 그대로 씁니다", main.contains("getString(\n            R.string.perm_header_count,"))
        assertEquals("허용한 항목 %1\$d / %2\$d", stringValue("perm_header_count"))
    }

    @Test
    fun onboardingAllFilesRow_isWiredToSettingsAndLegacyRuntimeFallback() {
        val grant = block("private fun isPermGranted(permission: OnboardingPermission)", "private fun onboardingPermState(")
        assertTrue(grant.contains("OnboardingPermission.ALL_FILES_ACCESS -> AllFilesAccess.isGranted(this)"))

        val state = block("private fun onboardingPermState(permission: OnboardingPermission)", "private fun onOnboardingPermResult(")
        assertTrue("Android 11+는 허용 여부만", state.contains("GuardianOnboarding.settingsOnlyState(granted = granted, settingsOpened = false)"))
        assertTrue("Android 10 이하는 런타임 상태 머신", state.contains("Manifest.permission.READ_EXTERNAL_STORAGE"))

        val open = block("private fun openOnboardingAllFilesSettings()", "/** 배지 탭 동작:")
        assertTrue(open.contains("AllFilesAccess.openSettings(this)"))
        assertTrue(open.contains("onboardStorageLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)"))
        assertTrue(open.contains("openPermAppDetails(OnboardingPermission.ALL_FILES_ACCESS)"))

        val click = block("private fun onPermRowClicked(permission: OnboardingPermission)", "private fun pillBackground(")
        assertTrue(click.contains("if (permission == OnboardingPermission.ALL_FILES_ACCESS)"))
        assertTrue(click.contains("openOnboardingAllFilesSettings()"))
        assertTrue(main.contains("onboardStorageLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)"))
    }

    @Test
    fun newStringsPresentAndPolite() {
        for (n in listOf(
            "cleaner_btn_full", "cleaner_cancel", "cleaner_full_perm_title",
            "cleaner_full_perm_open", "cleaner_full_perm_pick", "cleaner_full_cancelling",
            "cleaner_full_cancelled", "cleaner_full_permission_denied",
            "cleaner_full_truncated", "cleaner_full_safety_note"
        )) {
            val v = stringValue(n)
            assertTrue("문구가 있어야 합니다: $n", v != null && v.isNotBlank())
        }
        for (n in listOf(
            "cleaner_full_perm_msg", "cleaner_full_cancelling", "cleaner_full_cancelled",
            "cleaner_full_permission_denied", "cleaner_full_truncated", "cleaner_full_safety_note"
        )) {
            val v = stringValue(n)!!
            assertTrue("입니다/습니다 체가 아닙니다: $n → $v", v.endsWith("니다.") || v.endsWith("습니다."))
        }
        assertTrue("cleaner_full_scanning 포맷", stringValue("cleaner_full_scanning")!!.contains("%1\$d"))
        assertTrue("cleaner_full_summary 포맷", stringValue("cleaner_full_summary")!!.contains("%1\$d") && stringValue("cleaner_full_summary")!!.contains("%2\$s"))
        assertTrue("SAF 보조 버튼 문구 유지", strings.contains("name=\"cleaner_btn_pick\">폴더 골라 정리 후보 찾기<"))
        assertTrue("cleanner_desc 전체 폴더 안내", stringValue("cleaner_desc")!!.contains("전체 저장공간"))
        assertTrue("cleaner_desc 폴더 선택 유지", stringValue("cleaner_desc")!!.contains("폴더 하나만 골라"))
    }

    @Test
    fun readmeHasPlayReviewMemoAndV66Section() {
        assertTrue(readme.contains("V6.6 (versionCode 13, versionName 6.6.0)"))
        assertTrue("V6.6 절", readme.contains("## V6.6에서 바뀐 점"))
        assertTrue("Google Play 심사 메모", readme.contains("Google Play 심사용 메모"))
        assertTrue("MANAGE_EXTERNAL_STORAGE 언급", readme.contains("MANAGE_EXTERNAL_STORAGE"))
        assertTrue("권한 선언서 제출 필요", readme.contains("권한 선언서"))
    }

    @Test
    fun treatmentWording_stillUntouchedPendingDecision() {
        assertTrue(strings.contains("name=\"dash_heal_note\">버튼 하나로 어플·APK·문자 링크를 한 번에 살펴보고 치료합니다.<"))
        assertTrue(strings.contains("name=\"heal_scanning\">가디언 키리니가 기기를 꼼꼼히 살피고 치료하는 중입니다.<"))
        assertTrue(messages.contains("const val HEAL_FINISHING = \"기기 치료를 마무리하는 중입니다.\""))
        assertEquals("문자열 리소스의 ‘치료’ 문구는 dash_heal_note · heal_scanning 두 곳 그대로", 2, Regex("치료").findAll(strings).count())
    }
}
