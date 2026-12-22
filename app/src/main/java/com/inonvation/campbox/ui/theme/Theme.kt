package com.inonvation.campbox.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * 跟随应用实际明暗主题切换的语义扩展色，避免页面直接调用 isSystemInDarkTheme()
 * 或借用日志面板固定颜色导致深浅模式错位。
 */
@Immutable
data class CampBoxExtraColors(
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val stop: Color,
    val onStop: Color,
)

private val LightExtraColors = CampBoxExtraColors(
    success = Color(0xFF2E7D32),
    successContainer = Color(0xFFE8F5E9),
    onSuccessContainer = Color(0xFF1B5E20),
    warningContainer = Color(0xFFFFF3E0),
    onWarningContainer = Color(0xFFE65100),
    stop = Color(0xFFD32F2F),
    onStop = Color.White,
)

private val DarkExtraColors = CampBoxExtraColors(
    success = Color(0xFF81C784),
    successContainer = Color(0xFF1B3A1B),
    onSuccessContainer = Color(0xFFA5D6A7),
    warningContainer = Color(0xFF3A2A1B),
    onWarningContainer = Color(0xFFFFCC80),
    stop = Color(0xFFE57373),
    onStop = Color(0xFF1A1A1A),
)

val LocalExtraColors = staticCompositionLocalOf { LightExtraColors }

val MaterialTheme.extraColors: CampBoxExtraColors
    @Composable
    @ReadOnlyComposable
    get() = LocalExtraColors.current

/** 根据自定义色相（0°~360°）生成与色相条完全一致的柔和种子色 */
fun customSeedColor(hue: Float): Color = hslToColor(hue, 0.44f, 0.44f)

/** 解析当前外观对应的种子色（预设取预设种子，自定义取滑块色相） */
fun seedForTheme(colorTheme: ColorTheme, customHue: Float = DEFAULT_CUSTOM_HUE): Color =
    if (colorTheme == ColorTheme.CUSTOM) customSeedColor(customHue) else colorTheme.seed

/**
 * 统一色板生成器：所有主题（含自定义色相）共享同一套极简白卡 + 细边框 + 柔和主题强调的明暗规则，
 * 并自动校验主色与容器文字的 WCAG 对比度，保证任意种子色在深浅模式下观感一致。
 */
fun generateColorScheme(seed: Color, darkTheme: Boolean): ColorScheme {
    val (hue, rawSat, _) = rgbToHsl(seed)
    val accentSat = rawSat.coerceIn(0.24f, 0.56f)

    return if (!darkTheme) {
        val onPrimary = Color.White
        val primary = ensureContrast(hue, accentSat, initialL = 0.38f, against = onPrimary, minRatio = 4.6f, darker = true)
        val primaryContainer = hslToColor(hue, (accentSat * 0.72f).coerceIn(0.18f, 0.44f), 0.92f)
        val onPrimaryContainer = ensureContrast(hue, accentSat, initialL = 0.24f, against = primaryContainer, minRatio = 7.0f, darker = true)
        val secondary = ensureContrast(hue, (accentSat * 0.72f).coerceIn(0.16f, 0.40f), initialL = 0.42f, against = Color.White, minRatio = 4.5f, darker = true)
        val secondaryContainer = hslToColor(hue, (accentSat * 0.52f).coerceIn(0.14f, 0.34f), 0.89f)

        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = Color.White,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onPrimaryContainer,
            tertiary = secondary,
            onTertiary = Color.White,
            tertiaryContainer = secondaryContainer,
            onTertiaryContainer = onPrimaryContainer,
            background = hslToColor(hue, 0.14f, 0.982f),
            onBackground = Color(0xFF1F1F1D),
            surface = Color.White,
            onSurface = Color(0xFF1F1F1D),
            surfaceVariant = hslToColor(hue, 0.10f, 0.945f),
            onSurfaceVariant = hslToColor(hue, 0.08f, 0.42f),
            outline = hslToColor(hue, 0.12f, 0.85f),
            outlineVariant = hslToColor(hue, 0.10f, 0.90f),
            surfaceTint = primary,
        )
    } else {
        val onPrimary = hslToColor(hue, 0.24f, 0.11f)
        val primary = ensureContrast(hue, (accentSat * 0.90f).coerceIn(0.28f, 0.62f), initialL = 0.76f, against = onPrimary, minRatio = 7.0f, darker = false)
        val primaryContainer = hslToColor(hue, (accentSat * 0.65f).coerceIn(0.20f, 0.46f), 0.25f)
        val onPrimaryContainer = ensureContrast(hue, (accentSat * 0.65f).coerceIn(0.18f, 0.48f), initialL = 0.88f, against = primaryContainer, minRatio = 7.0f, darker = false)
        val secondary = ensureContrast(hue, (accentSat * 0.65f).coerceIn(0.18f, 0.44f), initialL = 0.70f, against = onPrimary, minRatio = 6.0f, darker = false)
        val secondaryContainer = hslToColor(hue, (accentSat * 0.48f).coerceIn(0.16f, 0.36f), 0.22f)

        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onPrimary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onPrimaryContainer,
            tertiary = secondary,
            onTertiary = onPrimary,
            tertiaryContainer = secondaryContainer,
            onTertiaryContainer = onPrimaryContainer,
            background = hslToColor(hue, 0.12f, 0.085f),
            onBackground = Color(0xFFE6E6E3),
            surface = hslToColor(hue, 0.11f, 0.125f),
            onSurface = Color(0xFFE6E6E3),
            surfaceVariant = hslToColor(hue, 0.10f, 0.165f),
            onSurfaceVariant = hslToColor(hue, 0.08f, 0.65f),
            outline = hslToColor(hue, 0.10f, 0.26f),
            outlineVariant = hslToColor(hue, 0.08f, 0.21f),
            surfaceTint = primary,
        )
    }
}

