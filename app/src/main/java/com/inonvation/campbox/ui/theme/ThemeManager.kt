package com.inonvation.campbox.ui.theme

import android.content.Context
import androidx.compose.ui.graphics.Color

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/**
 * 单源主题枚举：新增配色只需增加一条枚举（名称 + 种子色），
 * 浅色/深色整套 ColorScheme 均由 Theme.kt 中的统一色板生成器派生。
 */
enum class ColorTheme(
    val label: String,
    val seed: Color,
) {
    GREEN("绿色", Color(0xFF4E6E5D)),
    PINK("粉色", Color(0xFFB56E7D)),
    YELLOW("黄色", Color(0xFF9C7A32)),
    BLUE("蓝色", Color(0xFF4A748A)),
    BROWN("棕色", Color(0xFF7A6654)),
    PURPLE("紫色", Color(0xFF6750A4)),
    ORANGE("橙色", Color(0xFFA25A1C)),
    TEAL("青色", Color(0xFF006874)),
    RED("红色", Color(0xFF9C4146)),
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

    private companion object {
        private const val KEY_MODE = "theme_mode"
        private const val KEY_COLOR_THEME = "color_theme"
    }
}
