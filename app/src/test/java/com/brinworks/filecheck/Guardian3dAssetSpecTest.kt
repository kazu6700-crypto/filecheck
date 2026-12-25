package com.brinworks.filecheck

import com.brinworks.filecheck.engine.Guardian3dAssetSpec
import com.brinworks.filecheck.engine.GuardianAnimState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Guardian3dAssetSpecTest {

    @Test fun folderPath_matchesAssetContract() {
        assertEquals("guardian3d/idle", Guardian3dAssetSpec.folder(GuardianAnimState.IDLE))
        assertEquals("guardian3d/scan", Guardian3dAssetSpec.folder(GuardianAnimState.SCANNING))
        assertEquals("guardian3d/done", Guardian3dAssetSpec.folder(GuardianAnimState.DONE))
        // 모든 상태가 폴더를 만듭니다.
        for (s in GuardianAnimState.entries) {
            val f = Guardian3dAssetSpec.folder(s)
            assertTrue(f.startsWith("guardian3d/"))
            assertEquals(s.assetKey, f.substringAfterLast('/'))
        }
    }

    @Test fun metaPath_andFramePath_areInsideFolder() {
        val folder = Guardian3dAssetSpec.folder(GuardianAnimState.IDLE)
        assertEquals("$folder/meta.json", Guardian3dAssetSpec.metaPath(GuardianAnimState.IDLE))
        assertEquals("$folder/frame_000.webp", Guardian3dAssetSpec.framePath(GuardianAnimState.IDLE, 0))
        assertEquals("$folder/frame_007.png", Guardian3dAssetSpec.framePath(GuardianAnimState.IDLE, 7, Guardian3dAssetSpec.EXT_PNG))
        assertEquals("frame_042.webp", Guardian3dAssetSpec.frameFileName(42))
    }

    @Test fun loopPath_andCandidates_coverAnimatedWebpAndPng() {
        assertEquals("guardian3d/idle/loop.webp", Guardian3dAssetSpec.loopPath(GuardianAnimState.IDLE))
        assertEquals(
            "guardian3d/scan/loop.png",
            Guardian3dAssetSpec.loopPath(GuardianAnimState.SCANNING, Guardian3dAssetSpec.LOOP_FILE_PNG)
        )
        assertEquals(
            listOf("guardian3d/idle/loop.webp", "guardian3d/idle/loop.png"),
            Guardian3dAssetSpec.loopCandidates(GuardianAnimState.IDLE)
        )
        // 루프 파일은 프레임 시퀀스로 오인되지 않습니다.
        assertFalse(Guardian3dAssetSpec.isFrameName(Guardian3dAssetSpec.LOOP_FILE_WEBP))
    }

    @Test fun parseMeta_readsValuesAndDefaultsOnBlankOrBroken() {
        val m = Guardian3dAssetSpec.parseMeta("""{"fps":30,"frames":60,"loop":false}""")
        assertEquals(30, m.fps)
        assertEquals(60, m.frames)
        assertFalse(m.loop)

        assertEquals(Guardian3dAssetSpec.Meta(), Guardian3dAssetSpec.parseMeta(null))
        assertEquals(Guardian3dAssetSpec.Meta(), Guardian3dAssetSpec.parseMeta("  "))
        assertEquals(Guardian3dAssetSpec.Meta(), Guardian3dAssetSpec.parseMeta("{not json"))
        assertTrue(Guardian3dAssetSpec.parseMeta("{}").loop)
        assertEquals(Guardian3dAssetSpec.DEFAULT_FPS, Guardian3dAssetSpec.parseMeta("{}").fps)
    }

    @Test fun parseMeta_clampsOutOfRangeValues() {
        assertEquals(Guardian3dAssetSpec.DEFAULT_FPS, Guardian3dAssetSpec.parseMeta("""{"fps":0}""").fps)
        assertEquals(Guardian3dAssetSpec.DEFAULT_FPS, Guardian3dAssetSpec.parseMeta("""{"fps":999}""").fps)
        assertEquals(0, Guardian3dAssetSpec.parseMeta("""{"frames":-3}""").frames)
        assertEquals(Guardian3dAssetSpec.MAX_FRAMES, Guardian3dAssetSpec.parseMeta("""{"frames":9999}""").frames)
    }

    @Test fun metaFor_usesActualFoundFrameCount() {
        val m = Guardian3dAssetSpec.metaFor(48, """{"fps":24,"frames":999,"loop":true}""")
        assertEquals(48, m.frames)
        assertEquals(24, m.fps)
        val empty = Guardian3dAssetSpec.metaFor(0, null)
        assertEquals(0, empty.frames)
    }

    @Test fun frameIndex_loopsAndClamps() {
        val loop = Guardian3dAssetSpec.Meta(fps = 10, frames = 20, loop = true)
        assertEquals(0, Guardian3dAssetSpec.frameIndex(0f, loop))
        assertEquals(5, Guardian3dAssetSpec.frameIndex(0.55f, loop))
        assertEquals(0, Guardian3dAssetSpec.frameIndex(2.0f, loop))
        assertEquals(5, Guardian3dAssetSpec.frameIndex(2.5f, loop))

        val once = Guardian3dAssetSpec.Meta(fps = 10, frames = 20, loop = false)
        assertEquals(19, Guardian3dAssetSpec.frameIndex(2.5f, once))
        assertEquals(19, Guardian3dAssetSpec.frameIndex(99f, once))

        assertEquals(-1, Guardian3dAssetSpec.frameIndex(1f, Guardian3dAssetSpec.Meta(frames = 0)))
    }

    @Test fun pickFrameNames_filtersSortsAndSkipsOtherFiles() {
        val list = arrayOf(
            "frame_010.webp", "frame_002.png", "meta.json", "extra.txt",
            "frame_001.webp", "frame_bad.webp", "frame_000.webp", "thumbnail.jpg", "frame_003.webp"
        )
        val picked = Guardian3dAssetSpec.pickFrameNames(list)
        assertEquals(
            listOf("frame_000.webp", "frame_001.webp", "frame_002.png", "frame_003.webp", "frame_010.webp"),
            picked
        )
        assertEquals(emptyList<String>(), Guardian3dAssetSpec.pickFrameNames(null))
        assertEquals(emptyList<String>(), Guardian3dAssetSpec.pickFrameNames(arrayOf("meta.json")))
    }

    @Test fun pickFrameNames_isLimitedToMaxFrames() {
        val many = Array(Guardian3dAssetSpec.MAX_FRAMES + 20) { i ->
            "frame_" + String.format("%03d", i) + ".webp"
        }
        assertEquals(Guardian3dAssetSpec.MAX_FRAMES, Guardian3dAssetSpec.pickFrameNames(many).size)
    }

    @Test fun isFrameName_acceptsOnlyNumberedFrames() {
        assertTrue(Guardian3dAssetSpec.isFrameName("frame_000.webp"))
        assertTrue(Guardian3dAssetSpec.isFrameName("frame_123.png"))
        assertFalse(Guardian3dAssetSpec.isFrameName("frame_.webp"))
        assertFalse(Guardian3dAssetSpec.isFrameName("frame_a1.webp"))
        assertFalse(Guardian3dAssetSpec.isFrameName("frame_001.gif"))
        assertFalse(Guardian3dAssetSpec.isFrameName("meta.json"))
    }
}
