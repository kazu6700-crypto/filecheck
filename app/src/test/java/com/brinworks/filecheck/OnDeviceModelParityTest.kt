package com.brinworks.filecheck

import com.brinworks.filecheck.engine.OnDeviceApkModel
import com.brinworks.filecheck.engine.OnDeviceUrlModel
import com.brinworks.filecheck.platform.OnDeviceModelRepository
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs

/**
 * V8.0 온디바이스 AI 모델 v1 — Python 학습 구현 ↔ Kotlin 이식 일치(parity) 검증.
 *
 * - URL 모델: url_parity_vectors.json 196건
 * - APK 권한 모델: apk_parity_vectors.json 46건
 * - 허용 오차: |Kotlin score − Python expected_score| ≤ 0.0002 (expected_score는 소수 4자리 반올림 값)
 * - 모델 JSON은 app/src/main/assets/ai/ 에 내장된 실제 자산을 그대로 읽는다(별도 사본 없음).
 */
class OnDeviceModelParityTest {

    private val assetDir = File("src/main/assets/ai")

    private fun readAsset(name: String): String = File(assetDir, name).readText(Charsets.UTF_8)

    private fun readResource(name: String): String =
        javaClass.classLoader!!.getResourceAsStream(name)!!.use { it.readBytes().toString(Charsets.UTF_8) }

    @Test
    fun assetsExist_withExpectedSchemaAndSizeUnderBudget() {
        val urlText = readAsset("model_url_v1.json")
        val apkText = readAsset("model_apk_v1.json")
        val urlBytes = urlText.toByteArray(Charsets.UTF_8).size
        val apkBytes = apkText.toByteArray(Charsets.UTF_8).size
        println("[V8 parity] model_url_v1.json = $urlBytes B, model_apk_v1.json = $apkBytes B, total = ${urlBytes + apkBytes} B")
        assertTrue("URL 모델 ≤ 100KB", urlBytes <= OnDeviceModelRepository.MAX_URL_BYTES)
        assertTrue("APK 모델 ≤ 50KB", apkBytes <= OnDeviceModelRepository.MAX_APK_BYTES)
        assertTrue("합계 ≤ 500KB", urlBytes + apkBytes <= 500 * 1024)
        assertEquals(OnDeviceUrlModel.SCHEMA, JSONObject(urlText).getString("schema"))
        assertEquals(OnDeviceUrlModel.FEATURE_VERSION, JSONObject(urlText).getString("feature_version"))
        assertEquals(OnDeviceApkModel.SCHEMA, JSONObject(apkText).getString("schema"))
        assertEquals(OnDeviceApkModel.FEATURE_VERSION, JSONObject(apkText).getString("feature_version"))
        assertNotNull("검증 통과 URL 모델", OnDeviceModelRepository.parseUrlModel(urlText))
        assertNotNull("검증 통과 APK 모델", OnDeviceModelRepository.parseApkModel(apkText))
    }

    @Test
    fun urlModel_matchesAllPythonGoldenVectors() {
        val text = readAsset("model_url_v1.json")
        val model = OnDeviceUrlModel(JSONObject(text))
        val vectors = JSONObject(readResource("ai/url_parity_vectors.json")).getJSONArray("vectors")
        assertEquals("URL parity vector 수", 196, vectors.length())
        var maxDiff = 0.0
        var worst = ""
        var flagChecked = 0
        for (i in 0 until vectors.length()) {
            val v = vectors.getJSONObject(i)
            val host = v.getString("host")
            val path = v.getString("path")
            val expected = v.getDouble("expected_score")
            val expectedFlag = v.getBoolean("expected_flag")
            val r = model.score(host, path)
            val d = abs(r.score - expected)
            if (d > maxDiff) {
                maxDiff = d
                worst = "$host$path (expected=$expected actual=${"%.6f".format(r.score)})"
            }
            assertTrue(
                "URL vector[$i] $host$path score 차이 ${"%.6f".format(d)} > 0.0002",
                d <= 0.0002
            )
            assertEquals("URL vector[$i] $host$path flagged 불일치", expectedFlag, r.flagged)
            if (r.flagged) flagChecked++
        }
        println("[V8 parity] URL 196건 최대 |score-expected| = ${"%.8f".format(maxDiff)} ($worst), flagged=${flagChecked}건")
        assertTrue("flagged 벡터가 있어야 검증 의미가 있습니다", flagChecked > 0)
    }

