package com.brinworks.filecheck

import com.brinworks.filecheck.engine.AppJudge
import com.brinworks.filecheck.engine.AppRecord
import com.brinworks.filecheck.engine.ExemptionEntry
import com.brinworks.filecheck.engine.ExemptionKind
import com.brinworks.filecheck.engine.GuardianIntro
import com.brinworks.filecheck.engine.LinkVerdictType
import com.brinworks.filecheck.engine.ResultCategory
import com.brinworks.filecheck.engine.ResultItem
import com.brinworks.filecheck.engine.SafeExemption
import com.brinworks.filecheck.engine.StepKind
import com.brinworks.filecheck.engine.StepOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V7.0 광고 없는 모바일 백신 · '이 앱은 안전해요(다시 안 띄우기)' 예외 · 가족 위험 알림 제거 · 배포 검증.
 *
 * 대표님 승인(2026-12-27 12:2x · 12:3x 통화):
 * 1) 가족 위험 알림 제거 — 피싱 의심 문자는 그 폰 사용자 본인에게만 알린다.
 * 2) '이 앱은 안전해요(다시 안 띄우기)' 예외 버튼 — 경쟁사 V3가 못 채운 칸.
 *    확인된 위협(해시 일치 · 피싱 목록 일치)은 무시해도 경고를 약화하지 않는다.
 * 3) 자사 포지셔닝 “광고 없는 모바일 백신” — 사실에 근거한 범위로만.
 * 버전 7.0.0 (versionCode 17) · ?v=70 · ‘치료’ 문구 3곳 유지.
 */
class V70ContentTest {

    private val strings = File("src/main/res/values/strings.xml").readText()
    private val layout = File("src/main/res/layout/activity_main.xml").readText()
    private val itemResult = File("src/main/res/layout/item_result.xml").readText()
    private val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
    private val adapter = File("src/main/java/com/brinworks/filecheck/ui/ResultAdapter.kt").readText()
    private val messages = File("src/main/java/com/brinworks/filecheck/engine/GuardianMessages.kt").readText()
    private val gradle = File("build.gradle.kts").readText()
    private val html = File("../docs/index.html").readText()
    private val readme = File("../README.md").readText()
    private val manifest = File("src/main/AndroidManifest.xml").readText()
    private val notifications = File("src/main/java/com/brinworks/filecheck/platform/Notifications.kt").readText()
    private val smsWatch = File("src/main/java/com/brinworks/filecheck/platform/SmsWatch.kt").readText()
    private val watchPrefs = File("src/main/java/com/brinworks/filecheck/platform/WatchPrefs.kt").readText()
    private val blockRecord = File("src/main/java/com/brinworks/filecheck/engine/PhishingBlockRecord.kt").readText()
    private val realtime = File("src/main/java/com/brinworks/filecheck/platform/RealtimeWatchService.kt").readText()
    private val periodic = File("src/main/java/com/brinworks/filecheck/platform/PeriodicScanWorker.kt").readText()
    private val store = File("src/main/java/com/brinworks/filecheck/platform/SafeExemptionStore.kt").readText()
    private val lastScan = File("src/main/java/com/brinworks/filecheck/engine/LastScan.kt").readText()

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
    fun versionIs70_andDocsUpdated() {
        assertEquals("7.0.0", stringValue("app_version"))
        assertTrue(gradle.contains("versionCode = 17"))
        assertTrue(gradle.contains("versionName = \"7.0.0\""))
        assertFalse("6.9.0이 남으면 안 됩니다", gradle.contains("\"6.9.0\""))
        assertTrue("설치 페이지 V7.0", html.contains("V7.0"))
        assertTrue("설치 페이지 버전 표기", html.contains("7.0.0 (versionCode 17)"))
        assertTrue("푸터 버전", html.contains("v7.0.0 (versionCode 17)"))
        assertTrue("캐시버스트 ?v=70 배너", html.contains("bringuard_banner.jpg?v=70"))
        assertTrue("캐시버스트 ?v=70 키리니", html.contains("kirin_badge.png?v=70"))
        assertTrue("캐시버스트 ?v=70 베이비", html.contains("kirin_baby.png?v=70"))
        assertTrue("캐시버스트 ?v=70 청년기", html.contains("kirin_youth.png?v=70"))
        assertFalse("옛 ?v=69 캐시버스트가 남으면 안 됩니다", html.contains("?v=69"))
        assertTrue("설치 페이지 V7.0 변경 카드", html.contains("V7.0에서 바뀐 점"))
        assertTrue("설치 페이지 V6.9 변경 카드 유지", html.contains("V6.9에서 바뀐 점"))
        assertTrue("설치 페이지 V6.8 변경 카드 유지", html.contains("V6.8에서 바뀐 점"))
        assertTrue("설치 페이지 링크 평판 소개 유지", html.contains("링크 평판"))
        assertTrue("설치 페이지 시그니처 수 유지", html.contains("206,041건"))
        assertTrue("설치 페이지 피싱 목록 수 유지", html.contains("17,594개"))
        assertFalse("테스트 개수 자리표시자가 남으면 안 됩니다", html.contains("TESTCOUNT"))
        assertFalse("README 테스트 개수 자리표시자가 남으면 안 됩니다", readme.contains("TESTCOUNT"))
        assertTrue("README 버전", readme.contains("V7.0 (versionCode 17, versionName 7.0.0)"))
        assertTrue("README V7.0 절", readme.contains("## V7.0에서 바뀐 점"))
        assertTrue("README V6.9 절 유지", readme.contains("## V6.9에서 바뀐 점"))
        assertTrue("README 링크 평판 절 유지", readme.contains("## 링크 평판"))
    }

