package com.brinworks.filecheck.engine

import org.json.JSONObject
import java.util.Locale

/**
 * 브린가드 V6.2 가디언 키리니 3D 렌더링 에셋(뮤린 제작 예정)을 갈아 끼우는 지점의 약속입니다.
 *
 * 앱 `assets/` 안 경로:
 *
 *     assets/guardian3d/idle/meta.json      (선택)
 *     assets/guardian3d/idle/frame_000.webp
 *     assets/guardian3d/idle/frame_001.webp ...
 *     assets/guardian3d/scan/frame_000.webp ...
 *     assets/guardian3d/done/frame_000.webp ...
 *
 * - 폴더 이름은 `GuardianAnimState.assetKey`(`idle` | `scan` | `done`)입니다.
 * - `meta.json`(선택): `{"fps":24,"frames":48,"loop":true}`
 * - 확장자는 `.webp`를 먼저 찾고, 없으면 `.png`를 찾습니다. 투명 배경을 권장합니다.
 * - 프레임이 없으면 GuardianHeroView가 GuardianAnimSpec 기반 예비 루프(호흡·bob·눈 깜빡임)로 대신 그립니다.
 * - `scan`·`done` 폴더가 없으면 `idle` 폴더(또는 예비 연출)로 자동 대체됩니다.
 *
 * 한 파일짜리 애니메이션(Animated WebP · APNG)도 받습니다(Android 9+ / API 28+).
 *
 *     assets/guardian3d/idle/loop.webp   (또는 loop.png = APNG)
 *
 * 이 파일이 있으면 ImageDecoder의 AnimatedImageDrawable로 그대로 재생합니다. 프레임 시퀀스가 우선입니다.
 */
object Guardian3dAssetSpec {

    const val ASSET_ROOT = "guardian3d"
    const val META_FILE = "meta.json"
    const val FRAME_PREFIX = "frame_"
    const val EXT_WEBP = ".webp"
    const val EXT_PNG = ".png"
    const val LOOP_FILE_WEBP = "loop.webp"
    const val LOOP_FILE_PNG = "loop.png"
    const val DEFAULT_FPS = 24
    const val MIN_FPS = 1
    const val MAX_FPS = 60
    const val MAX_FRAMES = 240

    data class Meta(
        val fps: Int = DEFAULT_FPS,
        val frames: Int = 0,
        val loop: Boolean = true
    )

    /** 예: `guardian3d/idle` */
    fun folder(state: GuardianAnimState): String = "$ASSET_ROOT/${state.assetKey}"

    /** 예: `guardian3d/idle/meta.json` */
    fun metaPath(state: GuardianAnimState): String = folder(state) + "/" + META_FILE

    /** 예: `guardian3d/idle/frame_007.webp` */
    fun framePath(
        state: GuardianAnimState,
        index: Int,
        ext: String = EXT_WEBP
    ): String = folder(state) + "/" + frameFileName(index, ext)

    /** 한 파일짜리 애니메이션 경로. 예: `guardian3d/idle/loop.webp` */
    fun loopPath(state: GuardianAnimState, fileName: String = LOOP_FILE_WEBP): String =
        folder(state) + "/" + fileName

    /** 한 파일짜리 애니메이션 후보(Animated WebP 먼저, APNG 다음). */
    fun loopCandidates(state: GuardianAnimState): List<String> =
        listOf(loopPath(state, LOOP_FILE_WEBP), loopPath(state, LOOP_FILE_PNG))

    fun frameFileName(index: Int, ext: String = EXT_WEBP): String =
        FRAME_PREFIX + String.format(Locale.US, "%03d", index) + ext

    /** `meta.json` 내용을 읽습니다. 비었거나 깨졌으면 기본값(24fps, loop)으로 돌아갑니다. */
    fun parseMeta(json: String?): Meta {
        if (json.isNullOrBlank()) return Meta()
        return try {
            val o = JSONObject(json)
            val fpsRaw = o.optInt("fps", DEFAULT_FPS)
            val fps = if (fpsRaw in MIN_FPS..MAX_FPS) fpsRaw else DEFAULT_FPS
            val framesRaw = o.optInt("frames", 0)
            val frames = framesRaw.coerceIn(0, MAX_FRAMES)
            val loop = o.optBoolean("loop", true)
            Meta(fps = fps, frames = frames, loop = loop)
        } catch (_: Exception) {
            Meta()
        }
    }

    /** 실제로 찾은 프레임 개수를 반영한 메타를 만듭니다. */
    fun metaFor(foundFrames: Int, json: String?): Meta {
        val parsed = parseMeta(json)
        val count = foundFrames.coerceIn(0, MAX_FRAMES)
        return if (count > 0) parsed.copy(frames = count) else parsed.copy(frames = 0)
    }

    /** 경과 시간(초)에 표시할 프레임 번호. 프레임이 없으면 -1. */
    fun frameIndex(elapsedSeconds: Float, meta: Meta): Int {
        if (meta.frames <= 0) return -1
        val fps = meta.fps.coerceIn(MIN_FPS, MAX_FPS)
        val raw = (elapsedSeconds.coerceAtLeast(0f) * fps).toInt()
        return if (meta.loop) positiveMod(raw, meta.frames) else raw.coerceAtMost(meta.frames - 1)
    }

    /** assets 목록(String[]?)에서 `frame_###.webp|png` 파일 이름만 골라 정렬해 돌려줍니다. */
    fun pickFrameNames(assetList: Array<String>?): List<String> {
        if (assetList == null) return emptyList()
        return assetList
            .filter { isFrameName(it) }
            .sorted()
            .take(MAX_FRAMES)
    }

    fun isFrameName(name: String): Boolean {
        if (!name.startsWith(FRAME_PREFIX)) return false
        if (!name.endsWith(EXT_WEBP) && !name.endsWith(EXT_PNG)) return false
        val digits = name.removePrefix(FRAME_PREFIX).substringBefore('.')
        return digits.isNotEmpty() && digits.all { it.isDigit() }
    }

    private fun positiveMod(value: Int, mod: Int): Int {
        if (mod <= 0) return 0
        val r = value % mod
        return if (r < 0) r + mod else r
    }
}
