package com.inonvation.campbox.ui.screen

import android.content.Intent
import android.net.Uri as AndroidUri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.inonvation.campbox.ui.AppUiState
import com.inonvation.campbox.ui.AppViewModel
import com.inonvation.campbox.ui.theme.CardShapes
import com.inonvation.campbox.ui.theme.ColorTheme
import com.inonvation.campbox.ui.theme.Spacings
import com.inonvation.campbox.ui.theme.ThemeMode
import com.inonvation.campbox.ui.theme.cardBorder
import com.inonvation.campbox.ui.theme.customSeedColor
import com.inonvation.campbox.ui.theme.extraColors
import kotlin.math.roundToInt

/**
 * 设置页：按 外观 / 喝水·胖乖生活 / 校园网 / 洗澡·趣智校园 / 通用 / 调试 / 关于 分组，
 * 每个平台的账号管理与该平台的功能开关放在一起，调试入口与版本信息集中在最后。
 */
@Composable
fun SettingsScreen(state: AppUiState, vm: AppViewModel) {
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current
    val currentMode = state.themeMode
    var showDisclaimerDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(WindowInsets.statusBars.asPaddingValues())
            .navigationBarsPadding()
    ) {
        SettingsTopBar(
            title = "设置",
            onBack = { vm.dismissSettings() },
            hapticEnabled = state.hapticEnabled,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
        val scrollState = rememberScrollState()

        LaunchedEffect(scrollState) {
            var lastEdgeTrigger = 0L
            var started = false
            snapshotFlow { scrollState.canScrollBackward to scrollState.canScrollForward }
                .collect { pair ->
                    if (!started) { started = true; return@collect }
                    val atEdge = !pair.first || !pair.second
                    if (atEdge) {
                        val now = System.currentTimeMillis()
                        if (now - lastEdgeTrigger > 500) {
                            lastEdgeTrigger = now
                            if (vm.state.value.hapticEnabled)
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(Spacings.sm),
        ) {
            // ═══ 外观 ═══
            SectionLabel("外观")
            StandardCard {
                Column {
                    Text("主题模式", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("应用的明暗主题", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(10.dp))
                    ThemeModeSegmentedControl(
                        currentMode = currentMode,
                        hapticEnabled = state.hapticEnabled,
                        onSelect = vm::updateThemeMode,
                    )
                    Spacer(Modifier.height(14.dp))
                    SettingsDivider()
                    Spacer(Modifier.height(14.dp))

                    // 主题配色标题 + 当前状态徽章
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("主题配色", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text("精选预设或拖动色相条无级调色", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        ActiveThemeBadge(
                            colorTheme = state.colorTheme,
                            customHue = state.customThemeHue,
                        )
                    }
                    Spacer(Modifier.height(12.dp))

                    // 迷你实时预览条：拖动滑块或点预设时眼前直接看到按钮/容器效果
                    ThemeMiniPreviewStrip()
                    Spacer(Modifier.height(12.dp))

                    // 精选预设：单行横向滚动胶囊，打开或切换时自动滚动到当前选中项
                    val presetListState = rememberLazyListState()
                    LaunchedEffect(state.colorTheme) {
                        val idx = ColorTheme.presets.indexOf(state.colorTheme)
                        if (idx >= 0 && presetListState.layoutInfo.visibleItemsInfo.none { it.index == idx }) {
                            presetListState.animateScrollToItem(idx)
                        }
                    }
                    LazyRow(
                        state = presetListState,
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        items(ColorTheme.presets, key = { it.name }) { theme ->
                            ThemePresetChip(
                                theme = theme,
                                selected = state.colorTheme == theme,
                                hapticEnabled = state.hapticEnabled,
                                onClick = { vm.updateColorTheme(theme) },
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))

                    // 自定义色相滑动条（0°~360° 无级自由调色）
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "自由调色",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (state.colorTheme == ColorTheme.CUSTOM) {
                                Text(
                                    "恢复默认",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            if (state.hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            vm.updateColorTheme(ColorTheme.GREEN)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                )
                            }
                            Text(
                                "${state.customThemeHue.roundToInt()}°",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    HueColorSlider(
                        hue = state.customThemeHue,
                        hapticEnabled = state.hapticEnabled,
                        onHueChange = { vm.updateCustomThemeHue(it, persist = false) },
                        onHueChangeFinished = { vm.updateCustomThemeHue(it, persist = true) },
                    )

                    Spacer(Modifier.height(14.dp))
                    SettingsDivider()
                    Spacer(Modifier.height(14.dp))
                    SettingSwitchRow(
                        title = "触感反馈",
                        subtitle = "操作按钮和开关时轻微振动",
                        checked = state.hapticEnabled,
                        onCheckedChange = { vm.toggleHaptic() },
                        hapticEnabled = state.hapticEnabled,
                    )
                }
            }

            Spacer(Modifier.height(Spacings.xs))

            // ═══ 喝水 · 胖乖生活 ═══
            SectionLabel("喝水 · 胖乖生活", subtitle = "开水与积分属于此平台；账号为手机号注册")
            AccountCard(
                platform = "胖乖生活账号",
                loggedIn = state.hasToken,
                accountLine = if (state.phone.length == 11) {
                    state.phone.take(3) + "****" + state.phone.takeLast(4)
                } else {
                    state.phone
                },
                onAction = {
                    if (state.hasToken) vm.showLogoutConfirm() else vm.dismissSettings()
                },
                hapticEnabled = state.hapticEnabled,
            )
            StandardCard {
                Column {
                    SettingSwitchRow(
                        title = "启动时自动签到",
                        subtitle = "打开 App 时自动完成每日签到",
                        checked = state.autoSignInEnabled,
                        onCheckedChange = { vm.toggleAutoSignIn() },
                        hapticEnabled = state.hapticEnabled,
                    )
                    // 未登录时无会话可换，重置入口只在登录后出现
                    if (state.hasToken) {
                        Spacer(Modifier.height(Spacings.md))
                        SettingsDivider()
                        Spacer(Modifier.height(Spacings.md))
                        ClickableRow(
                            title = "重置设备标识",
                            subtitle = "登录被限制或提示设备异常时重试",
                            onClick = { vm.showResetDeviceIdConfirm() },
                            hapticEnabled = state.hapticEnabled,
                        )
                    }
                }
            }

            Spacer(Modifier.height(Spacings.xs))

            // ═══ 校园网 ═══
            SectionLabel("校园网", subtitle = "学校 Dr.COM 上网认证，用学号登录，与前两个平台账号互不相关")
            StandardCard {
                SettingSwitchRow(
                    title = "启动时自动连校园网",
                    subtitle = "自动用已保存的账号认证",
                    checked = state.autoCampusNetEnabled,
                    onCheckedChange = { vm.toggleAutoCampusNet() },
                    hapticEnabled = state.hapticEnabled,
                )
            }

            Spacer(Modifier.height(Spacings.xs))

            // ═══ 洗澡 · 趣智校园 ═══
            SectionLabel("洗澡 · 趣智校园", subtitle = "宿舍淋浴属于此平台，需另注册趣智账号，与胖乖无关")
            AccountCard(
                platform = "趣智校园账号",
                loggedIn = state.qzxy.loggedIn,
                accountLine = listOf(state.qzxy.userName, state.qzxy.accountPhone)
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                onAction = {
                    if (state.qzxy.loggedIn) {
                        vm.qzxyShowLogoutConfirm()
                    } else {
                        vm.dismissSettings()
                        vm.qzxyShowLogin()
                    }
                },
                hapticEnabled = state.hapticEnabled,
            )
            StandardCard {
                Column {
                    ClickableRow(
                        title = "查询钱包余额",
                        subtitle = if (state.qzxy.loggedIn) "趣智钱包 ${state.qzxy.wallet?.balanceText ?: "—"}" else "登录趣智账号后查询",
                        onClick = {
                            vm.dismissSettings()
                            vm.qzxyShowWallet()
                        },
                        hapticEnabled = state.hapticEnabled,
                    )
                    SettingsDivider(modifier = Modifier.padding(vertical = Spacings.md))
                    ClickableRow(
                        title = "使用码",
                        subtitle = "查看、领取或开关热水器键盘使用码",
                        onClick = {
                            vm.dismissSettings()
                            vm.qzxyShowUseCode()
                        },
                        hapticEnabled = state.hapticEnabled,
                    )
                    SettingsDivider(modifier = Modifier.padding(vertical = Spacings.md))
                    ClickableRow(
                        title = "绑定设备",
                        subtitle = state.qzxy.boundDevice?.name ?: "未绑定，去扫描或手输 MAC",
                        onClick = {
                            vm.dismissSettings()
                            vm.qzxySetDevicePicker(true)
                        },
                        hapticEnabled = state.hapticEnabled,
                    )
                }
            }

            Spacer(Modifier.height(Spacings.xs))

            // ═══ 通用 ═══
            SectionLabel("通用")
            StandardCard {
                Column {
                    SettingSwitchRow(
                        title = "显示首页快捷方式",
                        subtitle = "在主界面顶部显示常用链接卡片",
                        checked = state.quickLinksEnabled,
                        onCheckedChange = { vm.toggleQuickLinksEnabled() },
                        hapticEnabled = state.hapticEnabled,
                    )
                    SettingsDivider(modifier = Modifier.padding(vertical = Spacings.md))
                    ClickableRow(
                        title = "管理快捷链接",
                        subtitle = "编辑链接、图标与桌面快捷方式",
                        onClick = { vm.showQuickLinksSettings() },
                        hapticEnabled = state.hapticEnabled,
                    )
                    SettingsDivider(modifier = Modifier.padding(vertical = Spacings.md))
                    AboutLink(
                        title = "免责声明",
                        subtitle = "使用即代表同意以下条款",
                        isError = true,
                        onClick = { showDisclaimerDialog = true }
                    )
                }
            }

            Spacer(Modifier.height(Spacings.xs))

            // ═══ 调试 ═══
            SectionLabel("调试")
            StandardCard {
                Column {
                    ClickableRow(
                        title = "我的 Token",
                        subtitle = "当前胖乖生活登录凭证",
                        onClick = { vm.showCurrentToken() },
                        hapticEnabled = state.hapticEnabled,
                    )
                    SettingsDivider(modifier = Modifier.padding(vertical = Spacings.md))
                    ClickableRow(
                        title = "设备信息",
                        subtitle = "请求所用的客户端标识，反馈问题时可提供",
                        onClick = { vm.showCurrentDeviceInfo() },
                        hapticEnabled = state.hapticEnabled,
                    )
                }
            }

            Spacer(Modifier.height(Spacings.xs))

            // ═══ 关于 ═══（放在最底部）
            SectionLabel("关于")
            StandardCard {
                Column {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, AndroidUri.parse(REPO_URL)),
                                )
                            }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("版本", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "CampBox v${state.appVersion}",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = "前往官网",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    SettingsDivider(modifier = Modifier.padding(vertical = Spacings.md))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                if (state.hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                vm.checkUpdate()
                            }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("检查更新", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                if (state.updateChecking) "正在检查更新…" else "获取最新版本与下载地址",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (state.updateChecking) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // 求 star：一行低调的小字，点击跳转仓库主页
            Spacer(Modifier.height(Spacings.xs))
            Text(
                "CampBox 持续更新中，觉得好用的话去 GitHub 点个 Star 吧",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, AndroidUri.parse(REPO_URL)),
                        )
                    }
                    .padding(vertical = 4.dp),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(Spacings.xl))
        }
    }

    if (showDisclaimerDialog) {
        InfoDialog(
            title = "免责声明",
            titleColor = MaterialTheme.colorScheme.error,
            subtitle = "使用即代表同意以下条款，请仔细阅读",
            content = listOf(
                "本项目为个人兴趣开发，仅供学习和测试使用。",
                "自动签到与开水功能模拟正常用户操作流程，可能违反相关平台服务条款。",
                "请自行承担账号、设备、接口变更和平台规则风险。",
                "可能面临账户积分清零、永久无法使用积分甚至封号的风险。",
                "本人概不承担因此产生的任何责任。"
            ),
            onDismiss = { showDisclaimerDialog = false }
        )
    }
}

@Composable
private fun SettingsDivider(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    )
}

/** 主题模式三段式分段控件：跟随系统 / 浅色 / 深色 */
@Composable
private fun ThemeModeSegmentedControl(
    currentMode: ThemeMode,
    hapticEnabled: Boolean,
    onSelect: (ThemeMode) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val options = remember {
        listOf(ThemeMode.SYSTEM to "跟随系统", ThemeMode.LIGHT to "浅色", ThemeMode.DARK to "深色")
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        options.forEach { (mode, label) ->
            val selected = currentMode == mode
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(9.dp))
                    .background(if (selected) MaterialTheme.colorScheme.surface else Color.Transparent)
                    .then(
                        if (selected) Modifier.border(
                            width = 0.8.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(9.dp),
                        ) else Modifier
                    )
                    .selectable(selected = selected, role = Role.RadioButton) {
                        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onSelect(mode)
                    }
                    .padding(vertical = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** 当前配色状态小胶囊（展示预设名称或自定义色相度数） */
@Composable
private fun ActiveThemeBadge(colorTheme: ColorTheme, customHue: Float) {
    val label = if (colorTheme == ColorTheme.CUSTOM) "自定义" else colorTheme.label
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.primaryContainer)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
        )
    }
}

/** 迷你实时预览条：让用户在设置页直观看到主按钮、容器徽章与边框效果 */
@Composable
private fun ThemeMiniPreviewStrip() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.background)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            ) {
                Text(
                    "128 分",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "实时预览",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(MaterialTheme.colorScheme.primary)
                .padding(horizontal = 12.dp, vertical = 5.dp),
        ) {
            Text(
                "主按钮",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        }
    }
}

/** 单行精选预设胶囊：圆形色点 + 中文名称 */
@Composable
private fun ThemePresetChip(
    theme: ColorTheme,
    selected: Boolean,
    hapticEnabled: Boolean,
    onClick: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(999.dp),
            )
            .semantics { contentDescription = theme.label }
            .selectable(selected = selected, role = Role.RadioButton) {
                if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onClick()
            }
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(CircleShape)
                .background(theme.seed),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(11.dp),
                )
            }
        }
        Spacer(Modifier.width(6.dp))
        Text(
            text = theme.label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** 连续彩虹色相滑动条（0°~360°）：支持点击定位、手指拖动放大与每 30° 刻度轻触感反馈 */
@Composable
private fun HueColorSlider(
    hue: Float,
    hapticEnabled: Boolean,
    onHueChange: (Float) -> Unit,
    onHueChangeFinished: (Float) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val latestOnHueChange by rememberUpdatedState(onHueChange)
    val latestOnFinished by rememberUpdatedState(onHueChangeFinished)
    val latestHapticEnabled by rememberUpdatedState(hapticEnabled)
    var isDragging by remember { mutableStateOf(false) }
    var lastDraggedHue by remember { mutableFloatStateOf(hue) }
    var lastDetent by remember { mutableIntStateOf((hue / 30f).toInt()) }
    val thumbRadiusDp by animateDpAsState(
        targetValue = if (isDragging) 13.5.dp else 11.dp,
        label = "hueThumbRadius",
    )

    val spectrumColors = remember {
        (0..12).map { step -> customSeedColor(step * 30f) }
    }
    val activeColor = customSeedColor(hue)
    val thumbBorderColor = MaterialTheme.colorScheme.surface
    val trackOutlineColor = MaterialTheme.colorScheme.outlineVariant

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .semantics { contentDescription = "自定义主题色相滑块" }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val padPx = 13.5.dp.toPx()
                    val trackWidth = (size.width.toFloat() - padPx * 2f).coerceAtLeast(1f)
                    val newHue = ((offset.x - padPx) / trackWidth).coerceIn(0f, 1f) * 360f
                    lastDraggedHue = newHue
                    lastDetent = (newHue / 30f).toInt()
                    if (latestHapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    latestOnFinished(newHue)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        val padPx = 13.5.dp.toPx()
                        val trackWidth = (size.width.toFloat() - padPx * 2f).coerceAtLeast(1f)
                        val newHue = ((offset.x - padPx) / trackWidth).coerceIn(0f, 1f) * 360f
                        lastDraggedHue = newHue
                        lastDetent = (newHue / 30f).toInt()
                        if (latestHapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        latestOnHueChange(newHue)
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val padPx = 13.5.dp.toPx()
                        val trackWidth = (size.width.toFloat() - padPx * 2f).coerceAtLeast(1f)
                        val newHue = ((change.position.x - padPx) / trackWidth).coerceIn(0f, 1f) * 360f
                        lastDraggedHue = newHue
                        val detent = (newHue / 30f).toInt()
                        if (detent != lastDetent) {
                            lastDetent = detent
                            if (latestHapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        latestOnHueChange(newHue)
                    },
                    onDragEnd = {
                        isDragging = false
                        latestOnFinished(lastDraggedHue)
                    },
                    onDragCancel = {
                        isDragging = false
                        latestOnFinished(lastDraggedHue)
                    },
                )
            },
    ) {
        val trackPad = 13.5.dp.toPx()
        val thumbRadius = thumbRadiusDp.toPx()
        val trackHeight = 14.dp.toPx()
        val trackLeft = trackPad
        val trackWidth = (size.width - trackPad * 2f).coerceAtLeast(1f)
        val trackTop = (size.height - trackHeight) / 2f
        val corner = CornerRadius(trackHeight / 2f, trackHeight / 2f)

        drawRoundRect(
            brush = Brush.horizontalGradient(
                colors = spectrumColors,
                startX = trackLeft,
                endX = trackLeft + trackWidth,
            ),
            topLeft = Offset(trackLeft, trackTop),
            size = Size(trackWidth, trackHeight),
            cornerRadius = corner,
        )
        drawRoundRect(
            color = trackOutlineColor.copy(alpha = 0.5f),
            topLeft = Offset(trackLeft, trackTop),
            size = Size(trackWidth, trackHeight),
            cornerRadius = corner,
            style = Stroke(width = 1.dp.toPx()),
        )

        val fraction = (hue / 360f).coerceIn(0f, 1f)
        val thumbCenter = Offset(trackLeft + fraction * trackWidth, size.height / 2f)
        // 滑块外阴影环 + 白色描边 + 实时色芯
        drawCircle(
            color = Color.Black.copy(alpha = 0.16f),
            radius = thumbRadius + 1.5.dp.toPx(),
            center = thumbCenter,
        )
        drawCircle(
            color = thumbBorderColor,
            radius = thumbRadius,
            center = thumbCenter,
        )
        drawCircle(
            color = activeColor,
            radius = thumbRadius - 2.5.dp.toPx(),
            center = thumbCenter,
        )
    }
}

/** 平台账号卡：白卡细边框 + 状态小圆点，登录后操作为退出，未登录为去登录 */
@Composable
private fun AccountCard(
    platform: String,
    loggedIn: Boolean,
    accountLine: String,
    onAction: () -> Unit,
    hapticEnabled: Boolean,
) {
    val haptic = LocalHapticFeedback.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = CardShapes.cardCorner,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = cardBorder(),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(modifier = Modifier.padding(Spacings.lg)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(platform, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (loggedIn) MaterialTheme.extraColors.success else MaterialTheme.colorScheme.outline),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (loggedIn) "已登录" else "未登录",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (loggedIn) MaterialTheme.extraColors.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (loggedIn && accountLine.isNotBlank()) {
                Spacer(Modifier.height(3.dp))
                Text(
                    accountLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                if (loggedIn) "退出登录" else "去登录",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = if (loggedIn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .clickable {
                        if (hapticEnabled) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onAction()
                    }
                    .padding(vertical = 3.dp),
            )
        }
    }
}

// 仓库主页：设置页版本号与求 Star 小字点击跳转
private const val REPO_URL = "https://github.com/touchsky-real/CampBox"