    // ---------- 1) 가족 위험 알림 제거 ----------

    @Test
    fun familyAlert_isFullyRemoved() {
        assertFalse("문자열에 가족 알림이 남으면 안 됩니다", strings.contains("가족"))
        assertFalse("문자열에 family_alert가 남으면 안 됩니다", strings.contains("family_alert"))
        assertFalse("문자열에 phishing_family_action이 남으면 안 됩니다", strings.contains("phishing_family_action"))
        assertFalse("설정 대화상자에 가족 번호가 남으면 안 됩니다", main.contains("showFamilyAlertDialog"))
        assertFalse("가족 번호 문자열 참조가 남으면 안 됩니다", main.contains("family_alert"))
        assertFalse("WatchPrefs에 가족 번호가 남으면 안 됩니다", watchPrefs.contains("familyAlert") || watchPrefs.contains("KEY_FAMILY"))
        assertFalse("SmsWatch에 가족 번호 전달이 남으면 안 됩니다", smsWatch.contains("familyAlert"))
        assertFalse("경고 알림에 가족 동작이 남으면 안 됩니다", notifications.contains("familyNumber") || notifications.contains("ACTION_SENDTO") || notifications.contains("smsto:"))
        assertFalse("문자 초안 도우미가 남으면 안 됩니다", blockRecord.contains("familySmsDraft"))
        assertFalse("가족 알림 번호 설정 키가 남으면 안 됩니다", watchPrefs.contains("family_alert_number"))
        assertFalse("SEND_SMS 권한은 없습니다", manifest.contains("SEND_SMS"))
        // 피싱 의심 문자는 그 폰 사용자 본인에게만 알립니다 — 본인용 경고 알림·경고 대화상자·차단 기록은 그대로.
        assertTrue("본인용 경고 알림 유지", notifications.contains("fun postPhishingAlert("))
        assertTrue("가린 문자 알림 제목", notifications.contains("\"피싱 차단 경고\""))
        assertTrue("탭하면 경고 대화상자", main.contains("showSmsRiskWarningDialog"))
        assertTrue("피싱 차단 기록 유지", main.contains("private fun renderPhishingBlockLog()"))
        assertTrue("차단 기록 상한 50 유지", blockRecord.contains("const val MAX_RECORDS = 50"))
    }

