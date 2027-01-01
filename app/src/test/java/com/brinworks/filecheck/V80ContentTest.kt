package com.brinworks.filecheck

import com.brinworks.filecheck.engine.AppJudge
import com.brinworks.filecheck.engine.AppRecord
import com.brinworks.filecheck.engine.ExtractedLink
import com.brinworks.filecheck.engine.GuardianIntro
import com.brinworks.filecheck.engine.LinkGuard
import com.brinworks.filecheck.engine.LinkVerdictType
import com.brinworks.filecheck.engine.OnDeviceApkModel
import com.brinworks.filecheck.engine.OnDeviceUrlModel
import com.brinworks.filecheck.engine.PhishingSet
import com.brinworks.filecheck.engine.ReputationCaution
import com.brinworks.filecheck.engine.ResultCategory
import com.brinworks.filecheck.engine.SafeExemption
import com.brinworks.filecheck.engine.TrustedSigners
import com.brinworks.filecheck.platform.OnDeviceModelRepository
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V8.0 온디바이스 AI 보조 판정 통합 — LinkGuard · AppJudge · 자사 앱 면제 · 정직한 표기 · 버전/문서.
 *
 * 승인 범위(2026-12-28): 로컬 구현·단위 테스트·디버그 APK 빌드·로컬 커밋까지만. push·배포·슬랙 없음.
 */
class V80ContentTest {

    private val strings = File("src/main/res/values/strings.xml").readText()
    private val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
    private val linkGuardSrc = File("src/main/java/com/brinworks/filecheck/engine/LinkGuard.kt").readText()
    private val linkCheckSrc = File("src/main/java/com/brinworks/filecheck/platform/LinkCheckService.kt").readText()
    private val appJudgeSrc = File("src/main/java/com/brinworks/filecheck/engine/AppJudge.kt").readText()
    private val smsWatchSrc = File("src/main/java/com/brinworks/filecheck/platform/SmsWatch.kt").readText()
    private val periodicSrc = File("src/main/java/com/brinworks/filecheck/platform/PeriodicScanWorker.kt").readText()
    private val realtimeSrc = File("src/main/java/com/brinworks/filecheck/platform/RealtimeWatchService.kt").readText()
    private val repoLoaderSrc = File("src/main/java/com/brinworks/filecheck/platform/OnDeviceModelRepository.kt").readText()
    private val gradle = File("build.gradle.kts").readText()
    private val html = File("../docs/index.html").readText()
    private val readme = File("../README.md").readText()

    private val urlModelText = File("src/main/assets/ai/model_url_v1.json").readText(Charsets.UTF_8)
    private val apkModelText = File("src/main/assets/ai/model_apk_v1.json").readText(Charsets.UTF_8)
    private val urlModel = OnDeviceUrlModel(JSONObject(urlModelText))
    private val apkModel = OnDeviceApkModel(JSONObject(apkModelText))

    private fun stringValue(name: String): String? {
        val m = Regex("<string name=\"$name\">([^<]*)</string>").find(strings) ?: return null
        return m.groupValues[1]
    }

    private fun suspiciousPerms() = listOf(
        "android.permission.READ_SMS",
        "android.permission.RECEIVE_SMS",
        "android.permission.SYSTEM_ALERT_WINDOW",
        "android.permission.READ_PHONE_STATE",
        "android.permission.KILL_BACKGROUND_PROCESSES",
        "android.permission.RECEIVE_BOOT_COMPLETED"
    )

    private fun record(
        pkg: String = "com.example.suspicious",
        perms: List<String> = suspiciousPerms(),
        signer: String? = null,
        installer: String? = "com.android.vending",
        system: Boolean = false,
        hashMatch: Boolean = false,
        accessibilityEnabled: Boolean = false
    ) = AppRecord(
        packageName = pkg,
        label = "테스트 앱",
        versionName = "1.0",
        isSystem = system,
        installer = installer,
        firstInstallTime = 1000L,
        lastUpdateTime = 2000L,
        requestedPermissions = perms,
        accessibilityDeclared = false,
        accessibilityEnabled = accessibilityEnabled,
        overlayGranted = true,
        signerSha256 = signer,
        hashMatch = hashMatch
    )

    // ---------- 버전 · 문서 ----------

