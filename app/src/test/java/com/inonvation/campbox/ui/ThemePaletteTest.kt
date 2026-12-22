package com.inonvation.campbox.ui

import androidx.compose.ui.graphics.Color
import com.inonvation.campbox.ui.theme.ColorTheme
import com.inonvation.campbox.ui.theme.colorSchemeForTheme
import com.inonvation.campbox.ui.theme.contrastRatio
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ThemePaletteTest {
    @Test
    fun `所有主题在浅色和深色模式下均满足统一风格与WCAG可读对比度`() {
        for (theme in ColorTheme.entries) {
            val light = colorSchemeForTheme(theme, darkTheme = false)
            assertEquals(Color.White, light.surface, "${theme.name} 浅色卡片应统一为纯白")
            assertEquals(Color.White, light.onPrimary, "${theme.name} 浅色主按钮文字应统一为白色")
            assertTrue(
                contrastRatio(light.primary, light.onPrimary) >= 4.5f,
                "${theme.name} 浅色 primary/onPrimary 对比度不足",
            )
            assertTrue(
                contrastRatio(light.primaryContainer, light.onPrimaryContainer) >= 4.5f,
                "${theme.name} 浅色 primaryContainer/onPrimaryContainer 对比度不足",
            )
            assertTrue(
                contrastRatio(light.surface, light.onSurface) >= 7.0f,
                "${theme.name} 浅色 surface/onSurface 对比度不足",
            )

            val dark = colorSchemeForTheme(theme, darkTheme = true)
            assertTrue(
                contrastRatio(dark.primary, dark.onPrimary) >= 4.5f,
                "${theme.name} 深色 primary/onPrimary 对比度不足",
            )
            assertTrue(
                contrastRatio(dark.primaryContainer, dark.onPrimaryContainer) >= 4.5f,
                "${theme.name} 深色 primaryContainer/onPrimaryContainer 对比度不足",
            )
            assertTrue(
                contrastRatio(dark.surface, dark.onSurface) >= 7.0f,
                "${theme.name} 深色 surface/onSurface 对比度不足",
            )
        }
    }

    @Test
    fun `自定义色相滑块全色域在浅色和深色模式下均满足WCAG可读对比度`() {
        for (hueDeg in 0 until 360 step 15) {
            val hue = hueDeg.toFloat()
            val light = colorSchemeForTheme(ColorTheme.CUSTOM, darkTheme = false, customHue = hue)
            assertEquals(Color.White, light.surface, "hue=$hueDeg 浅色卡片应统一为纯白")
            assertEquals(Color.White, light.onPrimary, "hue=$hueDeg 浅色主按钮文字应统一为白色")
            assertTrue(
                contrastRatio(light.primary, light.onPrimary) >= 4.5f,
                "hue=$hueDeg 浅色 primary/onPrimary 对比度不足",
            )
            assertTrue(
                contrastRatio(light.primaryContainer, light.onPrimaryContainer) >= 4.5f,
                "hue=$hueDeg 浅色 primaryContainer/onPrimaryContainer 对比度不足",
            )
            assertTrue(
                contrastRatio(light.surface, light.onSurface) >= 7.0f,
                "hue=$hueDeg 浅色 surface/onSurface 对比度不足",
            )

            val dark = colorSchemeForTheme(ColorTheme.CUSTOM, darkTheme = true, customHue = hue)
            assertTrue(
                contrastRatio(dark.primary, dark.onPrimary) >= 4.5f,
                "hue=$hueDeg 深色 primary/onPrimary 对比度不足",
            )
            assertTrue(
                contrastRatio(dark.primaryContainer, dark.onPrimaryContainer) >= 4.5f,
                "hue=$hueDeg 深色 primaryContainer/onPrimaryContainer 对比度不足",
            )
            assertTrue(
                contrastRatio(dark.surface, dark.onSurface) >= 7.0f,
                "hue=$hueDeg 深色 surface/onSurface 对比度不足",
            )
        }
    }

    @Test
    fun `friendlyErrorMessage不会误吞包含500或502的普通业务提示`() {
        assertEquals("502宿舍饮水机离线", friendlyErrorMessage("502宿舍饮水机离线"))
        assertEquals("订单 2026500123 未完成", friendlyErrorMessage("订单 2026500123 未完成"))
        assertEquals("服务器繁忙，请稍后再试", friendlyErrorMessage("HTTP 502: Bad Gateway"))
        assertEquals("服务器繁忙，请稍后再试", friendlyErrorMessage("http 503 service unavailable"))
    }
}
