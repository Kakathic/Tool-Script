package com.tool.script.ui.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.animateScrollBy
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import androidx.compose.ui.platform.PlatformTextInputSession
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import coil3.compose.AsyncImage
import com.tool.script.R
import com.tool.script.ui.feedback.spanOf
import com.tool.script.ui.main.AppTopBar
import com.tool.script.ui.main.BlurRequests
import com.tool.script.ui.main.DialogBlurScrim
import com.tool.script.ui.main.LocalBackdropEpoch
import com.tool.script.ui.main.LocalBlurRequests
import com.tool.script.ui.main.LocalGlassBackdrop
import com.tool.script.ui.main.ProvideCorrectWindowSize
import com.tool.script.ui.main.isBlurSupported
import com.tool.script.ui.main.rememberBarBackdrop
import com.tool.script.ui.theme.AppTextField
import com.tool.script.ui.theme.LocalGlassEnabled
import com.tool.script.ui.theme.ThemePrefs
import com.tool.script.ui.theme.ToolScriptTheme
import com.tool.script.ui.theme.isDarkTheme
import com.tool.script.util.AppIcons
import com.tool.script.util.LanguagePrefs
import com.tool.script.util.Util
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.key.utf16CodePoint
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.geometry.Offset
import com.tool.script.ui.terminal.emu.A_BOLD
import com.tool.script.ui.terminal.emu.A_FAINT
import com.tool.script.ui.terminal.emu.A_INVERSE
import com.tool.script.ui.terminal.emu.A_INVISIBLE
import com.tool.script.ui.terminal.emu.A_ITALIC
import com.tool.script.ui.terminal.emu.A_STRIKE
import com.tool.script.ui.terminal.emu.A_UNDERLINE
import com.tool.script.ui.terminal.emu.COLOR_DEFAULT
import com.tool.script.ui.terminal.emu.KeyEncoder
import com.tool.script.ui.terminal.emu.RGB_FLAG
import com.tool.script.ui.terminal.emu.TermKeyCode
import com.tool.script.ui.terminal.emu.WIDE_TAIL
import kotlin.math.ceil
import android.app.Activity
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.heightIn
import androidx.compose.animation.core.AnimationState
import androidx.compose.animation.core.animateDecay
import androidx.compose.animation.core.exponentialDecay
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Job
import kotlin.math.roundToInt
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalView
import android.content.Intent
import com.tool.script.ui.files.FileGlassMenuHost
import com.tool.script.ui.files.FileMenuButton
import com.tool.script.ui.files.MenuRow
import com.tool.script.ui.main.rememberPageMenuState

/**
 * Khung của [com.tool.script.TerminalActivity]: ngôn ngữ, chủ đề, thanh hệ thống rồi tới [TerminalScreen].
 * Cùng cách dựng với [com.tool.script.ui.files.FileManagerHost].
 */
@Composable
fun TerminalHost(activity: ComponentActivity, backdropEpoch: Int, prefsEpoch: Int, group: TerminalGroup, title: String, onClose: () -> Unit) {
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
    val blur by remember(prefsEpoch) { mutableStateOf(ThemePrefs.loadBlur(context)) }
    val glass by remember(prefsEpoch) { mutableStateOf(ThemePrefs.loadGlass(context)) }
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
                TerminalScreen(group = group, title = title, blurEnabled = blur, glassEnabled = glass, onClose = onClose)
            }
        }
    }
}

private val TermBg = Color(0xFF000000)

/** Màu chữ / icon trên nền đen của thanh phím phụ và thanh soạn văn bản (không đổi theo chủ đề sáng / màu động). */
private val TermFg = Color(0xFFE6E6E6)
private val TermFgInt = 0xFFE5E5E5.toInt()
private val TermBgInt = 0xFF000000.toInt()
private const val SelInt = 0x663B82F6

/** Bảng 256 màu xterm; 16 màu đầu theo bảng màu mặc định của Termux. */
private val PALETTE = IntArray(256).also { p ->
    val base = intArrayOf(
        0x000000, 0xCD0000, 0x00CD00, 0xCDCD00, 0x6495ED, 0xCD00CD, 0x00CDCD, 0xE5E5E5,
        0x7F7F7F, 0xFF0000, 0x00FF00, 0xFFFF00, 0x5C5CFF, 0xFF00FF, 0x00FFFF, 0xFFFFFF,
    )
    for (i in 0 until 16) p[i] = 0xFF000000.toInt() or base[i]
    val steps = intArrayOf(0, 95, 135, 175, 215, 255)
    for (i in 0 until 216) p[16 + i] = 0xFF000000.toInt() or (steps[i / 36] shl 16) or (steps[i / 6 % 6] shl 8) or steps[i % 6]
    for (i in 0 until 24) {
        val v = 8 + i * 10
        p[232 + i] = 0xFF000000.toInt() or (v shl 16) or (v shl 8) or v
    }
}

private fun resolve(c: Int, default: Int): Int = when {
    c == COLOR_DEFAULT -> default
    c and RGB_FLAG != 0 -> 0xFF000000.toInt() or (c and 0xFFFFFF)
    else -> PALETTE[c and 0xFF]
}

/**
 * Màn hình Terminal kiểu Termux: lưới ký tự vẽ bằng Canvas, shell thật trong PTY, bàn phím mềm gõ thẳng vào shell,
 * hàng phím phụ (ESC, CTRL, ALT, mũi tên, F1-F12...), nhiều phiên, chụm hai ngón đổi cỡ chữ, vuốt để cuộn,
 * nhấn giữ để chọn chữ (hai tay cầm + thanh Sao chép / Dán).
 * Thanh trên chỉ có tiêu đề (không có mũi tên, thoát bằng nút Back hệ thống) và hai menu: danh sách phiên (Phiên mới, Đóng phiên, Đóng tất cả từ 2 phiên) và menu ba chấm.
 */
