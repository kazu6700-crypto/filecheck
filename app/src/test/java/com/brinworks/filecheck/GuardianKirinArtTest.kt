package com.brinworks.filecheck

import com.brinworks.filecheck.ui.GuardianKirinArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardianKirinArtTest {

    @Test fun eyes_areTwoEyesInsideThePictureOnTheHead() {
        val eyes = GuardianKirinArt.EYES
        assertEquals(2, eyes.size)
        for (eye in eyes) {
            assertTrue("눈은 그림 안에 있어야 합니다", eye.cx - eye.rx > 0f && eye.cx + eye.rx < 1f)
            assertTrue("눈은 그림 안에 있어야 합니다", eye.cy - eye.ry > 0f && eye.cy + eye.ry < 1f)
            assertTrue("눈 크기는 양수여야 합니다", eye.rx > 0f && eye.ry > 0f)
            // 가디언 키리니의 눈은 얼굴(머리) 높이에 있습니다.
            assertTrue("눈은 얼굴 높이에 있어야 합니다", eye.cy in 0.25f..0.38f)
        }
    }

    @Test fun eyes_sitOnTheFaceSideBySide() {
        val left = GuardianKirinArt.EYES[0]
        val right = GuardianKirinArt.EYES[1]
        assertTrue("왼쪽 눈이 오른쪽 눈보다 왼쪽에 있어야 합니다", left.cx < right.cx)
        // 살짝 돌아본 얼굴이라 오른쪽 눈이 조금 아래에 있지만, 높이는 가까워야 합니다.
        assertTrue("두 눈의 높이는 거의 같아야 합니다", kotlin.math.abs(left.cy - right.cy) < 0.04f)
        assertTrue("두 눈은 서로 떨어져 있어야 합니다", right.cx - right.rx > left.cx + left.rx)
    }

    @Test fun leftEye_isWiderFacingTheViewer() {
        val left = GuardianKirinArt.EYES[0]
        val right = GuardianKirinArt.EYES[1]
        // 키리니는 오른쪽을 살짝 바라보는 구도라 화면 왼쪽 눈이 더 크게 보입니다.
        assertTrue("화면 왼쪽 눈이 오른쪽 눈보다 커야 합니다", left.rx > right.rx)
    }

    @Test fun lidColor_isLightFurTone() {
        val c = GuardianKirinArt.LID_COLOR
        val a = (c ushr 24) and 0xFF
        val r = (c ushr 16) and 0xFF
        val g = (c ushr 8) and 0xFF
        val b = c and 0xFF
        assertEquals("눈꺼풀은 불투명해야 합니다", 0xFF, a)
        // 키리니의 눈가 털색(밝은 회보라빛 흰색)과 같은 톤입니다.
        assertTrue("눈꺼풀은 밝은 털색이어야 합니다", r in 220..255 && g in 220..255 && b in 225..255)
        assertTrue("눈꺼풀은 붉은빛이 과하지 않은 밝은 색이어야 합니다", kotlin.math.abs(r - g) <= 12)
        assertTrue("눈꺼풀은 밝아야 합니다", r + g + b >= 640)
    }

    @Test fun sparkleArea_staysInsideThePictureBelowTheEyes() {
        val cx = GuardianKirinArt.SPARKLE_CX
        val cy = GuardianKirinArt.SPARKLE_CY
        val rx = GuardianKirinArt.SPARKLE_RX
        val ry = GuardianKirinArt.SPARKLE_RY
        assertTrue(cx - rx > 0f && cx + rx < 1f)
        assertTrue(cy - ry > 0f && cy + ry < 1f)
        // 반짝이는 얼굴(눈)을 가리지 않도록 가슴의 B 방패·앞발 위에서 떠오릅니다.
        val lowestEyeEdge = GuardianKirinArt.EYES.maxOf { it.cy + it.ry }
        assertTrue("반짝이는 눈보다 아래에서 떠올라야 합니다", cy - ry > lowestEyeEdge)
    }
}
