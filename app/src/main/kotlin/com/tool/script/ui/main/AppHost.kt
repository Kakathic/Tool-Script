package com.tool.script.ui.main

import android.graphics.Color
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.tool.script.R
import com.tool.script.boot.BootViewModel
import com.tool.script.boot.SplashScreen
import com.tool.script.crash.CrashActivity
import com.tool.script.subapp.AppSession
import com.tool.script.subapp.SubApp
import com.tool.script.ui.theme.ThemeMode
import com.tool.script.ui.theme.ThemePrefs
import com.tool.script.ui.theme.ToolScriptTheme
import com.tool.script.ui.theme.isDarkTheme
import com.tool.script.util.AppLanguage
import com.tool.script.util.EnvFile
import com.tool.script.util.LanguagePrefs
import com.tool.script.util.Util
import kotlin.concurrent.thread

/**
 * Khung giao diện dùng chung của app chính ([com.tool.script.MainActivity]) và app phụ ([com.tool.script.SubAppActivity]):
 * chủ đề, ngôn ngữ, thanh hệ thống, rồi luồng khởi động tới màn hình chính của [session].
 *
 * @param backdropEpoch xem [LocalBackdropEpoch]; [resumeEpoch] xem [LocalResumeEpoch]; [prefsEpoch] tăng khi app quay lại từ nền, để đọc lại chủ đề / ngôn ngữ đã lưu.
 * @param onRootBack Back lần hai ở màn hình chính (xem [MainScreen]); [rootBackHint] là toast của lần đầu.
 */
