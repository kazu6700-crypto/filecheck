package com.brinworks.filecheck.ui

import android.animation.ValueAnimator
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import com.brinworks.filecheck.R
import com.brinworks.filecheck.engine.ResultItem

/** 짧고 담백한 움직임(사운드·진동 없음). */
object Anim {

    fun fadeInUp(view: View, delay: Long = 0, distanceDp: Float = 10f, duration: Long = 260) {
        view.alpha = 0f
        view.translationY = distanceDp * view.resources.displayMetrics.density
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(delay)
            .setDuration(duration)
            .setInterpolator(DecelerateInterpolator())
            .start()
    }

    fun popIn(view: View) {
        view.alpha = 0f
        view.scaleX = 0.94f
        view.scaleY = 0.94f
        view.animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(210)
            .setInterpolator(OvershootInterpolator(1.1f))
            .start()
    }

    /** 결과 숫자를 0(또는 from)에서 to까지 올린다. */
    fun countUp(tv: TextView, from: Int, to: Int, duration: Long = 650, format: (Int) -> String) {
        if (from == to) {
            tv.text = format(to)
            return
        }
        val a = ValueAnimator.ofInt(from, to)
        a.duration = duration
        a.interpolator = DecelerateInterpolator()
        a.addUpdateListener { tv.text = format(it.animatedValue as Int) }
        a.start()
    }

    fun detailsText(item: ResultItem): String = item.details.joinToString("\n") { d ->
        if (d.text.contains('\n')) "· ${d.label}:\n    ${d.text.trimStart()}"
        else "· ${d.label}: ${d.text}"
    }
}