    @Test
    fun versionIs801_andDocsUpdated() {
        assertEquals("8.0.1", stringValue("app_version"))
        assertTrue(gradle.contains("versionCode = 19"))
        assertTrue(gradle.contains("versionName = \"8.0.1\""))
        assertFalse("8.0.0이 versionName에 남으면 안 됩니다", gradle.contains("versionName = \"8.0.0\""))
        assertTrue("설치 페이지 V8.1", html.contains("V8.1"))
        assertTrue("설치 페이지 V8.0 기록 유지", html.contains("V8.0"))
        assertTrue("설치 페이지 버전 표기", html.contains("8.0.1 (versionCode 19)"))
        assertTrue("푸터 버전", html.contains("v8.0.1 (versionCode 19)"))
        assertTrue("캐시버스트 ?v=81 배너", html.contains("bringuard_banner.jpg?v=81"))
        assertTrue("캐시버스트 ?v=81 키리니", html.contains("kirin_badge.png?v=81"))
        assertFalse("옛 ?v=80 캐시버스트가 남으면 안 됩니다", html.contains("?v=80"))
        assertTrue("설치 페이지 V8.1 변경 카드", html.contains("V8.1에서 바뀐 점"))
        assertTrue("설치 페이지 V8.0 변경 카드 유지", html.contains("V8.0에서 바뀐 점"))
        assertTrue("설치 페이지 V7.0 변경 카드 유지", html.contains("V7.0에서 바뀐 점"))
        assertFalse("테스트 개수 자리표시자가 남으면 안 됩니다", html.contains("TESTCOUNT"))
        assertFalse("README 테스트 개수 자리표시자가 남으면 안 됩니다", readme.contains("TESTCOUNT"))
        assertTrue("README 버전", readme.contains("V8.1 (versionCode 19, versionName 8.0.1)"))
        assertTrue("README V8.1 절", readme.contains("## V8.1에서 바뀐 점"))
        assertTrue("README V8.0 절 유지", readme.contains("## V8.0에서 바뀐 점"))
        assertTrue("README 온디바이스 AI 절", readme.contains("## 온디바이스 AI 보조 판정 (V8.0 · 오프라인)"))
        assertTrue("README 실기기 확인 절", readme.contains("실기기 확인 필요(V8.0)"))
    }

    @Test
    fun honestCopy_offlineAiIsAuxiliaryEstimateOnly() {
        val scope = stringValue("link_ondevice_scope")
        assertNotNull("온디바이스 범위 안내 문자열", scope)
        assertTrue(scope!!.contains("AI 보조 판정(오프라인)"))
        assertTrue(scope.contains("기기 안에서"))
        assertTrue(scope.contains("추정"))
        assertTrue("외부로 보내지 않는다고 적는다", scope.contains("외부로 보내지 않습니다"))
        assertTrue("인트로 설명에 오프라인 AI 보조 판정", GuardianIntro.FEATURE_AI_DESC.contains("AI 보조 판정(오프라인)"))
        assertTrue("인트로 정직 고지에 오프라인 AI 보조 판정", GuardianIntro.HONEST_NOTE.contains("AI 보조 판정(오프라인)"))
        assertEquals("GuardianIntro와 strings.xml 일치", GuardianIntro.HONEST_NOTE, stringValue("intro_honest_note"))
        assertEquals("GuardianIntro와 strings.xml 일치", GuardianIntro.FEATURE_AI_DESC, stringValue("intro_feature_ai_desc"))
        // 과장 금지: 100% 차단 같은 단정 문구가 없어야 한다.
        val all = listOf(strings, html, readme, linkGuardSrc, appJudgeSrc).joinToString("\n")
        for (banned in listOf("100% 차단", "완전 차단", "AI가 100%", "감염을 100%", "무조건 차단")) {
            assertFalse("과장 문구가 있으면 안 됩니다: $banned", all.contains(banned))
        }
        // 판정 문구는 '추정'만 쓴다.
        assertTrue(linkGuardSrc.contains("AI 보조 판정(오프라인) 추정:"))
        assertTrue(appJudgeSrc.contains("BASIS_ON_DEVICE = \"AI 보조 판정(오프라인)\""))
    }

    // ---------- 모델 자산 · 로더 ----------

