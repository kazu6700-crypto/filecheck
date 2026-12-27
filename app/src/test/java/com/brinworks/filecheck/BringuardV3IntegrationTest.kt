package com.brinworks.filecheck

import com.brinworks.filecheck.engine.AppJudge
import com.brinworks.filecheck.engine.AppRecord
import com.brinworks.filecheck.engine.ExtractedLink
import com.brinworks.filecheck.engine.LinkGuard
import com.brinworks.filecheck.engine.LinkVerdictType
import com.brinworks.filecheck.engine.PermissionWatch
import com.brinworks.filecheck.engine.PhishingSet
import com.brinworks.filecheck.engine.ResultCategory
import com.brinworks.filecheck.engine.TrustGuard
import com.brinworks.filecheck.engine.TrustGuardBridge
import com.brinworks.filecheck.engine.TrustVerdict
import com.brinworks.filecheck.engine.TrustedSigners
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 뮤린 모듈(TrustGuard·LinkSanitizer)을 기존 V2 흐름에 '참고 근거'로만 연결한 경로의 통합 검증.
 * - 기존 판정(flagged·confirmedThreat·category·LinkVerdictType)이 그대로 유지되는지 확인한다.
 */
class BringuardV3IntegrationTest {

    private val now = 1_800_000_000_000L
    private val day = 24L * 60 * 60 * 1000
    private val unknownSigner = "aa".repeat(32)
    private val otherSigner = "bb".repeat(32)

    private fun rec(
        pkg: String = "com.example.app",
        label: String = "Example",
        installer: String? = "com.android.vending",
        perms: List<String> = emptyList(),
        accEnabled: Boolean = false,
        signer: String? = unknownSigner,
        hashMatch: Boolean = false
    ) = AppRecord(
        packageName = pkg, label = label, versionName = "1.0", isSystem = false,
        installer = installer, firstInstallTime = now - 400 * day, lastUpdateTime = now - 400 * day,
        requestedPermissions = perms, accessibilityDeclared = false, accessibilityEnabled = accEnabled,
        overlayGranted = false, signerSha256 = signer, hashMatch = hashMatch
    )

    // ---------- TrustGuard: 자사 서명 기준으로만 참고 근거 ----------

    @Test
    fun trustGuardBridgeUsesOnlyExistingBrinworksPinnedSigners() {
        assertTrue(TrustGuardBridge.pinnedSignersValid())
        assertEquals(2, TrustGuardBridge.WHITELIST.size)
        assertTrue(TrustGuardBridge.WHITELIST.any {
            it.packageName == "com.lintrio.chulgeunwang" && it.signerSha256 == TrustedSigners.BRINWORKS_CHULGEUNON
        })
        assertTrue(TrustGuardBridge.WHITELIST.any {
            it.packageName == "com.brinworks.filecheck" && it.signerSha256 == TrustedSigners.BRINWORKS_BRINGUARD
        })
        assertEquals(
            TrustVerdict.TRUSTED,
            TrustGuardBridge.evaluate("com.lintrio.chulgeunwang", TrustedSigners.BRINWORKS_CHULGEUNON).verdict
        )
        assertEquals(
            TrustVerdict.TRUSTED,
            TrustGuardBridge.evaluate("com.brinworks.filecheck", TrustedSigners.BRINWORKS_BRINGUARD).verdict
        )
        // 자사 서명이어도 신뢰 목록에 없는 패키지는 UNKNOWN(임의로 신뢰하지 않는다).
        assertEquals(
            TrustVerdict.UNKNOWN,
            TrustGuardBridge.evaluate("com.brinworks.unknown", TrustedSigners.BRINWORKS_BRINGUARD).verdict
        )
    }

    @Test
    fun appJudgeOwnBrandGetsTrustGuardReferenceEvidence() {
        val f = AppJudge.judge(
            rec(
                pkg = "com.lintrio.chulgeunwang",
                label = "출근온",
                installer = "com.google.android.packageinstaller",
                perms = listOf("android.permission.CAMERA"),
                signer = TrustedSigners.BRINWORKS_CHULGEUNON
            ),
            now
        )
        assertFalse(f.flagged)
        assertFalse(f.confirmedThreat)
        assertEquals("출근온", f.trustedBrand)
        val tg = f.evidence.firstOrNull { it.code == AppJudge.KIND_TRUST_GUARD }
        assertNotNull(tg)
        assertTrue(tg!!.text.contains("모두 일치"))
        assertTrue(tg.text.endsWith("(참고)"))
        assertEquals(ResultCategory.INFO, f.category)
    }