fun colorSchemeForTheme(
    colorTheme: ColorTheme,
    darkTheme: Boolean,
    customHue: Float = DEFAULT_CUSTOM_HUE,
): ColorScheme = generateColorScheme(seedForTheme(colorTheme, customHue), darkTheme)

@Composable
private fun animatedColorScheme(target: ColorScheme): ColorScheme {
    val spec = tween<Color>(durationMillis = 150)
    val primary by animateColorAsState(target.primary, spec, label = "primary")
    val onPrimary by animateColorAsState(target.onPrimary, spec, label = "onPrimary")
    val primaryContainer by animateColorAsState(target.primaryContainer, spec, label = "primaryContainer")
    val onPrimaryContainer by animateColorAsState(target.onPrimaryContainer, spec, label = "onPrimaryContainer")
    val secondary by animateColorAsState(target.secondary, spec, label = "secondary")
    val secondaryContainer by animateColorAsState(target.secondaryContainer, spec, label = "secondaryContainer")
    val background by animateColorAsState(target.background, spec, label = "background")
    val surface by animateColorAsState(target.surface, spec, label = "surface")
    val surfaceVariant by animateColorAsState(target.surfaceVariant, spec, label = "surfaceVariant")
    val onSurface by animateColorAsState(target.onSurface, spec, label = "onSurface")
    val onSurfaceVariant by animateColorAsState(target.onSurfaceVariant, spec, label = "onSurfaceVariant")
    val outline by animateColorAsState(target.outline, spec, label = "outline")
    val outlineVariant by animateColorAsState(target.outlineVariant, spec, label = "outlineVariant")
    return target.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        secondaryContainer = secondaryContainer,
        tertiary = secondary,
        tertiaryContainer = secondaryContainer,
        background = background,
        onBackground = onSurface,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        outline = outline,
        outlineVariant = outlineVariant,
        surfaceTint = primary,
    )
}

@Composable
fun DeviceControlTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    colorTheme: ColorTheme = ColorTheme.GREEN,
    customHue: Float = DEFAULT_CUSTOM_HUE,
    content: @Composable () -> Unit,
) {
    val targetScheme = remember(colorTheme, customHue, darkTheme) {
        colorSchemeForTheme(colorTheme, darkTheme, customHue)
    }
    val colorScheme = animatedColorScheme(targetScheme)
    val extraColors = if (darkTheme) DarkExtraColors else LightExtraColors
    CompositionLocalProvider(LocalExtraColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content,
        )
    }
}

// ── 纯 Kotlin HSL 与 WCAG 对比度工具（无 Android 框架依赖，便于 JVM 单测校验） ──

internal fun rgbToHsl(color: Color): FloatArray {
    val r = color.red
    val g = color.green
    val b = color.blue
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val delta = maxC - minC
    val l = (maxC + minC) / 2f
    val s = if (delta == 0f) 0f else delta / (1f - abs(2f * l - 1f))
    val h = when {
        delta == 0f -> 0f
        maxC == r -> 60f * (((g - b) / delta) % 6f)
        maxC == g -> 60f * (((b - r) / delta) + 2f)
        else -> 60f * (((r - g) / delta) + 4f)
    }.let { if (it < 0f) it + 360f else it }
    return floatArrayOf(h, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

internal fun hslToColor(h: Float, s: Float, l: Float): Color {
    val hue = ((h % 360f) + 360f) % 360f
    val sat = s.coerceIn(0f, 1f)
    val light = l.coerceIn(0f, 1f)
    val c = (1f - abs(2f * light - 1f)) * sat
    val x = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m = light - c / 2f
    val (r1, g1, b1) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
    )
}

internal fun contrastRatio(foreground: Color, background: Color): Float {
    val l1 = relativeLuminance(foreground)
    val l2 = relativeLuminance(background)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05f) / (darker + 0.05f)
}

private fun relativeLuminance(color: Color): Float {
    fun linearize(channel: Float): Float =
        if (channel <= 0.03928f) channel / 12.92f else ((channel + 0.055f) / 1.055f).pow(2.4f)
    return 0.2126f * linearize(color.red) + 0.7152f * linearize(color.green) + 0.0722f * linearize(color.blue)
}

private fun ensureContrast(
    hue: Float,
    saturation: Float,
    initialL: Float,
    against: Color,
    minRatio: Float,
    darker: Boolean,
): Color {
    var l = initialL.coerceIn(0.05f, 0.95f)
    var candidate = hslToColor(hue, saturation, l)
    var steps = 0
    while (contrastRatio(candidate, against) < minRatio && steps < 40) {
        l = if (darker) (l - 0.02f).coerceAtLeast(0.05f) else (l + 0.02f).coerceAtMost(0.95f)
        candidate = hslToColor(hue, saturation, l)
        steps++
    }
    return candidate
}
