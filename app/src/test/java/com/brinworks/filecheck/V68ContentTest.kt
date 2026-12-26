package com.brinworks.filecheck

import com.brinworks.filecheck.engine.GuardianIntro
import com.brinworks.filecheck.engine.GuardianOnboarding
import com.brinworks.filecheck.engine.LinkVerdictType
import com.brinworks.filecheck.engine.OnboardingPermission
import com.brinworks.filecheck.engine.PhishingBlockCodec
import com.brinworks.filecheck.engine.PhishingBlockRecord
import com.brinworks.filecheck.engine.PhishingBlockText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V6.8 첫 화면(2단계 인트로) · 피싱 문자 차단 · 배포 검증.
 *
 * 대표님 지시(2026-12-27 04:39~04:49 통화):
 * - “처음에는 로고 같은 게 필요해 … 이거 백신이다. 바이러스 백신이다 … AI 바이러스 체크 시스템 느낌이 들게.”
 * - “왜 권한을 해야 되지? 그런 설명이 하나도 안 써 있고 … 이렇게 친절하게 설명을 해 주고”
 * - “그럼 피싱 문자 차단 기능 한번 넣어 봐.”
 *
 * 1단계 인트로(처음 실행에만) → 2단계 권한 안내 리스트 5행(‘왜 필요한지’ 기본 노출).
 * 피싱 문자 차단: 알림 접근 단계에서 cancelNotification()으로 가리기 + 「피싱 차단 경고」 알림 +
 * 차단 기록(로그 보기) · 「피싱 알림 자동 가리기」 토글(기본 ON) · 가족 위험 알림 번호(ACTION_SENDTO 초안 · SEND_SMS 없음).
 * 버전 6.8.0 (versionCode 15) · ?v=68 · ‘치료’ 문구 3곳 유지.
 */
class V68ContentTest {

    private val strings = File("src/main/res/values/strings.xml").readText()
    private val layout = File("src/main/res/layout/activity_main.xml").readText()
    private val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
    private val messages = File("src/main/java/com/brinworks/filecheck/engine/GuardianMessages.kt").readText()
    private val gradle = File("build.gradle.kts").readText()
    private val html = File("../docs/index.html").readText()
    private val readme = File("../README.md").readText()
    private val manifest = File("src/main/AndroidManifest.xml").readText()
    private val listener = File("src/main/java/com/brinworks/filecheck/platform/SmsLinkListenerService.kt").readText()
    private val smsWatch = File("src/main/java/com/brinworks/filecheck/platform/SmsWatch.kt").readText()
    private val notifications = File("src/main/java/com/brinworks/filecheck/platform/Notifications.kt").readText()
    private val watchPrefs = File("src/main/java/com/brinworks/filecheck/platform/WatchPrefs.kt").readText()
    private val onboarding = File("src/main/java/com/brinworks/filecheck/engine/GuardianOnboarding.kt").readText()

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

    // ---------- 버전 · 배포 ----------

    @Test
    fun versionIs68_andDocsUpdated() {
        assertEquals("6.8.0", stringValue("app_version"))
        assertTrue(gradle.contains("versionCode = 15"))
        assertTrue(gradle.contains("versionName = \"6.8.0\""))
        assertFalse("6.7.0이 남으면 안 됩니다", gradle.contains("\"6.7.0\""))
        assertTrue("설치 페이지 V6.8", html.contains("V6.8"))
        assertTrue("설치 페이지 버전 표기", html.contains("6.8.0 (versionCode 15)"))
        assertTrue("푸터 버전", html.contains("v6.8.0 (versionCode 15)"))
        assertTrue("캐시버스트 ?v=68 배너", html.contains("bringuard_banner.jpg?v=68"))
        assertTrue("캐시버스트 ?v=68 키리니", html.contains("kirin_badge.png?v=68"))
        assertTrue("캐시버스트 ?v=68 베이비", html.contains("kirin_baby.png?v=68"))
        assertTrue("캐시버스트 ?v=68 청년기", html.contains("kirin_youth.png?v=68"))
        assertFalse("옛 ?v=67 캐시버스트가 남으면 안 됩니다", html.contains("?v=67"))
        assertTrue("설치 페이지 V6.8 변경 카드", html.contains("V6.8에서 바뀐 점"))
        assertTrue("설치 페이지 V6.8 인트로 소개", html.contains("브린가드 — AI 바이러스 체크"))
        assertTrue("설치 페이지 피싱 차단 소개", html.contains("피싱 차단 경고"))
        assertTrue("설치 페이지 가족 알림 소개", html.contains("가족 위험 알림 번호"))
        assertTrue("설치 페이지 V6.7 변경 카드 유지", html.contains("V6.7에서 바뀐 점"))
        assertFalse("테스트 개수 자리표시자가 남으면 안 됩니다", html.contains("__TEST_COUNT__"))
        assertFalse("README 테스트 개수 자리표시자가 남으면 안 됩니다", readme.contains("__TEST_COUNT__"))
        assertTrue("README 버전", readme.contains("V6.8 (versionCode 15, versionName 6.8.0)"))
        assertTrue("README V6.8 절", readme.contains("## V6.8에서 바뀐 점"))
        assertTrue("README 피싱 차단 절", readme.contains("피싱 차단"))
    }