@Composable
private fun TerminalScreen(group: TerminalGroup, title: String, blurEnabled: Boolean, glassEnabled: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scheme = MiuixTheme.colorScheme
    val session = group.sessions.getOrNull(group.selected)
    if (session == null) {
        LaunchedEffect(Unit) { onClose() }
        return
    }

    val prefs = remember { context.getSharedPreferences("terminal", Context.MODE_PRIVATE) }
    var fontSp by remember { mutableFloatStateOf(prefs.getFloat("font", DEFAULT_FONT_SP)) }
    var keepOn by remember { mutableStateOf(prefs.getBoolean("keep_on", false)) }
    var showKeys by remember { mutableStateOf(prefs.getBoolean("keys", true)) }
    var offset by remember(session) { mutableIntStateOf(0) }
    var ctrl by remember { mutableStateOf(false) }
    var alt by remember { mutableStateOf(false) }
    var composing by remember { mutableStateOf(false) }
    var composeText by remember { mutableStateOf(TextFieldValue()) }
    var refocus by remember { mutableIntStateOf(0) }
    // Trang SYM của hàng phím phụ đang bật: lúc đó ô nhập ẩn của terminal mới bật gợi ý / soạn chữ của bàn phím (xem TerminalView.suggestions).
    var symPage by remember { mutableStateOf(false) }
    // Hàng phím bị ẩn, hoặc đang mở thanh soạn MSG (thay hàng phím): SYM tự tắt như khi trang phím biến mất.
    LaunchedEffect(showKeys, composing) { if (!showKeys || composing) symPage = false }
    // Toàn màn hình (menu): ẩn thanh trên và thanh điều hướng (vẫn giữ thanh trạng thái để xem đồng hồ); thoát bằng bấm Back hệ thống hai lần liên tiếp.
    val view = LocalView.current
    var fullscreen by remember { mutableStateOf(false) }
    var lastBack by remember { mutableLongStateOf(0L) }
    val barVisible = !fullscreen
    val activity = remember(context) { context.findActivity() }
    DisposableEffect(fullscreen) {
        val window = activity?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        if (fullscreen && controller != null) {
            controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.navigationBars())
        }
        onDispose { controller?.show(WindowInsetsCompat.Type.navigationBars()) }
    }
    BackHandler(enabled = fullscreen) {
        val now = System.currentTimeMillis()
        if (now - lastBack < 2000L) {
            fullscreen = false
        } else {
            lastBack = now
            Toast.makeText(context, R.string.terminal_back_again, Toast.LENGTH_SHORT).show()
        }
    }

    DisposableEffect(keepOn) {
        view.keepScreenOn = keepOn
        onDispose { view.keepScreenOn = false }
    }

    fun mods(): Int = (if (ctrl) KeyEncoder.CTRL else 0) or (if (alt) KeyEncoder.ALT else 0)

    val sendText: (String) -> Unit = { text ->
        if (text.isNotEmpty()) {
            val m = mods()
            ctrl = false
            alt = false
            offset = 0
            session.write(KeyEncoder.text(text.replace('\n', '\r'), m))
        }
    }
    val sendKey: (TermKeyCode, Int) -> Unit = { code, extra ->
        val m = mods() or extra
        ctrl = false
        alt = false
        offset = 0
        val inApp = session.isStarted && session.emu.altActive
        val held = m and (KeyEncoder.CTRL or KeyEncoder.ALT) != 0
        val text = when {
            // Ở dòng lệnh (shell không hiểu mã chỉnh Ctrl/Alt kiểu xterm như \e[1;5D, sẽ in ra chữ lạ): Ctrl/Alt + ←/→ là nhảy từ,
            // các phím di chuyển / chức năng khác gửi như phím thường. Chương trình toàn màn hình (vim, htop...) vẫn nhận mã đầy đủ.
            !inApp && held && code == TermKeyCode.Left -> "\u001bb"
            !inApp && held && code == TermKeyCode.Right -> "\u001bf"
            !inApp && held && code != TermKeyCode.Backspace && code != TermKeyCode.Enter ->
                KeyEncoder.key(code, m and (KeyEncoder.CTRL or KeyEncoder.ALT).inv(), session.isStarted && session.emu.appCursor)
            else -> KeyEncoder.key(code, m, session.isStarted && session.emu.appCursor)
        }
        session.write(text)
    }
    val paste = {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val text = cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
        if (text.isNotEmpty() && session.isStarted) {
            offset = 0
            session.write(KeyEncoder.paste(text, session.emu.bracketedPaste))
        }
    }

    val tabState = rememberPageMenuState()
    val moreState = rememberPageMenuState()
    val tabRows = group.sessions.mapIndexed { i, s ->
        MenuRow(s.title.ifBlank { stringResource(R.string.terminal_tab, s.id) }.take(28), selected = i == group.selected) { group.selected = i }
    }.let { rows ->
        // Phiên mới luôn có; Đóng phiên chuyển từ menu ba chấm sang; Đóng tất cả chỉ hiện từ 2 phiên trở lên.
        val extra = mutableListOf(
            MenuRow(stringResource(R.string.terminal_new_tab), dividerBefore = true) { group.add() },
            MenuRow(stringResource(R.string.terminal_close_tab)) { if (!group.close(group.selected)) onClose() },
        )
        if (group.sessions.size >= 2) {
            extra += MenuRow(stringResource(R.string.terminal_close_all)) {
                group.closeAll()
                onClose()
            }
        }
        rows + extra
    }
    val moreRows = listOf(
        MenuRow(stringResource(R.string.terminal_copy)) {
            if (session.isStarted) {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("terminal", session.emu.allText()))
                Toast.makeText(context, R.string.files_copied, Toast.LENGTH_SHORT).show()
            }
        },
        MenuRow(stringResource(R.string.terminal_share)) {
            if (session.isStarted) {
                val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, session.emu.allText())
                context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        },
        MenuRow(stringResource(R.string.terminal_reset)) { session.clearScreen() },
        MenuRow(stringResource(R.string.terminal_fullscreen), selected = fullscreen, dividerBefore = true) {
            fullscreen = !fullscreen
            if (fullscreen) Toast.makeText(context, R.string.terminal_back_again, Toast.LENGTH_SHORT).show()
        },
        MenuRow(stringResource(R.string.terminal_keep_on), selected = keepOn) {
            keepOn = !keepOn
            prefs.edit().putBoolean("keep_on", keepOn).apply()
        },
        MenuRow(stringResource(R.string.terminal_show_keys), selected = showKeys) {
            showKeys = !showKeys
            prefs.edit().putBoolean("keys", showKeys).apply()
        },
    ).let { rows ->
        // Shell đã chết thì có thêm mục mở lại ở cuối.
        val restart = if (!session.alive) listOf(MenuRow(stringResource(R.string.terminal_restart), dividerBefore = true) { session.restart() }) else emptyList()
        rows + restart
    }

    val fullBackdrop = rememberBarBackdrop(blurEnabled)
    val listBackdrop = rememberBarBackdrop(blurEnabled)
    val blurRequests = remember { BlurRequests() }
    CompositionLocalProvider(
        LocalBlurRequests provides (if (fullBackdrop != null) blurRequests else null),
        LocalGlassEnabled provides (glassEnabled && isBlurSupported()),
        LocalGlassBackdrop provides fullBackdrop,
    ) {
        Scaffold { _ ->
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().then(if (fullBackdrop != null) Modifier.layerBackdrop(fullBackdrop) else Modifier)) {
                    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    Box(Modifier.fillMaxSize().background(scheme.surface)) {
                        Box(Modifier.fillMaxSize().then(if (listBackdrop != null) Modifier.layerBackdrop(listBackdrop) else Modifier)) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .background(TermBg)
                                    .padding(top = if (barVisible) topInset + TopAppBarDefaults.CollapsedHeight else topInset)
                                    .imePadding()
                                    .navigationBarsPadding(),
                            ) {
                                TerminalView(
                                    session = session,
                                    fontSp = fontSp,
                                    onFontSp = { fontSp = it },
                                    onFontCommit = { prefs.edit().putFloat("font", fontSp).apply() },
                                    offset = offset,
                                    onOffset = { offset = it },
                                    onText = sendText,
                                    onKey = sendKey,
                                    onCtrl = { ctrl = !ctrl },
                                    onPaste = paste,
                                    refocus = refocus,
                                    suggestions = symPage,
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                )
                                if (composing) {
                                    ComposeBar(
                                        value = composeText,
                                        onValue = { composeText = it },
                                        onSend = {
                                            // Mỗi dòng được gửi như gõ Enter; Enter cuối để chạy luôn. Thanh vẫn mở để trả lời tiếp.
                                            sendText(composeText.text.trimEnd('\n', '\r') + "\n")
                                            composeText = TextFieldValue()
                                        },
                                        onClose = {
                                            composing = false
                                            refocus++
                                        },
                                    )
                                } else if (showKeys) {
                                    ExtraKeys(ctrl = ctrl, alt = alt, symPage = symPage, onSym = { symPage = !symPage }) { key ->
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        when (key.kind) {
                                            KeyKind.Code -> { sendKey(key.code!!, 0); refocus++ }
                                            KeyKind.Text -> { sendText(key.text); refocus++ }
                                            KeyKind.Ctrl -> ctrl = !ctrl
                                            KeyKind.Alt -> alt = !alt
                                            KeyKind.Msg -> composing = true
                                            KeyKind.Sym -> Unit
                                        }
                                    }
                                }
                            }
                        }

                        if (barVisible) {
                            AppTopBar(
                                title = title,
                                backdrop = listBackdrop,
                                scrolled = false,
                                actions = {
                                    FileMenuButton(tabRows, tabState, stringResource(R.string.terminal_sessions), AppIcons.BarTabs)
                                    FileMenuButton(moreRows, moreState, stringResource(R.string.terminal_more))
                                },
                            )
                            FileGlassMenuHost(tabRows, tabState, listBackdrop, AppIcons.BarTabs, 22.dp)
                            FileGlassMenuHost(moreRows, moreState, listBackdrop, AppIcons.FabMenu, 22.dp)
                        }
                    }
                }
                if (fullBackdrop != null) DialogBlurScrim(blurRequests, fullBackdrop)
            }
        }
    }
}

