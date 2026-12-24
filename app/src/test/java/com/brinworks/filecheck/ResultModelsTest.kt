package com.brinworks.filecheck

import com.brinworks.filecheck.engine.ApkInspectInput
import com.brinworks.filecheck.engine.ApkPrecheck
import com.brinworks.filecheck.engine.PermissionIncrease
import com.brinworks.filecheck.engine.ReportExporter
import com.brinworks.filecheck.engine.ResultCategory
import com.brinworks.filecheck.engine.ResultItem
import com.brinworks.filecheck.engine.ResultLine
import com.brinworks.filecheck.engine.ResultSummary
import com.brinworks.filecheck.engine.StepKind
import com.brinworks.filecheck.engine.StepOutcome
import com.brinworks.filecheck.engine.TrustedSigners
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResultModelsTest {

    @Test
    fun headlineNeverSaysDangerWithoutHashMatch() {
        assertEquals("확인된 위협 없음", ResultSummary.headline(0, false))
        assertEquals("확인된 위협 2개", ResultSummary.headline(2, false))
        assertEquals("검사 못 함", ResultSummary.headline(0, true))
        // 해시 일치가 있으면 중단이어도 확인된 위협을 먼저 보여 준다.
        assertEquals("확인된 위협 1개", ResultSummary.headline(1, true))
    }

    @Test
    fun secondaryUsesCautionWordingNotDanger() {
        val s = ResultSummary.secondary(3, StepKind.APP, false)
        assertTrue(s.startsWith("주의 앱 3개"))
        assertFalse(s.contains("위험 앱"))
        val none = ResultSummary.secondary(0, StepKind.APP, false)
        assertTrue(none.contains("해시 목록에 없는 앱은 ‘위험’으로 단정하지 않습니다"))
    }

    @Test
    fun stepSummaryLineAndCategories() {
        val items = listOf(
            ResultItem("1", StepKind.APP, "A", "", "v", threat = false, caution = true, info = true, details = emptyList()),
            ResultItem("2", StepKind.APP, "B", "", "v", threat = false, caution = false, info = true, details = emptyList()),
            ResultItem("3", StepKind.APP, "C", "", "v", threat = false, caution = false, info = false, details = emptyList())
        )
        assertEquals(ResultCategory.CAUTION, items[0].category)
        assertEquals(ResultCategory.INFO, items[1].category)
        assertEquals(ResultCategory.NORMAL, items[2].category)
        val executed = StepOutcome(StepKind.APP, executed = true, items = items)
        assertEquals("어플: 확인된 위협 0 · 주의 1", executed.summaryLine())
        val skipped = StepOutcome(StepKind.APK, executed = false, skippedNote = "검사할 APK 파일이 없어 건너뛰었습니다.")
        assertEquals("APK: 건너뜀", skipped.summaryLine())
    }

    @Test
    fun reportExporterExcludesPathsAndIncludesEvidence() {
        val items = listOf(
            ResultItem(
                id = "file:f-1", kind = StepKind.FILE, title = "photo.jpg", subtitle = "10 KB",
                verdictShort = "참고 · 확장자는 JPEG이지만 실제 내용은 PNG입니다.",
                threat = false, caution = false, info = true,
                details = listOf(ResultLine("근거 목록", "· 확장자는 JPEG이지만 실제 내용은 PNG입니다."))
            ),
            ResultItem(
                id = "app:com.example", kind = StepKind.APP, title = "Example", subtitle = "2026-12-21 설치 · 설치 경로: Google Play 스토어",
                verdictShort = "확인된 주의 신호 없음", threat = false, caution = false, info = false,
                details = listOf(ResultLine("패키지", "com.example"), ResultLine("설치 경로", "Google Play 스토어"))
            )
        )
        val inc = PermissionIncrease(
            packageName = "com.example", label = "Example",
            addedPermissions = listOf("android.permission.CAMERA"), addedLabels = listOf("카메라"),
            sentence = "이 앱은 업데이트하면서 카메라 권한이 늘었습니다.", lastUpdateTime = 1_800_000_000_000L
        )
        val text = ReportExporter.build(
            title = "브린가드 검사 결과",
            generatedAt = "2026-12-21 15:00:00",
            headline = "확인된 위협 없음",
            secondary = "해시 목록에 없는 앱은 ‘위험’으로 단정하지 않습니다.",
            steps = listOf(StepOutcome(StepKind.APP, true, items = items), StepOutcome(StepKind.APK, false, skippedNote = "검사할 APK 파일이 없어 건너뛰었습니다.")),
            items = items,
            increases = listOf(inc),
            notes = listOf("APK 검사: 검사할 APK 파일이 없어 건너뛰었습니다.")
        )
        assertTrue(text.contains("확인된 위협 없음"))
        assertTrue(text.contains("photo.jpg"))
        assertTrue(text.contains("확장자는 JPEG이지만 실제 내용은 PNG입니다."))
        assertTrue(text.contains("권한이 늘어난 앱"))
        assertTrue(text.contains("이 앱은 업데이트하면서 카메라 권한이 늘었습니다."))
        assertTrue(text.contains("APK: 건너뜀"))
        assertFalse(text.contains("/storage/"))
        assertFalse(text.contains("content://"))
    }

    @Test
    fun apkPrecheckJudgesHashUnsignedAndOwnBrand() {
        val threat = ApkPrecheck.evaluate(
            ApkInspectInput(
                fileName = "bad.apk", packageName = "com.evil.app", label = "Bad", versionName = "1.0",
                signerSha256 = "bb".repeat(32), requestedPermissions = listOf("android.permission.CAMERA"),
                apkSha256 = "cc".repeat(32), hashMatch = true, signaturePresent = true, sizeBytes = 1000
            )
        )
        assertTrue(threat.threat)
        assertTrue(threat.verdictShort.startsWith("확인된 위협"))
        assertTrue(threat.details.any { it.text.contains("알려진 악성코드 목록의 해시와 일치합니다.") })

        val unsigned = ApkPrecheck.evaluate(
            ApkInspectInput(
                fileName = "unsigned.apk", packageName = "com.example.unsigned", label = "Unsigned", versionName = "1.0",
                signerSha256 = null, requestedPermissions = emptyList(),
                apkSha256 = "dd".repeat(32), hashMatch = false, signaturePresent = false, sizeBytes = 1000
            )
        )
        assertFalse(unsigned.threat)
        assertTrue(unsigned.caution)
        assertTrue(unsigned.verdictShort.startsWith("주의"))

        val chulgeunon = ApkPrecheck.evaluate(
            ApkInspectInput(
                fileName = "chulgeunon.apk", packageName = "com.lintrio.chulgeunwang", label = "출근온", versionName = "1.0",
                signerSha256 = TrustedSigners.BRINWORKS_CHULGEUNON,
                requestedPermissions = listOf("android.permission.CAMERA", "android.permission.INTERNET"),
                apkSha256 = "ee".repeat(32), hashMatch = false, signaturePresent = true, sizeBytes = 18_000_000
            )
        )
        assertFalse(chulgeunon.threat)
        assertFalse(chulgeunon.caution)
        assertEquals("출근온", chulgeunon.trustedBrand)
        assertTrue(chulgeunon.verdictShort.contains("브린웍스 자사 서명"))

        val clean = ApkPrecheck.evaluate(
            ApkInspectInput(
                fileName = "clean.apk", packageName = "com.google.android.apps.test", label = "Clean", versionName = "1.0",
                signerSha256 = "ff".repeat(32), requestedPermissions = emptyList(),
                apkSha256 = "aa".repeat(32), hashMatch = false, signaturePresent = true, sizeBytes = 1000
            )
        )
        assertFalse(clean.threat)
        assertFalse(clean.caution)
        assertEquals("Google", clean.trustedPublisher)
        assertTrue(clean.verdictShort.contains("확인된 위협 없음"))
    }
}
