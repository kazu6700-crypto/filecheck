package com.brinworks.filecheck.engine

/**
 * 브린가드 V5 테마 팔레트 선택지.
 * Phone Guardian식 색상 견본에서 출발했고, 다크 네이비는 Avast Mobile Security식
 * 어두운 배경 + 선명한 상태 대비를 따랐습니다.
 * 실제 색상 값은 values/themes.xml의 테마별 속성으로 정의됩니다.
 */
enum class GuardianTheme(
    val key: String,
    val label: String,
    val summary: String,
    val isDark: Boolean,
    val swatchArgb: Long
) {
    MINT(
        key = "mint",
        label = "기본 민트",
        summary = "가디언 키리니의 민트빛 보호 화면입니다.",
        isDark = false,
        swatchArgb = 0xFF0F9B63
    ),
    DARK_NAVY(
        key = "dark_navy",
        label = "다크 네이비",
        summary = "어두운 남색 바탕에 상태 색이 선명하게 보입니다.",
        isDark = true,
        swatchArgb = 0xFF0A1624
    ),
    ORANGE(
        key = "orange",
        label = "오렌지",
        summary = "따뜻한 오렌지빛 활기 있는 화면입니다.",
        isDark = false,
        swatchArgb = 0xFFC85A17
    ),
    SKY_BLUE(
        key = "sky_blue",
        label = "스카이 블루",
        summary = "맑은 하늘빛의 밝은 화면입니다.",
        isDark = false,
        swatchArgb = 0xFF1E7FD6
    );

    companion object {
        val DEFAULT = MINT

        fun fromKey(key: String?): GuardianTheme =
            entries.firstOrNull { it.key == key } ?: DEFAULT
    }
}