    // ---------- 1단계: 인트로 ----------

    @Test
    fun introStage_headlineAndHonestFeatureCopy() {
        assertEquals("브린가드 — AI 바이러스 체크", GuardianIntro.HEADLINE)
        assertEquals("브린가드 — AI 바이러스 체크", stringValue("intro_headline"))
        assertEquals("가디언 키리니", GuardianIntro.MASCOT_NAME)
        assertEquals("시작하기", GuardianIntro.START)
        assertEquals("나중에 둘러보기", GuardianIntro.LOOK_AROUND)
        for ((name, value) in listOf(
            "intro_badge" to GuardianIntro.BADGE,
            "intro_lead" to GuardianIntro.LEAD,
            "intro_tech_title" to GuardianIntro.TECH_TITLE,
            "intro_feature_sig_title" to GuardianIntro.FEATURE_SIG_TITLE,
            "intro_feature_sig_desc" to GuardianIntro.FEATURE_SIG_DESC,
            "intro_feature_ai_title" to GuardianIntro.FEATURE_AI_TITLE,
            "intro_feature_ai_desc" to GuardianIntro.FEATURE_AI_DESC,
            "intro_feature_tools_title" to GuardianIntro.FEATURE_TOOLS_TITLE,
            "intro_feature_tools_desc" to GuardianIntro.FEATURE_TOOLS_DESC,
            "intro_promise_no_ads" to GuardianIntro.PROMISE_NO_ADS,
            "intro_promise_no_upload" to GuardianIntro.PROMISE_NO_UPLOAD,
            "intro_honest_note" to GuardianIntro.HONEST_NOTE,
            "intro_btn_start" to GuardianIntro.START,
            "intro_btn_look_around" to GuardianIntro.LOOK_AROUND
        )) {
            assertEquals("GuardianIntro와 strings.xml이 어긋났습니다: $name", value, stringValue(name))
        }
        assertEquals("현재 시그니처 %1\$s개", stringValue("intro_sig_count"))
        assertTrue("시그니처 개수는 실제 숫자(%s)로 채웁니다", stringValue("intro_sig_count")!!.contains("%1\$s"))
        // 실제 구현 범위 안에서 정직하게 — 인트로 문구에 허풍·과장 금지
        val introCopy = listOf(
            GuardianIntro.HEADLINE, GuardianIntro.LEAD, GuardianIntro.FEATURE_SIG_DESC,
            GuardianIntro.FEATURE_AI_DESC, GuardianIntro.FEATURE_TOOLS_DESC,
            GuardianIntro.PROMISE_NO_ADS, GuardianIntro.PROMISE_NO_UPLOAD, GuardianIntro.HONEST_NOTE
        ).joinToString(" ")
        for (banned in listOf("자체 연구소", "연구소", "100%", "완벽", "치료", "백신 보장")) {
            assertFalse("인트로 문구에 과장 표현이 있으면 안 됩니다: $banned", introCopy.contains(banned))
        }
        assertTrue("온디바이스 대조를 정직하게 설명", GuardianIntro.FEATURE_SIG_DESC.contains("기기 안에서 대조"))
        assertTrue("3단 판정 안내", GuardianIntro.FEATURE_AI_DESC.contains("확인된 위협") && GuardianIntro.FEATURE_AI_DESC.contains("주의") && GuardianIntro.FEATURE_AI_DESC.contains("확인 안 됨"))
        assertTrue("광고·계정·구독 없음", GuardianIntro.PROMISE_NO_ADS.contains("광고") && GuardianIntro.PROMISE_NO_ADS.contains("계정") && GuardianIntro.PROMISE_NO_ADS.contains("유료 구독"))
        assertTrue("민감한 본문 외부 전송 없음", GuardianIntro.PROMISE_NO_UPLOAD.contains("외부로 보내지 않습니다"))
        assertTrue("원클릭 파일 검사 · 문자 피싱 감시 · 클리너", GuardianIntro.FEATURE_TOOLS_TITLE.contains("원클릭 파일 검사") && GuardianIntro.FEATURE_TOOLS_TITLE.contains("문자 피싱 감시") && GuardianIntro.FEATURE_TOOLS_TITLE.contains("클리너"))
        assertTrue("AI 추정은 무료 API 키를 넣었을 때만", GuardianIntro.HONEST_NOTE.contains("무료 API 키"))
        for (n in listOf("intro_sig_loading", "intro_mascot_desc")) {
            val v = stringValue(n)
            assertTrue("문구가 있어야 합니다: $n", v != null && v.isNotBlank())
        }
        assertTrue("시그니처 로딩 문구는 입니다/습니다 체", stringValue("intro_sig_loading")!!.endsWith("니다."))
    }

