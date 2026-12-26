package com.brinworks.filecheck.ui

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.ImageDecoder
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.SystemClock
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.brinworks.filecheck.R
import com.brinworks.filecheck.engine.Guardian3dAssetSpec
import com.brinworks.filecheck.engine.GuardianAnimSpec
import com.brinworks.filecheck.engine.GuardianAnimState
import com.brinworks.filecheck.engine.KiriniStage
import kotlin.math.min

/** 가디언 키리니의 눈 위치. 원본 그림 기준 0..1 정규화 좌표입니다. */
data class GuardianEye(val cx: Float, val cy: Float, val rx: Float, val ry: Float)

/**
 * V6.2 가디언 키리니 그림 한 장의 정보입니다(1024×1024 · 배경 투명 PNG).
 * 전설의 동물 기린을 닮은 흰빛 가디언 키리니가 초록 갈기와 날개, 이마의 뿔, 가슴의 B 방패 엠블럼을 차고
 * 네 발로 당당하게 서 있는 그림을 씁니다.
 * 눈 깜빡임 좌표는 이 그림의 두 눈(중심 왼쪽 458,326 · 오른쪽 586,349 픽셀 부근)을 0..1로 나눈 값입니다.
 */
object GuardianKirinArt {
    val RES_ID = R.drawable.guardian_kirin_badge
    /** V6.3: 성장 단계별 그림(베이비 → 청년기 → 어른). 단계 이름은 화면에 적지 않습니다. */
    fun resFor(stage: KiriniStage): Int = when (stage) {
        KiriniStage.BABY -> R.drawable.guardian_kirin_baby
        KiriniStage.YOUTH -> R.drawable.guardian_kirin_youth
        KiriniStage.ADULT -> R.drawable.guardian_kirin_badge
    }
    /** 눈 깜빡임 좌표(EYES)는 어른 키리니 그림 기준이라 다른 단계에서는 깜빡임을 그리지 않습니다. */
    fun hasBlink(stage: KiriniStage): Boolean = stage == KiriniStage.ADULT
    /** 눈꺼풀 색 — 눈가의 밝은 털색(#F0EDF3). */
    val LID_COLOR = 0xFFF0EDF3.toInt()
    val EYES = listOf(
        GuardianEye(0.4472f, 0.3187f, 0.0500f, 0.0480f),
        GuardianEye(0.5727f, 0.3413f, 0.0300f, 0.0410f)
    )

    /** 반짝이가 떠오르는 영역 (cx, cy, rx, ry) 정규화 — 가슴의 B 방패와 앞발 위. */
    const val SPARKLE_CX = 0.41f
    const val SPARKLE_CY = 0.70f
    const val SPARKLE_RX = 0.27f
    const val SPARKLE_RY = 0.29f
}

/**
 * 브린가드 V6.2 가디언 키리니 히어로 뷰.
 *
 * V5의 "등간격으로 위아래로 흔드는" 진동식 대신, [GuardianAnimSpec]의 서로 다른 주기·완만한 사인 곡선으로
 * 호흡(scale) · 떠오름(bob) · 좌우 기울기(sway) · 가디언 키리니의 눈 깜빡임 · 발광 펄스 · 반짝이를 그립니다.
 * 상태: IDLE(대기) · SCANNING(검사 중, 스캔 호 회전) · DONE(완료 — 한 번 반갑게 뛰는 동작).
 *
 * ── 3D 렌더링 에셋 교체 지점 (뮤린 제작 예정) ────────────────────────────────
 * ① `assets/guardian3d/<state>/frame_000.webp …` + 선택 `meta.json` (프레임 시퀀스, 모든 API)
 * ② `assets/guardian3d/<state>/loop.webp` 또는 `loop.png`(APNG) (한 파일짜리 애니메이션, API 28+,
 *    ImageDecoder → AnimatedImageDrawable)
 * 둘 중 하나가 있으면 ValueAnimator 예비 연출 대신 그것을 그대로 재생합니다.
 * 경로·규칙은 [Guardian3dAssetSpec] 한 곳에 모여 있습니다.
 *   - state: GuardianAnimState.assetKey (`idle` | `scan` | `done`)
 *   - 프레임이 없으면 예비 연출(이 뷰의 ValueAnimator 루프)로 자동 대체됩니다.
 * ──────────────────────────────────────────────────────────────────────────
 */
