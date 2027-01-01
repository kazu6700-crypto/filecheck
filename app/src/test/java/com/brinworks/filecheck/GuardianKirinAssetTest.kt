package com.brinworks.filecheck

import com.brinworks.filecheck.engine.GuardianMessages
import com.brinworks.filecheck.engine.ProtectionState
import com.brinworks.filecheck.ui.GuardianKirinArt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.Inflater

/**
 * V6.2 가디언 키리니 에셋(배경 투명 PNG)과 앱 문구 검증입니다.
 * 기존 로봇 강아지·램프의 요정 문구가 남아 있지 않고, 눈 깜빡임·반짝이 좌표가
 * 실제 그림 위에 올라가는지 파일을 읽어 확인합니다.
 *
 * Android JVM 단위 테스트에는 javax.imageio가 없어서 PNG를 직접 풀어(8비트 RGBA) 픽셀을 읽습니다.
 */
class GuardianKirinAssetTest {

    private val png = File("src/main/res/drawable-nodpi/guardian_kirin_badge.png")
    private val stringsXml = File("src/main/res/values/strings.xml")

    private val oldMascotWords = listOf("강아지", "로봇 강아지", "로봇 가디언", "로봇 개", "램프의 요정")

    /** 8비트 RGBA 비압축(interlace 0) PNG를 읽어 ARGB 픽셀 배열로 돌려줍니다. */
    private class Png(val width: Int, val height: Int, private val argb: IntArray) {
        fun pixel(x: Int, y: Int): Int = argb[y * width + x]
        fun alpha(x: Int, y: Int): Int = (pixel(x, y) ushr 24) and 0xFF
        fun red(x: Int, y: Int): Int = (pixel(x, y) ushr 16) and 0xFF
        fun green(x: Int, y: Int): Int = (pixel(x, y) ushr 8) and 0xFF
        fun blue(x: Int, y: Int): Int = pixel(x, y) and 0xFF

        companion object {
            fun read(f: File): Png {
                val b = f.readBytes()
                val sig = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
                for (i in sig.indices) assertEquals("PNG 서명이어야 합니다", sig[i], b[i])
                var pos = 8
                var w = 0
                var h = 0
                var bitDepth = 0
                var colorType = -1
                var interlace = -1
                val idat = ByteArrayOutputStream()
                while (pos < b.size) {
                    val len = ((b[pos].toInt() and 0xFF) shl 24) or ((b[pos + 1].toInt() and 0xFF) shl 16) or
                        ((b[pos + 2].toInt() and 0xFF) shl 8) or (b[pos + 3].toInt() and 0xFF)
                    val type = String(b, pos + 4, 4, Charsets.US_ASCII)
                    val data = pos + 8
                    if (type == "IHDR") {
                        w = beInt(b, data)
                        h = beInt(b, data + 4)
                        bitDepth = b[data + 8].toInt() and 0xFF
                        colorType = b[data + 9].toInt() and 0xFF
                        interlace = b[data + 12].toInt() and 0xFF
                    } else if (type == "IDAT") {
                        idat.write(b, data, len)
                    } else if (type == "IEND") {
                        break
                    }
                    pos = data + len + 4
                }
                assertEquals("8비트 PNG여야 합니다", 8, bitDepth)
                assertEquals("RGBA(컬러타입 6) PNG여야 합니다", 6, colorType)
                assertEquals("인터레이스 없는 PNG여야 합니다", 0, interlace)

                val raw = inflate(idat.toByteArray())
                val stride = w * 4
                val out = ByteArray(h * stride)
                var rp = 0
                for (y in 0 until h) {
                    val filter = raw[rp++].toInt() and 0xFF
                    for (x in 0 until stride) {
                        val cur = raw[rp++].toInt() and 0xFF
                        val a = if (x >= 4) out[y * stride + x - 4].toInt() and 0xFF else 0
                        val up = if (y > 0) out[(y - 1) * stride + x].toInt() and 0xFF else 0
                        val c = if (x >= 4 && y > 0) out[(y - 1) * stride + x - 4].toInt() and 0xFF else 0
                        val v = when (filter) {
                            0 -> cur
                            1 -> cur + a
                            2 -> cur + up
                            3 -> cur + ((a + up) ushr 1)
                            4 -> cur + paeth(a, up, c)
                            else -> throw IllegalStateException("알 수 없는 PNG 필터: $filter")
                        }
                        out[y * stride + x] = (v and 0xFF).toByte()
                    }
                }
                val argb = IntArray(w * h)
                for (i in 0 until w * h) {
                    val r = out[i * 4].toInt() and 0xFF
                    val g = out[i * 4 + 1].toInt() and 0xFF
                    val bl = out[i * 4 + 2].toInt() and 0xFF
                    val al = out[i * 4 + 3].toInt() and 0xFF
                    argb[i] = (al shl 24) or (r shl 16) or (g shl 8) or bl
                }
                return Png(w, h, argb)
            }

            private fun beInt(b: ByteArray, p: Int): Int =
                ((b[p].toInt() and 0xFF) shl 24) or ((b[p + 1].toInt() and 0xFF) shl 16) or
                    ((b[p + 2].toInt() and 0xFF) shl 8) or (b[p + 3].toInt() and 0xFF)

            private fun paeth(a: Int, b: Int, c: Int): Int {
                val p = a + b - c
                val pa = kotlin.math.abs(p - a)
                val pb = kotlin.math.abs(p - b)
                val pc = kotlin.math.abs(p - c)
                return if (pa <= pb && pa <= pc) a else if (pb <= pc) b else c
            }

            private fun inflate(data: ByteArray): ByteArray {
                val inf = Inflater()
                inf.setInput(data)
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                while (!inf.finished()) {
                    val n = inf.inflate(buf)
                    if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
                    out.write(buf, 0, n)
                }
                inf.end()
                return out.toByteArray()
            }
        }
    }

