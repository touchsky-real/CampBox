package com.inonvation.campbox.ui.screen

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.inonvation.campbox.ui.AppUiState
import com.inonvation.campbox.ui.theme.CardShapes
import com.inonvation.campbox.ui.theme.ComponentHeights
import com.inonvation.campbox.ui.theme.Spacings
import com.inonvation.campbox.ui.theme.cardBorder
import com.inonvation.campbox.ui.theme.extraColors
import kotlinx.coroutines.delay

/**
 * 脉动运行指示器（绿色圆点 + 可选文字）
 */
@Composable
fun RunningIndicator(
    modifier: Modifier = Modifier,
    showLabel: Boolean = true,
) {
    val pulse by rememberInfiniteTransition(label = "dot")
        .animateFloat(0.3f, 1f, infiniteRepeatable(
            tween(900), RepeatMode.Reverse
        ), label = "dotA")
    val indicatorColor = MaterialTheme.extraColors.success
    androidx.compose.foundation.layout.Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
    ) {
        androidx.compose.foundation.layout.Box(
            Modifier.size(8.dp)
                .alpha(pulse)
                .background(indicatorColor.copy(alpha = 0.4f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            androidx.compose.foundation.layout.Box(
                Modifier.size(4.dp)
                    .background(indicatorColor, CircleShape)
            )
        }
        if (showLabel) {
            Spacer(Modifier.width(6.dp))
            Text("执行中", style = MaterialTheme.typography.bodyMedium, color = indicatorColor)
        }
    }
}


/** 页面分区标题 */
@Composable
fun SectionHeader(title: String) {
    Text(title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
}

/** 首页/设置统一分区小标题：小号灰字 + 细分隔线；subtitle 可选，一句话说明该分区是什么 */
@Composable
fun SectionLabel(title: String, modifier: Modifier = Modifier, subtitle: String? = null) {
    Column(modifier = modifier.fillMaxWidth().padding(top = Spacings.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                letterSpacing = 1.2.sp,
            )
            Spacer(Modifier.width(Spacings.sm))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        }
        if (subtitle != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            )
        }
    }
}

/**
 * 通用卡片容器：白卡 + 细边框、无阴影，统一各页面卡片视觉。
 */
@Composable
fun StandardCard(
    modifier: Modifier = Modifier,
    shape: Shape = CardShapes.cardCorner,
    elevation: Dp = 0.dp,
    highlighted: Boolean = false,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit,
) {
    val cardModifier = if (onClick != null) modifier.fillMaxWidth().clip(shape).clickable(onClick = onClick) else modifier.fillMaxWidth()
    Card(
        modifier = cardModifier,
        shape = shape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder(highlighted = highlighted),
        elevation = CardDefaults.cardElevation(defaultElevation = elevation),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(contentPadding),
            content = content
        )
    }
}

/**
 * 设置页面通用顶栏。
 * 左侧返回按钮 + 标题，支持右侧自定义操作区。
 */
@Composable
fun SettingsTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    hapticEnabled: Boolean = true,
    haptic: HapticFeedback = LocalHapticFeedback.current,
    actions: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = Spacings.xl, vertical = Spacings.md)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onBack()
                }) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "返回",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            actions()
        }
    }
}

/**
 * 带右侧箭头的可点击行，常用于设置页面进入二级页。
 */
@Composable
fun ClickableRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hapticEnabled: Boolean = true,
    haptic: HapticFeedback = LocalHapticFeedback.current,
    titleColor: Color = Color.Unspecified,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable {
                if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacings.sm)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = titleColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "进入",
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * 设置页面开关行，标题 + 副标题 + Switch；点击整行即可切换开关。
 */
@Composable
fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    hapticEnabled: Boolean = true,
    haptic: HapticFeedback = LocalHapticFeedback.current,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .toggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = {
                    if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onCheckedChange(it)
                },
            )
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacings.md)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                // 关闭态去掉默认灰色轨道底，只留描边，更干净
                uncheckedTrackColor = MaterialTheme.colorScheme.surface,
                uncheckedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        )
    }
}

/**
 * 下拉刷新保持最少显示时长，避免一闪而过
 * @param loading 实际的加载状态
 * @return 实际应显示的刷新状态（加载中 + 400ms 保持）
 */
@Composable
fun rememberMinRefreshDuration(loading: Boolean): Boolean {
    var forceShow by remember { mutableStateOf(false) }
    LaunchedEffect(loading) {
        if (loading) {
            forceShow = true
        } else if (forceShow) {
            delay(400)
            forceShow = false
        }
    }
    return loading || forceShow
}

@Composable
fun InfoDialog(
    title: String,
    titleColor: Color = Color.Unspecified,
    subtitle: String,
    content: List<String>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, color = titleColor) },
        text = {
            Column {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(8.dp))
                content.forEach { item ->
                    Text("• $item", style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(4.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("我知道了") } },
        shape = CardShapes.dialogCorner,
    )
}

