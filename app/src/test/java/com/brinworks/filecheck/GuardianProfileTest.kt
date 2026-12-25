package com.brinworks.filecheck

import com.brinworks.filecheck.engine.GuardianCharacter
import com.brinworks.filecheck.engine.GuardianProfile
import com.brinworks.filecheck.engine.GuardianTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardianProfileTest {

    @Test fun default_isMaleChani() {
        assertEquals(GuardianCharacter.MALE_CHANI, GuardianCharacter.DEFAULT)
        assertEquals(GuardianCharacter.MALE_CHANI, GuardianCharacter.fromKey(null))
        assertEquals(GuardianCharacter.MALE_CHANI, GuardianCharacter.fromKey("알 수 없는 값"))
    }

    @Test fun fromKey_roundTripsEveryCharacter() {
        for (c in GuardianCharacter.entries) {
            assertEquals(c, GuardianCharacter.fromKey(c.key))
        }
        assertEquals(GuardianCharacter.FEMALE_RANI, GuardianCharacter.fromKey("rani"))
        assertEquals(2, GuardianCharacter.entries.size)
    }

    @Test fun optionLabels_matchMaleFemaleWording() {
        assertEquals("남자 · 차니", GuardianCharacter.MALE_CHANI.optionLabel)
        assertEquals("여자 · 라니", GuardianCharacter.FEMALE_RANI.optionLabel)
        assertEquals("남자", GuardianCharacter.MALE_CHANI.genderLabel)
        assertEquals("여자", GuardianCharacter.FEMALE_RANI.genderLabel)
        assertEquals("차니", GuardianCharacter.MALE_CHANI.displayName)
        assertEquals("라니", GuardianCharacter.FEMALE_RANI.displayName)
    }

    @Test fun artwork_followsCharacter() {
        assertEquals(
            GuardianProfile.Artwork.CHANI_WITH_DOG,
            GuardianProfile.artworkFor(GuardianCharacter.MALE_CHANI)
        )
        assertEquals(
            GuardianProfile.Artwork.RANI_WITH_DOG,
            GuardianProfile.artworkFor(GuardianCharacter.FEMALE_RANI)
        )
    }

    @Test fun companionLine_mentionsNameAndRobotDog() {
        val chani = GuardianProfile.companionLine(GuardianCharacter.MALE_CHANI)
        val rani = GuardianProfile.companionLine(GuardianCharacter.FEMALE_RANI)
        assertTrue(chani.contains("차니"))
        assertTrue(chani.contains("로봇 가디언"))
        assertTrue(rani.contains("라니"))
        assertTrue(rani.contains("로봇 가디언"))
    }

    @Test fun greet_usesPoliteTone() {
        val chani = GuardianProfile.greet(GuardianCharacter.MALE_CHANI)
        val rani = GuardianProfile.greet(GuardianCharacter.FEMALE_RANI)
        assertTrue(chani.endsWith("습니다."))
        assertTrue(rani.endsWith("습니다."))
        assertTrue(chani.contains("차니"))
        assertTrue(rani.contains("라니"))
    }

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
