package com.brinworks.filecheck.engine

/**
 * 브린웍스(BRINWORKS)가 직접 서명한 자사 앱의 서명 인증서 SHA-256.
 * 서명이 일치하는 앱은 "자사 앱"으로 표시하고 주의 대상에서 제외한다.
 *
 * 값은 실제 배포 APK에서 apksigner로 뽑은 값이다(2026-12-21 확인).
 * - 출근온: https://kazu6700-crypto.github.io/king/chulgeunon.apk (패키지 com.lintrio.chulgeunwang)
 * - 브린가드(옛 백신온): 이 저장소의 debug.keystore로 서명한 앱
 */
object TrustedSigners {
    const val BRINWORKS_CHULGEUNON = "eee6d0fe3ce9f8ae09a1e43445ff43fe07f41e4b690251e366916b7e73649d82"
    const val BRINWORKS_BRINGUARD = "d9eb63cd296572cb160ae47272fe36066748da59feb5fa0cf4e365f2a5a52466"

    private val OWN_BRAND: Map<String, String> = mapOf(
        BRINWORKS_CHULGEUNON to "출근온",
        BRINWORKS_BRINGUARD to "브린가드"
    )

    /** 자사 서명이면 앱 이름을, 아니면 null. */
    fun ownBrandName(signerSha256: String?): String? {
        val s = signerSha256?.trim()?.lowercase() ?: return null
        return OWN_BRAND[s]
    }

    fun isOwnBrand(signerSha256: String?): Boolean = ownBrandName(signerSha256) != null
}
