package com.brinworks.filecheck

import com.brinworks.filecheck.ui.GuardianDogArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardianDogArtTest {

    @Test fun eyes_areTwoVisorEyesInsideThePicture() {
        val eyes = GuardianDogArt.EYES
        assertEquals(2, eyes.size)
        for (eye in eyes) {
            assertTrue("눈은 그림 안에 있어야 합니다", eye.cx - eye.rx > 0f && eye.cx + eye.rx < 1f)
            assertTrue("눈은 그림 안에 있어야 합니다", eye.cy - eye.ry > 0f && eye.cy + eye.ry < 1f)
            assertTrue("눈 크기는 양수여야 합니다", eye.rx > 0f && eye.ry > 0f)
            // 바이저는 그림 위쪽(머리)에 있습니다.
            assertTrue("눈은 바이저 높이(위쪽)에 있어야 합니다", eye.cy in 0.20f..0.32f)
        }
    }

    @Test fun eyes_sitOnTheVisorSideBySide() {
        val left = GuardianDogArt.EYES[0]
        val right = GuardianDogArt.EYES[1]
        assertTrue("왼쪽 눈이 오른쪽 눈보다 왼쪽에 있어야 합니다", left.cx < right.cx)
        // 두 눈은 바이저 한가운데를 사이에 두고 마주 봅니다(좌우 대칭에 가까운 높이).
        assertTrue("두 눈의 높이는 거의 같아야 합니다", kotlin.math.abs(left.cy - right.cy) < 0.02f)
        assertTrue("두 눈은 서로 떨어져 있어야 합니다", right.cx - right.rx > left.cx + left.rx)
    }

    @Test fun lidColor_isDarkVisorTone() {
        val c = GuardianDogArt.LID_COLOR
        val a = (c ushr 24) and 0xFF
        val r = (c ushr 16) and 0xFF
        val g = (c ushr 8) and 0xFF
        val b = c and 0xFF
        assertEquals("눈꺼풀은 불투명해야 합니다", 0xFF, a)
        // 시안 B 바이저(어두운 남회색)와 같은 톤입니다.
        assertTrue("눈꺼풀은 어두운 남회색이어야 합니다", r in 30..90 && g in 45..110 && b in 60..125 && b > r)
    }

    @Test fun sparkleArea_staysInsideThePictureBelowTheEyes() {
        val cx = GuardianDogArt.SPARKLE_CX
        val cy = GuardianDogArt.SPARKLE_CY
        val rx = GuardianDogArt.SPARKLE_RX
        val ry = GuardianDogArt.SPARKLE_RY
        assertTrue(cx - rx > 0f && cx + rx < 1f)
        assertTrue(cy - ry > 0f && cy + ry < 1f)
        // 반짝이는 얼굴(눈)을 가리지 않도록 방패·스마트폰 쪽(눈 아래)에서 떠오릅니다.
        val lowestEyeEdge = GuardianDogArt.EYES.maxOf { it.cy + it.ry }
        assertTrue("반짝이는 눈보다 아래에서 떠올라야 합니다", cy - ry > lowestEyeEdge)
    }
}
