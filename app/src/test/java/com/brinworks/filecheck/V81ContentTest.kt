package com.brinworks.filecheck

import com.brinworks.filecheck.engine.GuardianMessages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.security.MessageDigest

/**
 * V8.1 가디언 키리니 정본 루프(loop.webp) 반영 · '치료' → '보호' 문구 3곳 변경 · 버전/문서.
 *
 * 승인 범위(2027-01-01): 대표님 승인("통합+보호 진행") — 로컬 구현·단위 테스트·디버그 APK 빌드·로컬 커밋까지만.
 * push·GitHub Pages 배포·슬랙 보고 없음. 실기기(브린폰) 미검증.
 */
class V81ContentTest {

    private val strings = File("src/main/res/values/strings.xml").readText()
    private val layout = File("src/main/res/layout/activity_main.xml").readText()
    private val messages = File("src/main/java/com/brinworks/filecheck/engine/GuardianMessages.kt").readText()
    private val gradle = File("build.gradle.kts").readText()
    private val html = File("../docs/index.html").readText()
    private val readme = File("../README.md").readText()
    private val loop = File("src/main/assets/guardian3d/idle/loop.webp")
    private val stagingLoop = File("../staging/guardian3d/idle/loop.webp")

    private fun stringValue(name: String): String? {
        val m = Regex("<string name=\"$name\">([^<]*)</string>").find(strings) ?: return null
        return m.groupValues[1]
    }

    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(file.readBytes())
        return digest.joinToString("") { "%02x".format(it) }
    }

    // ---------- ① loop.webp 정본 반영 ----------

    @Test
    fun loopWebp_assetIsStagingCanonical() {
        assertTrue("assets/guardian3d/idle/loop.webp가 있어야 합니다", loop.isFile)
        assertEquals("정본 크기 1,952,644 B", 1_952_644L, loop.length())
        assertEquals(
            "정본 SHA-256",
            "c36ab12a4dda768c0788d22f71d35973d9d9ed9809af51bdb640d81f0942572f",
            sha256(loop)
        )
        // 2026-12-29에 보관한 staging 원본과 바이트가 같아야 합니다.
        assertTrue("staging 정본이 있어야 합니다", stagingLoop.isFile)
        assertEquals("staging 원본과 크기 동일", stagingLoop.length(), loop.length())
        assertTrue("staging 원본과 바이트 동일", stagingLoop.readBytes().contentEquals(loop.readBytes()))
        // Animated WebP(RIFF/WEBP · ANIM/ANMF) 확인
        val b = loop.readBytes()
        assertEquals("RIFF", String(b, 0, 4, Charsets.US_ASCII))
        assertEquals("WEBP", String(b, 8, 4, Charsets.US_ASCII))
        val head = String(b, 0, minOf(b.size, 4096), Charsets.ISO_8859_1)
        assertTrue("애니메이션 WebP여야 합니다(ANIM/ANMF)", head.contains("ANIM") || head.contains("ANMF"))
        // 교체 지점(어른 단계에서만 3D 루프)은 그대로입니다.
        val hero = File("src/main/java/com/brinworks/filecheck/ui/GuardianHeroView.kt").readText()
        assertTrue("어른 단계에서만 3D 루프", hero.contains("if (stage != KiriniStage.ADULT)"))
    }

    // ---------- ② '치료' → '보호' 문구 3곳 ----------

    @Test
    fun protectionWording_threeSentencesUpdated() {
        // ① 홈 원형 검사 버튼 아래 한 줄 (strings.xml dash_heal_note)
        assertEquals(
            "버튼 하나로 어플·APK·문자 링크를 한 번에 살펴보고 보호합니다.",
            stringValue("dash_heal_note")
        )
        // ② 검사 중 문구 (strings.xml heal_scanning · GuardianMessages.HEAL_SCANNING)
        assertEquals(
            "가디언 키리니가 기기를 꼼꼼히 살피고 보호하는 중입니다.",
            stringValue("heal_scanning")
        )
        assertEquals("가디언 키리니가 기기를 꼼꼼히 살피고 보호하는 중입니다.", GuardianMessages.HEAL_SCANNING)
        // ③ 마무리 문구 (GuardianMessages.HEAL_FINISHING)
        assertEquals("기기 보호를 마무리하는 중입니다.", GuardianMessages.HEAL_FINISHING)
        assertEquals(GuardianMessages.HEAL_SCANNING, GuardianMessages.healingLine(false))
        assertEquals(GuardianMessages.HEAL_FINISHING, GuardianMessages.healingLine(false, finishing = true))
    }

    @Test
    fun treatmentWord_removedFromUserFacingCopy() {
        assertEquals("strings.xml의 사용자 문구에 ‘치료’가 남지 않습니다", 0, Regex("치료").findAll(strings).count())
        assertFalse("GuardianMessages.kt에 ‘치료’가 남지 않습니다", messages.contains("치료"))
        // 레이아웃은 문자열 리소스를 참조합니다(하드코딩 없음).
        assertTrue(layout.contains("@string/dash_heal_note"))
        assertTrue(layout.contains("@string/heal_scanning"))
        assertFalse("레이아웃에 ‘치료’ 하드코딩이 없습니다", layout.contains("치료"))
        // 세 문장 모두 입니다/습니다 체 유지
        assertTrue(stringValue("dash_heal_note")!!.endsWith("니다."))
        assertTrue(stringValue("heal_scanning")!!.endsWith("니다."))
        assertTrue(GuardianMessages.HEAL_FINISHING.endsWith("니다."))
    }

    // ---------- 버전 · 문서 ----------

    @Test
    fun versionIs801_andDocsUpdated() {
        assertEquals("8.0.1", stringValue("app_version"))
        assertTrue(gradle.contains("versionCode = 19"))
        assertTrue(gradle.contains("versionName = \"8.0.1\""))
        assertFalse("8.0.0이 versionName에 남으면 안 됩니다", gradle.contains("versionName = \"8.0.0\""))
        assertTrue("설치 페이지 V8.1", html.contains("V8.1"))
        assertTrue("설치 페이지 버전 표기", html.contains("8.0.1 (versionCode 19)"))
        assertTrue("푸터 버전", html.contains("v8.0.1 (versionCode 19)"))
        assertTrue("캐시버스트 ?v=81 배너", html.contains("bringuard_banner.jpg?v=81"))
        assertTrue("캐시버스트 ?v=81 키리니", html.contains("kirin_badge.png?v=81"))
        assertFalse("옛 ?v=80 캐시버스트가 남으면 안 됩니다", html.contains("?v=80"))
        assertTrue("설치 페이지 V8.1 변경 카드", html.contains("V8.1에서 바뀐 점"))
        assertTrue("설치 페이지 V8.0 변경 카드 유지", html.contains("V8.0에서 바뀐 점"))
        assertFalse("테스트 개수 자리표시자가 남으면 안 됩니다", html.contains("TESTCOUNT"))
        assertFalse("README 테스트 개수 자리표시자가 남으면 안 됩니다", readme.contains("TESTCOUNT"))
        assertTrue("README 버전", readme.contains("V8.1 (versionCode 19, versionName 8.0.1)"))
        assertTrue("README V8.1 절", readme.contains("## V8.1에서 바뀐 점"))
        assertTrue("README V8.0 절 유지", readme.contains("## V8.0에서 바뀐 점"))
        assertTrue("README 실기기 확인 절(V8.1)", readme.contains("실기기 확인 필요(V8.1)"))
    }
}