@Composable
fun LoginCard(
    state: AppUiState,
    onUpdatePhone: (String) -> Unit,
    onUpdateCode: (String) -> Unit,
    onSendCode: () -> Unit,
    onLogin: () -> Unit,
    onToggleTokenLogin: () -> Unit,
    onUpdateTokenLoginInput: (String) -> Unit,
    onToggleTokenLoginVisibility: () -> Unit,
    onLoginWithToken: () -> Unit,
    haptic: HapticFeedback,
) {
    val focusManager = LocalFocusManager.current
    StandardCard {
        Column {
            Text("登录", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(Spacings.md))
            OutlinedTextField(
                value = state.phone,
                onValueChange = onUpdatePhone,
                label = { Text("手机号") },
                isError = state.phoneError != null,
                supportingText = state.phoneError?.let { { Text(it) } },
                singleLine = true,
                shape = CardShapes.inputCorner,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next
                ),
            )
            Spacer(Modifier.height(Spacings.sm))
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.code,
                    onValueChange = onUpdateCode,
                    label = { Text("验证码") },
                    singleLine = true,
                    shape = CardShapes.inputCorner,
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number, imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            focusManager.clearFocus()
                            if (!state.loggingIn && state.phone.isNotBlank() && state.code.isNotBlank()) {
                                onLogin()
                            }
                        }
                    ),
                )
                Spacer(Modifier.width(Spacings.sm))
                Button(
                    onClick = {
                        if (state.hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSendCode()
                    },
                    enabled = !state.sendingCode && state.phone.isNotBlank(),
                    modifier = Modifier.height(ComponentHeights.button),
                    shape = CardShapes.buttonCorner,
                ) {
                    Text(if (state.sendingCode) "发送中" else "发送验证码")
                }
            }
            Spacer(Modifier.height(Spacings.md))
            Button(
                onClick = {
                    focusManager.clearFocus()
                    if (state.hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onLogin()
                },
                enabled = !state.loggingIn && state.phone.isNotBlank() && state.code.isNotBlank(),
                modifier = Modifier.fillMaxWidth().height(ComponentHeights.button),
                shape = CardShapes.buttonCorner,
            ) {
                if (state.loggingIn) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(Spacings.sm))
                }
                Text("登录")
            }
            Spacer(Modifier.height(Spacings.xs))
            Text(
                "手机号登录会在原设备上生成新 Token，官方 App 需重新登录",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!state.loggingIn) {
                Spacer(Modifier.height(Spacings.lg))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        "其他登录方式",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = Spacings.sm),
                    )
                    HorizontalDivider(modifier = Modifier.weight(1f), color = MaterialTheme.colorScheme.outlineVariant)
                }
                Spacer(Modifier.height(Spacings.md))
                OutlinedButton(
                    onClick = {
                        if (state.hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onToggleTokenLogin()
                    },
                    modifier = Modifier.fillMaxWidth().height(ComponentHeights.button),
                    shape = CardShapes.buttonCorner,
                ) {
                    Text("Token 登录")
                }
            }
            androidx.compose.animation.AnimatedVisibility(visible = state.showTokenLogin) {
                Column {
                    Spacer(Modifier.height(Spacings.sm))
                    Text(
                        "粘贴从官方 App 获取的 Token 直接登录。Token 的会话绑定原设备，建议优先用手机号登录",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(Spacings.sm))
                    OutlinedTextField(
                        value = state.tokenLoginInput,
                        onValueChange = onUpdateTokenLoginInput,
                        label = { Text("Token") },
                        singleLine = true,
                        shape = CardShapes.inputCorner,
                        modifier = Modifier.fillMaxWidth(),
                        visualTransformation = if (state.tokenLoginVisible) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = {
                            IconButton(onClick = onToggleTokenLoginVisibility) {
                                Icon(
                                    if (state.tokenLoginVisible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                    contentDescription = if (state.tokenLoginVisible) "隐藏" else "显示",
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password, imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                focusManager.clearFocus()
                                if (!state.tokenLoggingIn && state.tokenLoginInput.isNotBlank()) {
                                    onLoginWithToken()
                                }
                            }
                        ),
                    )
                    Spacer(Modifier.height(Spacings.md))
                    Button(
                        onClick = {
                            focusManager.clearFocus()
                            if (state.hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            onLoginWithToken()
                        },
                        enabled = !state.tokenLoggingIn && state.tokenLoginInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(ComponentHeights.button),
                        shape = CardShapes.buttonCorner,
                    ) {
                        if (state.tokenLoggingIn) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.width(Spacings.sm))
                        }
                        Text("Token 登录")
                    }
                }
            }
        }
    }
}

@Composable
fun AboutLink(
    title: String,
    subtitle: String,
    isError: Boolean = false,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = Spacings.sm)) {
            Text(
                title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = if (isError) MaterialTheme.colorScheme.error else Color.Unspecified
            )
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = "进入",
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