    @Test
    fun introStage_layoutAndTwoStepFlow() {
        // 레이아웃: 1단계 인트로 스크롤 + 하단 버튼줄(2단계 권한 리스트와 별개)
        assertTrue(layout.contains("android:id=\"@+id/onboardingIntroScroll\""))
        assertTrue(layout.contains("android:id=\"@+id/onboardingIntroBox\""))
        assertTrue(layout.contains("android:id=\"@+id/onboardingIntroCtaBar\""))
        assertTrue("인트로 영역은 처음에 숨김", layout.contains("android:id=\"@+id/onboardingIntroScroll\"") )
        val introScroll = layout.substring(layout.indexOf("@+id/onboardingIntroScroll"), layout.indexOf("@+id/onboardingIntroBox"))
        assertTrue(introScroll.contains("android:visibility=\"gone\""))
        // 2단계 권한 리스트(onboardingScroll/onboardingCtaBar)는 그대로
        assertTrue(layout.contains("android:id=\"@+id/onboardingScroll\""))
        assertTrue(layout.contains("android:id=\"@+id/onboardingBox\""))
        assertTrue(layout.contains("android:id=\"@+id/onboardingCtaBar\""))
        // 1단계 ↔ 2단계 전환
        assertTrue(main.contains("private enum class OnboardingStage { INTRO, PERMISSIONS }"))
        assertTrue(main.contains("private fun buildOnboardingIntro()"))
        assertTrue(main.contains("private fun showOnboardingStage(stage: OnboardingStage)"))
        val build = block("private fun buildOnboardingIntro()", "private fun showOnboardingStage(")
        assertTrue("로고·마스코트 가디언 키리니", build.contains("R.drawable.guardian_kirin_badge"))
        assertTrue(build.contains("R.string.intro_headline"))
        assertTrue(build.contains("R.string.intro_badge"))
        assertTrue(build.contains("R.string.intro_feature_sig_title"))
        assertTrue(build.contains("R.string.intro_feature_ai_title"))
        assertTrue(build.contains("R.string.intro_feature_tools_title"))
        assertTrue(build.contains("R.string.intro_promise_no_ads"))
        assertTrue(build.contains("R.string.intro_promise_no_upload"))
        assertTrue(build.contains("R.string.intro_honest_note"))
        assertTrue("시그니처 개수 문구를 들고 있습니다", build.contains("introSigText = sig"))
        // 하단 버튼: 시작하기 → 2단계, 나중에 둘러보기 → 바로 홈(스킵)
        assertTrue(build.contains("R.string.intro_btn_start"))
        assertTrue(build.contains("R.string.intro_btn_look_around"))
        assertTrue("시작하기는 2단계 권한 안내로", build.contains("showOnboardingStage(OnboardingStage.PERMISSIONS)"))
        assertTrue("나중에 둘러보기는 홈으로", build.contains("finishOnboarding(skipped = true)"))
        val startBtn = build.substring(build.indexOf("R.string.intro_btn_start"))
        assertTrue("시작하기 버튼이 권한 안내로 이동", startBtn.contains("showOnboardingStage(OnboardingStage.PERMISSIONS)"))
        // 화면 표시: 처음 실행은 인트로, 설정 → 권한 설정은 곧바로 권한 안내
        assertTrue(main.contains("if (screen == Screen.ONBOARDING) showOnboardingStage(if (onboardingFromSettings) OnboardingStage.PERMISSIONS else OnboardingStage.INTRO)"))
        val stage = block("private fun showOnboardingStage(stage: OnboardingStage)", "/** V6.6: 헤더 + 권한 행 5개")
        assertTrue(stage.contains("val showIntro = stage == OnboardingStage.INTRO && !onboardingFromSettings"))
        assertTrue(stage.contains("onboardingIntroScroll?.visibility"))
        assertTrue(stage.contains("onboardingCtaBar?.visibility"))
        assertTrue(stage.contains("if (showIntro) updateIntroSigText() else refreshOnboardingStates()"))
        // onCreate에서 인트로와 권한 리스트를 둘 다 만듭니다.
        assertTrue(main.contains("buildOnboarding()\n        buildOnboardingIntro()"))
        assertTrue(main.contains("if (!OnboardingPrefs.isDone(this)) showScreen(Screen.ONBOARDING) else showScreen(Screen.DASHBOARD)"))
        // 시그니처 개수: 실제 개수(formatCount)로 표시 · 로딩 중에는 안내 문구
        val sig = block("private fun updateIntroSigText()", "private fun refreshSignature(")
        assertTrue(sig.contains("R.string.intro_sig_count, formatCount(s.count)"))
        assertTrue(sig.contains("R.string.intro_sig_loading"))
        assertTrue("시그니처 로드 후 인트로 숫자 갱신", block("private fun loadSignature()", "private fun updateSigTexts()").contains("updateIntroSigText()"))
        assertTrue("시그니처 갱신 후 인트로 숫자 갱신", block("private fun updateSigTexts()", "private fun updateIntroSigText()").contains("updateIntroSigText()"))
    }

