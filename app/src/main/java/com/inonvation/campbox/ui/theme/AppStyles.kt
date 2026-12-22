package com.inonvation.campbox.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// Spacings
object Spacings {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 20.dp
    val xxl = 24.dp
}

// Unified corner radii across cards, inputs, buttons, dialogs, and sheets
object CardShapes {
    val cardCorner = RoundedCornerShape(16.dp)
    val headerCorner = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
    val smallCardCorner = RoundedCornerShape(12.dp)
    val buttonCorner = RoundedCornerShape(12.dp)
    val inputCorner = RoundedCornerShape(12.dp)
    val dialogCorner = RoundedCornerShape(20.dp)
    val sheetCorner = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
}

// Standard component heights
object ComponentHeights {
    val button = 46.dp
    val smallButton = 34.dp
}

/** 统一卡片细边框：白卡 + 细边框、无阴影风格 */
@Composable
@ReadOnlyComposable
fun cardBorder(highlighted: Boolean = false): BorderStroke =
    BorderStroke(
        width = if (highlighted) 1.5.dp else 1.dp,
        color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
        else MaterialTheme.colorScheme.outlineVariant,
    )

// 语义化颜色便捷访问：统一读取当前应用主题对应的 LocalExtraColors，不再直接判断系统暗色模式
@Composable
@ReadOnlyComposable
fun successContainerColor(): Color = MaterialTheme.extraColors.successContainer

@Composable
@ReadOnlyComposable
fun onSuccessContainerColor(): Color = MaterialTheme.extraColors.onSuccessContainer

@Composable
@ReadOnlyComposable
fun warningContainerColor(): Color = MaterialTheme.extraColors.warningContainer

@Composable
@ReadOnlyComposable
fun onWarningContainerColor(): Color = MaterialTheme.extraColors.onWarningContainer