    @Test
    fun appJudgePinnedPackageWithWrongSignerIsReferenceOnlyNotCaution() {
        val f = AppJudge.judge(
            rec(
                pkg = "com.brinworks.filecheck",
                label = "브린가드 흉내",
                installer = "com.google.android.packageinstaller",
                signer = otherSigner
            ),
            now
        )
        // 참고 근거로만 붙고 주의·위협으로 올리지 않는다.
        assertFalse(f.flagged)
        assertFalse(f.confirmedThreat)
        assertTrue(f.category != ResultCategory.CAUTION && f.category != ResultCategory.THREAT)
        val tg = f.evidence.firstOrNull { it.code == AppJudge.KIND_TRUST_GUARD }
        assertNotNull(tg)
        assertTrue(tg!!.text.contains("서명"))
        assertTrue(tg.text.contains("(참고)"))
        assertNull(f.trustedBrand)
    }

    @Test
    fun appJudgeUnknownExternalSignerGetsNoTrustGuardEvidenceAndStaysNormal() {
        val f = AppJudge.judge(rec(), now)
        assertTrue(f.evidence.none { it.code == AppJudge.KIND_TRUST_GUARD })
        assertFalse(f.flagged)
        assertFalse(f.confirmedThreat)
        assertEquals(ResultCategory.NORMAL, f.category)
    }