class GuardianHeroView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private var loaded = false
    private var art: Bitmap? = null
    private var stage: KiriniStage = KiriniStage.ADULT

    // 3D 프레임 시퀀스 (있을 때만)
    private var frames3d: List<Bitmap> = emptyList()
    private var meta3d: Guardian3dAssetSpec.Meta = Guardian3dAssetSpec.Meta()
    private var animatedLoop: Drawable? = null
    private var using3d = false

    private var animState: GuardianAnimState = GuardianAnimState.IDLE
    private var stateStartedAt = 0L
    private var doneStartedAt = -1L
    private var afterDoneState: GuardianAnimState = GuardianAnimState.IDLE

    private var accentColor = 0xFF0F9B63.toInt()
    private var accentSoftColor = 0xFFDDF4EA.toInt()

    private var loop: ValueAnimator? = null
    private var running = false

    private val loopCallback = object : Drawable.Callback {
        override fun invalidateDrawable(who: Drawable) {
            invalidate()
        }

        override fun scheduleDrawable(who: Drawable, what: Runnable, whenNanos: Long) {
            val delayMs = ((whenNanos - System.nanoTime()) / 1_000_000L).coerceIn(0L, 1_000L)
            postDelayed(what, delayMs)
        }

        override fun unscheduleDrawable(who: Drawable, what: Runnable) {
            removeCallbacks(what)
        }
    }

    private val density = resources.displayMetrics.density
    private val dst = RectF()
    private val matrix = Matrix()
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val lidPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val snowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val arcPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val starPath = Path()
    private val arcRect = RectF()
    private val tmpMatrix = Matrix()
    private var lidShader: RadialGradient? = null
    private var glowShader: RadialGradient? = null

    /** 지금 3D 프레임 시퀀스를 재생 중인지(아니면 예비 ValueAnimator 연출). */
    val isPlaying3dAsset: Boolean get() = using3d

    init {
        arcPaint.style = Paint.Style.STROKE
        arcPaint.strokeCap = Paint.Cap.ROUND
        arcPaint.strokeWidth = 3.2f * density
        snowPaint.style = Paint.Style.FILL
        lidPaint.style = Paint.Style.FILL
        setWillNotDraw(false)
    }

    // ---------- 공개 API ----------

    /** 가디언 키리니 그림을 불러옵니다. 처음 한 번만 실제로 읽습니다. */
    fun bindArtwork() {
        if (loaded) return
        loaded = true
        art = decodeArt()
        resolve3d()
        if (stateStartedAt == 0L) stateStartedAt = SystemClock.uptimeMillis()
        invalidate()
    }

    private fun decodeArt(): Bitmap? = try {
        BitmapFactory.decodeResource(resources, GuardianKirinArt.resFor(stage))
    } catch (_: Exception) {
        null
    }

    /**
     * V6.3: 성장 단계 그림을 바꿉니다(베이비 → 청년기 → 어른).
     * 어른 단계에서만 3D 루프(assets/guardian3d/idle/loop.webp)와 눈 깜빡임을 그립니다.
     */
    fun setStage(newStage: KiriniStage) {
        if (stage == newStage) return
        stage = newStage
        if (loaded) {
            art = decodeArt()
            resolve3d()
        }
        invalidate()
    }

    /** 지금 그리는 단계(테스트·표시용). */
    val currentStage: KiriniStage get() = stage

    /** 상태를 바꿉니다. 같은 상태면 아무것도 하지 않습니다. */
    fun setState(state: GuardianAnimState) {
        if (animState == state && doneStartedAt < 0L) return
        animState = state
        doneStartedAt = -1L
        stateStartedAt = SystemClock.uptimeMillis()
        resolve3d()
        invalidate()
    }

    /** 완료 순간의 "반가운 동작 한 번"을 재생한 뒤 [returnTo] 상태로 돌아갑니다. */
    fun playDone(returnTo: GuardianAnimState = GuardianAnimState.IDLE) {
        afterDoneState = returnTo
        animState = GuardianAnimState.DONE
        doneStartedAt = SystemClock.uptimeMillis()
        stateStartedAt = doneStartedAt
        resolve3d()
        invalidate()
    }

    fun setAccent(accent: Int, accentSoft: Int) {
        if (accentColor == accent && accentSoftColor == accentSoft) return
        accentColor = accent
        accentSoftColor = accentSoft
        glowShader = null
        invalidate()
    }

    // ---------- 생명주기 ----------

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        bindArtwork()
        if (visibility == VISIBLE) startLoop()
    }

    override fun onDetachedFromWindow() {
        stopLoop()
        super.onDetachedFromWindow()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (visibility == VISIBLE) {
            if (isAttachedToWindow) startLoop()
        } else {
            stopLoop()
        }
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == VISIBLE) {
            if (isAttachedToWindow) startLoop()
        } else {
            stopLoop()
        }
    }

    private fun startLoop() {
        if (running) return
        running = true
        val now = SystemClock.uptimeMillis()
        if (stateStartedAt == 0L) stateStartedAt = now
        startAnimatedLoop()
        loop = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1000L
            repeatCount = ValueAnimator.INFINITE
            interpolator = LinearInterpolator()
            addUpdateListener { tick() }
            start()
        }
    }

    private fun stopLoop() {
        running = false
        loop?.cancel()
        loop = null
        stopAnimatedLoop()
    }

    /** 한 파일짜리 3D 애니메이션(Animated WebP/APNG)을 재생/정지합니다(API 28+). */
    private fun startAnimatedLoop() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val d = animatedLoop as? AnimatedImageDrawable ?: return
        try {
            if (!d.isRunning) d.start()
        } catch (_: Exception) {
        }
    }

    private fun stopAnimatedLoop() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val d = animatedLoop as? AnimatedImageDrawable ?: return
        try {
            if (d.isRunning) d.stop()
        } catch (_: Exception) {
        }
    }

    private fun tick() {
        val now = SystemClock.uptimeMillis()
        if (animState == GuardianAnimState.DONE && doneStartedAt > 0L) {
            val elapsed = (now - doneStartedAt) / 1000f
            if (GuardianAnimSpec.doneFinished(elapsed)) {
                animState = afterDoneState
                doneStartedAt = -1L
                stateStartedAt = now
                resolve3d()
            }
        }
        invalidate()
    }

    /**
     * 상태에 맞는 3D 에셋을 찾아 둡니다.
     * ① 프레임 시퀀스 → ② 한 파일짜리 애니메이션(loop.webp/loop.png, API 28+) → ③ 예비 연출(using3d = false).
     */
    private fun resolve3d() {
        // 3D 루프(뮤린 제작 kirini-loop.webp)는 다 자란 어른 키리니 모습입니다. 다른 단계는 단계별 그림으로 그립니다.
        if (stage != KiriniStage.ADULT) {
            frames3d = emptyList()
            meta3d = Guardian3dAssetSpec.Meta()
            animatedLoop = null
            using3d = false
            return
        }
        val loaded3d = load3dFor(animState)
            ?: if (animState != GuardianAnimState.IDLE) load3dFor(GuardianAnimState.IDLE) else null
        if (loaded3d != null) {
            frames3d = loaded3d.first
            meta3d = loaded3d.second
            animatedLoop = null
            using3d = true
            return
        }
        val loopDrawable = loadAnimatedLoop(animState)
            ?: if (animState != GuardianAnimState.IDLE) loadAnimatedLoop(GuardianAnimState.IDLE) else null
        if (loopDrawable != null) {
            frames3d = emptyList()
            meta3d = Guardian3dAssetSpec.Meta()
            animatedLoop = loopDrawable
            using3d = true
            if (running) startAnimatedLoop()
            return
        }
        frames3d = emptyList()
        meta3d = Guardian3dAssetSpec.Meta()
        animatedLoop = null
        using3d = false
    }

    /** `assets/guardian3d/<state>/loop.webp|loop.png`(Animated WebP · APNG)을 AnimatedImageDrawable로 읽습니다. */
    private fun loadAnimatedLoop(state: GuardianAnimState): Drawable? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return null
        return try {
            val am = context.assets
            for (path in Guardian3dAssetSpec.loopCandidates(state)) {
                val d = try {
                    ImageDecoder.decodeDrawable(ImageDecoder.createSource(am, path))
                } catch (_: Exception) {
                    null
                }
                if (d is AnimatedImageDrawable) {
                    d.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                    d.callback = loopCallback
                    return d
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun load3dFor(state: GuardianAnimState): Pair<List<Bitmap>, Guardian3dAssetSpec.Meta>? {
        return try {
            val am = context.assets
            val dir = Guardian3dAssetSpec.folder(state)
            val names = am.list(dir) ?: return null
            val picked = Guardian3dAssetSpec.pickFrameNames(names)
            if (picked.isEmpty()) return null
            val json = try {
                am.open(Guardian3dAssetSpec.metaPath(state)).bufferedReader().use { it.readText() }
            } catch (_: Exception) {
                null
            }
            val bitmaps = picked.mapNotNull { name ->
                try {
                    am.open("$dir/$name").use { BitmapFactory.decodeStream(it) }
                } catch (_: Exception) {
                    null
                }
            }
            if (bitmaps.isEmpty()) null
            else bitmaps to Guardian3dAssetSpec.metaFor(bitmaps.size, json)
        } catch (_: Exception) {
            null
        }
    }

    // ---------- 그리기 ----------

    private fun elapsedSeconds(): Float =
        ((SystemClock.uptimeMillis() - stateStartedAt).coerceAtLeast(0L)) / 1000f

    private fun dp(v: Float): Float = v * density

    override fun onDraw(canvas: Canvas) {
        val base = art ?: return
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val t = elapsedSeconds()
        val bmp: Bitmap = if (using3d && frames3d.isNotEmpty()) {
            val idx = Guardian3dAssetSpec.frameIndex(t, meta3d).coerceAtLeast(0)
            frames3d[idx % frames3d.size]
        } else {
            base
        }

        // fitCenter
        val scale = min(w / bmp.width, h / bmp.height)
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        val left = (w - dw) / 2f
        val top = (h - dh) / 2f
        dst.set(left, top, left + dw, top + dh)

        drawGlow(canvas, t)

        // 한 파일짜리 3D 애니메이션(Animated WebP · APNG)이 있으면 그것을 그대로 그립니다.
        val loopDrawable = animatedLoop
        if (loopDrawable != null) {
            loopDrawable.setBounds(
                dst.left.toInt(), dst.top.toInt(), dst.right.toInt(), dst.bottom.toInt()
            )
            loopDrawable.draw(canvas)
            return
        }

        val pivotX = dst.centerX()
        val pivotY = dst.bottom - dst.height() * 0.30f
        matrix.reset()
        val isDone = animState == GuardianAnimState.DONE && doneStartedAt > 0L
        val doneElapsed = if (isDone) {
            ((SystemClock.uptimeMillis() - doneStartedAt).coerceAtLeast(0L)) / 1000f
        } else 0f

        if (!using3d) {
            val sy = GuardianAnimSpec.scaleY(t, animState)
            val sx = GuardianAnimSpec.scaleX(t, animState)
            val bob = dp(GuardianAnimSpec.bobDp(t, animState))
            val rot = GuardianAnimSpec.swayDegrees(t, animState)
            var hop = 0f
            var pop = 0f
            if (isDone) {
                hop = -dp(GuardianAnimSpec.DONE_HOP_DP * GuardianAnimSpec.doneHop(doneElapsed))
                pop = GuardianAnimSpec.DONE_SCALE * GuardianAnimSpec.doneScale(doneElapsed)
            }
            matrix.postTranslate(0f, bob + hop)
            matrix.postScale(sx * (1f + pop), sy * (1f + pop), pivotX, pivotY)
            matrix.postRotate(rot, pivotX, pivotY)
        }

        canvas.save()
        canvas.concat(matrix)
        canvas.drawBitmap(bmp, null, dst, bitmapPaint)
        if (!using3d) {
            val blink = GuardianAnimSpec.blink(t, animState)
            if (blink > 0.02f && GuardianKirinArt.hasBlink(stage)) {
                drawBlink(canvas, bmp.width.toFloat(), bmp.height.toFloat(), blink)
            }
        }
        canvas.restore()

        drawSparkles(canvas, t)
        if (animState == GuardianAnimState.SCANNING) drawScanArcs(canvas, t)
        if (isDone) drawDoneBurst(canvas, doneElapsed)
    }

    private fun drawGlow(canvas: Canvas, t: Float) {
        val alpha = GuardianAnimSpec.glowAlpha(t, animState)
        val cx = dst.centerX()
        val cy = dst.centerY() - dst.height() * 0.04f
        val radius = min(dst.width(), dst.height()) * 0.56f
        if (radius <= 0f) return
        val shader = glowShader ?: RadialGradient(
            cx, cy, radius,
            intArrayOf(
                ThemeColorsProvider.withAlpha(accentColor, (alpha * 255).toInt().coerceIn(0, 255)),
                ThemeColorsProvider.withAlpha(accentColor, (alpha * 120).toInt().coerceIn(0, 255)),
                Color.TRANSPARENT
            ),
            floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        ).also { glowShader = it }
        glowPaint.shader = shader
        glowPaint.alpha = (alpha / GuardianAnimSpec.SCANNING_PROFILE.glowMax * 255).toInt().coerceIn(0, 255)
        canvas.drawCircle(cx, cy, radius, glowPaint)
        glowPaint.shader = null
        glowPaint.alpha = 255
    }

    /** 가디언 키리니의 눈을 위에서 아래로 부드럽게 감습니다(밝은 털색 눈꺼풀). */
    private fun drawBlink(canvas: Canvas, bw: Float, bh: Float, amount: Float) {
        val shader = lidShader ?: RadialGradient(
            0f, 0f, 1f,
            intArrayOf(GuardianKirinArt.LID_COLOR, GuardianKirinArt.LID_COLOR, Color.TRANSPARENT),
            floatArrayOf(0f, 0.78f, 1f),
            Shader.TileMode.CLAMP
        ).also { lidShader = it }
        lidPaint.shader = shader
        for (eye in GuardianKirinArt.EYES) {
            val cx = eye.cx * bw
            val cy = eye.cy * bh
            val rx = eye.rx * bw
            val ry = eye.ry * bh
            val lidBottom = (cy - ry) + (2f * ry) * amount
            canvas.save()
            canvas.clipRect(cx - rx * 1.08f, cy - ry * 1.08f, cx + rx * 1.08f, lidBottom)
            tmpMatrix.reset()
            tmpMatrix.setScale(rx, ry)
            tmpMatrix.postTranslate(cx, cy)
            shader.setLocalMatrix(tmpMatrix)
            canvas.drawOval(cx - rx, cy - ry, cx + rx, cy + ry, lidPaint)
            canvas.restore()
        }
        lidPaint.shader = null
    }

    private fun drawSparkles(canvas: Canvas, t: Float) {
        if (dst.isEmpty) return
        for (i in 0 until GuardianAnimSpec.SPARKLE_COUNT) {
            val a = GuardianAnimSpec.sparkleAlpha(t, i, animState)
            if (a < 0.04f) continue
            val rise = GuardianAnimSpec.sparkleRise(t, i, animState)
            val dx = GuardianAnimSpec.sparkleDx(i)
            val phase = GuardianAnimSpec.sparklePhase(i)
            val x = dst.left + (GuardianKirinArt.SPARKLE_CX + dx * GuardianKirinArt.SPARKLE_RX * (0.55f + 0.45f * phase)) * dst.width()
            val y = dst.top + (GuardianKirinArt.SPARKLE_CY + GuardianKirinArt.SPARKLE_RY * (0.45f - 0.9f * rise)) * dst.height()
            val base = dp(3.4f) + dp(2.2f) * a
            snowPaint.color = ThemeColorsProvider.withAlpha(
                if (i % 2 == 0) accentColor else accentSoftColor,
                (a * 210).toInt().coerceIn(0, 255)
            )
            starPath.reset()
            starPath.moveTo(x, y - base)
            starPath.lineTo(x + base * 0.28f, y - base * 0.28f)
            starPath.lineTo(x + base, y)
            starPath.lineTo(x + base * 0.28f, y + base * 0.28f)
            starPath.lineTo(x, y + base)
            starPath.lineTo(x - base * 0.28f, y + base * 0.28f)
            starPath.lineTo(x - base, y)
            starPath.lineTo(x - base * 0.28f, y - base * 0.28f)
            starPath.close()
            canvas.drawPath(starPath, snowPaint)
        }
    }

    private fun drawScanArcs(canvas: Canvas, t: Float) {
        val radius = min(dst.width(), dst.height()) * 0.44f
        if (radius <= 0f) return
        val cx = dst.centerX()
        val cy = dst.centerY()
        arcRect.set(cx - radius, cy - radius, cx + radius, cy + radius)
        for (lane in 0..1) {
            val start = GuardianAnimSpec.scanArcAngle(t, animState, lane)
            val sweep = if (lane == 0) 72f else 44f
            arcPaint.color = ThemeColorsProvider.withAlpha(accentColor, if (lane == 0) 200 else 130)
            canvas.drawArc(arcRect, start, sweep, false, arcPaint)
        }
    }

    private fun drawDoneBurst(canvas: Canvas, elapsed: Float) {
        val burst = GuardianAnimSpec.doneBurst(elapsed)
        if (burst <= 0.02f) return
        val cx = dst.centerX()
        val cy = dst.centerY() - dst.height() * 0.08f
        val baseR = min(dst.width(), dst.height()) * 0.34f
        val r = baseR + baseR * 0.30f * burst
        arcPaint.color = ThemeColorsProvider.withAlpha(accentColor, (burst * 150).toInt().coerceIn(0, 255))
        arcPaint.strokeWidth = dp(2.4f)
        canvas.drawCircle(cx, cy, r, arcPaint)
        arcPaint.strokeWidth = 3.2f * density
    }
}