    @Test fun drawable_isTransparent1024PngWithMascotCentered() {
        assertTrue("가디언 키리니 PNG가 있어야 합니다: ${png.path}", png.isFile)
        val img = Png.read(png)
        assertEquals(1024, img.width)
        assertEquals(1024, img.height)
        // 네 귀퉁이는 투명해야 합니다(배경 제거).
        assertEquals("왼쪽 위 귀퉁이는 투명", 0, img.alpha(0, 0))
        assertEquals("오른쪽 위 귀퉁이는 투명", 0, img.alpha(1023, 0))
        assertEquals("왼쪽 아래 귀퉁이는 투명", 0, img.alpha(0, 1023))
        assertEquals("오른쪽 아래 귀퉁이는 투명", 0, img.alpha(1023, 1023))
        // 가운데는 캐릭터가 불투명하게 차 있습니다.
        assertEquals("가운데는 불투명해야 합니다", 0xFF, img.alpha(512, 512))
        // 투명 배경과 캐릭터가 함께 있어야 합니다(캐릭터 영역 30~70%).
        var opaque = 0
        var total = 0
        for (y in 0 until img.height step 8) for (x in 0 until img.width step 8) {
            total++
            if (img.alpha(x, y) > 200) opaque++
        }
        val fraction = opaque.toDouble() / total.toDouble()
        assertTrue("캐릭터가 화면을 고르게 채워야 합니다: $fraction", fraction in 0.30..0.70)
    }

    @Test fun eyeCenters_landOnOpaqueDarkIris() {
        val img = Png.read(png)
        for (eye in GuardianKirinArt.EYES) {
            val x = (eye.cx * img.width).toInt()
            val y = (eye.cy * img.height).toInt()
            assertEquals("눈 좌표는 캐릭터 위(불투명)여야 합니다", 0xFF, img.alpha(x, y))
            val r = img.red(x, y)
            val g = img.green(x, y)
            val b = img.blue(x, y)
            assertTrue("눈 좌표는 어두운 눈동자·홍채 색이어야 합니다: ($r,$g,$b)", r + g + b < 300)
            assertTrue("눈 좌표는 초록빛 눈이어야 합니다(r ≤ g): ($r,$g,$b)", r <= g && r < 60)
            assertTrue("눈 좌표는 어두운 청록빛이어야 합니다: ($r,$g,$b)", b < 120)
        }
    }

    @Test fun sparkleCenter_isOnTheOpaqueMascot() {
        val img = Png.read(png)
        val x = (GuardianKirinArt.SPARKLE_CX * img.width).toInt()
        val y = (GuardianKirinArt.SPARKLE_CY * img.height).toInt()
        assertEquals("반짝이 중심은 캐릭터 위여야 합니다", 0xFF, img.alpha(x, y))
    }