    // ---------- 2) 예외 목록 순수 로직 ----------

    @Test
    fun safeExemption_pureLogic() {
        // 키 정규화: 어플은 패키지명(소문자), 링크는 호스트(소문자·끝점·포트·사용자 정보 제거)
        assertEquals("com.kakao.talk", SafeExemption.appKey(" Com.Kakao.Talk "))
        assertEquals("www.example.com", SafeExemption.linkKey("WWW.Example.COM."))
        assertEquals("example.com", SafeExemption.linkKey("example.com:8443"))

        // 예외 대상은 '주의'뿐 — 확인된 위협(THREAT)과 참고·일반은 예외로 둘 수 없다.
        assertTrue(SafeExemption.isExemptible(ResultCategory.CAUTION))
        assertFalse(SafeExemption.isExemptible(ResultCategory.THREAT))
        assertFalse(SafeExemption.isExemptible(ResultCategory.INFO))
        assertFalse(SafeExemption.isExemptible(ResultCategory.NORMAL))

        // 확인된 위협은 예외가 있어도 절대 바꾸지 않는다.
        assertEquals(ResultCategory.INFO, SafeExemption.applyExemption(ResultCategory.CAUTION, true))
        assertEquals(ResultCategory.CAUTION, SafeExemption.applyExemption(ResultCategory.CAUTION, false))
        assertEquals(ResultCategory.THREAT, SafeExemption.applyExemption(ResultCategory.THREAT, true))
        assertEquals(ResultCategory.INFO, SafeExemption.applyExemption(ResultCategory.INFO, true))
        assertEquals(ResultCategory.NORMAL, SafeExemption.applyExemption(ResultCategory.NORMAL, true))

        // 링크: AI 추정 · 링크 평판 '주의'만 예외 대상. 피싱 목록 일치(LISTED — 확인된 위협)는 아니다.
        assertTrue(SafeExemption.isExemptibleLinkType(LinkVerdictType.AI_CAUTION))
        assertTrue(SafeExemption.isExemptibleLinkType(LinkVerdictType.REPUTATION_CAUTION))
        assertFalse(SafeExemption.isExemptibleLinkType(LinkVerdictType.LISTED))
        assertFalse(SafeExemption.isExemptibleLinkType(LinkVerdictType.UNKNOWN))
        assertFalse(SafeExemption.isExemptibleLinkType(LinkVerdictType.WHITELISTED))

        // 추가 · 조회 · 같은 키 대체 · 해제
        var list = emptyList<ExemptionEntry>()
        list = SafeExemption.add(list, ExemptionEntry(ExemptionKind.APP, "com.foo.app", "푸 앱", 1000L))
        list = SafeExemption.add(list, ExemptionEntry(ExemptionKind.LINK, "Scam.Example", "scam.example", 2000L))
        assertEquals(2, list.size)
        assertTrue(SafeExemption.isExempt(list, ExemptionKind.APP, "COM.FOO.APP"))
        assertTrue(SafeExemption.isExempt(list, ExemptionKind.LINK, "scam.example"))
        assertFalse(SafeExemption.isExempt(list, ExemptionKind.APP, "scam.example"))
        assertNotNull(SafeExemption.find(list, ExemptionKind.APP, "com.foo.app"))
        assertNull(SafeExemption.find(list, ExemptionKind.APP, "com.bar.app"))
        // 같은 키를 다시 넣으면 하나만 남고 최신으로 바뀐다(맨 앞).
        list = SafeExemption.add(list, ExemptionEntry(ExemptionKind.APP, "com.foo.app", "푸 앱 새 이름", 3000L))
        assertEquals(2, list.size)
        assertEquals("푸 앱 새 이름", list[0].label)
        assertEquals(3000L, list[0].addedAtMillis)
        // 빈 키는 넣지 않는다.
        assertEquals(2, SafeExemption.add(list, ExemptionEntry(ExemptionKind.APP, "   ", "x", 4000L)).size)
        // 해제
        val removed = SafeExemption.remove(list, ExemptionKind.APP, "com.foo.app")
        assertEquals(1, removed.size)
        assertFalse(SafeExemption.isExempt(removed, ExemptionKind.APP, "com.foo.app"))
        // 상한
        var many = emptyList<ExemptionEntry>()
        for (i in 1..(SafeExemption.MAX_ENTRIES + 20)) {
            many = SafeExemption.add(many, ExemptionEntry(ExemptionKind.APP, "com.app$i", "앱$i", i.toLong()))
        }
        assertEquals("상한 100개", SafeExemption.MAX_ENTRIES, many.size)
        assertEquals("가장 최근이 맨 앞", "com.app${SafeExemption.MAX_ENTRIES + 20}", many[0].key)

        // 링크 예외 적용: 주의는 무시, 목록 일치(LISTED)는 예외가 있어도 그대로 경고
        assertTrue(SafeExemption.isExemptedLink(list, "SCAM.EXAMPLE", LinkVerdictType.AI_CAUTION))
        assertTrue(SafeExemption.isExemptedLink(list, "scam.example", LinkVerdictType.REPUTATION_CAUTION))
        assertFalse("목록 일치(확인된 위협)는 예외가 있어도 경고를 유지", SafeExemption.isExemptedLink(list, "scam.example", LinkVerdictType.LISTED))
        assertFalse(SafeExemption.isExemptedLink(list, "other.example", LinkVerdictType.AI_CAUTION))

        // JSON 코덱: 기기에만 저장 · 왕복 유지 · 깨진 값은 빈 목록
        val json = SafeExemption.encode(list)
        val decoded = SafeExemption.decode(json)
        assertEquals(list.size, decoded.size)
        assertEquals("최신순 정렬", "com.foo.app", decoded[0].key)
        assertEquals(ExemptionKind.APP, decoded[0].kind)
        assertEquals("scam.example", decoded[1].key)
        assertEquals(ExemptionKind.LINK, decoded[1].kind)
        assertEquals(2000L, decoded[1].addedAtMillis)
        assertTrue(SafeExemption.decode(null).isEmpty())
        assertTrue(SafeExemption.decode("{not json").isEmpty())
        assertTrue(SafeExemption.decode("[{\"kind\":\"UNKNOWN\",\"key\":\"x\"}]").isEmpty())
        // 목록 한 줄
        assertEquals("어플 · 푸 앱 (com.foo.app)", SafeExemption.rowLabel(ExemptionEntry(ExemptionKind.APP, "com.foo.app", "푸 앱", 1L)))
        assertEquals("링크 주소 · scam.example", SafeExemption.rowLabel(ExemptionEntry(ExemptionKind.LINK, "scam.example", "scam.example", 1L)))
    }