    // ---------- 2단계: 권한 5행 ‘왜 필요한지’ ----------

    @Test
    fun permissionRows_showWhyLineByDefault() {
        val expected = mapOf(
            OnboardingPermission.POST_NOTIFICATIONS to "실시간 검사 결과와 위험 알림을 띄우기 위해 필요합니다.",
            OnboardingPermission.READ_SMS to "스미싱·보이스피싱 문자 링크를 검사하기 위해 필요합니다.",
            OnboardingPermission.NOTIFICATION_LISTENER to "위험한 문자 알림이 뜨는 순간 가리고 경고하기 위해 필요합니다.",
            OnboardingPermission.USAGE_ACCESS to "오래 안 쓴 앱을 찾아 정리하기 위해 필요합니다.",
            OnboardingPermission.ALL_FILES_ACCESS to "저장공간 전체에서 임시·중복·설치 파일을 한 번에 찾기 위해 필요합니다."
        )
        assertEquals(5, GuardianOnboarding.rows.size)
        for ((perm, why) in expected) {
            assertEquals("행의 한 줄 설명(기본 노출)은 대표님이 정한 ‘왜 필요한지’ 문구입니다: ${perm.key}", why, GuardianOnboarding.row(perm).desc)
        }
        // 행 그리기는 제목 · desc(이유) · detail(ⓘ) 순서 — desc는 ⓘ 안이 아니라 리스트 행에 바로 그려집니다.
        val row = block("private fun buildPermRow(row: PermissionRow): View", "private fun refreshOnboardingStates()")
        assertTrue(row.contains("text = row.title"))
        assertTrue("이유 한 줄을 행에 바로 표시", row.contains("text = row.desc"))
        assertTrue(row.contains("setMessage(row.detail)"))
        val descAt = row.indexOf("text = row.desc")
        val infoAt = row.indexOf("\"ⓘ\"")
        assertTrue("이유 한 줄은 ⓘ 버튼보다 먼저(기본 노출)", descAt in 0 until infoAt)
        // 헤더의 안내 한 줄
        assertTrue(GuardianOnboarding.WHY_LEAD.contains("왜 필요한지"))
        assertTrue(GuardianOnboarding.WHY_LEAD.endsWith("니다."))
        assertTrue(block("private fun buildOnboarding()", "private fun buildPermRow(").contains("GuardianOnboarding.WHY_LEAD"))
        // V6.5~V6.7 상태 머신 · ⋮ 안내 · onResume 갱신 · 자동 스캔 유지
        assertTrue(main.contains("private fun onboardingPermState(permission: OnboardingPermission): PermState"))
        assertTrue(onboarding.contains("enum class PermState { GRANTED, REQUESTABLE, PERMANENT, RESTRICTED }"))
        assertTrue(onboarding.contains("제한된 설정 허용"))
        assertTrue(main.contains("if (currentScreen == Screen.ONBOARDING) refreshOnboardingStates()"))
        assertTrue(main.contains("pendingFullCleanerScan = true"))
        assertTrue(main.contains("handleFullCleanerPermissionReturn(AllFilesAccess.isGranted(this), fromCleanerButton)"))
        assertEquals("허용한 항목 %1\$d / %2\$d", stringValue("perm_header_count"))
    }

