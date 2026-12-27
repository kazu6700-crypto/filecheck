package com.brinworks.filecheck

import com.brinworks.filecheck.engine.FlaggedItem
import com.brinworks.filecheck.engine.LastScanCodec
import com.brinworks.filecheck.engine.LastScanSummary
import com.brinworks.filecheck.engine.ResultItem
import com.brinworks.filecheck.engine.ResultLine
import com.brinworks.filecheck.engine.ResultSummary
import com.brinworks.filecheck.engine.StepKind
import com.brinworks.filecheck.engine.StepOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** V6.3 ‘로그 보기 → 마지막 검사’ 요약 저장·복원 검증. */
class LastScanTest {

    private fun item(title: String, threat: Boolean = false, caution: Boolean = false, info: Boolean = false): ResultItem =
        ResultItem(
            id = "id:$title",
            kind = StepKind.APP,
            title = title,
            subtitle = "",
            verdictShort = if (threat) "확인된 위협 · 해시 일치" else if (caution) "주의 · 접근성 사용 중" else "확인된 위협 없음",
            threat = threat,
            caution = caution,
            info = info,
            details = listOf(ResultLine("패널", "값"))
        )

    @Test fun summary_keepsCountsStepsAndFlaggedItemsOnly() {
        val items = listOf(
            item("정상 앱"),
            item("수상 앱", caution = true),
            item("악성 앱", threat = true),
            item("참고 앱", info = true)
        )
        val steps = listOf(StepOutcome(StepKind.APP, executed = true, items = items), StepOutcome(StepKind.APK, executed = false, skippedNote = "검사할 APK 파일이 없어 건너뛰었습니다."))
        val s = LastScanSummary.from(1_766_000_000_000L, steps, items, cancelled = false)
        assertEquals(1, s.threats)
        assertEquals(1, s.cautions)
        assertEquals(1, s.info)
        assertEquals(4, s.total)
        assertEquals("확인된 위협 1개", s.headline)
        assertEquals("확인된 위협 1개", ResultSummary.headline(s.threats, s.cancelled))
        assertEquals(2, s.flagged.size)
        assertEquals("악성 앱", s.flagged[0].title) // 확인된 위협이 맨 위
        assertTrue(s.flagged[0].threat)
        assertEquals("수상 앱", s.flagged[1].title)
        assertEquals(2, s.steps.size)
        assertTrue(s.steps[1].contains("APK: 건너뜀"))
        assertTrue(s.countsLine().contains("전체 4개"))
    }

    @Test fun flaggedList_isCappedToMax() {
        val items = (0 until 40).map { item("앱$it", caution = true) }
        val s = LastScanSummary.from(1L, listOf(StepOutcome(StepKind.APP, executed = true, items = items)), items, false)
        assertEquals(LastScanSummary.MAX_FLAGGED, s.flagged.size)
        assertEquals(40, s.cautions)
    }

    @Test fun codec_roundTrip() {
        val s = LastScanSummary(
            atMillis = 1_766_000_000_000L,
            threats = 1,
            cautions = 2,
            info = 3,
            total = 12,
            cancelled = false,
            steps = listOf("어플: 확인된 위협 1 · 주의 2"),
            flagged = listOf(FlaggedItem("악성 앱", "확인된 위협 · 해시 일치", true, false), FlaggedItem("수상 앱", "주의 · 접근성 사용 중", false, true))
        )
        val json = LastScanCodec.encode(s)
        val back = LastScanCodec.decode(json)
        assertEquals(s, back)
        assertNull(LastScanCodec.decode(null))
        assertNull(LastScanCodec.decode("  "))
        assertNull(LastScanCodec.decode("{broken"))
        assertNotNull(LastScanCodec.decode("{}"))
    }

    @Test fun mainActivity_storesAndShowsLastScanInLog() {
        val main = File("src/main/java/com/brinworks/filecheck/MainActivity.kt").readText()
        val layout = File("src/main/res/layout/activity_main.xml").readText()
        assertTrue(main.contains("OnboardingPrefs.setLastResultJson("))
        // V7.0: 예외 적용 후의 결과(outcomes) 기준으로 요약을 저장합니다.
        assertTrue(main.contains("LastScanCodec.encode(LastScanSummary.from(lastScanAt, outcomes, allItems, cancelled))"))
        assertTrue(main.contains("updateLastScanCard()"))
        assertTrue(layout.contains("android:id=\"@+id/tvLastScanBody\""))
        // 말풍선 안내가 실제 동선(‘로그 보기’의 ‘마지막 검사’)과 맞아야 합니다.
        val messages = File("src/main/java/com/brinworks/filecheck/engine/GuardianMessages.kt").readText()
        assertTrue(messages.contains("‘로그 보기’의 ‘마지막 검사’"))
        assertTrue(messages.contains("fun homeMeta(lastScanLabel: String, safeDays: Int)"))
    }
}
