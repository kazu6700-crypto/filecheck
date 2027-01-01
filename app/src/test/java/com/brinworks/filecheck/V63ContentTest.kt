package com.brinworks.filecheck

import com.brinworks.filecheck.engine.KiriniStage
import com.brinworks.filecheck.engine.StepKind
import com.brinworks.filecheck.engine.title
import com.brinworks.filecheck.ui.GuardianKirinArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V6.3 화면·문구·에셋 배치 검증.
 * - 용어를 「문자 감시」로 통일했는지
 * - 홈 첫 화면에 원형 검사 버튼이 바로 보이도록 크기·순서를 다듬었는지
 * - 키리니 3단계 그림과 3D 루프(assets/guardian3d/idle/loop.webp)가 실제로 앱 안에 들어갔는지
 * - 로그 화면 뒤로가기·위치 표시, 결과 화면 작은 키리니·건너뛴 단계 바로가기
 */
class V63ContentTest {

    private val strings = File("src/main/res/values/strings.xml").readText()
    private val layout = File("src/main/res/layout/activity_main.xml").readText()
    private val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
    private val docNodpi = File("src/main/res/drawable-nodpi")
    private val assets = File("src/main/assets")

    private fun stringValue(name: String): String? {
        val m = Regex("<string name=\"$name\">([^<]*)</string>").find(strings) ?: return null
        return m.groupValues[1]
    }

    @Test fun terminology_isUnifiedToSmsWatch() {
        assertFalse("strings.xml에 ‘문자 링크 감시’가 남으면 안 됩니다", strings.contains("문자 링크 감시"))
        assertFalse("strings.xml에 ‘문자 검사’가 남으면 안 됩니다", strings.contains("문자 검사"))
        assertEquals("문자 감시", stringValue("watch_sms_title"))
        assertEquals("문자 감시", stringValue("sms_dialog_title"))
        assertEquals("문자 감시", stringValue("sms_watch_dialog_title"))
        assertEquals("문자 감시", stringValue("start_btn_sms_scan"))
        assertEquals("문자 감시", StepKind.LINK.title)
        for (f in File("src/main/java").walkTopDown().filter { it.isFile && it.extension == "kt" }) {
            val t = f.readText()
            assertFalse("소스에 ‘문자 링크 감시’가 남았습니다: ${f.name}", t.contains("문자 링크 감시"))
            assertFalse("소스에 ‘문자 검사’가 남았습니다: ${f.name}", t.contains("문자 검사"))
        }
    }

    @Test fun homeButtonsHaveOneLineDescriptionsInPoliteStyle() {
        val cleanerSub = stringValue("home_btn_cleaner_sub")!!
        assertTrue("정리 설명은 입니다 체", cleanerSub.endsWith("니다."))
        assertTrue("정리를 누르면 폴더를 고른다는 설명", cleanerSub.contains("폴더"))
        val smsDesc = stringValue("home_btn_sms_desc")!!
        assertTrue("문자 감시 설명은 입니다 체", smsDesc.endsWith("니다."))
        assertTrue(smsDesc.contains("문자"))
        assertTrue(stringValue("home_btn_sms_off")!!.endsWith("니다."))
        assertTrue(stringValue("home_btn_sms_on")!!.endsWith("니다."))
        val note = stringValue("dash_heal_note")!!
        assertTrue("원형 버튼 아래 한 줄 설명이 있습니다", note.isNotBlank() && note.endsWith("니다."))
        // 레벨 숫자·등급명 표시 금지: 키리니 방 문구에는 "성장 중"만, 레벨이라는 말이 없어야 합니다.
        val kiriniStrings = strings.lines().filter { it.contains("kirini") || it.contains("성장") }.joinToString("\n")
        assertFalse(kiriniStrings.contains("레벨"))
        assertFalse(kiriniStrings.contains("Lv"))
        assertEquals("성장 중", stringValue("kirini_room_heading"))
    }

    @Test fun firstViewportFitsRoundScanButton() {
        val hero = Regex("android:id=\"@\\+id/heroCard\"[\\s\\S]*?android:layout_height=\"(\\d+)dp\"").find(layout)!!
        assertTrue("히어로는 190dp 이하로 줄여야 합니다: ${hero.groupValues[1]}", hero.groupValues[1].toInt() <= 190)
        val ring = Regex("android:id=\"@\\+id/viewScanRing\"[\\s\\S]*?android:layout_width=\"(\\d+)dp\"").find(layout)!!
        assertTrue("원형 링 크기는 180dp 이하여야 합니다", ring.groupValues[1].toInt() <= 180)
        val btn = Regex("android:id=\"@\\+id/btnDashScan\"[\\s\\S]*?android:layout_width=\"(\\d+)dp\"").find(layout)!!
        assertTrue("원형 버튼은 150dp 이하여야 합니다", btn.groupValues[1].toInt() <= 150)
        // 말풍선은 히어로·원형 버튼보다 아래에 있어야 합니다.
        val iBubble = layout.indexOf("android:id=\"@+id/tvSpeechBubble\"")
        val iHero = layout.indexOf("android:id=\"@+id/heroCard\"")
        val iScan = layout.indexOf("android:id=\"@+id/btnDashScan\"")
        assertTrue("말풍선은 히어로 아래", iBubble > iHero)
        assertTrue("말풍선은 원형 검사 버튼 아래", iBubble > iScan)
        // 합산 높이 추정(상태 알약 60 + 히어로 176 + 원형 176 + 여백 ≈ 430dp)이 6.4인치급 뷰포트(~470dp) 안에 들어옵니다.
        val pill = 60; val margins = 8 + 6 + 6
        assertTrue(pill + hero.groupValues[1].toInt() + ring.groupValues[1].toInt() + margins <= 470)
    }