    // ---------- 피싱 문자 차단 ----------

    @Test
    fun phishingBlock_notificationListener_hidesThenWarns() {
        assertTrue("알림 접근 단계에서 위험 판정된 문자 알림을 즉시 가립니다", listener.contains("cancelNotification(key)"))
        assertTrue("가리기 토글(기본 ON)을 확인", listener.contains("WatchPrefs.phishingBlockEnabled(this@SmsLinkListenerService)"))
        assertTrue("위험 판정은 기존 문자 링크 감시 엔진 재사용", listener.contains("SmsWatch.findThreat(applicationContext, body)"))
        assertTrue("가렸는지 여부를 넘겨 경고·기록", listener.contains("SmsWatch.onThreatDetected(applicationContext, hit, hidden)"))
        assertTrue("알림 접근이 꺼져 있으면 서비스가 돌지 않음", listener.contains("if (!WatchPrefs.smsWatchEnabled(this)) return"))
        // 가리기 전에 위험 판정 → 그 다음 cancelNotification → 그 다음 경고
        val l = listener
        val findAt = l.indexOf("SmsWatch.findThreat(applicationContext, body)")
        val cancelAt = l.indexOf("cancelNotification(key)")
        val notifyAt = l.indexOf("SmsWatch.onThreatDetected(applicationContext, hit, hidden)")
        assertTrue("위험 판정 후 가리기", findAt in 0 until cancelAt)
        assertTrue("가린 뒤 경고 알림", cancelAt < notifyAt)
        // 가리기 토글이 꺼져 있으면 cancelNotification을 부르지 않습니다.
        assertTrue(l.contains("if (WatchPrefs.phishingBlockEnabled(this@SmsLinkListenerService) && !key.isNullOrBlank())"))

        assertTrue("문자 본문에서 위험 링크 찾기", smsWatch.contains("fun findThreat(context: Context, body: String): PhishingHit?"))
        assertTrue("위험 판정 결과 처리", smsWatch.contains("fun onThreatDetected(context: Context, hit: PhishingHit, hidden: Boolean)"))
        assertTrue("차단 기록 저장", smsWatch.contains("PhishingBlockStore.add("))
        assertTrue("오늘의 활동에도 기록", smsWatch.contains("ActivityKind.LINK, \"피싱 문자 알림 가림\""))
        assertTrue("경고 알림 호출", smsWatch.contains("Notifications.postPhishingAlert("))
        assertTrue("가족 번호 전달", smsWatch.contains("familyNumber = WatchPrefs.familyAlertNumber(context)"))
        assertTrue("기존 LinkCheckService(피싱 도메인 목록 · LinkSanitizer 경유 AI) 재사용", smsWatch.contains("LinkCheckService(context).checkAll(links)"))
        assertTrue("기존 LinkGuard.extractLinks 재사용", smsWatch.contains("LinkGuard.extractLinks(body)"))
        assertTrue("위험 판정만 경고 대상", smsWatch.contains(".filter { it.verdict.shouldWarn }"))
    }