    // ---------- 결과 항목 · 어플 판정 연동 ----------

    private fun item(
        caution: Boolean = true,
        threat: Boolean = false,
        exempted: Boolean = false,
        kind: ExemptionKind? = ExemptionKind.APP,
        key: String? = "com.foo.app"
    ) = ResultItem(
        id = "app:com.foo.app",
        kind = StepKind.APP,
        title = "푸 앱",
        subtitle = "",
        verdictShort = "주의 · 접근성 서비스가 켜져 있습니다.",
        threat = threat,
        caution = caution,
        info = false,
        details = emptyList(),
        exemptionKind = kind,
        exemptionKey = key,
        exempted = exempted
    )

    @Test
    fun resultItem_exemptionOnlyDemotesCaution() {
        val plain = item()
        assertEquals(ResultCategory.CAUTION, plain.category)
        assertEquals(plain.verdictShort, plain.displayVerdict)

        val exempted = item(exempted = true)
        assertEquals("주의 → 참고로 내려간다", ResultCategory.INFO, exempted.category)
        assertTrue("무시됨 표시", exempted.displayVerdict.startsWith("무시됨(다시 안 띄우기) · "))
        assertTrue(exempted.displayVerdict.contains(plain.verdictShort))

        val threat = item(caution = false, threat = true, exempted = true)
        assertEquals("확인된 위협은 예외가 있어도 위협 그대로", ResultCategory.THREAT, threat.category)
        assertEquals("확인된 위협에는 무시됨 표시를 붙이지 않는다", threat.verdictShort, threat.displayVerdict)

        val outcome = StepOutcome(StepKind.APP, executed = true, items = listOf(item(), item(exempted = true)))
        assertEquals("예외 항목은 주의 건수에서 빠진다", 1, outcome.cautionCount)
        assertTrue(outcome.summaryLine().contains("주의 1"))
    }

