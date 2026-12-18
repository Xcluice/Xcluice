package com.xcluice.app.tg

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.View
import coil.ImageLoader
import coil.decode.SvgDecoder
import coil.request.ImageRequest
import com.xcluice.app.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TgBackDrawable(private val close: Boolean = false) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = TgTheme.dpf(2f)
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }
    var iconColor: Int = Color.WHITE
        set(v) { field = v; paint.color = v; invalidateSelf() }

    override fun draw(canvas: Canvas) {
        val cx = bounds.centerX().toFloat()
        val cy = bounds.centerY().toFloat()
        canvas.save()
        canvas.translate(cx, cy)
        val d = TgTheme.dpf(1f)
        if (close) {
            val r = d * 6.5f
            canvas.drawLine(-r, -r, r, r, paint)
            canvas.drawLine(-r, r, r, -r, paint)
        } else {
            canvas.drawLine(-d * 7.5f, 0f, d * 8f, 0f, paint)
            canvas.drawLine(-d * 7.5f, 0f, -d * 1.2f, -d * 6.3f, paint)
            canvas.drawLine(-d * 7.5f, 0f, -d * 1.2f, d * 6.3f, paint)
        }
        canvas.restore()
    }

    override fun getIntrinsicWidth(): Int = TgTheme.dp(24f)
    override fun getIntrinsicHeight(): Int = TgTheme.dp(24f)
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { paint.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSPARENT
}

class TgMenuDrawable : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = TgTheme.dpf(2f)
        strokeCap = Paint.Cap.ROUND
        color = Color.WHITE
    }
    var iconColor: Int = Color.WHITE
        set(v) { field = v; paint.color = v; invalidateSelf() }

    override fun draw(canvas: Canvas) {
        val cx = bounds.centerX().toFloat()
        val cy = bounds.centerY().toFloat()
        val half = TgTheme.dpf(9f)
        val dy = TgTheme.dpf(5.5f)
        canvas.drawLine(cx - half, cy - dy, cx + half, cy - dy, paint)
        canvas.drawLine(cx - half, cy, cx + half, cy, paint)
        canvas.drawLine(cx - half, cy + dy, cx + half, cy + dy, paint)
    }

    override fun getIntrinsicWidth(): Int = TgTheme.dp(24f)
    override fun getIntrinsicHeight(): Int = TgTheme.dp(24f)
    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { paint.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSPARENT
}

