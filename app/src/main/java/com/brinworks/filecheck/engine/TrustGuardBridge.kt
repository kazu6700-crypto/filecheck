package com.brinworks.filecheck.engine

/**
 * 뮤린의 TrustGuard 모듈을 기존 V2 판정에 '참고 근거'로만 연결하는 다리.
 *
 * - 기준은 TrustedSigners에 이미 있는 브린웍스 자사 서명 두 개뿐이다(출근온·브린가드).
 * - 신뢰 목록에 없는 외부 서명 앱(UNKNOWN)은 아무 근거도 붙이지 않는다. 위협·주의로 올리지 않는다.
 * - 기존 판정(flagged, confirmedThreat, category)은 바꾸지 않는다.
 * - 권한 스냅샷 감시는 계속 PermissionWatch가 주 감시자이고, TrustGuard는 교차 확인에만 쓴다.
 */
object TrustGuardBridge {
    const val KIND_TRUST_GUARD = "TRUST_GUARD"
    const val PUBLISHER_BRINWORKS = "브린웍스"

    /** 자사 서명 기준 신뢰 목록. 패키지와 서명 해시가 둘 다 같아야 TRUSTED가 된다. */
    val WHITELIST: List<TrustedPublisher> = listOf(
        TrustedPublisher(PUBLISHER_BRINWORKS, "com.lintrio.chulgeunwang", TrustedSigners.BRINWORKS_CHULGEUNON),
        TrustedPublisher(PUBLISHER_BRINWORKS, "com.brinworks.filecheck", TrustedSigners.BRINWORKS_BRINGUARD)
    )

    /** TrustedSigners의 서명 고정값이 SHA-256 형식이며 TrustGuard 고정 검증을 통과하는지. */
    fun pinnedSignersValid(): Boolean = WHITELIST.all {
        TrustGuard.isValidSha256(it.signerSha256) &&
            TrustGuard.verifyPinnedSigner(it.signerSha256, it.signerSha256)
    }

    /** 자사 서명이 확인된 앱만 게시자(브린웍스)로 넘긴다. 아니면 null(게시자 불명). */
    fun evaluate(packageName: String, signerSha256: String?): TrustResult {
        val publisher = if (TrustedSigners.isOwnBrand(signerSha256)) PUBLISHER_BRINWORKS else null
        return TrustGuard.evaluate(publisher, packageName, signerSha256, WHITELIST)
    }

    /**
     * 앱 검사 참고 근거 한 줄.
     * - TRUSTED: 게시자·패키지·서명 모두 일치 확인(참고)
     * - SIGNER_MISMATCH / PUBLISHER_MISMATCH: 자사 패키지 이름을 쓰지만 서명이 다름(참고 — 주의로 올리지 않음)
     * - UNKNOWN: 신뢰 목록에 없는 일반 앱 — null(아무것도 붙이지 않음)
     */
    fun evidenceFor(r: AppRecord): AppEvidence? {
        val result = evaluate(r.packageName, r.signerSha256)
        return when (result.verdict) {
            TrustVerdict.TRUSTED,
            TrustVerdict.SIGNER_MISMATCH,
            TrustVerdict.PUBLISHER_MISMATCH -> AppEvidence(
                KIND_TRUST_GUARD,
                "TrustGuard 교차 확인: ${result.sentence}(참고)"
            )
            TrustVerdict.UNKNOWN -> null
        }
    }

    /**
     * PermissionWatch가 계산한 권한 증가를 TrustGuard.detectAddedPermissions로 교차 확인한다.
     * PermissionWatch가 주 감시자이며 이 값은 참고 확인에만 쓴다.
     */
    fun crossCheckAdded(
        packageName: String,
        currentPermissions: Set<String>,
        baselinePermissions: Set<String>,
        baselineLastUpdateTime: Long
    ): List<String> = TrustGuard.detectAddedPermissions(
        packageName = packageName,
        currentPermissions = currentPermissions,
        baseline = mapOf(packageName to TrustGuard.BaselineEntry(baselinePermissions, baselineLastUpdateTime))
    ).addedPermissions
}