    @Test
    fun apkModel_matchesAllPythonGoldenVectors() {
        val text = readAsset("model_apk_v1.json")
        val model = OnDeviceApkModel(JSONObject(text))
        val vectors = JSONObject(readResource("ai/apk_parity_vectors.json")).getJSONArray("vectors")
        assertEquals("APK parity vector 수", 46, vectors.length())
        var maxDiff = 0.0
        var worst = ""
        var flagChecked = 0
        for (i in 0 until vectors.length()) {
            val v = vectors.getJSONObject(i)
            val arr: JSONArray = v.getJSONArray("permissions")
            val perms = List(arr.length()) { arr.getString(it) }
            val expected = v.getDouble("expected_score")
            val expectedFlag = v.getBoolean("expected_flag")
            val r = model.score(perms)
            val d = abs(r.score - expected)
            if (d > maxDiff) {
                maxDiff = d
                worst = "${v.optString("name", "#$i")} (expected=$expected actual=${"%.6f".format(r.score)})"
            }
            assertTrue(
                "APK vector[$i] score 차이 ${"%.6f".format(d)} > 0.0002",
                d <= 0.0002
            )
            assertEquals("APK vector[$i] flagged 불일치", expectedFlag, r.flagged)
            if (r.flagged) {
                flagChecked++
                assertTrue("flagged면 근거 Top 3가 있어야 합니다", r.topReasons.isNotEmpty())
            }
        }
        println("[V8 parity] APK 46건 최대 |score-expected| = ${"%.8f".format(maxDiff)} ($worst), flagged=${flagChecked}건")
        assertTrue("flagged 벡터가 있어야 검증 의미가 있습니다", flagChecked > 0)
    }

    @Test
    fun urlModel_examplesAndReasonsAreFriendlyKorean() {
        val model = OnDeviceUrlModel(JSONObject(readAsset("model_url_v1.json")))
        val phishingLike = model.score("kb-secure-login.sbs", "/login")
        assertTrue("피싱 유형 점수 기본 임계값 이상", phishingLike.flagged)
        assertTrue("근거 Top 3", phishingLike.topReasons.size in 1..3)
        assertTrue("근거 문장은 한국어", phishingLike.topReasons.first().text.any { it in '가'..'힣' })

        val ownSite = model.score("brinworks.pages.dev", "/")
        assertTrue("자사 홈페이지는 임계값 미만(non-flagged): ${ownSite.score}", !ownSite.flagged)

        val lottelogistics = model.score("www.lottelogistics.co.kr", "/")
        assertTrue("한국 정상 도메인은 임계값 미만", !lottelogistics.flagged)
    }

    @Test
    fun apkModel_examples() {
        val model = OnDeviceApkModel(JSONObject(readAsset("model_apk_v1.json")))

        // 자사 APK 스모크(설계서 §4.3): 브린가드 권한 프로필 — 기본 임계값 미만
        val bringuardPerms = listOf(
            "android.permission.RECEIVE_BOOT_COMPLETED",
            "android.permission.RECEIVE_SMS",
            "android.permission.READ_SMS",
            "android.permission.INTERNET",
            "android.permission.POST_NOTIFICATIONS"
        )
        val bg = model.score(bringuardPerms)
        assertTrue("브린가드 유사 프로필은 임계값 미만: ${bg.score}", !bg.flagged)

        // 고위험 조합(전화 상태 + 문자 + 오버레이 + 부팅 + 백그라운드 제어)
        val suspicious = listOf(
            "android.permission.READ_SMS", "android.permission.RECEIVE_SMS",
            "android.permission.SYSTEM_ALERT_WINDOW", "android.permission.READ_PHONE_STATE",
            "android.permission.KILL_BACKGROUND_PROCESSES", "android.permission.RECEIVE_BOOT_COMPLETED"
        )
        val s = model.score(suspicious)
        assertTrue("고위험 권한 조합은 기본 임계값 이상: ${s.score}", s.flagged)
        assertTrue("근거 Top 3", s.topReasons.size in 1..3)
    }

    @Test
    fun modelValidation_rejectsBadSchemasOversizeAndBadThresholds() {
        val urlText = readAsset("model_url_v1.json")
        val apkText = readAsset("model_apk_v1.json")
        assertNull("빈 문자열", OnDeviceModelRepository.parseUrlModel(""))
        assertNull("깨진 JSON", OnDeviceModelRepository.parseUrlModel("{not json"))
        assertNull("스키마 불일치", OnDeviceModelRepository.parseUrlModel(urlText.replace(OnDeviceUrlModel.SCHEMA, "other/1")))
        assertNull("특징 버전 불일치", OnDeviceModelRepository.parseUrlModel(urlText.replace(OnDeviceUrlModel.FEATURE_VERSION, "url_v0")))
        val badThreshold = JSONObject(urlText).apply {
            getJSONObject("thresholds").put("default", 0.2)
        }.toString()
        assertNull("임계값 범위 밖", OnDeviceModelRepository.parseUrlModel(badThreshold))
        val huge = urlText + " ".repeat(OnDeviceModelRepository.MAX_URL_BYTES + 1)
        assertNull("크기 상한 초과", OnDeviceModelRepository.parseUrlModel(huge))

        assertNull("APK 스키마 불일치", OnDeviceModelRepository.parseApkModel(apkText.replace(OnDeviceApkModel.SCHEMA, "other/1")))
        assertNull("APK 깨진 JSON", OnDeviceModelRepository.parseApkModel("{"))
    }
}
