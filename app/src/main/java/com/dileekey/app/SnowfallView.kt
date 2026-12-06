package com.dileekey.app

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.view.MotionEvent
import android.view.View
import kotlin.math.sin
import kotlin.random.Random

class SnowfallView(context: Context) : View(context) {

    private data class Flake(
        var x: Float,
        var y: Float,
        var radius: Float,
        var speedY: Float,
        var driftPhase: Float,
        var driftAmp: Float,
        var alpha: Int
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }

    private val flakes = mutableListOf<Flake>()
    private var w = 0
    private var h = 0
    private var active = false

    init {
        isClickable = false
        isFocusable = false
    }

    fun setSnowEnabled(enabled: Boolean) {
        active = enabled
        visibility = if (enabled) VISIBLE else GONE
        if (enabled) {
            post { postInvalidateOnAnimation() }
        }
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (active && visibility == VISIBLE) {
            post { postInvalidateOnAnimation() }
        }
    }

    override fun onTouchEvent(event: MotionEvent?): Boolean = false

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        this.w = w
        this.h = h
        if (w > 0 && h > 0 && flakes.isEmpty()) {
            repeat(34) {
                flakes.add(randomFlake(randomY = true))
            }
        }
    }

    private fun randomFlake(randomY: Boolean): Flake {
        val density = resources.displayMetrics.density
        return Flake(
            x = Random.nextFloat() * w.coerceAtLeast(1),
            y = if (randomY) Random.nextFloat() * h.coerceAtLeast(1) else -Random.nextFloat() * 30f,
            radius = (1.6f + Random.nextFloat() * 2.8f) * density,
            speedY = (0.7f + Random.nextFloat() * 1.4f) * density,
            driftPhase = Random.nextFloat() * 6.28f,
            driftAmp = (0.4f + Random.nextFloat() * 0.8f) * density,
            alpha = Random.nextInt(95, 205)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!active || w <= 0 || h <= 0) return

        for (f in flakes) {
            paint.alpha = f.alpha
            canvas.drawCircle(f.x, f.y, f.radius, paint)

            f.y += f.speedY
            f.driftPhase += 0.03f
            f.x += sin(f.driftPhase) * f.driftAmp

            if (f.y > h + f.radius) {
                val reset = randomFlake(randomY = false)
                f.x = reset.x
                f.y = reset.y
                f.radius = reset.radius
                f.speedY = reset.speedY
                f.alpha = reset.alpha
            }
            if (f.x < -10f) f.x = w + 10f
            if (f.x > w + 10f) f.x = -10f
        }

        if (isShown) {
            postInvalidateOnAnimation()
        }
    }
}