    private fun record(pkg: String, hashMatch: Boolean) = AppRecord(
        packageName = pkg,
        label = "테스트 앱",
        versionName = "1.0",
        isSystem = false,
        installer = "com.android.vending",
        firstInstallTime = 1000L,
        lastUpdateTime = 2000L,
        requestedPermissions = emptyList(),
        accessibilityDeclared = true,
        accessibilityEnabled = true,
        overlayGranted = false,
        signerSha256 = null,
        hashMatch = hashMatch
    )

    @Test
    fun appJudgeToResultItems_marksExemptibleCautionOnly() {
        val now = 10_000L
        val cautionFinding = AppJudge.judge(record("com.foo.app", hashMatch = false), now)
        val threatFinding = AppJudge.judge(record("com.bad.app", hashMatch = true), now)

        val plain = AppJudge.toResultItems(listOf(cautionFinding)).single()
        assertEquals(ResultCategory.CAUTION, plain.category)
        assertEquals(ExemptionKind.APP, plain.exemptionKind)
        assertEquals("com.foo.app", plain.exemptionKey)
        assertFalse(plain.exempted)

        val exempted = AppJudge.toResultItems(
            listOf(cautionFinding),
            exemptPackages = setOf(SafeExemption.appKey("com.foo.app"))
        ).single()
        assertEquals("예외 목록에 있으면 참고로 내려간다", ResultCategory.INFO, exempted.category)
        assertTrue(exempted.exempted)
        assertEquals(0, StepOutcome(StepKind.APP, executed = true, items = listOf(exempted)).cautionCount)

        // 확인된 위협(해시 일치)은 예외 목록에 같은 패키지가 있어도 예외 대상이 아니고 그대로 위협이다.
        val threat = AppJudge.toResultItems(
            listOf(threatFinding),
            exemptPackages = setOf(SafeExemption.appKey("com.bad.app"))
        ).single()
        assertEquals(ResultCategory.THREAT, threat.category)
        assertNull("확인된 위협에는 예외 버튼(대상)이 없다", threat.exemptionKind)
        assertNull(threat.exemptionKey)
        assertFalse(threat.exempted)
    }

    // ---------- 예외 UI: 결과 카드 · 경고 대화상자 · 설정 목록 ----------

