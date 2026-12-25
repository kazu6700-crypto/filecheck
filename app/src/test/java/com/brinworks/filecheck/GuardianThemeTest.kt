package com.brinworks.filecheck

import com.brinworks.filecheck.engine.GuardianTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** V6: 사람 캐릭터 선택(차니·라니)은 빠지고, 테마 색상 네 가지만 남았습니다. */
class GuardianThemeTest {

    @Test fun theme_default_isMint_andAllFourSelectable() {
        assertEquals(GuardianTheme.MINT, GuardianTheme.DEFAULT)
        assertEquals(GuardianTheme.MINT, GuardianTheme.fromKey(null))
        assertEquals(GuardianTheme.MINT, GuardianTheme.fromKey("없는 테마"))
        assertEquals(4, GuardianTheme.entries.size)
        assertEquals(
            listOf("기본 민트", "다크 네이비", "오렌지", "스카이 블루"),
            GuardianTheme.entries.map { it.label }
        )
    }

    @Test fun theme_onlyDarkNavyIsDark_andKeysRoundTrip() {
        assertFalse(GuardianTheme.MINT.isDark)
        assertTrue(GuardianTheme.DARK_NAVY.isDark)
        assertFalse(GuardianTheme.ORANGE.isDark)
        assertFalse(GuardianTheme.SKY_BLUE.isDark)
        for (t in GuardianTheme.entries) {
            assertEquals(t, GuardianTheme.fromKey(t.key))
            assertNotNull(t.summary)
            assertTrue(t.summary.isNotBlank())
            assertEquals(0xFF000000L, t.swatchArgb and 0xFF000000L)
        }
        assertEquals(GuardianTheme.entries.size, GuardianTheme.entries.map { it.key }.toSet().size)
    }
}