    @Test
    fun phishingBlock_warningNotification_honestAndFamilyDraft() {
        assertTrue(notifications.contains("fun postPhishingAlert("))
        assertTrue("가렸을 때 제목은 「피싱 차단 경고」", notifications.contains("val title = if (hidden) \"피싱 차단 경고\" else \"위험한 문자 링크 감지\""))
        assertTrue("도메인·근거만 표시(원본 링크 자동 열기 없음)", notifications.contains("주소: \$display"))
        assertTrue("가렸다는 안내 한 줄", notifications.contains("위험한 문자 알림을 가렸습니다"))
        assertTrue("탭하면 앱의 판정 근거 대화상자로", notifications.contains("putExtra(EXTRA_OPEN_LINK_VERDICT, true)"))
        assertFalse("원본 링크를 자동으로 여는 인텐트가 없어야 합니다", notifications.contains("ACTION_VIEW"))
        // 가족 알림: ACTION_SENDTO 초안 — 자동 발송 없음(SEND_SMS 권한 없음)
        assertTrue("가족 알림 동작은 ACTION_SENDTO", notifications.contains("Intent.ACTION_SENDTO"))
        assertTrue("미리 채워진 문자 초안", notifications.contains("PhishingBlockText.familySmsDraft(host, path, verdictType)"))
        assertTrue("sms_body로 초안 전달", notifications.contains("putExtra(\"sms_body\""))
        assertTrue("번호가 있을 때만 동작", notifications.contains("if (familyNumber.isNotBlank())"))
        assertFalse("문자 자동 발송(SmsManager)은 하지 않습니다", notifications.contains("SmsManager"))
        assertFalse("매니페스트에 SEND_SMS 권한을 추가하지 않습니다", manifest.contains("SEND_SMS"))
        assertFalse("매니페스트에 CALL_PHONE 권한을 추가하지 않습니다", manifest.contains("CALL_PHONE"))
        // 가족 초안에는 도메인과 판정만, 원문·발신번호 없음
        val draft = PhishingBlockText.familySmsDraft("scam.example", "/pay", LinkVerdictType.LISTED.name)
        assertTrue(draft.contains("scam.example/pay"))
        assertTrue(draft.contains("알려진 피싱 도메인 목록 일치"))
        assertTrue(draft.contains("브린가드"))
    }

