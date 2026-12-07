/*
 * AyuGram-style two-page panel: the main and detail pages share one container.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.exteragram.messenger.plugins.ui.components

import android.animation.Animator
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.LinearLayout
import org.telegram.messenger.AndroidUtilities
import org.telegram.ui.Components.CubicBezierInterpolator
import org.telegram.ui.Components.LayoutHelper
import kotlin.math.abs

/**
 * Port of the behavior used by AyuGramMenuPopupWrapper: a [mainPage] and a [detailPage]
 * inside a single container. The detail page starts GONE; opening animates a 0→1
 * progress with [CubicBezierInterpolator.EASE_OUT_QUINT], cross-fades the two pages,
 * dims the main page, slides the detail in from the right and interpolates the
 * container height. A right-to-left drag closes the detail again.
 */
class AyuStyleAnalysisPanel(context: Context) : FrameLayout(context) {
    val mainPage: LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
    }
    val detailPage: LinearLayout = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        visibility = View.GONE
    }

    private var detailOpen = false
    private var progress = 0f
    private var animator: ValueAnimator? = null
    private var mainHeight = 0
    private var detailHeight = 0

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private val dimPaint = Paint()
    private var downX = 0f
    private var downY = 0f
    private var dragging = false
    private var decided = false

    init {
        addView(mainPage, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT.toFloat()))
        addView(detailPage, LayoutHelper.createFrame(LayoutHelper.MATCH_PARENT, LayoutHelper.WRAP_CONTENT.toFloat()))
    }

    fun openDetail() {
        if (detailOpen || animator != null) return
        detailPage.visibility = View.VISIBLE
        val parentWidth = if (width > 0) width else AndroidUtilities.displaySize.x
        val widthSpec = View.MeasureSpec.makeMeasureSpec(parentWidth, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        mainPage.measure(widthSpec, heightSpec)
        detailPage.measure(widthSpec, heightSpec)
        mainHeight = mainPage.measuredHeight
        detailHeight = detailPage.measuredHeight
        detailOpen = true
        applyProgress(0f)
        animateTo(1f)
    }

    fun closeDetail() {
        if (!detailOpen) return
        animateTo(0f)
    }

    /** Immediately returns to the main page; used when the content is rebuilt. */
    fun reset() {
        animator?.cancel()
        animator = null
        detailOpen = false
        dragging = false
        decided = false
        applyProgress(0f)
        detailPage.visibility = View.GONE
        restoreWrapContent()
    }

    private fun animateTo(target: Float) {
        animator?.cancel()
        val valueAnimator = ValueAnimator.ofFloat(progress, target)
        animator = valueAnimator
        valueAnimator.duration = 300L
        valueAnimator.interpolator = CubicBezierInterpolator.EASE_OUT_QUINT
        valueAnimator.addUpdateListener { applyProgress(it.animatedValue as Float) }
        valueAnimator.addListener(object : Animator.AnimatorListener {
            override fun onAnimationStart(animation: Animator) {}
            override fun onAnimationCancel(animation: Animator) {}
            override fun onAnimationRepeat(animation: Animator) {}
            override fun onAnimationEnd(animation: Animator) {
                this@AyuStyleAnalysisPanel.animator = null
                if (target <= 0f) {
                    detailPage.visibility = View.GONE
                    detailOpen = false
                }
                restoreWrapContent()
                invalidate()
            }
        })
        valueAnimator.start()
    }

    private fun applyProgress(value: Float) {
        progress = value.coerceIn(0f, 1f)
        val p = progress
        // Cross-fade the two pages, dim/shrink the main one and slide the detail in.
        mainPage.alpha = 1f - p
        detailPage.alpha = p
        mainPage.translationX = -width * 0.08f * p
        mainPage.scaleX = 1f - 0.04f * p
        mainPage.scaleY = 1f - 0.04f * p
        detailPage.translationX = width * (1f - p)
        if (mainHeight >= 0 && detailHeight > 0) {
            val height = (mainHeight + (detailHeight - mainHeight) * p).toInt().coerceAtLeast(0)
            layoutParams?.let { lp ->
                if (lp.height != height) {
                    lp.height = height
                    layoutParams = lp
                }
            }
        }
        invalidate()
    }

    private fun restoreWrapContent() {
        layoutParams?.let { lp ->
            if (lp.height != LayoutHelper.WRAP_CONTENT) {
                lp.height = LayoutHelper.WRAP_CONTENT
                layoutParams = lp
            }
        }
    }

    override fun drawChild(canvas: Canvas, child: View, drawingTime: Long): Boolean {
        val result = super.drawChild(canvas, child, drawingTime)
        if (child === mainPage && progress > 0f) {
            dimPaint.color = Color.BLACK
            dimPaint.alpha = (progress * 48).toInt()
            canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
        }
        return result
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        if (!detailOpen || animator != null) return false
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                downY = ev.y
                dragging = false
                decided = false
            }
            MotionEvent.ACTION_MOVE -> if (!decided) {
                val dx = ev.x - downX
                val dy = ev.y - downY
                if (abs(dx) > touchSlop || abs(dy) > touchSlop) {
                    decided = true
                    // Swipe right-to-left (finger moves left) to dismiss the detail page.
                    if (dx < 0 && -dx > abs(dy) * 1.5f) {
                        dragging = true
                        return true
                    }
                }
            }
        }
        return dragging
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (!detailOpen) return super.onTouchEvent(ev)
        when (ev.actionMasked) {
            MotionEvent.ACTION_MOVE -> if (dragging) {
                val dx = downX - ev.x
                applyProgress((1f - dx / width.coerceAtLeast(1)).coerceIn(0f, 1f))
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> if (dragging) {
                dragging = false
                animateTo(if (progress < 0.5f) 0f else 1f)
                return true
            }
        }
        return dragging
    }

    override fun onDetachedFromWindow() {
        reset()
        super.onDetachedFromWindow()
    }
}
