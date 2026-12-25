package com.brinworks.filecheck

import com.brinworks.filecheck.engine.GuardianCharacter
import com.brinworks.filecheck.engine.GuardianHomeState
import com.brinworks.filecheck.engine.GuardianMessages
import com.brinworks.filecheck.engine.ProtectionState
import com.brinworks.filecheck.engine.WifiCipher
import com.brinworks.filecheck.engine.WifiSecurityEvaluator
import com.brinworks.filecheck.engine.WifiSnapshot
import com.brinworks.filecheck.engine.WifiTransport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardianMessagesTest {

    private val protectedWifi = WifiSecurityEvaluator.assess(
        WifiSnapshot(WifiTransport.WIFI, "\"Home_5G\"", WifiCipher.WPA2)
    )
    private val openWifi = WifiSecurityEvaluator.assess(
        WifiSnapshot(WifiTransport.WIFI, "\"Public_WiFi\"", WifiCipher.OPEN)
    )

    @Test fun stateOf_unscanned_isNeedsScan() {
        assertEquals(ProtectionState.NEEDS_SCAN, GuardianMessages.stateOf(false, 0, 0, protectedWifi))
        assertEquals(ProtectionState.NEEDS_SCAN, GuardianMessages.stateOf(false, 2, 1, openWifi))
    }

    @Test fun stateOf_scannedCleanProtected_isProtected() {
        assertEquals(ProtectionState.PROTECTED, GuardianMessages.stateOf(true, 0, 0, protectedWifi))
    }

    @Test fun stateOf_threatsCautionsOrOpenWifi_isCaution() {
        assertEquals(ProtectionState.CAUTION, GuardianMessages.stateOf(true, 1, 0, protectedWifi))
        assertEquals(ProtectionState.CAUTION, GuardianMessages.stateOf(true, 0, 1, protectedWifi))
        assertEquals(ProtectionState.CAUTION, GuardianMessages.stateOf(true, 0, 0, openWifi))
    }

    @Test fun pillTitles_matchPhoneGuardianWording() {
        assertEquals("보호 중입니다", GuardianMessages.pillTitle(ProtectionState.PROTECTED))
        assertEquals("주의가 필요합니다", GuardianMessages.pillTitle(ProtectionState.CAUTION))
        assertEquals("검사가 필요합니다", GuardianMessages.pillTitle(ProtectionState.NEEDS_SCAN))
    }

    @Test fun pillWifiLine_showsRealSsidOrConnectionName() {
        assertEquals("Wi-Fi · Home_5G", GuardianMessages.pillWifiLine(protectedWifi))
        val cell = WifiSecurityEvaluator.assess(WifiSnapshot(WifiTransport.CELLULAR))
        assertEquals("모바일 데이터", GuardianMessages.pillWifiLine(cell))
        val off = WifiSecurityEvaluator.assess(WifiSnapshot(WifiTransport.OFFLINE))
        assertEquals("오프라인", GuardianMessages.pillWifiLine(off))
    }

    @Test fun homeCopy_unscanned_isPoliteAndGuidesSmartScan() {
        val state = GuardianHomeState(GuardianCharacter.MALE_CHANI, false, 0, 0, protectedWifi)
        val copy = GuardianMessages.homeCopy(state, "-")
        assertEquals(ProtectionState.NEEDS_SCAN, copy.state)
        assertTrue(copy.speech.contains("차니"))
        assertTrue(copy.speech.contains("로봇 가디언"))
        assertTrue(copy.speech.contains("스마트 검사 실행"))
        assertTrue(copy.speech.endsWith("됩니다."))
        assertEquals("검사 대기 중", copy.heroBadge)
    }

    @Test fun homeCopy_protected_mentionsCharacterAndLastScan() {
        val chani = GuardianMessages.homeCopy(
            GuardianHomeState(GuardianCharacter.MALE_CHANI, true, 0, 0, protectedWifi),
            "2026-12-25 15:30"
        )
        assertEquals(ProtectionState.PROTECTED, chani.state)
        assertEquals("보호 중입니다", chani.pillTitle)
        assertTrue(chani.speech.contains("차니"))
        assertTrue(chani.speech.contains("2026-12-25 15:30"))
        assertTrue(chani.speech.endsWith("입니다."))
        assertEquals("로봇 가디언 보호 중", chani.heroBadge)

        val rani = GuardianMessages.homeCopy(
            GuardianHomeState(GuardianCharacter.FEMALE_RANI, true, 0, 0, protectedWifi),
            "방금"
        )
        assertTrue(rani.speech.contains("라니"))
        assertFalse(rani.speech.contains("차니"))
    }

    @Test fun homeCopy_cautionsThreatsAndSmsAlert_takePriority() {
        val threats = GuardianMessages.homeCopy(
            GuardianHomeState(GuardianCharacter.MALE_CHANI, true, 2, 1, protectedWifi),
            "방금"
        )
        assertEquals(ProtectionState.CAUTION, threats.state)
        assertTrue(threats.speech.contains("2건"))
        assertTrue(threats.speech.endsWith("습니다."))

        val cautions = GuardianMessages.homeCopy(
            GuardianHomeState(GuardianCharacter.MALE_CHANI, true, 0, 3, protectedWifi),
            "방금"
        )
        assertTrue(cautions.speech.contains("3건"))

        val sms = GuardianMessages.homeCopy(
            GuardianHomeState(GuardianCharacter.MALE_CHANI, true, 0, 0, protectedWifi, smsAlert = true),
            "방금"
        )
        assertTrue(sms.speech.contains("문자 링크"))
        assertTrue(sms.speech.endsWith("됩니다."))
    }

    @Test fun homeCopy_openWifiWithoutScanFindings_isCaution() {
        val copy = GuardianMessages.homeCopy(
            GuardianHomeState(GuardianCharacter.FEMALE_RANI, true, 0, 0, openWifi),
            "방금"
        )
        assertEquals(ProtectionState.CAUTION, copy.state)
        assertEquals("주의가 필요합니다", copy.pillTitle)
        assertTrue(copy.speech.contains("Wi-Fi"))
    }

    @Test fun healingLines_arePoliteHealerTone() {
        assertEquals(GuardianMessages.HEAL_SCANNING, GuardianMessages.healingLine(false))
        assertEquals(GuardianMessages.HEAL_FOUND, GuardianMessages.healingLine(true))
        assertEquals(GuardianMessages.HEAL_FINISHING, GuardianMessages.healingLine(false, finishing = true))
        assertEquals(GuardianMessages.HEAL_CANCELLING, GuardianMessages.healingLine(false, cancelled = true))
        assertTrue(GuardianMessages.HEAL_SCANNING.contains("로봇 가디언"))
        assertTrue(GuardianMessages.HEAL_SCANNING.contains("치료"))
        assertTrue(GuardianMessages.HEAL_SCANNING.endsWith("니다."))
        assertTrue(GuardianMessages.HEAL_FOUND.endsWith("습니다."))
        assertTrue(GuardianMessages.HEAL_CLEAN.endsWith("니다."))
    }
}