private const val DEFAULT_FONT_SP = 12f

private fun mapKey(key: Key): TermKeyCode? = when (key) {
    Key.DirectionUp -> TermKeyCode.Up
    Key.DirectionDown -> TermKeyCode.Down
    Key.DirectionLeft -> TermKeyCode.Left
    Key.DirectionRight -> TermKeyCode.Right
    Key.MoveHome -> TermKeyCode.Home
    Key.MoveEnd -> TermKeyCode.End
    Key.PageUp -> TermKeyCode.PageUp
    Key.PageDown -> TermKeyCode.PageDown
    Key.Insert -> TermKeyCode.Insert
    Key.Delete -> TermKeyCode.Delete
    Key.Tab -> TermKeyCode.Tab
    Key.Escape -> TermKeyCode.Escape
    Key.Enter, Key.NumPadEnter -> TermKeyCode.Enter
    Key.Backspace -> TermKeyCode.Backspace
    Key.F1 -> TermKeyCode.F1
    Key.F2 -> TermKeyCode.F2
    Key.F3 -> TermKeyCode.F3
    Key.F4 -> TermKeyCode.F4
    Key.F5 -> TermKeyCode.F5
    Key.F6 -> TermKeyCode.F6
    Key.F7 -> TermKeyCode.F7
    Key.F8 -> TermKeyCode.F8
    Key.F9 -> TermKeyCode.F9
    Key.F10 -> TermKeyCode.F10
    Key.F11 -> TermKeyCode.F11
    Key.F12 -> TermKeyCode.F12
    else -> null
}

/** Giữ Vol+ rồi bấm chữ như Termux: w a s d = mũi tên, p n = PgUp / PgDn, t = Tab, e = Esc, x = Del, 1-9 0 = F1-F10, h u l = ~ _ |. */
private fun volumeUpCombo(ch: Int): Pair<TermKeyCode?, String?>? = when (ch.toChar().lowercaseChar()) {
    'w' -> TermKeyCode.Up to null
    'a' -> TermKeyCode.Left to null
    's' -> TermKeyCode.Down to null
    'd' -> TermKeyCode.Right to null
    'p' -> TermKeyCode.PageUp to null
    'n' -> TermKeyCode.PageDown to null
    't' -> TermKeyCode.Tab to null
    'e' -> TermKeyCode.Escape to null
    'x' -> TermKeyCode.Delete to null
    'h' -> null to "~"
    'u' -> null to "_"
    'l' -> null to "|"
    '1' -> TermKeyCode.F1 to null
    '2' -> TermKeyCode.F2 to null
    '3' -> TermKeyCode.F3 to null
    '4' -> TermKeyCode.F4 to null
    '5' -> TermKeyCode.F5 to null
    '6' -> TermKeyCode.F6 to null
    '7' -> TermKeyCode.F7 to null
    '8' -> TermKeyCode.F8 to null
    '9' -> TermKeyCode.F9 to null
    '0' -> TermKeyCode.F10 to null
    else -> null
}

private const val SENTINEL = " "

/** Ô nhập ẩn đang soạn dở dài quá mức này thì đặt lại (tránh bộ đệm phình mãi khi bàn phím không chốt từ). */
private const val SINK_MAX = 64

