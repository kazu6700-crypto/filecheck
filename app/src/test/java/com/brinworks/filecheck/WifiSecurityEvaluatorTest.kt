package com.brinworks.filecheck

import com.brinworks.filecheck.engine.WifiCipher
import com.brinworks.filecheck.engine.WifiSecurityEvaluator
import com.brinworks.filecheck.engine.WifiSecurityLevel
import com.brinworks.filecheck.engine.WifiSnapshot
import com.brinworks.filecheck.engine.WifiTransport
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WifiSecurityEvaluatorTest {

    @Test fun cipherFromSecurityType_mapsAndroidConstants() {
        assertEquals(WifiCipher.OPEN, WifiSecurityEvaluator.cipherFromSecurityType(0))
        assertEquals(WifiCipher.WEP, WifiSecurityEvaluator.cipherFromSecurityType(1))
        assertEquals(WifiCipher.WPA2, WifiSecurityEvaluator.cipherFromSecurityType(2))
        assertEquals(WifiCipher.WPA2, WifiSecurityEvaluator.cipherFromSecurityType(3))
        assertEquals(WifiCipher.WPA3, WifiSecurityEvaluator.cipherFromSecurityType(4))
        assertEquals(WifiCipher.WPA3, WifiSecurityEvaluator.cipherFromSecurityType(6))
        assertEquals(WifiCipher.WPA3, WifiSecurityEvaluator.cipherFromSecurityType(13))
        assertEquals(WifiCipher.UNKNOWN, WifiSecurityEvaluator.cipherFromSecurityType(-1))
        assertEquals(WifiCipher.UNKNOWN, WifiSecurityEvaluator.cipherFromSecurityType(null))
        assertEquals(WifiCipher.UNKNOWN, WifiSecurityEvaluator.cipherFromSecurityType(99))
    }

    @Test fun cipherFromCapabilities_readsScanResultStrings() {
        assertEquals(WifiCipher.WPA3, WifiSecurityEvaluator.cipherFromCapabilities("[WPA3-SAE-CCMP][WPA2-PSK-CCMP][ESS]"))
        assertEquals(WifiCipher.WPA2, WifiSecurityEvaluator.cipherFromCapabilities("[WPA2-PSK-CCMP][ESS]"))
        assertEquals(WifiCipher.WPA, WifiSecurityEvaluator.cipherFromCapabilities("[WPA-PSK-TKIP]"))
        assertEquals(WifiCipher.WEP, WifiSecurityEvaluator.cipherFromCapabilities("[WEP][ESS]"))
        assertEquals(WifiCipher.OPEN, WifiSecurityEvaluator.cipherFromCapabilities("[ESS]"))
        assertEquals(WifiCipher.UNKNOWN, WifiSecurityEvaluator.cipherFromCapabilities(""))
        assertEquals(WifiCipher.UNKNOWN, WifiSecurityEvaluator.cipherFromCapabilities(null))
    }

    @Test fun displaySsid_stripsQuotesAndRejectsHiddenValues() {
        assertEquals("Home_5G", WifiSecurityEvaluator.displaySsid("\"Home_5G\""))
        assertEquals("Our Wi-Fi", WifiSecurityEvaluator.displaySsid("  \"Our Wi-Fi\" "))
        assertNull(WifiSecurityEvaluator.displaySsid("<unknown ssid>"))
        assertNull(WifiSecurityEvaluator.displaySsid("0x"))
        assertNull(WifiSecurityEvaluator.displaySsid("02:00:00:00:00:00"))
        assertNull(WifiSecurityEvaluator.displaySsid(""))
        assertNull(WifiSecurityEvaluator.displaySsid(null))
    }

    @Test fun assess_wpa2Wifi_isProtectedWithRealSsid() {
        val a = WifiSecurityEvaluator.assess(
            WifiSnapshot(WifiTransport.WIFI, "\"Home_5G\"", WifiCipher.WPA2, validated = true)
        )
        assertEquals(WifiSecurityLevel.PROTECTED, a.level)
        assertEquals("WPA2/WPA3 보안", a.headline)
        assertEquals("Home_5G", a.networkName)
        assertTrue(a.isWifi)
        assertFalse(a.needsCaution)
        assertTrue(a.detail.endsWith("니다."))
        assertFalse(a.detail.contains("VPN"))
    }

    @Test fun assess_wpa3AndWpa_areProtected() {
        val wpa3 = WifiSecurityEvaluator.assess(WifiSnapshot(WifiTransport.WIFI, "Cafe", WifiCipher.WPA3))
        assertEquals(WifiSecurityLevel.PROTECTED, wpa3.level)
        assertEquals("WPA3 보안", wpa3.headline)

        val wpa = WifiSecurityEvaluator.assess(WifiSnapshot(WifiTransport.WIFI, "Old", WifiCipher.WPA))
        assertEquals(WifiSecurityLevel.PROTECTED, wpa.level)
        assertEquals("WPA 보안", wpa.headline)
    }

    @Test fun assess_openWifi_isCaution_andNeverClaimsVpn() {
        val a = WifiSecurityEvaluator.assess(
            WifiSnapshot(WifiTransport.WIFI, "\"Public_WiFi\"", WifiCipher.OPEN)
        )
        assertEquals(WifiSecurityLevel.CAUTION, a.level)
        assertEquals("개방형 Wi-Fi 주의", a.headline)
        assertEquals("Public_WiFi", a.networkName)
        assertTrue(a.needsCaution)
        assertTrue(a.detail.contains("공공 Wi-Fi"))
        assertFalse(a.detail.contains("VPN"))
        assertTrue(a.detail.endsWith("니다."))
    }

    @Test fun assess_wepWifi_isCaution() {
        val a = WifiSecurityEvaluator.assess(WifiSnapshot(WifiTransport.WIFI, "Legacy", WifiCipher.WEP))
        assertEquals(WifiSecurityLevel.CAUTION, a.level)
        assertEquals("WEP 보안 주의", a.headline)
        assertTrue(a.needsCaution)
    }

    @Test fun assess_unknownCipher_staysHonest() {
        val a = WifiSecurityEvaluator.assess(WifiSnapshot(WifiTransport.WIFI, "Mystery", WifiCipher.UNKNOWN))
        assertEquals(WifiSecurityLevel.UNKNOWN, a.level)
        assertEquals("연결 확인 불가", a.headline)
        assertFalse(a.needsCaution)
        assertTrue(a.detail.contains("직접 확인"))
    }

    @Test fun assess_hiddenSsid_usesFallbackName() {
        val a = WifiSecurityEvaluator.assess(
            WifiSnapshot(WifiTransport.WIFI, WifiSecurityEvaluator.UNKNOWN_SSID, WifiCipher.WPA2)
        )
        assertEquals("Wi-Fi 연결됨", a.networkName)
        assertEquals(WifiSecurityLevel.PROTECTED, a.level)
    }

    @Test fun assess_cellularAndOffline_areNotWifi() {
        val cell = WifiSecurityEvaluator.assess(WifiSnapshot(WifiTransport.CELLULAR))
        assertEquals(WifiSecurityLevel.UNKNOWN, cell.level)
        assertEquals("모바일 데이터", cell.networkName)
        assertFalse(cell.isWifi)
        assertFalse(cell.needsCaution)

        val off = WifiSecurityEvaluator.assess(WifiSnapshot(WifiTransport.OFFLINE))
        assertEquals(WifiSecurityLevel.UNKNOWN, off.level)
        assertEquals("오프라인", off.networkName)
        assertFalse(off.isWifi)

        val other = WifiSecurityEvaluator.assess(WifiSnapshot(WifiTransport.OTHER))
        assertEquals(WifiSecurityLevel.UNKNOWN, other.level)
        assertFalse(other.isWifi)
    }
}
