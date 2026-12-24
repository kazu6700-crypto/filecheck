package com.brinworks.filecheck.engine

/**
 * BRINGUARD 오탐 감소 엔진.
 *
 * 읽기 전용입니다. 삭제·격리·치료 동작은 포함하지 않으며,
 * 결과는 사실 보고 문장(~입니다 체)으로만 제공합니다.
 * Android 의존성이 없는 순수 Kotlin 로직입니다.
 */

/** 신뢰 화이트리스트 항목. 게시자·패키지·서명 해시가 동시에 일치해야 합니다. */
data class TrustedPublisher(
    val publisher: String,
    val packageName: String,
    val signerSha256: String
)

enum class TrustVerdict {
    /** 게시자·패키지·서명 해시가 모두 일치합니다. */
    TRUSTED,

    /** 패키지는 일치하지만 서명 해시가 다릅니다. 사칭 가능성을 보고합니다. */
    SIGNER_MISMATCH,

    /** 패키지는 일치하지만 게시자가 다릅니다. */
    PUBLISHER_MISMATCH,

    /** 화이트리스트에 없는 앱입니다. */
    UNKNOWN
}

data class TrustResult(
    val verdict: TrustVerdict,
    val sentence: String
)

object TrustGuard {

    /**
     * 해시 정규화: 공백·콜론·하이픈 제거 후 소문자 hex로 통일합니다.
     * 예) "AB:CD-12 ..." -> "abcd12..."
     */
    fun normalizeHash(raw: String?): String =
        raw.orEmpty()
            .filter { !it.isWhitespace() && it != ':' && it != '-' }
            .lowercase()

    /** 정규화된 해시가 SHA-256 hex 형식(64자 hex)인지 확인합니다. */
    fun isValidSha256(raw: String?): Boolean {
        val h = normalizeHash(raw)
        return h.length == 64 && h.all { it in '0'..'9' || it in 'a'..'f' }
    }

    /**
     * APK 서명 고정 검증: 실제 서명 해시가 고정값(pinned)과 일치하는지 대조합니다.
     * 어느 한쪽이라도 형식이 올바르지 않으면 일치하지 않은 것으로 봅니다.
     */
    fun verifyPinnedSigner(actualSignerSha256: String?, pinnedSignerSha256: String?): Boolean {
        if (!isValidSha256(actualSignerSha256) || !isValidSha256(pinnedSignerSha256)) return false
        return normalizeHash(actualSignerSha256) == normalizeHash(pinnedSignerSha256)
    }

    /**
     * 신뢰 판정: 게시자·패키지·signerSha256 동시 일치 시에만 TRUSTED입니다.
     * 패키지만 같고 서명이 다르면 사칭 방어를 위해 SIGNER_MISMATCH로 보고합니다.
     */
    fun evaluate(
        publisher: String?,
        packageName: String,
        signerSha256: String?,
        whitelist: List<TrustedPublisher>
    ): TrustResult {
        val byPackage = whitelist.filter { it.packageName == packageName }
        if (byPackage.isEmpty()) {
            return TrustResult(
                TrustVerdict.UNKNOWN,
                "신뢰 목록에 없는 앱입니다."
            )
        }
        val signerOk = byPackage.any { verifyPinnedSigner(signerSha256, it.signerSha256) }
        val publisherOk = byPackage.any {
            publisher != null && it.publisher.equals(publisher.trim(), ignoreCase = true)
        }
        return when {
            signerOk && publisherOk -> TrustResult(
                TrustVerdict.TRUSTED,
                "게시자·패키지·서명이 신뢰 목록과 모두 일치하는 앱입니다."
            )
            signerOk && !publisherOk -> TrustResult(
                TrustVerdict.PUBLISHER_MISMATCH,
                "패키지와 서명은 일치하지만 게시자 표기가 신뢰 목록과 다른 앱입니다."
            )
            !signerOk && publisherOk -> TrustResult(
                TrustVerdict.SIGNER_MISMATCH,
                "이름과 패키지는 같지만 서명이 신뢰 목록과 다른 앱입니다. 다른 출처에서 설치됐을 수 있습니다."
            )
            else -> TrustResult(
                TrustVerdict.SIGNER_MISMATCH,
                "패키지는 같지만 게시자와 서명이 모두 신뢰 목록과 다른 앱입니다."
            )
        }
    }

    // ---- 권한 상승 감지 헬퍼 (기준선 스냅샷 대비) ----

    /** 기준선 항목: 패키지별 권한 집합과 마지막 업데이트 시각. */
    data class BaselineEntry(
        val permissions: Set<String>,
        val lastUpdateTime: Long
    )

    data class PermissionIncreaseResult(
        val packageName: String,
        val addedPermissions: List<String>,
        val sentence: String
    )

    /**
     * 현재 권한 집합을 기준선과 비교해 새로 추가된 권한만 반환합니다.
     * 기준선에 없는 패키지는 신규 설치로 보고 상승으로 치지 않습니다.
     * 권한이 줄었거나 그대로면 빈 목록입니다.
     */
    fun detectAddedPermissions(
        packageName: String,
        currentPermissions: Set<String>,
        baseline: Map<String, BaselineEntry>
    ): PermissionIncreaseResult {
        val base = baseline[packageName]
            ?: return PermissionIncreaseResult(
                packageName, emptyList(),
                "기준선에 없던 앱이라 권한 변화를 비교할 수 없습니다."
            )
        val added = (currentPermissions - base.permissions).sorted()
        val sentence = if (added.isEmpty()) {
            "기준선 대비 새로 추가된 권한이 없는 앱입니다."
        } else {
            "기준선 대비 권한 ${added.size}개가 새로 추가된 앱입니다: ${added.joinToString(", ")}"
        }
        return PermissionIncreaseResult(packageName, added, sentence)
    }

    /** 여러 패키지를 한 번에 비교해 상승이 있는 항목만 반환합니다. */
    fun detectAllIncreases(
        current: Map<String, Set<String>>,
        baseline: Map<String, BaselineEntry>
    ): List<PermissionIncreaseResult> =
        current.entries
            .map { (pkg, perms) -> detectAddedPermissions(pkg, perms, baseline) }
            .filter { it.addedPermissions.isNotEmpty() }
            .sortedBy { it.packageName }
}