    @Test
    fun exemptionUi_resultCardAndSettingsList() {
        // 결과 카드 버튼
        assertTrue(itemResult.contains("android:id=\"@+id/exemptBox\""))
        assertTrue(itemResult.contains("android:id=\"@+id/btnExempt\""))
        assertTrue(itemResult.contains("@string/exemption_action_app"))
        val box = itemResult.substring(itemResult.indexOf("@+id/exemptBox"), itemResult.indexOf("@+id/btnExempt"))
        assertTrue("기본은 숨김(주의 항목에만 보임)", box.contains("android:visibility=\"gone\""))
        assertTrue(adapter.contains("var onExemptToggle: ((ResultItem) -> Unit)? = null"))
        assertTrue(adapter.contains("holder.tvVerdict.text = item.displayVerdict"))
        assertTrue(adapter.contains("val canExempt = item.exemptionKind != null && !item.exemptionKey.isNullOrEmpty() && (item.caution || item.exempted)"))
        assertTrue(adapter.contains("R.string.exemption_undo"))
        assertTrue(adapter.contains("R.string.exemption_action_app"))
        assertTrue(adapter.contains("R.string.exemption_action_link"))
        assertTrue(adapter.contains("holder.exemptBox.visibility"))

        // MainActivity: 예외 적용·토글·즉시 다시 그리기
        assertTrue(main.contains("resultAdapter.onExemptToggle = { item -> onResultExemptToggled(item) }"))
        assertTrue(main.contains("exemptionEntries = SafeExemptionStore.load(this)"))
        val apply = block("private fun withExemption(item: ResultItem): ResultItem", "/** 결과 카드의")
        assertTrue("주어진 키로 예외 여부를 판단", apply.contains("SafeExemption.isExempt(exemptionEntries, kind, key)"))
        assertTrue("확인된 위협은 절대 예외로 내리지 않는다", apply.contains("!item.threat"))
        assertTrue(apply.contains("SafeExemption.isExemptible(ResultCategory.CAUTION)"))
        val toggle = block("private fun onResultExemptToggled(item: ResultItem)", "private fun refreshResultAfterExemption()")
        assertTrue("예외 추가", toggle.contains("SafeExemptionStore.add(this, kind, key, item.title)"))
        assertTrue("예외 해제", toggle.contains("SafeExemptionStore.remove(this, kind, key)"))
        assertTrue(toggle.contains("refreshResultAfterExemption()"))
        val refresh = block("private fun refreshResultAfterExemption()", "/** V6.3: 검사 완료 먹이 지급과 가챠.")
        assertTrue("결과 항목을 다시 적용", refresh.contains("o.items.map { withExemption(it) }"))
        assertTrue(refresh.contains("buildStepChips()"))
        assertTrue(refresh.contains("updateFilterChips()"))
        assertTrue(refresh.contains("applyResultFilter()"))
        // renderResult에서도 예외 목록을 불러와 적용한다(검사 직후).
        val render = block("private fun renderResult(list: List<StepOutcome>", "private fun stepItems(")
        assertTrue(render.contains("exemptionEntries = SafeExemptionStore.load(this)"))
        assertTrue(render.contains("outcomes = list.map { o -> o.copy(items = o.items.map { withExemption(it) }) }"))
        // 링크 결과 항목: 주의 링크만 예외 대상(목록 일치 LISTED는 대상 아님)
        assertTrue(main.contains("exemptionKind = if (caution && SafeExemption.isExemptibleLinkType(v.type)) ExemptionKind.LINK else null"))
        assertTrue(main.contains("exemptionKey = if (caution && SafeExemption.isExemptibleLinkType(v.type)) SafeExemption.linkKey(l.host) else null"))

        // 설정 → 「안전 예외 목록 (다시 안 띄우기)」
        val settings = block("private fun showSettingsDialog()", "private fun showExemptionListDialog()")
        assertTrue(settings.contains("R.string.settings_btn_exemptions"))
        assertTrue(settings.contains("showExemptionListDialog()"))
        assertEquals("안전 예외 목록 (다시 안 띄우기)", stringValue("settings_btn_exemptions"))
        val dlg = block("private fun showExemptionListDialog()", "private fun confirmRemoveExemption(")
        assertTrue(dlg.contains("SafeExemptionStore.load(this)"))
        assertTrue(dlg.contains("SafeExemption.rowLabel(e)"))
        assertTrue(dlg.contains("R.string.exemption_list_empty"))
        assertTrue(dlg.contains("setItems(labels)"))
        assertTrue(dlg.contains("confirmRemoveExemption(e)"))
        assertTrue(dlg.contains("R.string.exemption_clear_all"))
        assertTrue(dlg.contains("confirmClearAllExemptions()"))
        val remove = block("private fun confirmRemoveExemption(", "private fun confirmClearAllExemptions()")
        assertTrue(remove.contains("SafeExemptionStore.remove(this, e.kind, e.key)"))
        assertTrue(remove.contains("R.string.exemption_remove_msg"))
        val clear = main.substring(main.indexOf("private fun confirmClearAllExemptions()"), main.indexOf("private fun confirmClearAllExemptions()") + 900)
        assertTrue("전체 해제", clear.contains("SafeExemptionStore.clear(this)"))

        // 저장소: 기기 안 SharedPreferences에만
        assertTrue(store.contains("\"filecheck_safe_exemptions\""))
        assertTrue(store.contains("SafeExemption.decode"))
        assertTrue(store.contains("SafeExemption.encode"))
        assertTrue(store.contains("fun add(") && store.contains("fun remove(") && store.contains("fun clear(") && store.contains("fun appKeys("))
        assertFalse("서버로 보내지 않는다", store.contains("http"))
    }

