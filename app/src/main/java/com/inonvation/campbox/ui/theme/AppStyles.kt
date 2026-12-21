package com.inonvation.campbox.ui.theme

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

// Card corner radius
object CardShapes {
    val cardCorner = RoundedCornerShape(12.dp)
    val headerCorner = RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp)
    val smallCardCorner = RoundedCornerShape(10.dp)
    val dialogCorner = RoundedCornerShape(8.dp)
}

// Standard component heights
object ComponentHeights {
    val button = 48.dp
    val smallButton = 32.dp
}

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