    @Test
    fun appJudgeAccessibilityRuleIsUnchangedByTrustGuard() {
        // 외부 서명 앱의 접근성 사용은 기존 정책대로 주의, TrustGuard 근거는 붙지 않는다.
        val unknown = AppJudge.judge(
            rec(accEnabled = true, perms = listOf("android.permission.READ_SMS")),
            now
        )
        assertTrue(unknown.flagged)
        assertTrue(unknown.evidence.none { it.code == AppJudge.KIND_TRUST_GUARD })
        assertEquals(ResultCategory.CAUTION, unknown.category)

        // 자사 서명 앱은 기존처럼 주의에서 제외된다.
        val own = AppJudge.judge(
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
        assertFalse(own.flagged)
        assertTrue(own.evidence.any { it.code == AppJudge.KIND_TRUST_GUARD })
    }

    // ---------- PermissionWatch가 주 감시자, TrustGuard는 교차 확인 ----------

    @Test
    fun permissionWatchRemainsPrimaryAndTrustGuardCrossCheckAgrees() {
        val (_, baseline) = PermissionWatch.compareAndUpdate(
            null,
            listOf(rec(perms = listOf("android.permission.CAMERA"))),
            now
        )
        val current = listOf(
            rec(perms = listOf("android.permission.CAMERA", "android.permission.READ_SMS", "android.permission.RECORD_AUDIO"))
        )
        val (inc, _) = PermissionWatch.compareAndUpdate(baseline, current, now + 1000)
        assertEquals(1, inc.size)
        val i = inc.first()
        assertEquals(
            listOf("android.permission.READ_SMS", "android.permission.RECORD_AUDIO"),
            i.addedPermissions
        )
        assertTrue(i.crossChecked)

        // 같은 기준선을 TrustGuard.detectAddedPermissions에 직접 넣어도 같은 결과다.
        val direct = TrustGuard.detectAddedPermissions(
            "com.example.app",
            setOf("android.permission.CAMERA", "android.permission.READ_SMS", "android.permission.RECORD_AUDIO"),
            mapOf("com.example.app" to TrustGuard.BaselineEntry(setOf("android.permission.CAMERA"), baseline.packages.getValue("com.example.app").lastUpdateTime))
        )
        assertEquals(i.addedPermissions, direct.addedPermissions)
        assertEquals(i.addedPermissions, i.addedPermissions.sorted())
    }

    @Test
    fun realtimeSingleCheckIsAlsoCrossChecked() {
        val (_, baseline) = PermissionWatch.compareAndUpdate(
            null,
            listOf(rec(perms = listOf("android.permission.CAMERA"))),
            now
        )
        val updated = rec(perms = listOf("android.permission.CAMERA", "android.permission.READ_SMS"))
        val (inc, _) = PermissionWatch.checkSingle(baseline, updated, now + 2000)
        assertNotNull(inc)
        assertTrue(inc!!.crossChecked)
        assertEquals(listOf("android.permission.READ_SMS"), inc.addedPermissions)
    }

    // ---------- LinkSanitizer: 참고 근거로만, 판정 승격 없음 ----------

    private val feedText = """
        https://evil-login.example.com/account?token=abc
    """.trimIndent()

    private val phishing = PhishingSet.fromOpenPhishText(feedText, "2026.12.25", "2026-12-25T00:00:00Z")

    @Test
    fun shortenerAloneStaysUnknownWithReferenceOnly() {
        val l = LinkGuard.parseSingleUrl("https://bit.ly/3xyz")!!
        val v = LinkGuard.evaluate(l, phishing, null)
        assertEquals(LinkVerdictType.UNKNOWN, v.type)
        assertFalse(v.shouldWarn)
        assertEquals("확인 안 됨", v.basis)
        assertTrue(v.reference.contains("정제 주소 https://bit.ly/3xyz"))
        assertTrue(v.reference.contains("단축 URL"))
        assertFalse(v.reason.contains("단축"))
    }

    @Test
    fun ipHostIsCautionInV8_whileApkAndSimilarDomainStayUnknownWithoutModel() {
        // V8.0: parseSingleUrl이 IP 호스트 링크도 뽑는다(피싱 목록의 IP 호스트 누락 버그 수정).
        // 모델 대신 규칙으로 '주의(IP 주소 연결)' — 확인된 위협은 아니다.
        val ipLink = LinkGuard.parseSingleUrl("http://192.168.0.1/login")!!
        assertEquals("192.168.0.1", ipLink.host)
        assertEquals("/login", ipLink.path)
        val ip = LinkGuard.evaluate(ipLink, phishing, null)
        assertEquals(LinkVerdictType.IP_CAUTION, ip.type)
        assertTrue("주의(IP 주소 연결)는 경고 대상", ip.shouldWarn)
        assertFalse("확인된 위협은 아니다", ip.isThreat)
        assertTrue(ip.reason.contains("IP 주소"))
        assertTrue(ip.reference.contains("IP 주소"))

        val apk = LinkGuard.evaluate(LinkGuard.parseSingleUrl("https://example.com/files/app.apk?token=secret")!!, phishing, null)
        assertEquals(LinkVerdictType.UNKNOWN, apk.type)
        assertFalse(apk.shouldWarn)
        assertTrue(apk.reference.contains(".apk"))
        assertFalse(apk.reference.contains("token"))
        assertFalse(apk.reference.contains("secret"))

        val typo = LinkGuard.evaluate(LinkGuard.parseSingleUrl("https://naver-login.example.com/login?id=1")!!, phishing, null)
        assertEquals(LinkVerdictType.UNKNOWN, typo.type)
        assertFalse(typo.shouldWarn)
        assertTrue(typo.reference.contains("naver.com"))
        assertTrue(typo.reference.contains("비슷하게 생긴 도메인"))
        assertFalse(typo.reference.contains("id=1"))
    }

    @Test
    fun referenceStripsQueryUserinfoAndPhoneBeforeDisplay() {
        val l = LinkGuard.parseSingleUrl("https://user:pw@evil.example.com/010-1234-5678/check?token=abc#frag")!!
        val v = LinkGuard.evaluate(l, phishing, null)
        assertTrue(v.reference.contains("정제 주소 https://evil.example.com/"))
        assertFalse(v.reference.contains("010"))
        assertFalse(v.reference.contains("token"))
        assertFalse(v.reference.contains("user"))
        assertFalse(v.reference.contains("frag"))
        // 정제된 호스트·경로만 남아 판정은 그대로 확인 안 됨이다.
        assertEquals(LinkVerdictType.UNKNOWN, v.type)
        assertFalse(v.shouldWarn)
    }

    @Test
    fun aiCautionStillComesOnlyFromAiAndGetsReferenceAppended() {
        val l = LinkGuard.parseSingleUrl("https://look-alike-bank.xyz/login?token=secret")!!
        val v = LinkGuard.evaluate(l, phishing, "은행을 사칭하는 낯선 도메인입니다")
        assertEquals(LinkVerdictType.AI_CAUTION, v.type)
        assertTrue(v.shouldWarn)
        assertTrue(v.reason.startsWith("AI 추정:"))
        assertTrue(v.reasonWithReference.startsWith("AI 추정:"))
        assertTrue(v.reasonWithReference.contains("참고(LinkSanitizer)"))
        assertFalse(v.reasonWithReference.contains("secret"))
    }

    @Test
    fun listedAndWhitelistedVerdictsKeepBasisAndOrder() {
        val listed = LinkGuard.evaluate(LinkGuard.parseSingleUrl("https://evil-login.example.com/account?token=abc")!!, phishing, "AI도 의심")
        assertEquals(LinkVerdictType.LISTED, listed.type)
        assertEquals("도메인 목록 일치", listed.basis)
        assertTrue(listed.shouldWarn)
        assertTrue(listed.reference.contains("정제 주소 https://evil-login.example.com/account"))
        assertFalse(listed.reference.contains("token"))

        val white = LinkGuard.evaluate(LinkGuard.parseSingleUrl("https://www.naver.com/login?x=1")!!, phishing, "AI도 의심")
        assertEquals(LinkVerdictType.WHITELISTED, white.type)
        assertFalse(white.shouldWarn)
        assertTrue(white.reference.contains("정제 주소 https://naver.com/login"))
        assertFalse(white.reference.contains("x=1"))
    }

    @Test
    fun extractLinksIsUnchangedByLinkSanitizer() {
        val body = "안녕하세요. https://bit.ly/3abc 그리고 https://example.com/a?x=1"
        val links = LinkGuard.extractLinks(body)
        assertEquals(2, links.size)
        assertEquals("bit.ly", links[0].host)
        assertEquals("/a", links[1].path)
        assertEquals("https://example.com/a", links[1].aiUrl())
    }
}
