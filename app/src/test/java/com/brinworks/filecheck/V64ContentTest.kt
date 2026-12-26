package com.brinworks.filecheck

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * V6.4 실기기 결함 수정(브린폰 QA) 검증.
 *
 * - P1-1 설정 강제 종료(포맷 문자열) → `FormatStringAuditTest`와 `link_phishing_version` %2$s 확인
 * - P1-2 결과 목록 0높이 · 하단 버튼 가림 → 헤더+목록이 함께 스크롤(NestedScrollView), 버튼 줄은 스크롤 밖 고정
 * - P2-2 결과 화면 작은 키리니 탭 무반응 → 클릭 리스너 + 반짝 반응 뒤 키리니 방
 * - P2-4 ‘Wi-Fi · Wi-Fi 연결됨’ 중복 → `GuardianMessagesTest`
 * - P2-5 ‘문자 감시’ 대화상자 중립 버튼 라벨 중복 → “문자 감시 화면 보기”
 * - P3-1 온보딩 허용 뒤 버튼 문구 → `GuardianOnboardingTest`
 * - P3-2 클리너 탭 폴더 고르기 버튼도 홈 ‘정리’ 카드처럼 설명 대화상자를 거침
 * - ‘치료’→‘보호’ 3곳은 대표님 확인 대기라 이번에도 그대로 둡니다
 */
class V64ContentTest {

    private val strings = File("src/main/res/values/strings.xml").readText()
    private val layout = File("src/main/res/layout/activity_main.xml").readText()
    private val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
    private val messages = File("src/main/java/com/brinworks/filecheck/engine/GuardianMessages.kt").readText()
    private val gradle = File("build.gradle.kts").readText()

    private fun stringValue(name: String): String? {
        val m = Regex("<string name=\"$name\">([^<]*)</string>").find(strings) ?: return null
        return m.groupValues[1]
    }

    private fun sectionResultBlock(): String {
        val start = layout.indexOf("android:id=\"@+id/sectionResult\"")
        val end = layout.indexOf("android:id=\"@+id/bottomNav\"")
        assertTrue("sectionResult 블록을 찾지 못했습니다", start > 0 && end > start)
        val open = layout.lastIndexOf("<LinearLayout", start)
        return layout.substring(open, end)
    }

    @Test fun resultScreen_scrollsHeaderAndListTogether_withFixedActionBar() {
        val block = sectionResultBlock()
        // 1) 헤더·요약·필터·목록은 NestedScrollView 안에 있어 화면이 모자라면 함께 스크롤됩니다.
        val iScroll = block.indexOf("<androidx.core.widget.NestedScrollView")
        val iScrollId = block.indexOf("android:id=\"@+id/resultScroll\"")
        val iHeader = block.indexOf("android:id=\"@+id/resultHeader\"")
        val iList = block.indexOf("android:id=\"@+id/rvResults\"")
        val iScrollEnd = block.indexOf("</androidx.core.widget.NestedScrollView>")
        val iBar = block.indexOf("android:id=\"@+id/resultActionBar\"")
        val iBtnExport = block.indexOf("android:id=\"@+id/btnExport\"")
        assertTrue("resultScroll NestedScrollView가 있어야 합니다", iScroll >= 0 && iScrollId > iScroll)
        assertTrue("헤더는 스크롤 영역 안", iHeader > iScrollId)
        assertTrue("목록은 스크롤 영역 안", iList > iHeader)
        assertTrue("목록은 스크롤 영역이 끝나기 전에 있어야 합니다", iList < iScrollEnd && iScrollEnd > 0)
        assertTrue("하단 버튼 줄은 스크롤 영역 밖(아래)에 고정", iBar > iScrollEnd && iBtnExport > iBar)

        // 2) 스크롤 영역(NestedScrollView)은 남은 높이를 weight 로 차지하고, 버튼 줄은 wrap_content 여야 합니다.
        val scrollBlock = block.substring(iScroll, iScrollEnd)
        assertTrue("resultScroll은 layout_height=0dp + layout_weight=1", scrollBlock.contains("android:layout_height=\"0dp\"") && scrollBlock.contains("android:layout_weight=\"1\""))
        val barBlock = block.substring(iBar, iBtnExport)
        assertFalse("버튼 줄은 weight 로 찌그러지지 않습니다", barBlock.contains("android:layout_weight="))

        // 3) RecyclerView 는 wrap_content + nestedScrollingEnabled=false 로 스크롤 뷰 안에서 모든 항목을 펼칩니다(0높이 금지).
        val rvStart = block.indexOf("android:id=\"@+id/rvResults\"")
        val rvBlock = block.substring(block.lastIndexOf("<androidx.recyclerview.widget.RecyclerView", rvStart), block.indexOf("/>", rvStart))
        assertTrue("rvResults는 wrap_content", rvBlock.contains("android:layout_height=\"wrap_content\""))
        assertTrue("rvResults는 스크롤 뷰 안에서 자체 스크롤을 끕니다", rvBlock.contains("android:nestedScrollingEnabled=\"false\""))
        assertFalse("rvResults가 0dp/weight 로 접히면 안 됩니다", rvBlock.contains("android:layout_height=\"0dp\""))
        assertTrue("빈 목록 안내를 위한 최소 높이", Regex("android:minHeight=\"\\d+dp\"").containsMatchIn(block))
        assertTrue("목록이 비었을 때 안내 문구", block.contains("android:id=\"@+id/tvResultEmpty\""))
    }