/**
 * Phần thay đổi của ô nhập ẩn so với [old]: (số Backspace cần gửi, chữ cần gõ).
 * Bộ đệm chỉ là [SENTINEL] (vừa đặt lại): cách đơn giản, chữ thêm sau ký tự mẫu là chữ mới, mất ký tự mẫu là một Backspace.
 * Đang soạn dở (bộ đệm còn chữ): bàn phím có thể sửa giữa chừng (chọn gợi ý, sửa chính tả), nên so khớp phần đầu chung rồi
 * xóa phần lệch của chữ cũ và gõ phần mới; đếm theo điểm mã để emoji (cặp thay thế UTF-16) chỉ tính một Backspace.
 */
private fun sinkDelta(old: String, new: String): Pair<Int, String> {
    if (old == SENTINEL) {
        return when {
            new.length > SENTINEL.length -> 0 to (if (new.startsWith(SENTINEL)) new.substring(SENTINEL.length) else new)
            new.length < SENTINEL.length -> (SENTINEL.length - new.length) to ""
            new != SENTINEL -> 0 to new
            else -> 0 to ""
        }
    }
    var p = 0
    val n = minOf(old.length, new.length)
    while (p < n && old[p] == new[p]) p++
    // Không cắt đôi cặp thay thế (emoji...).
    if (p > 0 && ((p < old.length && Character.isLowSurrogate(old[p])) || (p < new.length && Character.isLowSurrogate(new[p])))) p--
    return old.codePointCount(p, old.length) to new.substring(p)
}

