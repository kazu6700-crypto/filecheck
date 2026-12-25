package com.brinworks.filecheck.ui

import android.content.Context
import android.graphics.Color
import android.util.TypedValue
import androidx.core.content.ContextCompat
import com.brinworks.filecheck.R

/**
 * 현재 테마(기본 민트 · 다크 네이비 · 오렌지 · 스카이 블루)의 색 묶음.
 * values/themes.xml에 정의한 테마 속성(g_*)을 읽어 코드에서도 같은 색을 씁니다.
 */
data class ThemeColors(
    val navy: Int,
    val navyDark: Int,
    val onNavy: Int,
    val bg: Int,
    val surface: Int,
    val textPrimary: Int,
    val muted: Int,
    val divider: Int,
    val accent: Int,
    val accentDeep: Int,
    val accentSoft: Int,
    val caution: Int,
    val cautionBg: Int,
    val chipBg: Int,
    val dotIdle: Int,
    val danger: Int,
    val dangerSoft: Int,
    val onAccent: Int,
    val onAccentDeep: Int
)

object ThemeColorsProvider {

    fun resolve(context: Context, attr: Int): Int {
        val tv = TypedValue()
        val ok = context.theme.resolveAttribute(attr, tv, true)
        if (!ok) return Color.BLACK
        return if (tv.resourceId != 0) ContextCompat.getColor(context, tv.resourceId) else tv.data
    }

    fun of(context: Context): ThemeColors = ThemeColors(
        navy = resolve(context, R.attr.g_navy),
        navyDark = resolve(context, R.attr.g_navy_dark),
        onNavy = resolve(context, R.attr.g_on_navy),
        bg = resolve(context, R.attr.g_bg),
        surface = resolve(context, R.attr.g_surface),
        textPrimary = resolve(context, R.attr.g_text_primary),
        muted = resolve(context, R.attr.g_muted),
        divider = resolve(context, R.attr.g_divider),
        accent = resolve(context, R.attr.g_accent),
        accentDeep = resolve(context, R.attr.g_accent_deep),
        accentSoft = resolve(context, R.attr.g_accent_soft),
        caution = resolve(context, R.attr.g_caution),
        cautionBg = resolve(context, R.attr.g_caution_bg),
        chipBg = resolve(context, R.attr.g_chip_bg),
        dotIdle = resolve(context, R.attr.g_dot_idle),
        danger = resolve(context, R.attr.g_danger),
        dangerSoft = resolve(context, R.attr.g_danger_soft),
        onAccent = resolve(context, R.attr.g_on_accent),
        onAccentDeep = resolve(context, R.attr.g_on_accent_deep)
    )

    /** 배경색 위에서 읽기 쉬운 글자색(흰색 또는 짙은 남색)을 고릅니다. */
    fun readableOn(background: Int): Int {
        val lum = (0.299 * Color.red(background) + 0.587 * Color.green(background) + 0.114 * Color.blue(background)) / 255.0
        return if (lum > 0.58) 0xFF0B1624.toInt() else Color.WHITE
    }

    fun withAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))
}
