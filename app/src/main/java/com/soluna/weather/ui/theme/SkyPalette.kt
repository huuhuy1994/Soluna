package com.soluna.weather.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.abs

enum class SkyScene { CLEAR, CLOUDY, FOG, RAIN, STORM, SNOW }

/**
 * Bầu trời của toàn app, tính từ mã thời tiết và vị trí thật của mặt trời.
 * Các màu được chọn để chữ trắng luôn đọc được, kể cả giữa trưa nắng.
 */
@Immutable
data class SkyState(
    val top: Color,
    val middle: Color,
    val bottom: Color,
    val scene: SkyScene,
    val isNight: Boolean,
    /** 0 = bình minh, 1 = hoàng hôn; ngoài khoảng 0..1 là ban đêm. */
    val sunProgress: Float
) {
    val colors: List<Color> get() = listOf(top, middle, bottom)
}

object SkyPalette {
    private val ClearNight = Triple(Color(0xFF060B1D), Color(0xFF0F1B3F), Color(0xFF1C2D5C))
    private val ClearDay = Triple(Color(0xFF0B4A9E), Color(0xFF1B65BC), Color(0xFF2C71BC))
    private val Dawn = Triple(Color(0xFF1A2C62), Color(0xFF5B4A86), Color(0xFFAB6160))
    private val Dusk = Triple(Color(0xFF17224F), Color(0xFF663C75), Color(0xFFB2584C))
    private val CloudyDay = Triple(Color(0xFF2F4A69), Color(0xFF436281), Color(0xFF557594))
    private val CloudyNight = Triple(Color(0xFF0A101F), Color(0xFF172239), Color(0xFF273651))
    private val FogDay = Triple(Color(0xFF425160), Color(0xFF566775), Color(0xFF61727F))
    private val FogNight = Triple(Color(0xFF10161F), Color(0xFF1F2933), Color(0xFF303C48))
    private val RainDay = Triple(Color(0xFF1A2D44), Color(0xFF2A4560), Color(0xFF3B5B79))
    private val RainNight = Triple(Color(0xFF070D19), Color(0xFF111D2F), Color(0xFF1E2E45))
    private val Storm = Triple(Color(0xFF11152A), Color(0xFF232844), Color(0xFF383C60))
    private val SnowDay = Triple(Color(0xFF3F5878), Color(0xFF546D8E), Color(0xFF5B7492))
    private val SnowNight = Triple(Color(0xFF0D1526), Color(0xFF1C2943), Color(0xFF2E3E5E))

    fun sceneOf(code: Int): SkyScene = when (code) {
        in 95..99 -> SkyScene.STORM
        in 51..67, in 80..82 -> SkyScene.RAIN
        in 71..77, 85, 86 -> SkyScene.SNOW
        45, 48 -> SkyScene.FOG
        3 -> SkyScene.CLOUDY
        else -> SkyScene.CLEAR
    }

    fun resolve(weatherCode: Int, isDay: Boolean, sunProgress: Float?): SkyState {
        val scene = sceneOf(weatherCode)
        val progress = sunProgress ?: if (isDay) 0.5f else 1.5f
        // 0 = giữa đêm, 1 = ban ngày hẳn; chuyển dần quanh bình minh và hoàng hôn
        val daylight = when {
            progress <= -TWILIGHT || progress >= 1f + TWILIGHT -> 0f
            progress in TWILIGHT..(1f - TWILIGHT) -> 1f
            progress < 0.5f -> (progress + TWILIGHT) / (2 * TWILIGHT)
            else -> (1f + TWILIGHT - progress) / (2 * TWILIGHT)
        }.coerceIn(0f, 1f)

        val (day, night) = when (scene) {
            SkyScene.CLEAR -> ClearDay to ClearNight
            SkyScene.CLOUDY -> CloudyDay to CloudyNight
            SkyScene.FOG -> FogDay to FogNight
            SkyScene.RAIN -> RainDay to RainNight
            SkyScene.STORM -> Storm to Storm
            SkyScene.SNOW -> SnowDay to SnowNight
        }
        var sky = mix(night, day, daylight)

        // Ráng màu bình minh / hoàng hôn, mây càng dày càng nhạt
        val glow = 1f - abs(daylight - 0.5f) * 2f
        val strength = when (scene) {
            SkyScene.CLEAR -> 1f
            SkyScene.CLOUDY -> 0.35f
            else -> 0f
        } * glow
        if (strength > 0f) sky = mix(sky, if (progress < 0.5f) Dawn else Dusk, strength)

        return SkyState(sky.first, sky.second, sky.third, scene, daylight < 0.5f, progress)
    }

    private const val TWILIGHT = 0.07f

    private fun mix(a: Triple<Color, Color, Color>, b: Triple<Color, Color, Color>, t: Float) =
        Triple(lerp(a.first, b.first, t), lerp(a.second, b.second, t), lerp(a.third, b.third, t))
}