/**
 * Vùng terminal: vẽ lưới ký tự, nhận bàn phím (ô nhập ẩn bắt chữ từ bàn phím mềm, phím cứng qua onPreviewKeyEvent), cử chỉ chạm.
 * Ô nhập ẩn luôn giữ đúng một ký tự mồi: chữ thêm vào được gửi đi rồi ô được đặt lại; bị xóa bớt thì gửi Backspace.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun TerminalView(
    session: TerminalSession,
    fontSp: Float,
    onFontSp: (Float) -> Unit,
    onFontCommit: () -> Unit,
    offset: Int,
    onOffset: (Int) -> Unit,
    onText: (String) -> Unit,
    onKey: (TermKeyCode, Int) -> Unit,
    onCtrl: () -> Unit,
    onPaste: () -> Unit,
    refocus: Int,
    suggestions: Boolean,
    modifier: Modifier,
) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val keyboard = LocalSoftwareKeyboardController.current
    val focus = remember { FocusRequester() }
    val fontPx = with(density) { fontSp.sp.toPx() }
    val paint = remember(fontPx) { Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = Typeface.MONOSPACE; textSize = fontPx } }
    val linePaint = remember { Paint() }
    val cellW = remember(paint) { paint.measureText("M") }
    val cellH = remember(paint) { ceil(paint.fontMetrics.descent - paint.fontMetrics.ascent) }
    val ascent = -paint.fontMetrics.ascent

    var tick by remember { mutableIntStateOf(0) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var sink by remember { mutableStateOf(TextFieldValue(SENTINEL, TextRange(SENTINEL.length))) }
    fun resetSink() {
        sink = TextFieldValue(SENTINEL, TextRange(SENTINEL.length))
    }
    // Tắt gợi ý bằng cờ NO_SUGGESTIONS của Android (Compose không có cờ này). Không dùng kiểu Password vì bàn phím sẽ che chip dán clipboard thành "***".
    val noSuggestions by rememberUpdatedState(!suggestions)
    val noSuggestInterceptor = remember {
        object : PlatformTextInputInterceptor {
            override suspend fun interceptStartInputMethod(request: PlatformTextInputMethodRequest, nextHandler: PlatformTextInputSession): Nothing =
                nextHandler.startInputMethod(
                    object : PlatformTextInputMethodRequest {
                        override fun createInputConnection(outAttributes: EditorInfo): InputConnection {
                            val connection = request.createInputConnection(outAttributes)
                            if (noSuggestions) {
                                val autoFlags = InputType.TYPE_TEXT_FLAG_AUTO_CORRECT or InputType.TYPE_TEXT_FLAG_AUTO_COMPLETE
                                outAttributes.inputType = (outAttributes.inputType and autoFlags.inv()) or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                                // Không để bàn phím học từ từ những gì gõ trong terminal (lệnh, đường dẫn, mật khẩu...).
                                if (Build.VERSION.SDK_INT >= 26) outAttributes.imeOptions = outAttributes.imeOptions or EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING
                            }
                            return connection
                        }
                    },
                )
        }
    }
    // Vùng chọn: [dòng đầu, cột đầu, dòng cuối, cột cuối] theo chỉ số dòng toàn cục.
    var sel by remember(session) { mutableStateOf<IntArray?>(null) }
    // Menu Dán nổi khi nhấn giữ vào chỗ trống (vị trí chạm).
    var pasteAt by remember(session) { mutableStateOf<Offset?>(null) }
    var volUpHeld by remember { mutableStateOf(false) }
    var pinching by remember { mutableStateOf(false) }
    var zoomShow by remember { mutableStateOf(false) }
    var zoomTick by remember { mutableIntStateOf(0) }
    var lastAdded by remember(session) { mutableLongStateOf(0L) }

    val curOffset by rememberUpdatedState(offset)
    val curOnOffset by rememberUpdatedState(onOffset)
    val curOnText by rememberUpdatedState(onText)
    val curOnKey by rememberUpdatedState(onKey)
    val curOnCtrl by rememberUpdatedState(onCtrl)
    val curFontSp by rememberUpdatedState(fontSp)

    LaunchedEffect(session) {
        while (true) {
            if (session.consumeDirty()) tick++
            delay(16)
        }
    }
    LaunchedEffect(session, size, cellW, cellH) {
        if (size.width > 0 && size.height > 0) {
            val r = (size.height / cellH).toInt().coerceAtLeast(1)
            val c = (size.width / cellW).toInt().coerceAtLeast(2)
            // Đổi số cột làm chữ xếp lại, chỉ số dòng/cột của vùng chọn cũ không còn đúng nữa.
            if (session.isStarted && (session.emu.rows != r || session.emu.cols != c)) {
                sel = null
                pasteAt = null
            }
            session.attach(r, c)
        }
    }
    // Giữ nguyên chỗ đang đọc khi có dòng mới đẩy vào scrollback; màn hình phụ thì không có scrollback.
    LaunchedEffect(tick) {
        if (session.isStarted) {
            val added = session.emu.scrollbackAdded
            if (curOffset > 0 && added > lastAdded) curOnOffset(curOffset + (added - lastAdded).toInt())
            lastAdded = added
            val max = (session.emu.totalLines - session.emu.rows).coerceAtLeast(0)
            if (curOffset > max) curOnOffset(max)
        }
    }
    LaunchedEffect(zoomTick) {
        if (zoomTick > 0) {
            delay(1000)
            if (!pinching) zoomShow = false
        }
    }
    LaunchedEffect(suggestions) {
        resetSink()
        runCatching {
            focus.requestFocus()
            keyboard?.show()
        }
    }
    LaunchedEffect(refocus, session) {
        // Phím bấm từ hàng phím phụ (mũi tên, Tab, Ctrl+C...) hoặc đổi phiên làm dòng lệnh khác đi: bộ đệm đang soạn không còn khớp.
        resetSink()
        runCatching {
            focus.requestFocus()
            keyboard?.show()
        }
    }

    fun showKeyboard() {
        runCatching {
            focus.requestFocus()
            keyboard?.show()
        }
    }

    fun cellAt(p: Offset): Pair<Int, Int> {
        val emu = session.emu
        val first = (emu.totalLines - emu.rows - curOffset).coerceAtLeast(0)
        val r = (p.y / cellH).toInt().coerceIn(0, emu.rows - 1)
        val c = (p.x / cellW).toInt().coerceIn(0, emu.cols - 1)
        return (first + r) to c
    }

    val scope = rememberCoroutineScope()
    var flingJob by remember { mutableStateOf<Job?>(null) }
    var scrollAcc by remember { mutableFloatStateOf(0f) }

    // Áp một đoạn cuộn [dy] (px): màn hình chính cuộn scrollback, màn hình phụ gửi mũi tên, chương trình bật chuột nhận lăn chuột.
    fun scrollBy(dy: Float, pos: Offset) {
        if (!session.isStarted) return
        scrollAcc += dy
        val lines = (scrollAcc / cellH).toInt()
        if (lines == 0) return
        scrollAcc -= lines * cellH
        val emu = session.emu
        when {
            emu.mouseMode != 0 -> {
                val c = (pos.x / cellW).toInt().coerceIn(0, emu.cols - 1)
                val r = (pos.y / cellH).toInt().coerceIn(0, emu.rows - 1)
                repeat(kotlin.math.abs(lines).coerceAtMost(5)) { emu.sendMouse(if (lines > 0) 64 else 65, c, r, true) }
            }
            emu.altActive -> repeat(kotlin.math.abs(lines).coerceAtMost(10)) { curOnKey(if (lines > 0) TermKeyCode.Up else TermKeyCode.Down, 0) }
            else -> {
                val max = (emu.totalLines - emu.rows).coerceAtLeast(0)
                curOnOffset((curOffset + lines).coerceIn(0, max))
            }
        }
    }

    Box(
        modifier
            .background(TermBg)
            .onSizeChanged { size = it }
            .pointerInput(cellW, cellH, session) {
                detectTapGestures(onLongPress = { p ->
                    if (session.isStarted) {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        // Nhấn giữ vào chữ: chọn cả từ; vào chỗ trống: chỉ hiện menu Dán.
                        val (line, c) = cellAt(p)
                        val emu = session.emu
                        val row = emu.lineAt(line)
                        val blank = { x: Int -> row.chars[x] == 0 || row.chars[x] == 32 }
                        if (blank(c)) {
                            sel = null
                            pasteAt = p
                        } else {
                            var l = c
                            var r = c
                            while (l > 0 && !blank(l - 1)) l--
                            while (r < emu.cols - 1 && !blank(r + 1)) r++
                            sel = intArrayOf(line, l, line, r)
                            pasteAt = null
                        }
                        tick++
                    }
                }, onTap = { p ->
                    flingJob?.cancel()
                    sel = null
                    pasteAt = null
                    showKeyboard()
                    if (session.isStarted && session.emu.mouseMode != 0) {
                        val first = (session.emu.totalLines - session.emu.rows - curOffset).coerceAtLeast(0)
                        val (line, c) = cellAt(p)
                        val r = line - first
                        session.emu.sendMouse(0, c, r, true)
                        session.emu.sendMouse(0, c, r, false)
                    }
                })
            }
            .pointerInput(cellW, cellH, session) {
                val tracker = VelocityTracker()
                detectVerticalDragGestures(
                    onDragStart = { _ ->
                        flingJob?.cancel()
                        scrollAcc = 0f
                        tracker.resetTracking()
                    },
                    onVerticalDrag = { change, dy ->
                        if (session.isStarted && !pinching) {
                            change.consume()
                            tracker.addPosition(change.uptimeMillis, change.position)
                            val emu = session.emu
                            val special = emu.altActive || emu.mouseMode != 0
                            scrollBy(dy, change.position)
                        }
                    },
                    onDragEnd = {
                        // Vuốt có đà: sau khi nhấc tay, cuộn tiếp và giảm dần theo vận tốc ngón tay.
                        val v = tracker.calculateVelocity().y
                        val emu = if (session.isStarted) session.emu else null
                        val special = emu != null && (emu.altActive || emu.mouseMode != 0)
                        if (emu != null && !pinching && kotlin.math.abs(v) > 200f ) {
                            val pos = Offset(size.width / 2f, size.height / 2f)
                            flingJob = scope.launch {
                                var last = 0f
                                AnimationState(initialValue = 0f, initialVelocity = v).animateDecay(exponentialDecay(frictionMultiplier = 0.7f)) {
                                    val d = value - last
                                    last = value
                                    scrollBy(d, pos)
                                    val atEnd = !special && ((velocity > 0f && curOffset >= (emu.totalLines - emu.rows).coerceAtLeast(0)) || (velocity < 0f && curOffset <= 0))
                                    if (atEnd) cancelAnimation()
                                }
                            }
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                // Chụm hai ngón đổi cỡ chữ: đọc ở lượt Initial và chặn các cử chỉ khác (cuộn, chạm) trong lúc chụm.
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    var last = 0f
                    var base = curFontSp
                    var changed = false
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val down = event.changes.filter { it.pressed }
                        if (down.size >= 2) {
                            pinching = true
                            zoomShow = true
                            val d = (down[0].position - down[1].position).getDistance()
                            if (last > 0f && d > 0f) {
                                base = (base * d / last).coerceIn(3f, 30f)
                                onFontSp(base)
                                changed = true
                            }
                            last = d
                            event.changes.forEach { it.consume() }
                        } else {
                            last = 0f
                        }
                    } while (event.changes.any { it.pressed })
                    pinching = false
                    if (changed) onFontCommit()
                    zoomTick++
                }
            },
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val t = tick
            if (!session.isStarted) return@Canvas
            val emu = session.emu
            val selection = sel?.let { s -> if (s[0] < s[2] || (s[0] == s[2] && s[1] <= s[3])) s else intArrayOf(s[2], s[3], s[0], s[1]) }
            drawIntoCanvas { canvas ->
                val nc = canvas.nativeCanvas
                synchronized(emu.lock) {
                    val rows = emu.rows
                    val cols = emu.cols
                    val total = emu.totalLines
                    val first = (total - rows - curOffset).coerceAtLeast(0)
                    val cursorLine = emu.screenStart + emu.cy
                    val showCursor = emu.cursorVisible && curOffset == 0
                    val fgs = IntArray(cols)
                    val bgs = IntArray(cols)
                    for (r in 0 until rows) {
                        val li = first + r
                        if (li >= total) break
                        val row = emu.lineAt(li)
                        val y = r * cellH
                        for (x in 0 until minOf(cols, row.size)) {
                            val attr = row.attr[x]
                            var fgIdx = row.fg[x]
                            if (attr and A_BOLD != 0 && fgIdx in 0..7) fgIdx += 8
                            var fc = resolve(fgIdx, TermFgInt)
                            var bc = resolve(row.bg[x], TermBgInt)
                            if (attr and A_INVERSE != 0) { val tmp = fc; fc = bc; bc = tmp }
                            if (selection != null && (li > selection[0] || (li == selection[0] && x >= selection[1])) && (li < selection[2] || (li == selection[2] && x <= selection[3]))) bc = SelInt
                            if (attr and A_FAINT != 0) fc = (fc and 0x00FFFFFF) or (0x99 shl 24)
                            // Con trỏ: luôn là khối trắng, chữ bên dưới đen, bất kể màu / đảo màu của ô.
                            if (showCursor && li == cursorLine && x == emu.cx) { fc = TermBgInt; bc = TermFgInt }
                            fgs[x] = fc
                            bgs[x] = bc
                        }
                        // Nền: gom các ô liền nhau cùng màu.
                        var x = 0
                        val n = minOf(cols, row.size)
                        paint.style = Paint.Style.FILL
                        while (x < n) {
                            val bc = bgs[x]
                            var e = x + 1
                            while (e < n && bgs[e] == bc) e++
                            if (bc != TermBgInt) {
                                paint.color = bc
                                nc.drawRect(x * cellW, y, e * cellW, y + cellH, paint)
                            }
                            x = e
                        }
                        // Chữ: gom các ô ASCII liền nhau cùng kiểu; ký tự khác ASCII vẽ riêng từng ô.
                        x = 0
                        while (x < n) {
                            val ch = row.chars[x]
                            val attr = row.attr[x]
                            if (ch == WIDE_TAIL || ((ch == 0 || ch == 32) && attr and (A_UNDERLINE or A_STRIKE) == 0) || attr and A_INVISIBLE != 0) { x++; continue }
                            paint.color = fgs[x]
                            paint.isFakeBoldText = attr and A_BOLD != 0
                            paint.textSkewX = if (attr and A_ITALIC != 0) -0.25f else 0f
                            var e = x + 1
                            val text: String
                            if (ch in 32..126 || ch == 0) {
                                val sb = StringBuilder()
                                sb.append(if (ch == 0) ' ' else ch.toChar())
                                while (e < n) {
                                    val c2 = row.chars[e]
                                    if ((c2 in 32..126 || c2 == 0) && fgs[e] == fgs[x] && row.attr[e] == attr) {
                                        sb.append(if (c2 == 0) ' ' else c2.toChar())
                                        e++
                                    } else {
                                        break
                                    }
                                }
                                text = sb.toString()
                            } else {
                                text = String(Character.toChars(ch))
                                if (e < n && row.chars[e] == WIDE_TAIL) e++
                            }
                            nc.drawText(text, x * cellW, y + ascent, paint)
                            if (attr and (A_UNDERLINE or A_STRIKE) != 0) {
                                linePaint.color = fgs[x]
                                if (attr and A_UNDERLINE != 0) nc.drawRect(x * cellW, y + cellH - 2f, e * cellW, y + cellH - 1f, linePaint)
                                if (attr and A_STRIKE != 0) nc.drawRect(x * cellW, y + cellH / 2f, e * cellW, y + cellH / 2f + 1f, linePaint)
                            }
                            x = e
                        }
                    }
                    paint.isFakeBoldText = false
                    paint.textSkewX = 0f
                }
            }
        }

        if (zoomShow) {
            Box(
                Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xCC303030))
                    .padding(horizontal = 14.dp, vertical = 6.dp),
            ) {
                Text(text = "${(fontSp / DEFAULT_FONT_SP * 100f).roundToInt()}%", color = Color.White, fontSize = 15.sp)
            }
        }

        // Chọn chữ: hai tay cầm kéo được và thanh nổi Sao chép / Dán phía trên vùng chọn.
        val selNow = sel
        if (session.isStarted && selNow != null) {
            val emu = session.emu
            val first = (emu.totalLines - emu.rows - offset).coerceAtLeast(0)
            val startRow = selNow[0] - first
            val endRow = selNow[2] - first
            val handlePx = with(density) { 24.dp.toPx() }
            val startPos = Offset(selNow[1] * cellW, (startRow + 1) * cellH)
            val endPos = Offset((selNow[3] + 1) * cellW, (endRow + 1) * cellH)
            val doCopy = {
                val text = emu.text(selNow[0], selNow[1], selNow[2], selNow[3])
                if (text.isNotEmpty()) {
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("terminal", text))
                    Toast.makeText(context, R.string.files_copied, Toast.LENGTH_SHORT).show()
                }
                sel = null
            }
            if (startRow in 0 until emu.rows) {
                SelectionHandle(startPos, handlePx) { abs ->
                    val (line, c) = cellAt(abs - Offset(0f, cellH))
                    val cur = sel
                    if (cur != null && (line < cur[2] || (line == cur[2] && c <= cur[3]))) sel = intArrayOf(line, c, cur[2], cur[3])
                }
            }
            if (endRow in 0 until emu.rows) {
                SelectionHandle(endPos, handlePx) { abs ->
                    val (line, c) = cellAt(abs - Offset(0f, cellH))
                    val cur = sel
                    if (cur != null && (line > cur[0] || (line == cur[0] && c >= cur[1]))) sel = intArrayOf(cur[0], cur[1], line, c)
                }
            }
            FloatingBar(
                x = selNow[1] * cellW,
                anchorTop = startRow * cellH,
                anchorBottom = (endRow + 1) * cellH,
                belowExtra = handlePx,
                bounds = size,
                labels = listOf(stringResource(R.string.terminal_copy_sel) to doCopy, stringResource(R.string.terminal_paste) to { sel = null; onPaste() }),
            )
        }
        val pasteNow = pasteAt
        if (pasteNow != null && selNow == null) {
            FloatingBar(
                x = pasteNow.x,
                anchorTop = pasteNow.y - with(density) { 24.dp.toPx() },
                anchorBottom = pasteNow.y + with(density) { 24.dp.toPx() },
                belowExtra = 0f,
                bounds = size,
                center = true,
                labels = listOf(stringResource(R.string.terminal_paste) to { pasteAt = null; onPaste() }),
            )
        }

        // key(suggestions): đổi chế độ (SYM) thì dựng lại ô nhập để bàn phím đọc lại cờ; LaunchedEffect(suggestions) lấy lại focus.
        key(suggestions) {
        InterceptPlatformTextInput(interceptor = noSuggestInterceptor) {
        BasicTextField(
            value = sink,
            onValueChange = { v ->
                val (back, added) = sinkDelta(sink.text, v.text)
                repeat(back) { curOnKey(TermKeyCode.Backspace, 0) }
                if (added.isNotEmpty()) curOnText(added)
                // Chữ vẫn được gửi cho shell ngay từng ký tự. Còn đang soạn một từ (con trỏ ở cuối) thì giữ nguyên bộ đệm để bàn phím
                // không mất ngữ cảnh: đặt lại sau MỖI ký tự làm dải gợi ý bị xóa rồi dựng lại, nhìn như nháy khi gõ. Chốt từ (dấu cách, chọn gợi ý...) thì đặt lại.
                val keep = v.composition != null && v.selection.collapsed && v.selection.end == v.text.length && v.text.length <= SINK_MAX
                if (keep) sink = v else resetSink()
            },
            modifier = Modifier
                .size(1.dp)
                .alpha(0f)
                .focusRequester(focus)
                .onPreviewKeyEvent { e ->
                    if (e.key == Key.VolumeUp) {
                        volUpHeld = e.type == KeyEventType.KeyDown
                        return@onPreviewKeyEvent true
                    }
                    if (e.key == Key.VolumeDown) {
                        if (e.type == KeyEventType.KeyDown) curOnCtrl()
                        return@onPreviewKeyEvent true
                    }
                    if (e.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val m = (if (e.isShiftPressed) KeyEncoder.SHIFT else 0) or (if (e.isAltPressed) KeyEncoder.ALT else 0) or (if (e.isCtrlPressed) KeyEncoder.CTRL else 0)
                    val code = mapKey(e.key)
                    when {
                        code != null -> { resetSink(); curOnKey(code, m); true }
                        volUpHeld && e.utf16CodePoint > 0 -> {
                            resetSink()
                            val combo = volumeUpCombo(e.utf16CodePoint)
                            if (combo?.first != null) curOnKey(combo.first!!, 0) else if (combo?.second != null) curOnText(combo.second!!)
                            true
                        }
                        m and (KeyEncoder.CTRL or KeyEncoder.ALT) != 0 && e.utf16CodePoint > 0 -> {
                            resetSink()
                            curOnText(KeyEncoder.text(String(Character.toChars(e.utf16CodePoint)), m and KeyEncoder.SHIFT.inv()))
                            true
                        }
                        else -> false
                    }
                },
            textStyle = TextStyle(color = Color.Transparent),
            cursorBrush = SolidColor(Color.Transparent),
            // Mặc định không gợi ý (cờ NO_SUGGESTIONS thêm ở noSuggestInterceptor); bật SYM thì kiểu Text để có gợi ý và gõ có dấu (Telex / VNI).
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.None,
                autoCorrectEnabled = false,
                keyboardType = if (suggestions) KeyboardType.Text else KeyboardType.Ascii,
            ),
        )
        }
        }
    }
}

/** Tay cầm vùng chọn: chấm tròn dưới điểm [pos]; kéo thì báo vị trí ngón tay (toạ độ của vùng terminal). */
@Composable
private fun SelectionHandle(pos: Offset, sizePx: Float, onDrag: (Offset) -> Unit) {
    val scheme = MiuixTheme.colorScheme
    val topLeft = Offset(pos.x - sizePx / 2f, pos.y)
    val curTopLeft by rememberUpdatedState(topLeft)
    val curOnDrag by rememberUpdatedState(onDrag)
    Box(
        Modifier
            .offset { IntOffset(topLeft.x.toInt(), topLeft.y.toInt()) }
            .size(with(LocalDensity.current) { sizePx.toDp() })
            .pointerInput(Unit) {
                detectDragGestures { change, _ ->
                    change.consume()
                    curOnDrag(curTopLeft + change.position)
                }
            },
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(Modifier.padding(top = 2.dp).size(16.dp).clip(CircleShape).background(scheme.primary))
    }
}

