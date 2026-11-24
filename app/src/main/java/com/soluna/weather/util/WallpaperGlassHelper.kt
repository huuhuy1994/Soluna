package com.soluna.weather.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.soluna.weather.data.model.GlassSurfaceMode
import com.soluna.weather.data.model.WidgetStyleConfig
import com.soluna.weather.domain.WeatherAnalyzer

object WallpaperGlassHelper {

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
        val effectiveMode = WeatherAnalyzer.resolveEffectiveGlassMode(style, isDay)

        // Pure Floating Text (0% frame background, only ultra-soft legibility vignette if shadow > 0)
        if (effectiveMode == GlassSurfaceMode.PURE_FLOATING) {
            val shadowStrength = style.textShadowStrength.coerceIn(0f, 1f)
            if (shadowStrength > 0.15f) {
                val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = RadialGradient(
                        w * 0.5f, h * 0.5f, w * 0.68f,
                        Color.argb((shadowStrength * 52).toInt(), 0, 0, 0),
                        Color.TRANSPARENT,
                        Shader.TileMode.CLAMP
                    )
                }
                canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vigPaint)
            }
            return bmp
        }

        val density = context.resources.displayMetrics.density
        val radius = if (isCapsule) h / 2f else style.cornerRadiusDp * density
        val inset = (1.2f * density).coerceAtLeast(1.5f)
        val rect = RectF(inset, inset, w - inset, h - inset)

        val opacity = style.glassOpacity.coerceIn(0.32f, 0.96f)
        val (topColor, bottomColor, accentGlow) = resolveColors(effectiveMode, weatherCode, isDay, opacity)

        // 1. Base Liquid Glass Gradient
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w * 0.4f, h.toFloat(),
                topColor, bottomColor, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        // 2. Ambient Weather Glow behind top-right hero
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.84f, h * 0.24f, w * 0.55f,
                accentGlow, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, glowPaint)

        // 3. Delicate Specular Top Sheen
        val isLight = effectiveMode == GlassSurfaceMode.FROSTED_LIGHT
        val sheenAlpha = if (isLight) {
            ((0.28f + style.blurRadius / 180f) * 255).toInt().coerceIn(45, 110)
        } else {
            ((0.08f + style.blurRadius / 260f) * 255).toInt().coerceIn(16, 48)
        }
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h * 0.42f,
                Color.argb(sheenAlpha, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, sheenPaint)

        // 4. Razor-thin ColorOS 17 Specular Rim Border
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.style = Paint.Style.STROKE
            strokeWidth = (1.1f * density).coerceAtLeast(1.8f)
            shader = LinearGradient(
                0f, 0f, 0f, h.toFloat(),
                if (isLight) Color.argb(230, 255, 255, 255) else Color.argb(168, 255, 255, 255),
                if (isLight) Color.argb(120, 210, 224, 240) else Color.argb(48, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, borderPaint)

        return bmp
    }

    private fun resolveColors(
        mode: GlassSurfaceMode,
        code: Int,
        isDay: Boolean,
        opacity: Float
    ): Triple<Int, Int, Int> {
        val accent = when {
            !isDay -> Color.argb(65, 92, 148, 255)
            code in 95..99 -> Color.argb(65, 136, 122, 230)
            code in 51..82 -> Color.argb(72, 74, 178, 255)
            code in 0..1 -> Color.argb(75, 255, 206, 102)
            else -> Color.argb(62, 120, 196, 255)
        }

        return when (mode) {
            GlassSurfaceMode.SMOKED -> {
                val topA = (opacity * 0.72f * 255).toInt().coerceIn(95, 218)
                val botA = (opacity * 0.85f * 255).toInt().coerceIn(115, 236)
                Triple(Color.argb(topA, 20, 30, 48), Color.argb(botA, 11, 17, 30), accent)
            }
            GlassSurfaceMode.FROSTED_LIGHT -> {
                val topA = (opacity * 0.88f * 255).toInt().coerceIn(165, 240)
                val botA = (opacity * 0.82f * 255).toInt().coerceIn(148, 228)
                Triple(
                    Color.argb(topA, 246, 250, 255),
                    Color.argb(botA, 224, 236, 248),
                    Color.argb(55, 130, 198, 255)
                )
            }
            GlassSurfaceMode.ATMOSPHERIC -> {
                val a = (opacity * 0.88f * 255).toInt().coerceIn(120, 235)
                val (c1, c2) = when {
                    !isDay -> Color.argb(a, 18, 30, 62) to Color.argb(a, 9, 14, 30)
                    code in 95..99 -> Color.argb(a, 38, 48, 74) to Color.argb(a, 20, 26, 44)
                    code in 51..82 -> Color.argb(a, 34, 68, 112) to Color.argb(a, 19, 40, 74)
                    code in 45..48 -> Color.argb(a, 62, 82, 104) to Color.argb(a, 38, 52, 70)
                    code == 3 -> Color.argb(a, 46, 76, 114) to Color.argb(a, 24, 46, 78)
                    else -> Color.argb(a, 30, 104, 186) to Color.argb(a, 17, 56, 128)
                }
                Triple(c1, c2, accent)
            }
            GlassSurfaceMode.CRYSTAL, GlassSurfaceMode.PURE_FLOATING -> {
                val topA = (opacity * 0.44f * 255).toInt().coerceIn(55, 145)
                val botA = (opacity * 0.56f * 255).toInt().coerceIn(72, 170)
                Triple(Color.argb(topA, 28, 38, 56), Color.argb(botA, 16, 22, 36), accent)
            }
        }
    }
}
