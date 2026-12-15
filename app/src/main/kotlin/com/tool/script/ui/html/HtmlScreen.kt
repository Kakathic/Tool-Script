package com.tool.script.ui.html

import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.tool.script.R
import com.tool.script.ui.files.FileMenuButton
import com.tool.script.ui.files.MenuRow
import com.tool.script.ui.main.AppTopBar
import com.tool.script.ui.main.LocalBackdropEpoch
import com.tool.script.ui.main.ProvideCorrectWindowSize
import com.tool.script.ui.main.rememberPageMenuState
import com.tool.script.ui.theme.LocalGlassEnabled
import com.tool.script.ui.theme.ThemePrefs
import com.tool.script.ui.theme.ToolScriptTheme
import com.tool.script.ui.theme.isDarkTheme
import com.tool.script.util.LanguagePrefs
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Màu giao diện hiện tại của Miuix, đổi thành biến CSS cho trang HTML. */
@Composable
fun rememberHtmlTheme(): HtmlTheme {
    val scheme = MiuixTheme.colorScheme
    return HtmlTheme(bg = scheme.surface.toArgb(), fg = scheme.onSurface.toArgb(), accent = scheme.primary.toArgb())
}

/**
 * Khung dựng của [com.tool.script.HtmlActivity]: cùng chủ đề / ngôn ngữ đã lưu như app chính (dựng giống TerminalHost), thanh trên có tiêu đề và nút X.
 * [onHolder] báo WebView đã tạo để Activity xử lý nút Back.
 */
@Composable
fun HtmlHost(
    activity: ComponentActivity,
    backdropEpoch: Int,
    prefsEpoch: Int,
    ctx: HtmlContext,
    onHolder: (HtmlWebHolder?) -> Unit,
    onClose: () -> Unit,
) {
    val activityContext = LocalContext.current
    val systemConfig = LocalConfiguration.current
    val language by remember(systemConfig, prefsEpoch) { mutableStateOf(LanguagePrefs.load(activityContext)) }
    val context = remember(language, activityContext, systemConfig) { LanguagePrefs.localize(activityContext, language) }
    // Android 12 trở xuống: bọc Context + Configuration để áp ngôn ngữ app chọn; Android 13+ hệ thống tự áp dụng.
    val localeProviders: Array<ProvidedValue<*>> = if (Build.VERSION.SDK_INT < 33) {
        arrayOf(LocalContext provides context, LocalConfiguration provides context.resources.configuration)
    } else {
        emptyArray()
    }
    val themeMode by remember(prefsEpoch) { mutableStateOf(ThemePrefs.load(context)) }
    val haptic by remember(prefsEpoch) { mutableStateOf(ThemePrefs.loadHaptic(context)) }
    val dark = isDarkTheme(themeMode)
    DisposableEffect(dark) {
        val barStyle = if (dark) {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        }
        activity.enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
        onDispose { }
    }
    CompositionLocalProvider(*localeProviders, LocalNavigationEventDispatcherOwner provides activity, LocalBackdropEpoch provides backdropEpoch) {
        ToolScriptTheme(themeMode, haptic) {
            ProvideCorrectWindowSize {
                HtmlPageScreen(ctx, onHolder, onClose)
            }
        }
    }
}

@Composable
private fun HtmlPageScreen(ctx: HtmlContext, onHolder: (HtmlWebHolder?) -> Unit, onClose: () -> Unit) {
    val theme = rememberHtmlTheme()
    val context = LocalContext.current
    val view = LocalView.current
    // Toàn màn hình (menu ba chấm hoặc `fullscreen = true`): ẩn thanh trên và thanh điều hướng (giữ thanh trạng thái); thoát bằng bấm Back hai lần liên tiếp.
    var fullscreen by remember { mutableStateOf(ctx.fullscreen) }
    var lastBack by remember { mutableLongStateOf(0L) }
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(fullscreen) {
        val controller = activity?.window?.let { WindowCompat.getInsetsController(it, view) }
        if (fullscreen && controller != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.navigationBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.navigationBars()) }
    }
    // Vào toàn màn hình (kể cả mở sẵn bằng TOML, lúc đó không có thanh trên để tìm menu) thì nhắc cách thoát.
    val backAgainText = if (ctx.fullscreen) R.string.html_back_again_close else R.string.html_back_again
    LaunchedEffect(fullscreen) {
        if (fullscreen) Toast.makeText(context, backAgainText, Toast.LENGTH_SHORT).show()
    }
    BackHandler(enabled = fullscreen) {
        val now = System.currentTimeMillis()
        if (now - lastBack < 2000L) {
            // Mở sẵn toàn màn hình bằng TOML thì Back hai lần thoát luôn trang; vào toàn màn hình từ menu thì chỉ thoát toàn màn hình.
            if (ctx.fullscreen) onClose() else fullscreen = false
        } else {
            lastBack = now
            Toast.makeText(context, backAgainText, Toast.LENGTH_SHORT).show()
        }
    }
    val moreState = rememberPageMenuState()
    val rows = listOf(MenuRow(stringResource(R.string.html_fullscreen), selected = fullscreen) { fullscreen = !fullscreen })

    // Thanh trên thường (không kính, không blur): WebView nằm ngay dưới thanh, nên không cần backdrop.
    CompositionLocalProvider(LocalGlassEnabled provides false) {
        Scaffold { _ ->
            Column(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface)) {
                if (!fullscreen) {
                    AppTopBar(
                        title = ctx.title,
                        onBack = onClose,
                        closeStyle = true,
                        actions = { FileMenuButton(rows, moreState, stringResource(R.string.html_more)) },
                    )
                }
                val scope = rememberCoroutineScope()
                val runner = remember(ctx) { HtmlRunner(ctx, scope, context) }
                val holder = remember(ctx) {
                    createHtmlWebView(context, ctx, theme, card = false, auto = false, onClose = onClose, onHeight = {}, onRun = runner::start).also { it.load() }
                }
                DisposableEffect(holder) {
                    onHolder(holder)
                    onDispose {
                        onHolder(null)
                        holder.destroy()
                    }
                }
                SideEffect { holder.setTheme(theme) }
                runner.log?.let { entry -> HtmlLogDialog(entry) { runner.log = null } }
                AndroidView(
                    factory = { holder.webView },
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (fullscreen) Modifier.statusBarsPadding() else Modifier)
                        .navigationBarsPadding()
                        .imePadding(),
                )
            }
        }
    }
}