/**
 * Thanh nổi nhỏ (Sao chép / Dán) cho vùng chọn nằm giữa [anchorTop] và [anchorBottom] (px của vùng terminal).
 * Đo kích thước thật của thanh rồi chọn chỗ không che vùng chọn: ưu tiên phía trên; không đủ chỗ (chọn sát thanh trên) thì phía dưới
 * (cách thêm [belowExtra] để tránh tay cầm); cả hai đều không đủ (vùng chọn dài gần hết màn hình) thì đặt giữa màn hình.
 * Luôn kẹp trong [bounds]; [center] căn giữa thanh theo [x].
 */
@Composable
private fun FloatingBar(
    x: Float,
    anchorTop: Float,
    anchorBottom: Float,
    belowExtra: Float,
    bounds: IntSize,
    labels: List<Pair<String, () -> Unit>>,
    center: Boolean = false,
) {
    val scheme = MiuixTheme.colorScheme
    val density = LocalDensity.current
    val margin = with(density) { 8.dp.toPx() }
    val gap = with(density) { 8.dp.toPx() }
    var barSize by remember { mutableStateOf(IntSize.Zero) }
    val measured = barSize.width > 0
    val barH = barSize.height.toFloat()
    val rawX = if (center) x - barSize.width / 2f else x
    val posX = rawX.coerceIn(margin, (bounds.width - barSize.width - margin).coerceAtLeast(margin))
    val above = anchorTop - barH - gap
    val below = anchorBottom + belowExtra + gap
    val posY = when {
        above >= margin -> above
        below + barH <= bounds.height - margin -> below
        else -> ((bounds.height - barH) / 2f).coerceAtLeast(margin)
    }
    Row(
        Modifier
            .onSizeChanged { barSize = it }
            .offset { IntOffset(posX.toInt(), posY.toInt()) }
            .alpha(if (measured) 1f else 0f)
            .shadow(6.dp, RoundedCornerShape(12.dp))
            .clip(RoundedCornerShape(12.dp))
            .background(scheme.surfaceContainer),
    ) {
        labels.forEach { (text, action) ->
            Box(
                Modifier
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = action)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(text = text, color = scheme.onSurface, fontSize = 14.sp)
            }
        }
    }
}

