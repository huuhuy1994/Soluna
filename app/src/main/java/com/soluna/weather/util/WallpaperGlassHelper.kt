package com.soluna.weather.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.soluna.weather.data.model.WidgetStyleConfig

object WallpaperGlassHelper {

    /**
     * Tạo bitmap nền Liquid Glass chuẩn ColorOS 17 cho RemoteViews:
     * - Độ mờ trong suốt theo thanh trượt trong Widget Studio
     * - Chuyển sắc nhẹ theo thời tiết thực tế (nắng, mưa, đêm)
     * - Viền bắt sáng mảnh (specular rim highlight) ở cạnh trên
     */
    fun renderLiquidGlassBitmap(
        context: Context,
        widthPx: Int,
        heightPx: Int,
        style: WidgetStyleConfig,
        weatherCode: Int,
        isDay: Boolean,
        isCapsule: Boolean = false
    ): Bitmap {
        val w = widthPx.coerceIn(160, 960)
        val h = heightPx.coerceIn(80, 720)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val density = context.resources.displayMetrics.density
        val radius = if (isCapsule) h / 2f else style.cornerRadiusDp * density
        val rect = RectF(1.5f, 1.5f, w - 1.5f, h - 1.5f)

        val alphaFill = (style.glassOpacity.coerceIn(0.18f, 0.96f) * 255).toInt()
        val (topColor, bottomColor) = resolveAtmosphericColors(weatherCode, isDay, alphaFill, style.useWallpaperGlass)

        // Base glass translucent gradient
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w * 0.65f, h.toFloat(),
                topColor, bottomColor, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        // Subtle frosted milky sheen (top half optical reflection)
        val sheenAlpha = ((0.18f + style.blurRadius / 120f) * 255).toInt().coerceIn(25, 95)
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h * 0.55f,
                Color.argb(sheenAlpha, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, sheenPaint)

        // 1px Specular Rim Border (bright top-left, soft bottom-right)
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = (1.2f * density).coerceAtLeast(2f)
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                Color.argb(175, 255, 255, 255),
                Color.argb(55, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        return bmp
    }

    private fun resolveAtmosphericColors(
        code: Int,
        isDay: Boolean,
        alpha: Int,
        wallpaperGlassMode: Boolean
    ): Pair<Int, Int> {
        if (wallpaperGlassMode) {
            return Color.argb((alpha * 0.68f).toInt(), 245, 250, 255) to
                Color.argb((alpha * 0.52f).toInt(), 180, 210, 245)
        }
        return when {
            !isDay -> Color.argb(alpha, 28, 43, 82) to Color.argb(alpha, 12, 18, 38)
            code in 95..99 -> Color.argb(alpha, 54, 65, 94) to Color.argb(alpha, 28, 34, 54)
            code in 51..82 -> Color.argb(alpha, 65, 108, 156) to Color.argb(alpha, 34, 64, 108)
            code in 45..48 -> Color.argb(alpha, 126, 152, 178) to Color.argb(alpha, 78, 103, 128)
            code == 3 -> Color.argb(alpha, 96, 140, 188) to Color.argb(alpha, 56, 94, 142)
            else -> Color.argb(alpha, 66, 168, 242) to Color.argb(alpha, 31, 98, 206)
        }
    }
}
