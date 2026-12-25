package com.brinworks.filecheck.platform

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import com.brinworks.filecheck.engine.WifiCipher
import com.brinworks.filecheck.engine.WifiSecurityEvaluator
import com.brinworks.filecheck.engine.WifiSnapshot
import com.brinworks.filecheck.engine.WifiTransport

/**
 * 기기 안에서 현재 연결 정보를 읽습니다.
 * ACCESS_WIFI_STATE · ACCESS_NETWORK_STATE(일반 권한)만 씁니다.
 * 위치 권한을 새로 요청하지 않으며, SSID·보안 방식을 읽지 못하면 그대로 UNKNOWN으로 둡니다.
 */
object WifiSecuritySource {

    @Suppress("DEPRECATION")
    fun snapshot(context: Context): WifiSnapshot {
        try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return WifiSnapshot(WifiTransport.OFFLINE)
            val network = cm.activeNetwork ?: return WifiSnapshot(WifiTransport.OFFLINE)
            val cap = cm.getNetworkCapabilities(network)
                ?: return WifiSnapshot(WifiTransport.OFFLINE)
            val validated = cap.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

            if (cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                val info = wm?.connectionInfo
                val rawSsid = info?.ssid
                var cipher = WifiCipher.UNKNOWN
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && info != null) {
                    cipher = WifiSecurityEvaluator.cipherFromSecurityType(info.currentSecurityType)
                }
                if (cipher == WifiCipher.UNKNOWN && wm != null) {
                    // 위치 권한이 이미 허용된 기기에서만 스캔 결과의 보안 문자열로 보완합니다.
                    try {
                        val name = WifiSecurityEvaluator.displaySsid(rawSsid)
                        if (name != null) {
                            val match = wm.scanResults?.firstOrNull {
                                WifiSecurityEvaluator.displaySsid(it.SSID) == name
                            }
                            if (match != null) {
                                cipher = WifiSecurityEvaluator.cipherFromCapabilities(match.capabilities)
                            }
                        }
                    } catch (_: SecurityException) {
                    } catch (_: Exception) {
                    }
                }
                return WifiSnapshot(WifiTransport.WIFI, rawSsid, cipher, validated)
            }
            if (cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                return WifiSnapshot(WifiTransport.CELLULAR, null, WifiCipher.UNKNOWN, validated)
            }
            return WifiSnapshot(WifiTransport.OTHER, null, WifiCipher.UNKNOWN, validated)
        } catch (_: Exception) {
            return WifiSnapshot(WifiTransport.OFFLINE)
        }
    }
}