    @Test
    fun modelAssetsBundled_andValidatedByLoader() {
        assertEquals(20_311, urlModelText.toByteArray(Charsets.UTF_8).size)
        assertEquals(11_685, apkModelText.toByteArray(Charsets.UTF_8).size)
        assertEquals("brinworks.ondevice.url/1", JSONObject(urlModelText).getString("schema"))
        assertEquals("brinworks.ondevice.apk/1", JSONObject(apkModelText).getString("schema"))
        assertNotNull(OnDeviceModelRepository.parseUrlModel(urlModelText))
        assertNotNull(OnDeviceModelRepository.parseApkModel(apkModelText))
        // 모델 JSON에는 실행 코드가 없다(문자열 상수·숫자만).
        assertFalse(urlModelText.contains("<script"))
        assertFalse(apkModelText.contains("Runtime"))
        // 로더는 assets/ai 경로만 읽는다(네트워크 없음).
        assertTrue(repoLoaderSrc.contains("\"ai/model_url_v1.json\""))
        assertTrue(repoLoaderSrc.contains("\"ai/model_apk_v1.json\""))
        assertFalse("로더는 네트워크를 쓰지 않는다", repoLoaderSrc.contains("HttpURLConnection") || repoLoaderSrc.contains("http://") || repoLoaderSrc.contains("https://"))
    }

    // ---------- LinkGuard: IP 호스트 ----------

    @Test
    fun linkGuard_parseSingleUrl_extractsIpHostLinks() {
        val ip = LinkGuard.parseSingleUrl("http://203.0.113.10/login?token=secret#frag")
        assertNotNull("IP 호스트 링크를 뽑아야 합니다", ip)
        assertEquals("203.0.113.10", ip!!.host)
        assertEquals("/login", ip.path)
        assertFalse("쿼리·프래그먼트는 버린다", ip.url.contains("secret") || ip.url.contains("frag"))
        assertTrue(LinkGuard.isIpv4Host("203.0.113.10"))
        assertFalse(LinkGuard.isIpv4Host("999.1.1.1"))
        assertFalse(LinkGuard.isIpv4Host("example.com"))
        assertNull("숫자만 있는 잘못된 호스트는 거부", LinkGuard.parseSingleUrl("http://999.1.1.1/"))
        assertNull(LinkGuard.parseSingleUrl("1234.5678"))
        // 문자 본문에서 스킴이 붙은 IP 링크도 추출된다.
        val links = LinkGuard.extractLinks("확인 http://203.0.113.10/pay 그리고 https://www.naver.com")
        assertEquals(2, links.size)
        assertTrue(links.any { it.host == "203.0.113.10" && it.path == "/pay" })
    }

    @Test
    fun linkGuard_ipHost_isRuleCaution_listedStillWins() {
        val ip = LinkGuard.parseSingleUrl("http://203.0.113.10/pay")!!
        val plain = LinkGuard.evaluate(ip, null, null)
        assertEquals(LinkVerdictType.IP_CAUTION, plain.type)
        assertTrue(plain.isCaution)
        assertTrue(plain.shouldWarn)
        assertFalse("IP 규칙은 확인된 위협이 아니다", plain.isThreat)
        assertTrue(plain.reason.contains("IP 주소"))
        assertEquals("규칙(IP 주소 연결)", plain.basis)
        assertTrue(plain.reference.contains("IP 주소"))

        // 피싱 목록에 IP 호스트가 있으면 LISTED(확인된 위협)가 먼저다.
        val set = PhishingSet("2026.12.28", "2026-12-28T00:00:00Z", setOf("203.0.113.10"))
        val listed = LinkGuard.evaluate(ip, set, "AI도 의심")
        assertEquals(LinkVerdictType.LISTED, listed.type)
        assertTrue(listed.isThreat)
        assertEquals("도메인 목록 일치", listed.basis)
    }

    // ---------- LinkGuard: ON_DEVICE_CAUTION 경로 · 순서 · Top 3 ----------