@Composable
fun AppHost(
    activity: ComponentActivity,
    session: AppSession,
    backdropEpoch: Int,
    resumeEpoch: Int,
    prefsEpoch: Int,
    openLogId: Int?,
    onLogOpened: () -> Unit,
    onRootBack: () -> Unit,
    @StringRes rootBackHint: Int,
) {
    val activityContext = LocalContext.current
    val systemConfig = LocalConfiguration.current
    // Đọc lại mỗi khi cấu hình đổi (Android 13+: người dùng có thể đổi ngôn ngữ app từ Cài đặt hệ thống).
    var language by remember(systemConfig, prefsEpoch) { mutableStateOf(LanguagePrefs.load(activityContext)) }
    // Android 12 trở xuống: bọc Context + Configuration của Compose để đổi ngôn ngữ ngay mà không dựng lại Activity
    // (lệnh shell đang chạy gắn với màn hình này). Android 13+: hệ thống tự áp dụng nên không cần bọc.
    val context = remember(language, activityContext, systemConfig) { LanguagePrefs.localize(activityContext, language) }
    val localeProviders: Array<ProvidedValue<*>> = if (Build.VERSION.SDK_INT < 33) {
        arrayOf(LocalContext provides context, LocalConfiguration provides context.resources.configuration)
    } else {
        emptyArray()
    }
    var themeMode by remember(prefsEpoch) { mutableStateOf(ThemePrefs.load(context)) }
    var hapticEnabled by remember(prefsEpoch) { mutableStateOf(ThemePrefs.loadHaptic(context)) }
    var blurEnabled by remember(prefsEpoch) { mutableStateOf(ThemePrefs.loadBlur(context)) }
    var glassEnabled by remember(prefsEpoch) { mutableStateOf(ThemePrefs.loadGlass(context)) }
    val dark = isDarkTheme(themeMode)
    // Thanh trạng thái / thanh điều hướng đổi màu icon theo chủ đề app (có thể khác chủ đề hệ thống).
    DisposableEffect(dark) {
        val barStyle = if (dark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        activity.enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        onDispose { }
    }
    // Miuix (OverlayDialog) cần NavigationEventDispatcher để bắt nút Back. ComponentActivity (activity >= 1.12)
    // chính là NavigationEventDispatcherOwner; cung cấp rõ ràng để không phụ thuộc việc tìm qua view tree.
    CompositionLocalProvider(*localeProviders, LocalNavigationEventDispatcherOwner provides activity, LocalBackdropEpoch provides backdropEpoch, LocalResumeEpoch provides resumeEpoch) {
        ToolScriptTheme(themeMode, hapticEnabled) {
            ProvideCorrectWindowSize {
                AppRoot(
                    activity = activity,
                    session = session,
                    themeMode = themeMode,
                    hapticEnabled = hapticEnabled,
                    onHapticChange = {
                        hapticEnabled = it
                        ThemePrefs.saveHaptic(context, it)
                    },
                    blurEnabled = blurEnabled,
                    onBlurChange = {
                        blurEnabled = it
                        ThemePrefs.saveBlur(context, it)
                    },
                    glassEnabled = glassEnabled,
                    onGlassChange = {
                        glassEnabled = it
                        ThemePrefs.saveGlass(context, it)
                    },
                    onThemeChange = {
                        themeMode = it
                        ThemePrefs.save(context, it)
                    },
                    language = language,
                    onLanguageChange = { chosen ->
                        language = chosen
                        LanguagePrefs.save(activityContext, chosen)
                        // env.sh có LANGAPP nên ghi lại bản mới; lệnh chạy sau đó thấy ngôn ngữ app vừa chọn.
                        val appContext = activity.applicationContext
                        thread(name = "env-refresh") { runCatching { EnvFile.prepare(appContext, chosen) } }
                    },
                    onExit = { activity.finish() },
                    openLogId = openLogId,
                    onLogOpened = onLogOpened,
                    onRootBack = onRootBack,
                    rootBackHint = rootBackHint,
                )
            }
        }
    }
}

/**
 * Luồng: Splash -> xin quyền bộ nhớ (từ chối thì thoát) -> dò backend, chạy script -> nạp TOML -> màn hình chính.
 */
@Composable
private fun AppRoot(
    activity: ComponentActivity,
    session: AppSession,
    themeMode: ThemeMode,
    hapticEnabled: Boolean,
    onHapticChange: (Boolean) -> Unit,
    blurEnabled: Boolean,
    onBlurChange: (Boolean) -> Unit,
    glassEnabled: Boolean,
    onGlassChange: (Boolean) -> Unit,
    onThemeChange: (ThemeMode) -> Unit,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onExit: () -> Unit,
    openLogId: Int?,
    onLogOpened: () -> Unit,
    onRootBack: () -> Unit,
    @StringRes rootBackHint: Int,
) {
    val context = LocalContext.current
    val vm: BootViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (Util.hasAllFilesAccess(context)) vm.start(session) else onExit()
    }
    // Android 7 đến 10: hộp thoại quyền ghi bộ nhớ thường.
    val legacyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.start(session) else onExit()
    }
    LaunchedEffect(Unit) {
        if (Util.hasAllFilesAccess(context)) {
            vm.start(session)
        } else if (Util.needsLegacyStoragePermission()) {
            legacyLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            try {
                permissionLauncher.launch(Util.allFilesAccessIntent(context))
            } catch (_: Exception) {
                // Máy không mở được màn hình cấp quyền riêng cho app: mở màn hình chung.
                permissionLauncher.launch(
                    android.content.Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                )
            }
        }
    }

    // Lỗi nghiêm trọng (vd main.toml sai cú pháp, app phụ không tìm thấy main.toml): sang Trung tâm lỗi rồi đóng màn hình này.
    val fatal = state.fatal
    LaunchedEffect(fatal) {
        if (fatal != null) {
            CrashActivity.launch(context, context.getString(R.string.crash_config_error), fatal, fatal = true)
            onExit()
        }
    }

    val result = state.result
    if (result != null) {
        MainScreen(
            result = result,
            themeMode = themeMode,
            onThemeChange = onThemeChange,
            hapticEnabled = hapticEnabled,
            onHapticChange = onHapticChange,
            blurEnabled = blurEnabled,
            onBlurChange = onBlurChange,
            glassEnabled = glassEnabled,
            onGlassChange = onGlassChange,
            language = language,
            onLanguageChange = onLanguageChange,
            onShowDetails = { title, text -> CrashActivity.launch(context, title, text, fatal = false) },
            openLogId = openLogId,
            onLogOpened = onLogOpened,
            isSubApp = session.isSub,
            onRootBack = onRootBack,
            rootBackHint = rootBackHint,
            // App phụ: "Khởi động lại" mở lại chính nó, "Đóng" chỉ đóng app phụ (không thoát tiến trình, app chính vẫn chạy).
            onRestartApp = if (session.isSub) ({ SubApp.restart(activity, session) }) else null,
            onCloseApp = if (session.isSub) ({ SubApp.close(activity, session) }) else null,
        )
    } else {
        SplashScreen(state)
    }
}