    @Test fun heroIsClickableAndOpensKiriniRoom() {
        assertTrue(layout.contains("android:id=\"@+id/heroCard\""))
        val heroBlock = layout.substring(layout.indexOf("android:id=\"@+id/heroCard\""), layout.indexOf("android:id=\"@+id/viewScanRing\""))
        assertTrue("히어로 카드 클릭 가능", heroBlock.contains("android:clickable=\"true\""))
        assertTrue(main.contains("heroCard.setOnClickListener { onKiriniTapped() }"))
        assertTrue(main.contains("fun showKiriniRoom()"))
        assertTrue(main.contains("fun onKiriniTapped()"))
        // 탭 반응: 바운스 + 안심 한 줄
        assertTrue(main.contains("ivHero.playDone(GuardianAnimState.IDLE)"))
        assertTrue(main.contains("KiriniGrowth.reassureLine("))
        // 홈 표시: 성장 중 · 먹이 개수 · 숫자 없는 성장 막대
        assertTrue(layout.contains("android:id=\"@+id/tvKiriniLine\""))
        assertTrue(layout.contains("android:id=\"@+id/progressKirini\""))
        assertTrue(main.contains("KiriniGrowth.homeLine(st)"))
        assertTrue(main.contains("KiriniGrowth.progressFraction(st)"))
        // 결과 화면에서 먹이 문구
        assertTrue(layout.contains("android:id=\"@+id/tvFoodGrant\""))
        assertTrue(main.contains("applyFoodReward(list, totalThreats, cancelled)"))
    }

    @Test fun kiriniStageArtworks_areTransparent1024Pngs() {
        for (name in listOf("guardian_kirin_baby.png", "guardian_kirin_youth.png", "guardian_kirin_badge.png")) {
            val f = File(docNodpi, name)
            assertTrue("단계 그림이 있어야 합니다: $name", f.isFile)
            val b = f.readBytes()
            val sig = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
            for (i in sig.indices) assertEquals("PNG 서명: $name", sig[i], b[i])
            val w = ((b[16].toInt() and 0xFF) shl 24) or ((b[17].toInt() and 0xFF) shl 16) or ((b[18].toInt() and 0xFF) shl 8) or (b[19].toInt() and 0xFF)
            val h = ((b[20].toInt() and 0xFF) shl 24) or ((b[21].toInt() and 0xFF) shl 16) or ((b[22].toInt() and 0xFF) shl 8) or (b[23].toInt() and 0xFF)
            val colorType = b[25].toInt() and 0xFF
            assertEquals("$name 크기", 1024, w)
            assertEquals("$name 크기", 1024, h)
            assertEquals("$name RGBA(컬러타입 6) 투명 PNG", 6, colorType)
            assertTrue("$name 용량이 너무 작습니다", b.size > 500_000)
        }
        assertTrue(GuardianKirinArt.resFor(KiriniStage.BABY) > 0)
        assertTrue(GuardianKirinArt.resFor(KiriniStage.YOUTH) > 0)
        assertTrue(GuardianKirinArt.resFor(KiriniStage.ADULT) > 0)
        assertFalse("베이비 단계에서 어른 눈 좌표로 깜빡이지 않습니다", GuardianKirinArt.hasBlink(KiriniStage.BABY))
        assertTrue(GuardianKirinArt.hasBlink(KiriniStage.ADULT))
        assertNotEquals(GuardianKirinArt.resFor(KiriniStage.BABY), GuardianKirinArt.resFor(KiriniStage.YOUTH))
    }