    @Test
    fun linkGuard_onDeviceCaution_afterListedAndBeforeOnlineAi_top3Reasons() {
        val link = LinkGuard.parseSingleUrl("https://kb-secure-login.sbs/auth")!!
        val onDevice = urlModel.score(link.host, link.path)
        assertTrue("테스트 링크는 기본 임계값 이상", onDevice.flagged)
        assertTrue(onDevice.topReasons.size in 1..3)

        val v = LinkGuard.evaluate(link, null, "온라인 AI도 의심", null, onDevice)
        assertEquals(LinkVerdictType.ON_DEVICE_CAUTION, v.type)
        assertTrue(v.isCaution)
        assertTrue(v.shouldWarn)
        assertFalse("주의이며 확인된 위협이 아니다", v.isThreat)
        assertTrue(v.reason.startsWith("AI 보조 판정(오프라인) 추정:"))
        assertEquals("AI 보조 판정(오프라인)", v.basis)
        // 근거 Top 3 문장이 모두 이어져 있어야 한다.
        for (r in onDevice.topReasons) assertTrue("근거 문장 포함: ${r.text}", v.reason.contains(r.text))
        // 화면 한 줄에도 LinkSanitizer 참고 근거가 붙는다.
        assertTrue(v.reasonWithReference.contains("참고(LinkSanitizer)"))

        // 화이트리스트가 먼저 — 모델을 불러도 정상 도메인
        val naver = LinkGuard.parseSingleUrl("https://www.naver.com/login")!!
        assertEquals(
            LinkVerdictType.WHITELISTED,
            LinkGuard.evaluate(naver, null, "AI도 의심", null, OnDeviceUrlModel.Result(0.99, true, true, onDevice.topReasons)).type
        )

        // 목록 일치(LISTED)는 모델 점수·온라인 AI가 있어도 절대 약화하지 않는다.
        val listedSet = PhishingSet("2026.12.28", "2026-12-28T00:00:00Z", setOf("kb-secure-login.sbs"))
        val listed = LinkGuard.evaluate(link, listedSet, "AI도 의심", null, onDevice)
        assertEquals(LinkVerdictType.LISTED, listed.type)
        assertTrue(listed.isThreat)
        assertEquals("알려진 피싱 도메인 목록에 있습니다.", listed.reason)
        assertFalse("목록 일치는 예외 불가", SafeExemption.isExemptibleLinkType(listed.type))

        // 링크 평판 단서가 있으면 평판이 먼저(설계서 §6.1 순서)
        val rep = ReputationCaution("등록한 지 3일 된 새 도메인입니다.", "도메인 등록 나이(RDAP)")
        assertEquals(LinkVerdictType.REPUTATION_CAUTION, LinkGuard.evaluate(link, null, "AI도 의심", rep, onDevice).type)

        // 온디바이스가 임계값 미만이면 온라인 AI 추정 → 없으면 UNKNOWN
        val normal = LinkGuard.parseSingleUrl("https://www.lottelogistics.co.kr/")!!
        val normalResult = urlModel.score(normal.host, normal.path)
        assertFalse("정상 도메인은 임계값 미만", normalResult.flagged)
        assertEquals(LinkVerdictType.AI_CAUTION, LinkGuard.evaluate(normal, null, "온라인 AI 의심", null, normalResult).type)
        assertEquals(LinkVerdictType.UNKNOWN, LinkGuard.evaluate(normal, null, null, null, normalResult).type)
    }

    // ---------- SafeExemption: 새 주의 유형 ----------

    @Test
    fun safeExemption_newCautionTypesExemptible_listedNever() {
        assertTrue(SafeExemption.isExemptibleLinkType(LinkVerdictType.ON_DEVICE_CAUTION))
        assertTrue(SafeExemption.isExemptibleLinkType(LinkVerdictType.IP_CAUTION))
        assertTrue(SafeExemption.isExemptibleLinkType(LinkVerdictType.AI_CAUTION))
        assertTrue(SafeExemption.isExemptibleLinkType(LinkVerdictType.REPUTATION_CAUTION))
        assertFalse(SafeExemption.isExemptibleLinkType(LinkVerdictType.LISTED))
        assertFalse(SafeExemption.isExemptibleLinkType(LinkVerdictType.UNKNOWN))
        assertFalse(SafeExemption.isExemptibleLinkType(LinkVerdictType.WHITELISTED))
    }

    // ---------- AppJudge: 온디바이스 모델 연결 + 자사·신뢰 게시자 면제 ----------

    @Test
    fun appJudge_onDeviceModelAddsCautionWithTop3_forUnknownApp() {
        val f = AppJudge.judge(record(), 10_000L, apkModel)
        assertNotNull("고위험 권한 조합은 AI 보조 판정 주의", f.aiCaution)
        assertEquals(AppJudge.BASIS_ON_DEVICE, f.aiCautionBasis)
        assertTrue("근거 Top 3(1~3개)", f.aiCautionReasons.size in 1..3)
        assertTrue(f.aiCaution!!.contains(f.aiCautionReasons.first()))
        assertTrue("주의 분류", f.category == ResultCategory.CAUTION)
        assertFalse("접근성 규칙 주의는 아니다", f.flagged)
        assertFalse("확인된 위협은 아니다", f.confirmedThreat)

        // 모델을 주지 않으면 기존 동작 그대로(주의 신호 없음)
        val legacy = AppJudge.judge(record(), 10_000L)
        assertNull(legacy.aiCaution)
        assertTrue("기존 규칙만으로는 주의가 아니다", legacy.category != ResultCategory.CAUTION)
    }