    @Test
    fun exemptionAppliedToWarningDialog_watchAndBlockLog() {
        // ② 경고 대화상자: 주의 링크에만 「이 주소는 안전해요(다시 안 띄우기)」 중립 버튼
        val warnDlg = block("private fun showSmsRiskWarningDialog(w: SmsWarning)", "// ---------- 시그니처 목록 ----------")
        assertTrue(warnDlg.contains("SafeExemption.isExemptibleLinkType(verdictType)"))
        assertTrue(warnDlg.contains("setNeutralButton(R.string.exemption_action_link)"))
        assertTrue(warnDlg.contains("SafeExemptionStore.add(this, ExemptionKind.LINK, SafeExemption.linkKey(w.host), w.host)"))
        assertTrue("시그니처 버튼은 그대로", warnDlg.contains(".setPositiveButton(R.string.dialog_confirm, null)"))

        // ③ 차단 기록 · 문자 알림: 예외 호스트의 '주의'는 경고·가림·기록에서 뺀다(LISTED는 그대로).
        val findThreat = smsWatch.substring(smsWatch.indexOf("fun findThreat(context: Context, body: String): PhishingHit?"))
        assertTrue(findThreat.contains("SafeExemptionStore.load(context)"))
        assertTrue(findThreat.contains(".filterNot { SafeExemption.isExemptedLink(exemptions, it.link.host, it.verdict.type) }"))
        val filterAt = findThreat.indexOf("SafeExemption.isExemptedLink")
        val sortAt = findThreat.indexOf(".sortedBy {")
        assertTrue("경고 대상에서 예외를 먼저 뺀다", filterAt in 1 until sortAt)

        // ④ 실시간 감시: 예외로 둔 앱의 '주의' 알림은 다시 띄우지 않는다(해시 일치 알림은 그대로).
        assertTrue(realtime.contains("SafeExemption.isExempt(SafeExemptionStore.load(this), ExemptionKind.APP, pkg)"))
        assertTrue(realtime.contains("finding.flagged && !exempted ->"))
        assertTrue("확인된 위협 알림은 예외 없이 그대로", realtime.contains("hashMatch -> Notifications.postAppAlert("))

        // ⑤ 주기 검사 · 마지막 검사 요약
        assertTrue(periodic.contains("SafeExemptionStore.appKeys(ctx)"))
        assertTrue(periodic.contains("AppJudge.toResultItems(findings, exemptPackages = exemptPackages)"))
        assertTrue(periodic.contains("val cautions = items.count { it.category == com.brinworks.filecheck.engine.ResultCategory.CAUTION }"))
        assertTrue(lastScan.contains(".filter { it.threat || it.category == ResultCategory.CAUTION }"))
    }

    // ---------- 3) 자사 포지셔닝 “광고 없는 모바일 백신” ----------

