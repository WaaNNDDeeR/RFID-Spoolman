package com.example.rfidspoolman

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.SweepGradient
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

class ColorWheelView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onColorSelected: ((Int) -> Unit)? = null
    var onColorChanged: ((Int) -> Unit)? = null

    private var hue = 0f
    private var saturation = 0f
    private var brightness = 1f

    private var centerX = 0f
    private var centerY = 0f
    private var radius = 0f

    private val wheelPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = Color.parseColor("#475569")
    }
    private val selectorOuterPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        color = Color.WHITE
    }
    private val selectorInnerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2.5f
        color = Color.BLACK
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        centerX = w / 2f
        centerY = h / 2f
        radius = (min(w, h) / 2f) - 18f
        if (radius <= 0f) return

        val colors = intArrayOf(
            Color.RED, Color.MAGENTA, Color.BLUE,
            Color.CYAN, Color.GREEN, Color.YELLOW, Color.RED
        )
        wheelPaint.shader = SweepGradient(centerX, centerY, colors, null)

        val radialShader = android.graphics.RadialGradient(
            centerX, centerY, radius,
            Color.WHITE, Color.TRANSPARENT,
            android.graphics.Shader.TileMode.CLAMP
        )
        shadePaint.shader = radialShader
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (radius <= 0f) return

        val oval = RectF(centerX - radius, centerY - radius, centerX + radius, centerY + radius)
        canvas.drawOval(oval, wheelPaint)
        canvas.drawOval(oval, shadePaint)

        val darkAlpha = ((1f - brightness) * 255).toInt().coerceIn(0, 255)
        if (darkAlpha > 0) {
            val dimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(darkAlpha, 0, 0, 0)
            }
            canvas.drawOval(oval, dimPaint)
        }

        canvas.drawOval(oval, borderPaint)

        val angleRad = Math.toRadians(-hue.toDouble())
        val dist = saturation * radius
        val selX = centerX + (cos(angleRad) * dist).toFloat()
        val selY = centerY + (sin(angleRad) * dist).toFloat()

        canvas.drawCircle(selX, selY, 15f, selectorInnerPaint)
        canvas.drawCircle(selX, selY, 13f, selectorOuterPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.action) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_MOVE -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                val dx = event.x - centerX
                val dy = event.y - centerY
                val dist = hypot(dx, dy)
                var angle = Math.toDegrees(atan2(-dy.toDouble(), dx.toDouble())).toFloat()
                if (angle < 0f) angle += 360f
                hue = angle
                saturation = (dist / radius).coerceIn(0f, 1f)
                invalidate()
                val c = getCurrentColor()
                onColorSelected?.invoke(c)
                onColorChanged?.invoke(c)
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
            }
        }
        return super.onTouchEvent(event)
    }

    fun setBrightness(value: Float) {
        brightness = value.coerceIn(0.05f, 1f)
        invalidate()
        val c = getCurrentColor()
        onColorSelected?.invoke(c)
        onColorChanged?.invoke(c)
    }

    fun setColor(color: Int) {
        val hsv = FloatArray(3)
        Color.colorToHSV(color, hsv)
        hue = hsv[0]
        saturation = hsv[1]
        brightness = hsv[2].coerceAtLeast(0.05f)
        invalidate()
    }

    fun getCurrentColor(): Int {
        return Color.HSVToColor(floatArrayOf(hue, saturation, brightness))
    }
}