private enum class KeyKind { Code, Text, Ctrl, Alt, Sym, Msg }

private class XKey(val label: String, val kind: KeyKind, val code: TermKeyCode? = null, val text: String = "", val repeat: Boolean = false)

private fun code(label: String, c: TermKeyCode, repeat: Boolean = false) = XKey(label, KeyKind.Code, c, repeat = repeat)
private fun txt(label: String, text: String = label) = XKey(label, KeyKind.Text, text = text)

private val SYM_KEY = XKey("SYM", KeyKind.Sym)

/** Trang ký tự đặc biệt (nút SYM): bấm ký tự thì gõ vào shell, trang vẫn giữ cho tới khi bấm lại SYM. */
private val KEYS_SYM = listOf(
    listOf(txt("/"), txt("-"), txt("|"), txt("~"), txt("\\"), txt("_"), txt("\"")),
    listOf(txt("'"), txt("&"), txt("*"), txt(";"), txt("$"), txt(">"), SYM_KEY),
)

private val KEYS_MAIN = listOf(
    listOf(code("ESC", TermKeyCode.Escape), SYM_KEY, XKey("MSG", KeyKind.Msg), code("HOME", TermKeyCode.Home), code("↑", TermKeyCode.Up, true), code("END", TermKeyCode.End), code("PGUP", TermKeyCode.PageUp)),
    listOf(code("TAB", TermKeyCode.Tab), XKey("CTRL", KeyKind.Ctrl), XKey("ALT", KeyKind.Alt), code("←", TermKeyCode.Left, true), code("↓", TermKeyCode.Down, true), code("→", TermKeyCode.Right, true), code("PGDN", TermKeyCode.PageDown)),
)

