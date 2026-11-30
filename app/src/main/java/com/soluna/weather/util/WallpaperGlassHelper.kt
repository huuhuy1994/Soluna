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
import com.soluna.weather.data.model.GlassTintTone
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
        val effectiveMode = WeatherAnalyzer.resolveEffectiveGlassMode(style, isDay)

        // Scale down to Binder-safe resolution (~<= 420 KB ARGB_8888) so Android/ColorOS never drops RemoteViews updates
        val rawW = widthPx.coerceIn(160, 960)
        val rawH = heightPx.coerceIn(80, 720)
        val maxDim = 440f
        val downScale = if (rawW > maxDim || rawH > maxDim) {
            minOf(maxDim / rawW.toFloat(), maxDim / rawH.toFloat())
        } else 1f
        val w = (rawW * downScale).toInt().coerceAtLeast(80)
        val h = (rawH * downScale).toInt().coerceAtLeast(48)

        // Pure Floating Text (0% frame background, tiny 8x8 transparent bitmap if no vignette needed)
        if (effectiveMode == GlassSurfaceMode.PURE_FLOATING) {
            val shadowStrength = style.safeShadow()
            if (shadowStrength <= 0.25f) {
                return Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
            }
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            val vigPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    w * 0.5f, h * 0.5f, w * 0.66f,
                    Color.argb(((shadowStrength - 0.2f) * 48).toInt().coerceIn(0, 44), 0, 0, 0),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), vigPaint)
            return bmp
        }

        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)

        val density = context.resources.displayMetrics.density * downScale
        val radius = if (isCapsule) h / 2f else (style.safeCornerDp() * density).coerceAtMost(minOf(w, h) / 2f)
        val inset = if (style.showGlassBorder) (1.2f * density).coerceAtLeast(1.0f) else 0f
        val rect = RectF(inset, inset, w - inset, h - inset)

        val opacity = style.safeOpacity()
        val tone = style.glassTintTone ?: GlassTintTone.NEUTRAL
        val (topColor, bottomColor, accentGlow) = resolveColors(effectiveMode, tone, weatherCode, isDay, opacity)

        // 1. Borderless Base Liquid Glass Gradient
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, w * 0.35f, h.toFloat(),
                topColor, bottomColor, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, fillPaint)

        // 2. Subtle Ambient Weather Glow behind top-right hero
        val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                w * 0.84f, h * 0.22f, w * 0.52f,
                accentGlow, Color.TRANSPARENT, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, glowPaint)

        // 2.5 Adaptive Contrast Backing controlled by textShadowStrength
        val shadowBoost = ((style.safeShadow() - 0.5f) * 68f).toInt()
        if (shadowBoost > 0) {
            val contrastPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    Color.argb(shadowBoost, 0, 0, 0),
                    Color.argb((shadowBoost * 1.25f).toInt().coerceAtMost(85), 0, 0, 0),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, contrastPaint)
        }

        // 3. Soft Optical Top Sheen
        val isLight = effectiveMode == GlassSurfaceMode.FROSTED_LIGHT
        val sheenAlpha = if (isLight) {
            ((0.22f + style.blurRadius / 200f) * 255).toInt().coerceIn(36, 90)
        } else {
            ((0.05f + style.blurRadius / 340f) * 255).toInt().coerceIn(10, 32)
        }
        val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, 0f, h * 0.38f,
                Color.argb(sheenAlpha, 255, 255, 255),
                Color.argb(0, 255, 255, 255),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(rect, radius, radius, sheenPaint)

        // 4. Optional subtle hairline border
        if (style.showGlassBorder) {
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.style = Paint.Style.STROKE
                strokeWidth = (1.0f * density).coerceAtLeast(1.0f)
                shader = LinearGradient(
                    0f, 0f, 0f, h.toFloat(),
                    if (isLight) Color.argb(170, 255, 255, 255) else Color.argb(95, 255, 255, 255),
                    if (isLight) Color.argb(80, 200, 215, 232) else Color.argb(24, 255, 255, 255),
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(rect, radius, radius, borderPaint)
        }

        return bmp
    }

    private fun resolveColors(
        mode: GlassSurfaceMode,
        tone: GlassTintTone,
        code: Int,
        isDay: Boolean,
        opacity: Float
    ): Triple<Int, Int, Int> {
        val accent = when {
            !isDay -> Color.argb(46, 110, 160, 255)
            code in 95..99 -> Color.argb(48, 136, 122, 230)
            code in 51..82 -> Color.argb(52, 84, 184, 255)
            code in 0..1 -> Color.argb(56, 255, 210, 118)
            else -> Color.argb(42, 175, 205, 240)
        }

        return when (mode) {
            GlassSurfaceMode.SMOKED -> {
                val topA = (opacity * 0.68f * 255).toInt().coerceIn(82, 208)
                val botA = (opacity * 0.80f * 255).toInt().coerceIn(98, 228)
                val (c1, c2) = when (tone) {
                    GlassTintTone.NEUTRAL -> Color.argb(topA, 28, 30, 36) to Color.argb(botA, 15, 17, 22)
                    GlassTintTone.WARM -> Color.argb(topA, 38, 30, 26) to Color.argb(botA, 22, 16, 14)
                    GlassTintTone.COOL -> Color.argb(topA, 20, 30, 48) to Color.argb(botA, 11, 17, 30)
                }
                Triple(c1, c2, accent)
            }
            GlassSurfaceMode.FROSTED_LIGHT -> {
                val topA = (opacity * 0.86f * 255).toInt().coerceIn(158, 236)
                val botA = (opacity * 0.80f * 255).toInt().coerceIn(142, 224)
                val (c1, c2) = when (tone) {
                    GlassTintTone.NEUTRAL -> Color.argb(topA, 248, 249, 251) to Color.argb(botA, 232, 236, 242)
                    GlassTintTone.WARM -> Color.argb(topA, 252, 248, 243) to Color.argb(botA, 240, 232, 224)
                    GlassTintTone.COOL -> Color.argb(topA, 244, 250, 255) to Color.argb(botA, 222, 236, 250)
                }
                Triple(c1, c2, Color.argb(40, 145, 204, 255))
            }
            GlassSurfaceMode.ATMOSPHERIC -> {
                val a = (opacity * 0.86f * 255).toInt().coerceIn(115, 232)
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
                val topA = (opacity * 0.40f * 255).toInt().coerceIn(46, 132)
                val botA = (opacity * 0.52f * 255).toInt().coerceIn(60, 158)
                val (c1, c2) = when (tone) {
                    GlassTintTone.NEUTRAL -> Color.argb(topA, 30, 32, 38) to Color.argb(botA, 18, 20, 26)
                    GlassTintTone.WARM -> Color.argb(topA, 42, 32, 28) to Color.argb(botA, 24, 18, 15)
                    GlassTintTone.COOL -> Color.argb(topA, 24, 36, 54) to Color.argb(botA, 14, 22, 36)
                }
                Triple(c1, c2, accent)
            }
        }
    }
}
