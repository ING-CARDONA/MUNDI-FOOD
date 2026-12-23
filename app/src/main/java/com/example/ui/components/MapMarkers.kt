package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import com.example.R
import kotlin.math.roundToInt

/**
 * Generates crisp, density-aware map marker drawables for MUNDI FOOD:
 * - User marker: circular app logo badge with mint halo & emerald border.
 * - Establishment marker: solid brand-green teardrop pin (brighter/larger when selected).
 */
object MapMarkers {

    private const val COLOR_EMERALD_PRIMARY = 0xFF0E6B47.toInt()
    private const val COLOR_EMERALD_DEEP = 0xFF08422B.toInt()
    private const val COLOR_EMERALD_BRIGHT = 0xFF28B478.toInt()
    private const val COLOR_OPEN_GREEN = 0xFF16A34A.toInt()

    fun createUserLogoMarker(context: Context): Drawable {
        val density = context.resources.displayMetrics.density
        val sizePx = (56f * density).roundToInt().coerceAtLeast(56)
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cx = sizePx / 2f
        val cy = sizePx / 2f

        // Soft translucent mint outer halo to stand out clearly as user location
        val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(68, 0x28, 0xB4, 0x78)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, sizePx * 0.48f, haloPaint)

        // Subtle emerald halo ring
        val haloStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(140, 0x0E, 0x6B, 0x47)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * density
        }
        canvas.drawCircle(cx, cy, sizePx * 0.45f, haloStrokePaint)

        // Badge core radius
        val outerRadius = sizePx * 0.36f
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(85, 0, 0, 0)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy + 2f * density, outerRadius, shadowPaint)

        // Solid emerald outer ring
        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_EMERALD_PRIMARY
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, outerRadius, ringPaint)

        // Thin white separator ring
        val whiteRingRadius = outerRadius - 3f * density
        val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, whiteRingRadius, whitePaint)

        // App logo clipped to inner circle
        val logoRadius = whiteRingRadius - 1.5f * density
        val logoDiameter = (logoRadius * 2f).roundToInt().coerceAtLeast(16)
        val rawLogo = runCatching {
            BitmapFactory.decodeResource(context.resources, R.drawable.mundi_food_logo)
        }.getOrNull()

        if (rawLogo != null) {
            val scaled = cropCenterSquare(rawLogo, logoDiameter)
            val shader = BitmapShader(scaled, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            val matrix = android.graphics.Matrix().apply {
                postTranslate(cx - logoRadius, cy - logoRadius)
            }
            shader.setLocalMatrix(matrix)
            val logoPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                this.shader = shader
            }
            canvas.drawCircle(cx, cy, logoRadius, logoPaint)
            if (scaled !== rawLogo) {
                scaled.recycle()
            }
            rawLogo.recycle()
        } else {
            val fallbackFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_EMERALD_BRIGHT
                style = Paint.Style.FILL
            }
            canvas.drawCircle(cx, cy, logoRadius, fallbackFill)
            val fallbackIcon = ContextCompat.getDrawable(context, R.mipmap.ic_launcher_round)
            fallbackIcon?.setBounds(
                (cx - logoRadius).roundToInt(),
                (cy - logoRadius).roundToInt(),
                (cx + logoRadius).roundToInt(),
                (cy + logoRadius).roundToInt()
            )
            fallbackIcon?.draw(canvas)
        }

        return BitmapDrawable(context.resources, bitmap)
    }

    fun createGreenEstablishmentPin(context: Context, isSelected: Boolean): Drawable {
        val density = context.resources.displayMetrics.density
        val widthDp = if (isSelected) 44f else 34f
        val heightDp = if (isSelected) 54f else 42f
        val widthPx = (widthDp * density).roundToInt().coerceAtLeast(32)
        val heightPx = (heightDp * density).roundToInt().coerceAtLeast(40)

        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val cx = widthPx / 2f
        val headRadius = widthPx * 0.36f
        val headCy = headRadius + 3f * density
        val tipY = heightPx - 3f * density

        // Ground shadow ellipse directly beneath pin tip
        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(if (isSelected) 95 else 70, 0x08, 0x42, 0x2B)
            style = Paint.Style.FILL
        }
        val shadowRect = RectF(
            cx - widthPx * 0.22f,
            tipY - 2.5f * density,
            cx + widthPx * 0.22f,
            tipY + 2.2f * density
        )
        canvas.drawOval(shadowRect, shadowPaint)

        // Sleek teardrop pin path anchored at (cx, tipY)
        val pinPath = Path().apply {
            val left = cx - headRadius
            val right = cx + headRadius
            val top = headCy - headRadius
            val bottom = headCy + headRadius
            arcTo(RectF(left, top, right, bottom), 145f, 250f, false)
            cubicTo(
                cx + headRadius * 0.65f, headCy + headRadius * 1.1f,
                cx + headRadius * 0.22f, tipY - heightPx * 0.14f,
                cx, tipY
            )
            cubicTo(
                cx - headRadius * 0.22f, tipY - heightPx * 0.14f,
                cx - headRadius * 0.65f, headCy + headRadius * 1.1f,
                (cx + headRadius * kotlin.math.cos(Math.toRadians(145.0))).toFloat(),
                (headCy + headRadius * kotlin.math.sin(Math.toRadians(145.0))).toFloat()
            )
            close()
        }

        // Completely green gradient fill using MUNDI FOOD emerald palette
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            shader = LinearGradient(
                cx,
                headCy - headRadius,
                cx,
                tipY,
                if (isSelected) COLOR_EMERALD_BRIGHT else COLOR_OPEN_GREEN,
                COLOR_EMERALD_PRIMARY,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawPath(pinPath, fillPaint)

        // Crisp deep-green border so the solid green pin pops against any map terrain
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isSelected) COLOR_EMERALD_DEEP else COLOR_EMERALD_DEEP
            style = Paint.Style.STROKE
            strokeWidth = (if (isSelected) 2.2f else 1.5f) * density
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(pinPath, borderPaint)

        // Subtle inner green tone dot (stays 100% green as requested)
        val innerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (isSelected) 0xFF0E6B47.toInt() else 0xFF08422B.toInt()
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, headCy, headRadius * 0.36f, innerDotPaint)

        val glossyHighlight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(65, 0xC8, 0xF4, 0xD5)
            style = Paint.Style.FILL
        }
        canvas.drawCircle(
            cx - headRadius * 0.32f,
            headCy - headRadius * 0.32f,
            headRadius * 0.22f,
            glossyHighlight
        )

        return BitmapDrawable(context.resources, bitmap)
    }

    private fun cropCenterSquare(source: Bitmap, targetSize: Int): Bitmap {
        val minEdge = minOf(source.width, source.height)
        val startX = (source.width - minEdge) / 2
        val startY = (source.height - minEdge) / 2
        val squared = Bitmap.createBitmap(source, startX, startY, minEdge, minEdge)
        val scaled = Bitmap.createScaledBitmap(squared, targetSize, targetSize, true)
        if (squared !== source && squared !== scaled) {
            squared.recycle()
        }
        return scaled
    }
}