    @Test fun strings_useGuardianKiriniOnly() {
        val text = stringsXml.readText()
        assertTrue("가디언 키리니 문구가 있어야 합니다", text.contains("가디언 키리니"))
        for (word in oldMascotWords) {
            assertFalse("strings.xml에 옛 표현이 남으면 안 됩니다: $word", text.contains(word))
        }
        assertTrue("hero_kirin_desc가 있어야 합니다", text.contains("name=\"hero_kirin_desc\""))
        assertFalse("hero_dog_desc는 없어야 합니다", text.contains("hero_dog_desc"))
        assertTrue("APK 버전은 8.0.1이어야 합니다", text.contains("<string name=\"app_version\">8.0.1</string>"))
    }

    @Test fun mainSourcesAndResources_haveNoOldMascotWords() {
        val files = (File("src/main/java").walkTopDown().filter { it.isFile && it.extension == "kt" }.toList() +
            File("src/main/res").walkTopDown().filter { it.isFile && it.extension == "xml" }.toList())
        assertTrue("검사할 소스가 있어야 합니다", files.size > 10)
        for (f in files) {
            val text = f.readText()
            for (word in oldMascotWords) {
                assertFalse("옛 마스코트 표현이 남아 있습니다: ${f.path} → $word", text.contains(word))
            }
            assertFalse("옛 그림 리소스 참조가 남아 있습니다: ${f.path}", text.contains("guardian_robot_dog_badge"))
        }
        // 새 마스코트 이름이 말풍선·검사 문구에 들어갔습니다.
        val messages = File("src/main/java/com/brinworks/filecheck/engine/GuardianMessages.kt").readText()
        assertTrue(messages.contains("가디언 키리니"))
        val hero = File("src/main/java/com/brinworks/filecheck/ui/GuardianHeroView.kt").readText()
        assertTrue(hero.contains("guardian_kirin_badge"))
        assertFalse("히어로 뷰에 옛 DogArt 이름이 남으면 안 됩니다", hero.contains("GuardianDogArt"))
        val layout = File("src/main/res/layout/activity_main.xml").readText()
        assertTrue("홈 히어로 설명이 가디언 키리니를 가리켜야 합니다", layout.contains("@string/hero_kirin_desc"))
        val smsDialog = File("src/main/res/layout/dialog_sms_warning.xml").readText()
        assertTrue("문자 경고 대화상자가 가디언 키리니 그림을 써야 합니다", smsDialog.contains("@drawable/guardian_kirin_badge"))
    }

    @Test fun guardianMessagesUseKiriniName() {
        assertEquals("가디언 키리니", GuardianMessages.GUARDIAN_NAME)
        assertEquals("가디언 키리니 보호 중", GuardianMessages.heroBadge(ProtectionState.PROTECTED))
        assertTrue(GuardianMessages.HEAL_SCANNING.startsWith("가디언 키리니"))
        // V8.1: 대표님 승인("통합+보호 진행")으로 '치료'→'보호' 문구를 반영했습니다.
        assertTrue(GuardianMessages.HEAL_SCANNING.contains("보호"))
        assertFalse(GuardianMessages.HEAL_SCANNING.contains("치료"))
    }

    @Test fun versionIs801() {
        val gradle = File("build.gradle.kts").readText()
        assertTrue("versionCode 19이어야 합니다", gradle.contains("versionCode = 19"))
        assertTrue("versionName 8.0.1이어야 합니다", gradle.contains("versionName = \"8.0.1\""))
        assertFalse("8.0.0이 남으면 안 됩니다", gradle.contains("\"8.0.0\""))
    }

    @Test fun docsPage_usesKiriniAnd81CacheBust() {
        val html = File("../docs/index.html").readText()
        assertTrue("설치 페이지에 V8.1이 있어야 합니다", html.contains("V8.1"))
        assertTrue("설치 페이지 버전 표기", html.contains("8.0.1 (versionCode 19)"))
        assertTrue("캐시버스트 ?v=81", html.contains("bringuard_banner.jpg?v=81"))
        assertTrue("캐시버스트 ?v=81", html.contains("kirin_badge.png?v=81"))
        assertTrue("가디언 키리니 소개", html.contains("가디언 키리니"))
        assertFalse("옛 강아지 문구가 남으면 안 됩니다", html.contains("강아지"))
        assertFalse("옛 로봇 가디언 문구가 남으면 안 됩니다", html.contains("로봇 가디언"))
    }
}