    @Test
    fun appJudge_exemptsOwnBrandTrustedPublisherTrustedInstallerHashMatchAndSystem() {
        // ① 자사 서명(출근온) — 고위험 권한이어도 AI 보조 판정 주의를 내지 않는다.
        val own = AppJudge.judge(
            record(pkg = "com.lintrio.chulgeunwang", signer = TrustedSigners.BRINWORKS_CHULGEUNON),
            10_000L, apkModel
        )
        assertNull("자사 서명 앱은 AI 주의 면제", own.aiCaution)
        assertEquals("출근온", own.trustedBrand)
        assertEquals(ResultCategory.INFO, own.category)

        // ② 신뢰 게시자 패키지(카카오) — 스토어에서 설치됨
        val kakao = AppJudge.judge(record(pkg = "com.kakao.talk"), 10_000L, apkModel)
        assertNull("신뢰 게시자 앱은 AI 주의 면제", kakao.aiCaution)
        assertEquals("카카오", kakao.trustedPublisher)

        // ③ 신뢰 게시자 앱이 설치한 일반 패키지(삼성 설치자)
        val bySamsung = AppJudge.judge(record(pkg = "com.example.smartwatch", installer = "com.sec.android.easyMover"), 10_000L, apkModel)
        assertNull("신뢰 게시자가 설치한 앱은 AI 주의 면제", bySamsung.aiCaution)

        // ④ 해시 일치(확인된 위협) — AI 주의를 덧붙이지 않고 THREAT 그대로
        val threat = AppJudge.judge(record(pkg = "com.example.evil", hashMatch = true), 10_000L, apkModel)
        assertNull("해시 일치 앱은 AI 주의 면제", threat.aiCaution)
        assertEquals(ResultCategory.THREAT, threat.category)

        // ⑤ 시스템 앱 — 판정 대상 아님
        val sys = AppJudge.judge(record(pkg = "com.android.systemui", system = true), 10_000L, apkModel)
        assertNull("시스템 앱은 AI 주의 면제", sys.aiCaution)
        assertNull(sys.skipReason?.let { if (it.contains("시스템")) null else it })

        // ⑥ 일반 권한만 가진 앱(카카오톡 유사) — 임계값 미만
        val normal = AppJudge.judge(
            record(pkg = "com.example.normal", perms = listOf("android.permission.INTERNET", "android.permission.CAMERA", "android.permission.ACCESS_NETWORK_STATE")),
            10_000L, apkModel
        )
        assertNull(normal.aiCaution)
    }

    @Test
    fun appJudge_toResultItems_showsTop3_andSuppressesWhenExempted() {
        val f = AppJudge.judge(record(pkg = "com.example.suspicious"), 10_000L, apkModel)
        val item = AppJudge.toResultItems(listOf(f)).single()
        assertEquals(ResultCategory.CAUTION, item.category)
        assertTrue("한 줄 판정은 추정으로 표기", item.verdictShort.startsWith("주의 · AI 보조 판정(오프라인, 추정):"))
        val details = item.details.joinToString("\n") { "${it.label}: ${it.text}" }
        assertTrue("근거 Top 3 줄", details.contains("AI 보조 판정(오프라인, 추정) · 근거 Top "))
        assertTrue("확정된 위협이 아님 안내", details.contains("확정된 위협이 아닙니다"))
        assertEquals("예외 버튼 대상", "com.example.suspicious", item.exemptionKey)

        // '이 앱은 안전해요' 예외 → 표시 억제(참고로 내려가고 AI 추정 문구를 사용자 확인으로 대체)
        val exempted = AppJudge.toResultItems(
            listOf(f),
            exemptPackages = setOf(SafeExemption.appKey("com.example.suspicious"))
        ).single()
        assertEquals(ResultCategory.INFO, exempted.category)
        assertTrue(exempted.exempted)
        assertEquals("참고 · 사용자가 안전하다고 확인한 앱", exempted.verdictShort)
        assertTrue(exempted.displayVerdict.startsWith("무시됨(다시 안 띄우기) · "))
        val exDetails = exempted.details.joinToString("\n") { "${it.label}: ${it.text}" }
        assertTrue("사용자 확인으로 예외됨 문구", exDetails.contains("사용자 확인으로 예외됨(다시 안 띄우기)"))
        assertFalse("예외된 앱에는 AI 추정 근거 문구가 남지 않는다", exDetails.contains("근거 Top"))
        // 예외 목록은 기기 안에만 — 업로드 코드가 없다.
        assertFalse(appJudgeSrc.contains("upload"))
        assertFalse(appJudgeSrc.contains("HttpURLConnection"))
    }