/**
 * Hàng phím phụ kiểu Termux (hai hàng bảy phím): ESC / - HOME ↑ END PGUP và TAB CTRL ALT ← ↓ → PGDN.
 * CTRL, ALT là phím dính (sáng khi bật, áp cho chữ / phím kế tiếp); mũi tên giữ để lặp.
 */
@Composable
private fun ExtraKeys(ctrl: Boolean, alt: Boolean, symPage: Boolean, onSym: () -> Unit, onKey: (XKey) -> Unit) {
    val rows = if (symPage) KEYS_SYM else KEYS_MAIN
    Column(
        Modifier.fillMaxWidth().background(TermBg).padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { key ->
                    ExtraKey(
                        key = key,
                        active = (key.kind == KeyKind.Ctrl && ctrl) || (key.kind == KeyKind.Alt && alt) || (key.kind == KeyKind.Sym && symPage),
                        modifier = Modifier.weight(1f),
                        onKey = {
                            when (it.kind) {
                                KeyKind.Sym -> onSym()
                                else -> onKey(it)
                            }
                        },
                    )
                }
            }
        }
    }
}

/** Thanh soạn văn bản nhiều dòng: nút đóng, ô nhập (Enter xuống dòng), nút gửi. Thay hàng phím phụ khi mở. */
@Composable
private fun ComposeBar(value: TextFieldValue, onValue: (TextFieldValue) -> Unit, onSend: () -> Unit, onClose: () -> Unit) {
    val scheme = MiuixTheme.colorScheme
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    val canSend = value.text.isNotBlank()
    Row(
        Modifier.fillMaxWidth().background(TermBg).padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(TermFg.copy(alpha = 0.12f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClose),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = Util.iconModel(AppIcons.BarClose),
                contentDescription = stringResource(R.string.terminal_compose_close),
                modifier = Modifier.size(20.dp),
                colorFilter = ColorFilter.tint(TermFg),
            )
        }
        Box(
            Modifier
                .weight(1f)
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(TermFg.copy(alpha = 0.12f))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            BasicTextField(
                value = value,
                onValueChange = onValue,
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                textStyle = TextStyle(color = TermFg, fontSize = 15.sp),
                cursorBrush = SolidColor(scheme.primary),
                maxLines = 6,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                decorationBox = { inner ->
                    if (value.text.isEmpty()) Text(text = stringResource(R.string.terminal_compose_hint), color = TermFg.copy(alpha = 0.4f), fontSize = 15.sp)
                    inner()
                },
            )
        }
        Box(
            Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(scheme.primary.copy(alpha = if (canSend) 1f else 0.35f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, enabled = canSend, onClick = onSend),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = Util.iconModel(AppIcons.BarCheck),
                contentDescription = stringResource(R.string.terminal_compose_send),
                modifier = Modifier.size(20.dp),
                colorFilter = ColorFilter.tint(scheme.onPrimary),
            )
        }
    }
}

@Composable
private fun ExtraKey(key: XKey, active: Boolean, modifier: Modifier, onKey: (XKey) -> Unit) {
    val scheme = MiuixTheme.colorScheme
    var pressed by remember { mutableStateOf(false) }
    val currentOnKey by rememberUpdatedState(onKey)
    val background = when {
        active -> scheme.primary
        pressed -> TermFg.copy(alpha = 0.18f)
        else -> Color.Transparent
    }
    Box(
        modifier
            .height(30.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(background)
            .pointerInput(key) {
                detectTapGestures(onPress = {
                    pressed = true
                    try {
                        currentOnKey(key)
                        // Mũi tên: giữ thì lặp sau 400ms, mỗi 60ms.
                        if (key.repeat) {
                            coroutineScope {
                                val repeating = launch {
                                    delay(400)
                                    while (true) {
                                        currentOnKey(key)
                                        delay(60)
                                    }
                                }
                                tryAwaitRelease()
                                repeating.cancel()
                            }
                        } else {
                            tryAwaitRelease()
                        }
                    } finally {
                        pressed = false
                    }
                })
            },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = key.label,
            color = if (active) scheme.onPrimary else TermFg,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
