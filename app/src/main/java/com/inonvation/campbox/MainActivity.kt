package com.inonvation.campbox

import android.Manifest

import android.app.Activity
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.inonvation.campbox.data.AppRepository
import com.inonvation.campbox.data.DeviceIdProvider
import com.inonvation.campbox.data.OrderHistoryStore
import com.inonvation.campbox.data.QuickLinkStore
import com.inonvation.campbox.data.TokenStore
import com.inonvation.campbox.data.UpdateInfo
import com.inonvation.campbox.data.UserPrefsStore
import com.inonvation.campbox.data.WaterLocationProvider
import com.inonvation.campbox.data.qzxy.QzxyAuthStore
import com.inonvation.campbox.data.qzxy.QzxyRepository
import com.inonvation.campbox.ui.AppViewModel
import com.inonvation.campbox.ui.DeviceShortcutRequest
import com.inonvation.campbox.ui.StrongHaptics
import com.inonvation.campbox.ui.UiEvent
import com.inonvation.campbox.ui.consumeShortcutRequestFromIntent
import com.inonvation.campbox.ui.screen.OrderHistoryBottomSheet
import com.inonvation.campbox.ui.screen.QuickLinksSettingsScreen
import com.inonvation.campbox.ui.screen.SettingsScreen
import com.inonvation.campbox.ui.screen.SimpleScreen
import com.inonvation.campbox.ui.screen.TokenDialog
import com.inonvation.campbox.ui.screen.WaterStatsBottomSheet
import com.inonvation.campbox.ui.theme.DeviceControlTheme
import com.inonvation.campbox.ui.theme.ThemeMode
import com.inonvation.campbox.ui.theme.ThemePreferences
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val pendingShortcut = MutableStateFlow<DeviceShortcutRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeShortcutRequestFromIntent(intent)?.let { pendingShortcut.value = it }

        val app = application
        val appVersion = packageManager.getPackageInfo(packageName, 0).versionName ?: "unknown"
        // Store / Repository 延后到 ViewModel 真正创建时构造，避免旋转或切暗色时重复做加密存储 I/O。
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                val appCtx = app.applicationContext
                val repository = AppRepository(
                    tokenStore = TokenStore(appCtx),
                    orderHistoryStore = OrderHistoryStore(appCtx),
                    locationProvider = WaterLocationProvider(appCtx),
                    deviceIdProvider = { DeviceIdProvider.deviceId(appCtx) },
                )
                return AppViewModel(
                    application = app,
                    repository = repository,
                    appVersion = appVersion,
                    userPrefsStore = UserPrefsStore(appCtx),
                    themePreferences = ThemePreferences(appCtx),
                    quickLinkStore = QuickLinkStore(appCtx),
                    qzxyRepository = QzxyRepository(appCtx, QzxyAuthStore(appCtx)),
                ) as T
            }
        }

        setContent {
            val vm: AppViewModel = viewModel(factory = factory)
            // 顶层主题只订阅外观设置，计时、日志等状态由 AppRoot 自己处理。
            val appearance by vm.appearance.collectAsState()
            val darkTheme = when (appearance.mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
            }
            // 状态栏和导航栏图标深浅跟随应用实际主题模式，而非写死浅色。
            LaunchedEffect(darkTheme) {
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
            }
            DeviceControlTheme(
                darkTheme = darkTheme,
                colorTheme = appearance.colorTheme,
                customHue = appearance.customHue,
            ) {
                // 全局换用强触感实现，绕开系统「触摸时振动」开关
                val view = LocalView.current
                val haptics = remember(view, vm) { StrongHaptics(view) { vm.state.value.hapticEnabled } }
                CompositionLocalProvider(LocalHapticFeedback provides haptics) {
                    AppRoot(vm = vm, pendingShortcut = pendingShortcut)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeShortcutRequestFromIntent(intent)?.let { pendingShortcut.value = it }
    }
}


@Composable
private fun AppRoot(vm: AppViewModel, pendingShortcut: MutableStateFlow<DeviceShortcutRequest?>) {
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.onResume() }
    val state by vm.state.collectAsState()
    val shortcutRequest by pendingShortcut.collectAsState()
    val context = LocalContext.current
    // 结算期间保持屏幕常亮：国产 ROM 息屏后几秒内会掐断后台网络，账单轮询会一直失败
    val activity = context as? Activity
    LaunchedEffect(state.unlocking) {
        if (activity == null) return@LaunchedEffect
        if (state.unlocking) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    val snackbarHostState = remember { SnackbarHostState() }
    val waterLocationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
        vm.onWaterLocationPermissionResult(grants.values.any { it })
    }
    var pendingIconIndex by remember { mutableStateOf(-1) }
    val iconPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null && pendingIconIndex >= 0) {
            vm.setQuickLinkIcon(pendingIconIndex, uri)
            pendingIconIndex = -1
        }
    }

    BackHandler(
        enabled = state.showOrderHistory || state.showLogoutConfirm || state.showResetDeviceIdConfirm ||
            state.showSettings || state.showQuickLinksSettings || state.tokenDialogText != null ||
            state.deviceInfoDialogText != null || state.showWaterStats || state.qzxy.showLogoutConfirm
    ) {
        when {
            state.tokenDialogText != null -> vm.dismissCurrentToken()
            state.deviceInfoDialogText != null -> vm.dismissCurrentDeviceInfo()
            state.showLogoutConfirm -> vm.dismissLogoutConfirm()
            state.showResetDeviceIdConfirm -> vm.dismissResetDeviceIdConfirm()
            state.qzxy.showLogoutConfirm -> vm.qzxyDismissLogoutConfirm()
            state.showOrderHistory -> vm.dismissOrderHistory()
            state.showWaterStats -> vm.dismissWaterStats()
            state.showQuickLinksSettings -> vm.dismissQuickLinksSettings()
            state.showSettings -> vm.dismissSettings()
        }
    }

    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            when (event) {
                is UiEvent.RequestWaterLocation -> waterLocationLauncher.launch(arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION,
                ))
                is UiEvent.OpenCampusPortal -> {
                    // 跳系统浏览器打开官方 HTTP 登录页；返回 App 后 onResume 检测联网
                    val url = vm.campusPortalUrl()
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }.onFailure {
                        Toast.makeText(context, "未找到可用的浏览器", Toast.LENGTH_LONG).show()
                    }
                }
                is UiEvent.Toast -> Toast.makeText(context, event.message, Toast.LENGTH_LONG).show()
                is UiEvent.Error -> snackbarHostState.showSnackbar(event.message)
            }
        }
    }

    LaunchedEffect(shortcutRequest) {
        val request = shortcutRequest ?: return@LaunchedEffect
        pendingShortcut.value = null
        vm.openDeviceShortcut(request)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        SimpleScreen(
            state = state,
            vm = vm,
            onPickIcon = { index ->
                pendingIconIndex = index
                iconPickerLauncher.launch("image/*")
            },
        )
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding(),
        )
    }

    // 退出登录确认
    if (state.showLogoutConfirm) {
        AlertDialog(
            onDismissRequest = vm::dismissLogoutConfirm,
            shape = com.inonvation.campbox.ui.theme.CardShapes.dialogCorner,
            title = { Text("确认退出") },
            text = { Text("退出后将清除本地登录状态与订单记录，确定退出吗？") },
            confirmButton = {
                TextButton(onClick = { vm.dismissLogoutConfirm(); vm.logout() }) {
                    Text("退出")
                }
            },
            dismissButton = {
                TextButton(onClick = vm::dismissLogoutConfirm) {
                    Text("取消")
                }
            },
        )
    }

    // 重置设备标识确认
    if (state.showResetDeviceIdConfirm) {
        AlertDialog(
            onDismissRequest = vm::dismissResetDeviceIdConfirm,
            shape = com.inonvation.campbox.ui.theme.CardShapes.dialogCorner,
            title = { Text("重置设备标识") },
            text = { Text("将更换设备标识并退出登录，已保存的账单历史和设置会保留。被限制登录或提示设备异常时可用此功能重试。") },
            confirmButton = {
                TextButton(onClick = { vm.dismissResetDeviceIdConfirm(); vm.resetDeviceId() }) {
                    Text("重置")
                }
            },
            dismissButton = {
                TextButton(onClick = vm::dismissResetDeviceIdConfirm) {
                    Text("取消")
                }
            },
        )
    }

    // 全屏设置页
    AnimatedVisibility(
        visible = state.showSettings,
        enter = slideInHorizontally { it },
        exit = slideOutHorizontally { it },
    ) {
        SettingsScreen(state = state, vm = vm)
    }
    AnimatedVisibility(
        visible = state.showQuickLinksSettings,
        enter = slideInHorizontally { it },
        exit = slideOutHorizontally { it },
    ) {
        QuickLinksSettingsScreen(state = state, vm = vm)
    }

    // 订单历史
    if (state.showOrderHistory) {
        OrderHistoryBottomSheet(orders = state.orderHistory, onDismiss = vm::dismissOrderHistory)
    }

    // 接水统计（长按累计花费）
    if (state.showWaterStats) {
        WaterStatsBottomSheet(
            stats = state.waterStats,
            recentOrders = state.orderHistory.take(10),
            hapticEnabled = state.hapticEnabled,
            onDismiss = vm::dismissWaterStats,
            onShowHistory = vm::showOrderHistory,
        )
    }

    // 发现新版本弹窗放在顶层：启动自动检查与设置页手动检查共用，不依赖设置页是否打开。
    state.updateInfo?.let { info ->
        UpdateAvailableDialog(
            info = info,
            startupUpdateReminder = state.startupUpdateReminder,
            onDismiss = { neverRemind ->
                vm.setStartupUpdateReminder(!neverRemind)
                vm.dismissUpdateDialog()
            },
            onDownload = { neverRemind ->
                vm.setStartupUpdateReminder(!neverRemind)
                vm.dismissUpdateDialog()
                val target = info.downloadUrl.ifBlank { info.releaseUrl }
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)))
                }.onFailure {
                    Toast.makeText(context, "未找到可用的浏览器", Toast.LENGTH_LONG).show()
                }
            },
        )
    }

    state.tokenDialogText?.let { TokenDialog(token = it, title = "我的 Token", onDismiss = vm::dismissCurrentToken) }
    state.deviceInfoDialogText?.let { TokenDialog(token = it, title = "设备信息", onDismiss = vm::dismissCurrentDeviceInfo) }
}