    @Test fun resultScreen_resetsScrollToTopAndBindsScrollView() {
        assertTrue(main.contains("resultScroll = findViewById(R.id.resultScroll)"))
        assertTrue(main.contains("private lateinit var resultScroll: NestedScrollView"))
        assertTrue(main.contains("import androidx.core.widget.NestedScrollView"))
        assertTrue(main.contains("resultScroll.scrollTo(0, 0)"))
        // renderResult 안에서 결과를 새로 그릴 때 맨 위로 되돌립니다.
        val renderStart = main.indexOf("private fun renderResult(")
        val renderEnd = main.indexOf("private fun stepItems(")
        assertTrue(renderStart > 0 && renderEnd > renderStart)
        val renderBlock = main.substring(renderStart, renderEnd)
        assertTrue("renderResult에서 resultScroll를 맨 위로", renderBlock.contains("resultScroll.scrollTo(0, 0)"))
        assertTrue(renderBlock.contains("rvResults.scrollToPosition(0)"))
    }

    @Test fun smallKiriniOnResultScreen_opensKiriniRoomWithReaction() {
        val i = layout.indexOf("android:id=\"@+id/ivResultKirini\"")
        val block = layout.substring(layout.lastIndexOf("<ImageView", i), layout.indexOf("/>", i))
        assertTrue("작은 키리니는 눌러야 하므로 clickable", block.contains("android:clickable=\"true\""))
        assertTrue("터치 피드백 배경", block.contains("selectableItemBackgroundBorderless"))
        assertTrue(main.contains("ivResultKirini.setOnClickListener { onResultKiriniTapped() }"))
        assertTrue(main.contains("private fun onResultKiriniTapped()"))
        val fnStart = main.indexOf("private fun onResultKiriniTapped()")
        val fnEnd = main.indexOf("/** 키리니 방:", fnStart)
        assertTrue(fnStart > 0 && fnEnd > fnStart)
        val fn = main.substring(fnStart, fnEnd)
        assertTrue("반응 애니메이션", fn.contains("Anim.popIn(ivResultKirini)"))
        assertTrue("키리니 방 연결", fn.contains("showKiriniRoom()"))
        // 먹이를 준 뒤 결과 화면의 작은 키리니 그림도 현재 단계로 갱신됩니다.
        val homeStart = main.indexOf("private fun updateKiriniHome()")
        val homeBlock = main.substring(homeStart, homeStart + 900)
        assertTrue("updateKiriniHome에서 결과 키리니 그림 갱신", homeBlock.contains("ivResultKirini.setImageResource(GuardianKirinArt.resFor(st.stage))"))
    }

    @Test fun smsWatchDialog_neutralButtonLabelDiffersFromTitle() {
        assertEquals("문자 감시", stringValue("sms_watch_dialog_title"))
        assertEquals("문자 감시 화면 보기", stringValue("sms_watch_dialog_scan"))
        assertFalse(
            "중립 버튼 라벨이 제목과 같으면 무엇을 하는 버튼인지 알 수 없습니다",
            stringValue("sms_watch_dialog_scan") == stringValue("sms_watch_dialog_title")
        )
        assertTrue(main.contains(".setNeutralButton(R.string.sms_watch_dialog_scan)"))
    }

    @Test fun cleanerTabPickButton_usesSameIntroDialogAsHomeCard() {
        val i = main.indexOf("btnCleanerPick.setOnClickListener {")
        assertTrue(i > 0)
        val block = main.substring(i, main.indexOf("btnCleanerDelete.setOnClickListener", i))
        assertTrue("클리너 탭 버튼도 설명 대화상자를 먼저 보여 줍니다", block.contains("showCleanerPickIntro(viewCleaner = false)"))
        assertFalse("클리너 탭 버튼이 SAF 선택기를 바로 열면 안 됩니다", block.contains("launchCleanerTreePicker()"))
        assertTrue(main.contains("btnCleanerShortcut.setOnClickListener { showCleanerPickIntro(viewCleaner = true) }"))
    }

    @Test fun treatmentWording_stillUntouchedPendingDecision() {
        // 대표님 확정 전이라 V6.4에서도 임의로 바꾸지 않았습니다(대표님 확인 대기).
        assertTrue(strings.contains("name=\"dash_heal_note\">버튼 하나로 어플·APK·문자 링크를 한 번에 살펴보고 치료합니다.<"))
        assertTrue(strings.contains("name=\"heal_scanning\">가디언 키리니가 기기를 꼼꼼히 살피고 치료하는 중입니다.<"))
        assertTrue(messages.contains("const val HEAL_FINISHING = \"기기 치료를 마무리하는 중입니다.\""))
        assertEquals("문자열 리소스의 ‘치료’ 문구는 dash_heal_note · heal_scanning 두 곳 그대로", 2, Regex("치료").findAll(strings).count())
    }

    @Test fun versionIs64() {
        assertEquals("6.4.0", stringValue("app_version"))
        assertTrue(gradle.contains("versionCode = 11"))
        assertTrue(gradle.contains("versionName = \"6.4.0\""))
    }
}