class TgAvatarDrawable(name: String, key: String) : Drawable() {
    private val grad = TgTheme.avatarGradientFor(key)
    private val initials: String = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.let { parts ->
        when {
            parts.isEmpty() -> "?"
            parts.size == 1 -> parts[0].take(1).uppercase()
            else -> (parts.first().take(1) + parts.last().take(1)).uppercase()
        }
    }
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        bgPaint.shader = LinearGradient(
            0f, bounds.top.toFloat(), 0f, bounds.bottom.toFloat(),
            grad[0], grad[1], Shader.TileMode.CLAMP
        )
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val r = minOf(b.width(), b.height()) / 2f
        val cx = b.exactCenterX()
        val cy = b.exactCenterY()
        canvas.drawCircle(cx, cy, r, bgPaint)
        textPaint.textSize = r * 0.82f
        val fm = textPaint.fontMetrics
        val ty = cy - (fm.ascent + fm.descent) / 2f
        canvas.drawText(initials, cx, ty, textPaint)
    }

    override fun setAlpha(alpha: Int) { bgPaint.alpha = alpha; textPaint.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { bgPaint.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSPARENT
}

class TgMessageDrawable(
    var isOut: Boolean,
    var hasTail: Boolean = true,
    var isSelected: Boolean = false
) : Drawable() {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val rect = RectF()

    override fun draw(canvas: Canvas) {
        val b = bounds
        val w = b.width().toFloat()
        val h = b.height().toFloat()
        if (w <= 0f || h <= 0f) return

        val tailW = TgTheme.dpf(6f)
        val r = minOf(TgTheme.dpf(17f), h / 2f, (w - tailW) / 2f)
        val rSmall = minOf(TgTheme.dpf(6f), r)

        val left = if (!isOut) tailW else 0f
        val right = if (isOut) w - tailW else w
        val top = 0f
        val bottom = h - TgTheme.dpf(1f)

        path.reset()
        if (hasTail) {
            if (isOut) {
                path.moveTo(left + r, top)
                path.lineTo(right - r, top)
                path.quadTo(right, top, right, top + r)
                path.lineTo(right, bottom - TgTheme.dpf(8f))
                path.cubicTo(right, bottom - TgTheme.dpf(2.5f), right + TgTheme.dpf(2.4f), bottom - TgTheme.dpf(0.4f), w, bottom)
                path.cubicTo(right + TgTheme.dpf(1.2f), bottom + TgTheme.dpf(0.3f), right - TgTheme.dpf(2.5f), bottom - TgTheme.dpf(0.5f), right - TgTheme.dpf(6f), bottom - TgTheme.dpf(2.2f))
                path.quadTo(right - TgTheme.dpf(9f), bottom, right - TgTheme.dpf(14f), bottom)
                path.lineTo(left + r, bottom)
                path.quadTo(left, bottom, left, bottom - r)
                path.lineTo(left, top + r)
                path.quadTo(left, top, left + r, top)
                path.close()
            } else {
                path.moveTo(left + r, top)
                path.lineTo(right - r, top)
                path.quadTo(right, top, right, top + r)
                path.lineTo(right, bottom - r)
                path.quadTo(right, bottom, right - r, bottom)
                path.lineTo(left + TgTheme.dpf(14f), bottom)
                path.quadTo(left + TgTheme.dpf(9f), bottom, left + TgTheme.dpf(6f), bottom - TgTheme.dpf(2.2f))
                path.cubicTo(left + TgTheme.dpf(2.5f), bottom - TgTheme.dpf(0.5f), left - TgTheme.dpf(1.2f), bottom + TgTheme.dpf(0.3f), 0f, bottom)
                path.cubicTo(left - TgTheme.dpf(2.4f), bottom - TgTheme.dpf(0.4f), left, bottom - TgTheme.dpf(2.5f), left, bottom - TgTheme.dpf(8f))
                path.lineTo(left, top + r)
                path.quadTo(left, top, left + r, top)
                path.close()
            }
        } else {
            val radii = if (isOut) {
                floatArrayOf(r, r, r, r, rSmall, rSmall, r, r)
            } else {
                floatArrayOf(r, r, r, r, r, r, rSmall, rSmall)
            }
            rect.set(left, top, right, bottom)
            path.addRoundRect(rect, radii, Path.Direction.CW)
        }

        shadowPaint.color = TgTheme.chatBubbleShadow
        canvas.save()
        canvas.translate(0f, TgTheme.dpf(0.8f))
        canvas.drawPath(path, shadowPaint)
        canvas.restore()

        paint.color = when {
            isOut && isSelected -> TgTheme.chatOutBubbleSelected
            isOut -> TgTheme.chatOutBubble
            isSelected -> TgTheme.chatInBubbleSelected
            else -> TgTheme.chatInBubble
        }
        canvas.drawPath(path, paint)
    }

    override fun setAlpha(alpha: Int) { paint.alpha = alpha }
    override fun setColorFilter(cf: ColorFilter?) { paint.colorFilter = cf }
    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSPARENT
}

class TgChatWallpaperView(ctx: Context) : View(ctx) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private var shader: BitmapShader? = null

    companion object {
        @Volatile private var cachedPattern: Bitmap? = null
        @Volatile private var loading = false
    }

    init {
        ensurePattern(ctx.applicationContext)
    }

    private fun ensurePattern(appCtx: Context) {
        if (cachedPattern != null || loading) return
        loading = true
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val loader = ImageLoader.Builder(appCtx)
                    .components { add(SvgDecoder.Factory()) }
                    .build()
                val req = ImageRequest.Builder(appCtx)
                    .data(R.raw.tg_default_pattern)
                    .size(560, 560)
                    .allowHardware(false)
                    .build()
                val res = loader.execute(req)
                val bmp = (res.drawable as? BitmapDrawable)?.bitmap
                if (bmp != null) {
                    cachedPattern = bmp
                    post {
                        shader = null
                        invalidate()
                    }
                }
            } catch (_: Throwable) {
            } finally {
                loading = false
            }
        }
    }

    override fun onDraw(canvas: Canvas) {
        canvas.drawColor(TgTheme.chatWallpaper)
        val bmp = cachedPattern ?: return
        if (shader == null) {
            shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
            paint.shader = shader
        }
        paint.colorFilter = PorterDuffColorFilter(TgTheme.chatPatternTint, PorterDuff.Mode.SRC_IN)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
    }
}