    @Test
    fun positioningCopy_adsFreeMobileAntivirus() {
        assertEquals("광고 없는 모바일 백신", GuardianIntro.POSITIONING_TITLE)
        assertEquals("광고 없는 모바일 백신", stringValue("intro_positioning_title"))
        assertEquals(GuardianIntro.POSITIONING_BODY, stringValue("intro_positioning_body"))
        assertEquals(GuardianIntro.HOME_POSITIONING, stringValue("home_positioning"))
        assertEquals(
            "광고가 없습니다. 남의 앱을 멋대로 지우지 않습니다. 왜 의심되는지 근거를 보여 드립니다.",
            GuardianIntro.POSITIONING_BODY
        )
        assertTrue(GuardianIntro.POSITIONING_BODY.contains("광고가 없습니다"))
        assertTrue(GuardianIntro.POSITIONING_BODY.contains("남의 앱을 멋대로 지우지 않습니다"))
        assertTrue(GuardianIntro.POSITIONING_BODY.contains("근거를 보여 드립니다"))
        // ~입니다/~습니다 체 · 과장·허풍 금지
        assertTrue(GuardianIntro.POSITIONING_BODY.endsWith("니다."))
        for (banned in listOf("자체 연구소", "연구소", "100%", "완벽", "치료", "최고", "보장")) {
            assertFalse("포지셔닝 문구에 과장 표현이 있으면 안 됩니다: $banned", GuardianIntro.POSITIONING_BODY.contains(banned))
            assertFalse("홈 한 줄에 과장 표현이 있으면 안 됩니다: $banned", GuardianIntro.HOME_POSITIONING.contains(banned))
        }
        // 첫 화면 인트로에 블록으로 들어감
        val intro = block("private fun buildOnboardingIntro()", "private fun showOnboardingStage(stage: OnboardingStage)")
        assertTrue(intro.contains("R.string.intro_positioning_title"))
        assertTrue(intro.contains("R.string.intro_positioning_body"))
        assertTrue(intro.contains("R.drawable.bg_accent_card"))
        // 홈 상단 한 줄
        assertTrue(layout.contains("android:id=\"@+id/tvHomePositioning\""))
        assertTrue(layout.contains("@string/home_positioning"))
        // README · 설치 페이지 유입 문단
        assertTrue("README 포지셔닝", readme.contains("**광고 없는 모바일 백신.**"))
        assertTrue("README 사실 근거", readme.contains("광고가 없고, 남의 앱을 멋대로 지우지 않으며, 왜 의심되는지 근거를 보여 준다"))
        assertTrue("설치 페이지 포지셔닝", html.contains("<b>광고 없는 모바일 백신</b>"))
        assertTrue("설치 페이지 사실 근거", html.contains("광고가 없고, 남의 앱을 멋대로 지우지 않으며, 왜 의심되는지 근거를 보여 드립니다."))
        assertTrue("설치 페이지 V7.0 카드", html.contains("광고 0 · 결제 0 · 자동 삭제 0"))
        assertFalse("옛 가족 알림 소개가 설치 페이지에 남으면 안 됩니다", html.contains("가족에게 알리기」 버튼이 뜹니다"))
        assertFalse("옛 가족 알림 소개가 README에 남으면 안 됩니다", readme.contains("「가족에게 알리기」** 동작을 붙인다"))
    }

    // ---------- 유지 ----------

    @Test
    fun treatmentWording_stillUntouchedPendingDecision() {
        assertTrue(strings.contains("name=\"dash_heal_note\">버튼 하나로 어플·APK·문자 링크를 한 번에 살펴보고 치료합니다.<"))
        assertTrue(strings.contains("name=\"heal_scanning\">가디언 키리니가 기기를 꼼꼼히 살피고 치료하는 중입니다.<"))
        assertTrue(messages.contains("const val HEAL_FINISHING = \"기기 치료를 마무리하는 중입니다.\""))
        assertEquals("문자열 리소스의 ‘치료’ 문구는 dash_heal_note · heal_scanning 두 곳 그대로", 2, Regex("치료").findAll(strings).count())
    }
}