    @Test
    fun phishingBlock_toggleDefaultOn_andNeedsNotificationAccess() {
        assertTrue("토글 기본값은 켜짐(ON)", watchPrefs.contains("fun phishingBlockEnabled(context: Context): Boolean = prefs(context).getBoolean(KEY_PHISHING_BLOCK, true)"))
        assertTrue(watchPrefs.contains("fun setPhishingBlockEnabled(context: Context, enabled: Boolean)"))
        assertTrue(watchPrefs.contains("fun familyAlertNumber(context: Context): String = prefs(context).getString(KEY_FAMILY_ALERT_NUMBER, \"\").orEmpty()"))
        assertEquals("피싱 알림 자동 가리기", stringValue("phishing_block_title"))
        val dialog = block("private fun showSmsWatchDialog()", "private fun showSmsDialog()")
        assertTrue("문자 감시 안내에 토글 스위치", dialog.contains("MaterialSwitch(this).apply"))
        assertTrue(dialog.contains("WatchPrefs.phishingBlockEnabled(this@MainActivity)"))
        assertTrue(dialog.contains("WatchPrefs.setPhishingBlockEnabled(this@MainActivity, checked)"))
        assertTrue("토글 이름", dialog.contains("R.string.phishing_block_title"))
        assertTrue("알림 접근 미허용 시 안내", dialog.contains("R.string.phishing_block_need_access"))
        assertTrue("문자 감시 꺼짐 시 안내", dialog.contains("R.string.phishing_block_need_watch"))
        assertTrue("켜짐 안내", dialog.contains("R.string.phishing_block_on"))
        assertTrue("꺼짐 안내", dialog.contains("R.string.phishing_block_off"))
        assertTrue("정직한 범위 한 줄", dialog.contains("R.string.phishing_block_scope_note"))
        assertTrue("문자 감시 1단계 흐름은 그대로", dialog.contains("!listenerReady -> b.setPositiveButton(R.string.sms_need_access_open) { _, _ -> openSmsListenerSettingsFromHome() }"))
        assertTrue(stringValue("phishing_block_need_access")!!.contains("알림 접근"))
        assertTrue("안드로이드 정책상 문자 원본 삭제 불가 안내", stringValue("phishing_block_scope_note")!!.contains("삭제할 수 없어"))
        for (n in listOf("phishing_block_on", "phishing_block_need_access", "phishing_block_need_watch")) {
            val v = stringValue(n)!!
            assertTrue("입니다/습니다 체: $n → $v", v.endsWith("니다.") || v.endsWith("습니다."))
        }
    }

    @Test
    fun phishingBlock_logScreenShowsRecords() {
        assertTrue(layout.contains("android:id=\"@+id/tvPhishingBlockLog\""))
        assertTrue(layout.contains("@string/phishing_block_log_title"))
        assertTrue(layout.contains("@string/phishing_block_log_empty"))
        assertTrue(main.contains("private fun renderPhishingBlockLog()"))
        assertTrue(block("private fun refreshLogScreen()", "private fun renderPhishingBlockLog()").contains("renderPhishingBlockLog()"))
        val render = block("private fun renderPhishingBlockLog()", "private fun updateGuardianHero()")
        assertTrue(render.contains("PhishingBlockStore.load(this)"))
        assertTrue(render.contains("PhishingBlockText.line(r, formatDateTime(r.atMillis))"))
        assertTrue(render.contains("list.take(10)"))
        assertTrue("기록 없음 안내", render.contains("R.string.phishing_block_log_empty"))

        // 기록 저장소 · 코덱: 기기에만 · 최신순 · 상한 50 · 문자 본문 없음
        val rec1 = PhishingBlockRecord(1000L, "scam.example", "/pay", LinkVerdictType.LISTED.name, "도메인 목록 일치", "일치", true)
        val rec2 = PhishingBlockRecord(2000L, "phish.example", "", LinkVerdictType.AI_CAUTION.name, "AI 추정", "의심", true)
        val encoded = PhishingBlockCodec.encode(listOf(rec1, rec2))
        assertTrue("문자 본문이 없습니다", !encoded.contains("문자 본문"))
        val decoded = PhishingBlockCodec.decode(encoded)
        assertEquals(2, decoded.size)
        assertEquals("최신순", 2000L, decoded[0].atMillis)
        assertEquals("scam.example/pay", rec1.displayAddress)
        assertEquals("phish.example", rec2.displayAddress)
        var list = emptyList<PhishingBlockRecord>()
        for (i in 1..60) list = PhishingBlockCodec.add(list, PhishingBlockRecord(i.toLong(), "h$i.example", "", LinkVerdictType.LISTED.name, "b", "r", true))
        assertEquals("상한 50개", PhishingBlockCodec.MAX_RECORDS, list.size)
        assertEquals("맨 앞이 가장 최근", 60L, list[0].atMillis)
        assertTrue(PhishingBlockCodec.decode(null).isEmpty())
        assertTrue(PhishingBlockCodec.decode("{not json").isEmpty())
        val line = PhishingBlockText.line(rec1, "2026-12-27 05:12:00")
        assertTrue(line.contains("2026-12-27 05:12:00"))
        assertTrue(line.contains("scam.example/pay"))
        assertTrue(line.contains("알려진 피싱 도메인 목록 일치"))
        assertTrue(line.contains("알림 가림"))
    }

    // ---------- 가족 위험 알림 번호(선택 설정) ----------