    @Test fun threeDeeLoopAsset_isBundledInAppAssets() {
        val loop = File(assets, "guardian3d/idle/loop.webp")
        assertTrue("3D 루프가 assets/guardian3d/idle/loop.webp에 있어야 합니다", loop.isFile)
        assertEquals(1_952_644L, loop.length())
        val b = loop.readBytes()
        assertEquals("RIFF", String(b, 0, 4, Charsets.US_ASCII))
        assertEquals("WEBP", String(b, 8, 4, Charsets.US_ASCII))
        val text = String(b, 0, minOf(b.size, 4096), Charsets.ISO_8859_1)
        assertTrue("애니메이션 WebP(ANIM/ANMF 청크)여야 합니다", text.contains("ANIM") || text.contains("ANMF"))
        val hero = File("src/main/java/com/brinworks/filecheck/ui/GuardianHeroView.kt").readText()
        assertTrue("어른 단계에서만 3D 루프를 씁니다", hero.contains("if (stage != KiriniStage.ADULT)"))
        assertTrue(hero.contains("GuardianKirinArt.resFor(stage)"))
    }

    @Test fun logScreenHasBackButtonLocationAndLastScan() {
        assertTrue(layout.contains("android:id=\"@+id/btnLogBack\""))
        assertTrue(layout.contains("android:id=\"@+id/tvLogLocation\""))
        assertTrue(layout.contains("android:id=\"@+id/tvLastScanBody\""))
        assertTrue(layout.contains("@string/last_scan_title"))
        assertTrue(main.contains("btnLogBack.setOnClickListener"))
        assertTrue(strings.contains("name=\"log_back_home\">← 홈<"))
        assertTrue(strings.contains("name=\"log_location\">홈 ›"))
    }

    @Test fun resultScreenHasSmallKiriniAndSkippedActions() {
        assertTrue(layout.contains("android:id=\"@+id/ivResultKirini\""))
        assertTrue(layout.contains("android:id=\"@+id/skippedBox\""))
        assertTrue(main.contains("skipped_apk_action"))
        assertTrue(main.contains("skipped_sms_action"))
        assertTrue(main.contains("fun buildSkippedActions("))
        assertTrue(main.contains("fun askReadSmsFromResult()"))
        assertTrue(main.contains("ivResultKirini.setImageResource(GuardianKirinArt.resFor("))
        // 건너뛴 APK는 결과에서 바로 APK 고르기로 이어집니다.
        assertTrue(main.contains("currentScreen == Screen.LOG || currentScreen == Screen.FILES || currentScreen == Screen.RESULT"))
    }

    @Test fun cleanerAndSmsEntryExplainBeforeSystemScreens() {
        assertTrue(main.contains("fun showCleanerPickIntro("))
        assertTrue(main.contains("btnCleanerShortcut.setOnClickListener { showCleanerPickIntro(viewCleaner = true) }"))
        assertTrue(layout.contains("android:id=\"@+id/btnCleanerPick\""))
        assertTrue(main.contains("title = R.string.cleaner_pick_intro_title") || main.contains("setTitle(R.string.cleaner_pick_intro_title)"))
        assertTrue(main.contains("setTitle(R.string.sms_need_access_title)"))
        assertTrue(main.contains("setMessage(R.string.sms_need_access_msg)"))
        assertTrue(main.contains("pendingSmsSettings = true"))
        // 돌아오면 상태 자동 갱신
        assertTrue(main.contains("if (isNotificationListenerEnabled()) {\n                WatchPrefs.setSmsWatchEnabled(this, true)"))
    }

    @Test fun protectionWordingIsAppliedInV81() {
        // V8.1: 대표님 승인("통합+보호 진행")으로 치료 → 보호로 바꿨습니다.
        assertTrue(strings.contains("보호합니다"))
        assertTrue(strings.contains("heal_scanning\">가디언 키리니가 기기를 꼼꼼히 살피고 보호하는 중입니다."))
        val messages = File("src/main/java/com/brinworks/filecheck/engine/GuardianMessages.kt").readText()
        assertTrue(messages.contains("기기 보호를 마무리하는 중입니다."))
        assertFalse("strings.xml에 ‘치료’가 남으면 안 됩니다", strings.contains("치료"))
        assertFalse("GuardianMessages.kt에 ‘치료’가 남으면 안 됩니다", messages.contains("치료"))
    }

    @Test fun strings_allUserFacingPoliteEndings() {
        // 새로 추가한 V6.3 문구 중 입니다/습니다 체가 아닌 것이 없도록 합니다.
        val names = listOf(
            "home_watch_note", "watch_periodic_desc", "bg_limit_note",
            "onboarding_intro", "onboarding_skip_toast", "cleaner_pick_intro_msg", "sms_need_access_msg",
            "last_scan_empty", "last_scan_note", "kirini_room_hint", "kirini_room_golden_note",
            "watch_periodic_no_notif", "skipped_sms_granted_rerun", "watch_sms_enabled_toast"
        )
        for (n in names) {
            val v = stringValue(n)
            assertTrue("문구가 있어야 합니다: $n", v != null)
            assertTrue("입니다/습니다 체가 아닙니다: $n → $v", v!!.endsWith("니다.") || v.endsWith("습니다."))
        }
    }
}
