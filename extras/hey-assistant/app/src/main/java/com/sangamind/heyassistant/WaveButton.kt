package com.sangamind.heyassistant

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin

/**
 * The big listen button: the app icon's five sound bars in a circle. Off, the bars rest low on
 * an outlined disc. Listening, the disc fills orange, the bars move and rings pulse outwards.
 */
class WaveButton(ctx: Context) : View(ctx) {
    private val accent = Color.parseColor("#FF7A2F")
    private val disc = Color.parseColor("#1A1F3D")
    private val restHeights = floatArrayOf(0.30f, 0.55f, 0.80f, 0.55f, 0.30f)

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val bar = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    private var phase = 0f
    private val anim = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = 2400; repeatCount = ValueAnimator.INFINITE; interpolator = LinearInterpolator()
        addUpdateListener { phase = it.animatedValue as Float; invalidate() }
    }

    var listening = false
        set(v) {
            field = v
            if (v && isAttachedToWindow) anim.start() else if (!v) anim.cancel()
            contentDescription = if (v) "Stop listening" else "Start listening"
            invalidate()
        }

    init { isClickable = true; isFocusable = true; contentDescription = "Start listening" }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); if (listening) anim.start() }
    override fun onDetachedFromWindow() { anim.cancel(); super.onDetachedFromWindow() }

    override fun onDraw(c: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val outer = min(width, height) / 2f
        val r = outer * 0.62f
        val d = resources.displayMetrics.density

        // Soft glow behind the disc.
        glow.shader = RadialGradient(cx, cy, outer,
            intArrayOf(Color.argb(if (listening) 90 else 40, 255, 122, 47), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        c.drawCircle(cx, cy, outer, glow)

        // Pulse rings moving outwards while listening.
        if (listening) {
            for (k in 0 until 2) {
                val t = (phase * 2 + k * 0.5f) % 1f
                stroke.strokeWidth = 2 * d
                stroke.color = Color.argb((140 * (1 - t)).toInt(), 255, 122, 47)
                c.drawCircle(cx, cy, r + (outer - r) * t, stroke)
            }
        }

        // Disc.
        fill.color = if (listening) accent else disc
        c.drawCircle(cx, cy, r, fill)
        if (!listening) {
            stroke.strokeWidth = 3 * d; stroke.color = accent
            c.drawCircle(cx, cy, r - 1.5f * d, stroke)
        }

        // Five rounded bars.
        val w = r * 0.13f
        val gap = r * 0.11f
        val maxH = r * 0.95f
        bar.color = if (listening) Color.WHITE else accent
        for (i in 0 until 5) {
            val wobble = if (listening) 0.55f + 0.45f * sin(2 * PI * (phase * 2 + i * 0.17)).toFloat() else 0.55f
            val h = maxH * restHeights[i] * wobble.coerceAtLeast(0.25f)
            val x = cx + (i - 2) * (w + gap)
            rect.set(x - w / 2, cy - h / 2, x + w / 2, cy + h / 2)
            c.drawRoundRect(rect, w / 2, w / 2, bar)
        }
    }
}
