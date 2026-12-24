package com.sangamind.heyassistant

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.provider.Settings
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.sin

/**
 * The icon's five sound bars, drawn inline beside the state. They move while listening,
 * jump when words come in ([pulse]), and lie flat otherwise. Motion is skipped if the phone
 * has animations turned off.
 */
class WaveBars(ctx: Context) : View(ctx) {
    private val rest = floatArrayOf(0.35f, 0.65f, 1f, 0.65f, 0.35f)
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()
    private var phase = 0f
    private var energy = 0f

    var color: Int = 0
        set(v) { field = v; paint.color = v; invalidate() }

    private val motionOn: Boolean
        get() = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f

    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 1800; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            energy = (energy * 0.96f)
            invalidate()
        }
    }

    var live = false
        set(v) {
            field = v
            if (v && motionOn && isAttachedToWindow) anim.start() else if (!v) { anim.cancel(); energy = 0f }
            invalidate()
        }

    /** Words were just heard: kick the bars up for a moment. */
    fun pulse() { energy = 1f; invalidate() }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (live && motionOn) anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        val w = width / 9f
        val maxH = height.toFloat()
        for (i in 0 until 5) {
            val wave = if (live) 0.55f + 0.45f * sin(2 * PI * (phase + i * 0.18)).toFloat() else 0.18f
            val k = (wave + energy * 0.6f).coerceIn(0.14f, 1f)
            val h = maxH * rest[i] * k
            val x = i * 2 * w
            rect.set(x, (maxH - h) / 2, x + w, (maxH + h) / 2)
            c.drawRoundRect(rect, w / 2, w / 2, paint)
        }
    }
}