    // ---------- 배선 검사 ----------

    @Test
    fun wiring_linkCheckAppStepAndWatchUseOnDeviceModel() {
        // LinkCheckService: 화이트리스트·목록 일치가 아닌 링크만, IP 호스트는 규칙으로
        assertTrue(linkCheckSrc.contains("OnDeviceModelRepository(context)"))
        assertTrue(linkCheckSrc.contains("onDeviceResults[key] = urlModel.score(link.host, link.path)"))
        assertTrue(linkCheckSrc.contains("if (!LinkGuard.needsAiCheck(link, phishing)) continue"))
        assertTrue(linkCheckSrc.contains("if (LinkGuard.isIpv4Host(link.host)) continue"))
        assertTrue(linkCheckSrc.contains("LinkGuard.evaluate(link, phishing, aiReasons[key], reputationFindings[key], onDeviceResults[key])"))

        // MainActivity: 어플 검사에 apkModel 전달 · 링크 경고 대화상자 분기
        assertTrue(main.contains("OnDeviceModelRepository(applicationContext).apkModel()"))
        assertTrue(main.contains("AppJudge.judge(rec, now, apkModel)"))
        assertTrue(main.contains("AppJudge.assess(enriched, now, apkModel)"))
        assertTrue(main.contains("LinkVerdictType.ON_DEVICE_CAUTION.name"))
        assertTrue(main.contains("R.string.link_ondevice_scope"))
        assertTrue(main.contains("주의(AI 보조 판정 · 오프라인)"))
        assertTrue(main.contains("AI 보조 판정(오프라인 — 기기 안에서만 계산)"))

        // 문자 감시 · 실시간 감시 · 주기 검사도 새 타입을 정렬/모델 연결에 반영
        assertTrue(smsWatchSrc.contains("LinkVerdictType.ON_DEVICE_CAUTION -> 2"))
        assertTrue(smsWatchSrc.contains("LinkVerdictType.IP_CAUTION -> 3"))
        assertTrue(realtimeSrc.contains("OnDeviceModelRepository(this).apkModel()"))
        assertTrue(periodicSrc.contains("OnDeviceModelRepository(ctx).apkModel()"))
        assertTrue(periodicSrc.contains("AppJudge.toResultItems(findings, exemptPackages = exemptPackages)"))

        // 피싱 목록 생성기도 V8.0부터 IPv4 호스트를 버리지 않는다(앱이 IP 링크를 다루게 됐으므로).
        val updater = File("../tools/update_phishing.py").readText()
        assertTrue(updater.contains("def is_ipv4(h: str) -> bool:"))
        assertTrue(updater.contains("not is_ipv4(h)"))
    }

    @Test
    fun linkGuard_evaluateWithoutOnDeviceResultKeepsLegacyBehaviour() {
        // 기존 호출부(4개 인자)는 온디바이스 결과가 없으므로 예전과 같이 동작한다.
        val l = LinkGuard.parseSingleUrl("https://look-alike-bank.xyz/login")!!
        assertEquals(LinkVerdictType.UNKNOWN, LinkGuard.evaluate(l, null, null).type)
        assertEquals(LinkVerdictType.AI_CAUTION, LinkGuard.evaluate(l, null, "낯선 도메인입니다").type)
        // ExtractedLink 직접 생성해도 IP 규칙은 동작한다.
        val ip = ExtractedLink("http://192.168.0.1/login", "http://192.168.0.1/login", "192.168.0.1", "/login", false)
        assertEquals(LinkVerdictType.IP_CAUTION, LinkGuard.evaluate(ip, null, null).type)
    }
}