    @Test
    fun familyAlertNumber_isOptionalSettingWithoutSmsPermission() {
        assertEquals("가족 위험 알림 번호", stringValue("settings_btn_family_alert"))
        val settings = block("private fun showSettingsDialog()", "private fun showFamilyAlertDialog()")
        assertTrue("설정에 가족 위험 알림 번호 버튼", settings.contains("R.string.settings_btn_family_alert"))
        assertTrue(settings.contains("showFamilyAlertDialog()"))
        val dlg = block("private fun showFamilyAlertDialog()", "/** V6 테마 설정")
        assertTrue(dlg.contains("R.string.family_alert_info"))
        assertTrue(dlg.contains("R.string.family_alert_hint"))
        assertTrue("숫자 입력은 전화 키패드", dlg.contains("InputType.TYPE_CLASS_PHONE"))
        assertTrue("현재 저장값을 보여 줍니다", dlg.contains("WatchPrefs.familyAlertNumber(this@MainActivity)"))
        assertTrue("비우면 해제", dlg.contains("WatchPrefs.setFamilyAlertNumber(this, number)"))
        assertTrue(dlg.contains("R.string.family_alert_saved"))
        assertTrue(dlg.contains("R.string.family_alert_saved_off"))
        assertTrue("안내: 자동으로 보내지 않습니다", stringValue("family_alert_info")!!.contains("자동으로 보내지 않으며"))
        assertTrue("안내: 비워 두면 동작 안 함", stringValue("family_alert_info")!!.contains("비워 두시면"))
        assertTrue("저장 문구는 %1\$s", stringValue("family_alert_saved")!!.contains("%1\$s"))
        assertTrue("가족 알림 동작 이름", stringValue("phishing_family_action") == "가족에게 알리기")
    }

    // ---------- 유지 ----------

    @Test
    fun treatmentWording_stillUntouchedPendingDecision() {
        assertTrue(strings.contains("name=\"dash_heal_note\">버튼 하나로 어플·APK·문자 링크를 한 번에 살펴보고 치료합니다.<"))
        assertTrue(strings.contains("name=\"heal_scanning\">가디언 키리니가 기기를 꼼꼼히 살피고 치료하는 중입니다.<"))
        assertTrue(messages.contains("const val HEAL_FINISHING = \"기기 치료를 마무리하는 중입니다.\""))
        assertEquals("문자열 리소스의 ‘치료’ 문구는 dash_heal_note · heal_scanning 두 곳 그대로", 2, Regex("치료").findAll(strings).count())
    }

    @Test
    fun v67CleanerFlow_andDeniedRetapToastKept() {
        assertEquals("정리 후보 찾기", stringValue("cleaner_btn_full"))
        assertEquals("폴더 골라 정리 후보 찾기", stringValue("cleaner_btn_pick"))
        // V6.8 미세 관찰: 거부 후 두 번째 탭 토스트를 짧게 정리(2줄 말줄임 방지)
        assertEquals("모든 파일 액세스가 꺼져 있어요. 아래 「폴더 골라 정리 후보 찾기」를 눌러 주세요.", stringValue("cleaner_full_suggest_pick"))
        assertEquals("모든 파일 액세스 없이 검사하려면 폴더를 골라 주세요.", stringValue("cleaner_full_permission_denied"))
        val click = block("private fun onFullCleanerClicked()", "private fun requestAllFilesForCleaner(")
        assertTrue("허용이면 즉시 스캔", click.contains("if (AllFilesAccess.isGranted(this)) {"))
        assertTrue(click.contains("runFullCleanerScan()"))
        assertTrue("거부 재탭은 SAF 안내", click.contains("toast(getString(R.string.cleaner_full_suggest_pick))"))
        assertTrue(main.contains("btnCleanerFullScan.setOnClickListener { onFullCleanerClicked() }"))
        assertTrue(main.contains("btnCleanerPick.setOnClickListener {"))
        assertTrue(main.contains("private fun runFullCleanerScan()"))
        assertTrue(main.contains("private fun showKiriniRoom()"))
        assertTrue(main.contains("private fun onKiriniTapped()"))
    }
}
