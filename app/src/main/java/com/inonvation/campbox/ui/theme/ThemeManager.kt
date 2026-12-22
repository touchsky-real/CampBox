package com.inonvation.campbox.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color

enum class ThemeMode { SYSTEM, LIGHT, DARK }

const val DEFAULT_CUSTOM_HUE = 148f

/**
 * 单源主题枚举：精选预设只需声明名称 + 种子色；
 * CUSTOM 搭配自定义色相滑动条（0°~360°）无级自由调色。
 */
enum class ColorTheme(
    val label: String,
    val seed: Color,
) {
    GREEN("森林绿", Color(0xFF4E6E5D)),
    BLUE("海盐蓝", Color(0xFF4A748A)),
    TEAL("青黛", Color(0xFF006874)),
    PURPLE("薰衣草", Color(0xFF6750A4)),
    PINK("樱花粉", Color(0xFFB56E7D)),
    RED("绯红", Color(0xFF9C4146)),
    ORANGE("琥珀橙", Color(0xFFA25A1C)),
    YELLOW("秋麦黄", Color(0xFF9C7A32)),
    BROWN("燕麦棕", Color(0xFF7A6654)),
    CUSTOM("自定义", Color(0xFF4E6E5D));

    companion object {
        val presets: List<ColorTheme> = entries.filter { it != CUSTOM }
    }
}

class ThemePreferences(context: Context) {
    private val prefs = context.getSharedPreferences("theme_prefs", Context.MODE_PRIVATE)

    fun getThemeMode(): ThemeMode = try {
        ThemeMode.valueOf(prefs.getString(KEY_MODE, ThemeMode.SYSTEM.name) ?: ThemeMode.SYSTEM.name)
    } catch (_: Exception) {
        ThemeMode.SYSTEM
    }

    fun setThemeMode(mode: ThemeMode) {
        prefs.edit().putString(KEY_MODE, mode.name).apply()
    }

    fun getColorTheme(): ColorTheme = try {
        ColorTheme.valueOf(prefs.getString(KEY_COLOR_THEME, ColorTheme.GREEN.name) ?: ColorTheme.GREEN.name)
    } catch (_: Exception) {
        ColorTheme.GREEN
    }

    fun setColorTheme(theme: ColorTheme) {
        prefs.edit().putString(KEY_COLOR_THEME, theme.name).apply()
    }

    fun getCustomHue(): Float =
        prefs.getFloat(KEY_CUSTOM_HUE, DEFAULT_CUSTOM_HUE).let { if (it.isNaN()) DEFAULT_CUSTOM_HUE else it.coerceIn(0f, 360f) }

    fun setCustomHue(hue: Float) {
        prefs.edit().putFloat(KEY_CUSTOM_HUE, hue.coerceIn(0f, 360f)).apply()
    }

    private companion object {
        private const val KEY_MODE = "theme_mode"
        private const val KEY_COLOR_THEME = "color_theme"
        private const val KEY_CUSTOM_HUE = "custom_hue"
    }
}