@Composable
private fun UpdateAvailableDialog(
    info: UpdateInfo,
    startupUpdateReminder: Boolean,
    onDismiss: (neverRemind: Boolean) -> Unit,
    onDownload: (neverRemind: Boolean) -> Unit,
) {
    // neverRemind 与 startupUpdateReminder 互为取反：勾选「不再提醒」后启动不再自动弹。
    var neverRemind by remember(info.version, startupUpdateReminder) { mutableStateOf(!startupUpdateReminder) }
    AlertDialog(
        onDismissRequest = { onDismiss(neverRemind) },
        shape = com.inonvation.campbox.ui.theme.CardShapes.dialogCorner,
        title = { Text("发现新版本 v${info.version}") },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 320.dp)
                    .verticalScroll(rememberScrollState()),
            ) {
                if (info.publishedAt.isNotBlank()) {
                    Text(
                        "发布于 ${info.publishedAt.take(10)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    info.notes.ifBlank { "暂无更新说明" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (info.downloadUrl.isBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "未找到 APK 附件，请前往发布页手动下载",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { neverRemind = !neverRemind },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Checkbox(
                        checked = neverRemind,
                        onCheckedChange = { neverRemind = it },
                    )
                    Text(
                        "不再提醒",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDownload(neverRemind) }) { Text("立即更新") }
        },
        dismissButton = {
            TextButton(onClick = { onDismiss(neverRemind) }) { Text("下次再说") }
        },
    )
}
