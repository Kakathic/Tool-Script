package com.tool.script.ui.html

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import com.tool.script.ui.main.AppTopBar
import com.tool.script.ui.main.LocalBackdropEpoch
import com.tool.script.ui.main.ProvideCorrectWindowSize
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
    // Thanh trên thường (không kính, không blur): WebView nằm ngay dưới thanh, nên không cần backdrop.
    CompositionLocalProvider(LocalGlassEnabled provides false) {
        Scaffold { _ ->
            Column(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface)) {
                AppTopBar(title = ctx.title, onBack = onClose, closeStyle = true)
                val appContext = LocalContext.current
                val holder = remember(ctx) {
                    createHtmlWebView(appContext, ctx, theme, card = false, auto = false, onClose = onClose, onHeight = {}).also { it.load() }
                }
                DisposableEffect(holder) {
                    onHolder(holder)
                    onDispose {
                        onHolder(null)
                        holder.destroy()
                    }
                }
                SideEffect { holder.setTheme(theme) }
                AndroidView(
                    factory = { holder.webView },
                    modifier = Modifier.fillMaxSize().navigationBarsPadding().imePadding(),
                )
            }
        }
    }
}
