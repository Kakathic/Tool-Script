package com.tool.script.ui.terminal

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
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
import androidx.compose.ui.platform.LocalConfiguration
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
import com.tool.script.ui.main.TopBarIcon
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
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

private val TermRed = Color(0xFFF47067)

/**
 * Khung của [com.tool.script.TerminalActivity]: ngôn ngữ, chủ đề, thanh hệ thống rồi tới [TerminalScreen].
 * Cùng cách dựng với [com.tool.script.ui.files.FileManagerHost].
 */
@Composable
fun TerminalHost(activity: ComponentActivity, backdropEpoch: Int, prefsEpoch: Int, session: TerminalSession, title: String, onClose: () -> Unit) {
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
                TerminalScreen(session = session, title = title, blurEnabled = blur, glassEnabled = glass, onClose = onClose)
            }
        }
    }
}

/**
 * Màn hình Terminal: đầu ra cuộn (chọn được chữ, tự cuộn xuống cuối khi đang ở cuối), ô nhập lệnh ở đáy với nút lịch sử ↑ ↓ và nút Gửi / Dừng.
 * Thanh trên có Sao chép đầu ra và Xóa màn hình. Gõ `clear` xóa màn hình, `exit` đóng màn hình.
 */
@Composable
private fun TerminalScreen(session: TerminalSession, title: String, blurEnabled: Boolean, glassEnabled: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current

    // Vẽ lại theo nhịp: đầu ra dồn dập chỉ làm đổi cờ, giao diện hỏi cờ mỗi 80ms.
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(session) {
        session.startInit()
        while (true) {
            if (session.consumeDirty()) tick++
            delay(REFRESH_MS)
        }
    }

    val scope = rememberCoroutineScope()
    var field by remember { mutableStateOf(TextFieldValue("")) }
    var historyIndex by remember { mutableIntStateOf(-1) }
    var draft by remember { mutableStateOf("") }
    // CTRL dính như Termux: phím chữ kế tiếp (gõ trên bàn phím mềm) thành Ctrl+chữ.
    var ctrl by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    var follow by remember { mutableStateOf(true) }
    // Người dùng cuộn xong: ở cuối thì tiếp tục bám theo đầu ra mới, cuộn lên đọc thì thôi bám.
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.isScrollInProgress }.collect { moving -> if (!moving) follow = scroll.value >= scroll.maxValue - 24 }
    }
    LaunchedEffect(field.text) { follow = true; scroll.scrollTo(scroll.maxValue) }
    LaunchedEffect(scroll) {
        snapshotFlow { scroll.maxValue }.collect { max -> if (follow) scroll.scrollTo(max) }
    }

    val scheme = MiuixTheme.colorScheme
    val dark = scheme.background.luminance() < 0.5f
    val styled: AnnotatedString = remember(tick, dark, scheme.onSurface, scheme.surface) {
        val rows = session.term.snapshot()
        buildAnnotatedString {
            rows.forEachIndexed { i, row ->
                if (i > 0) append('\n')
                for (run in row) {
                    val style = spanOf(run.style, TermRed, scheme.onSurface, scheme.surface, dark)
                    if (style == null) append(run.text) else withStyle(style) { append(run.text) }
                }
            }
        }
    }

    val setText = { value: String, cursor: Int -> field = TextFieldValue(value, TextRange(cursor.coerceIn(0, value.length))) }
    val insert = { piece: String ->
        val sel = field.selection
        val value = field.text.replaceRange(sel.min, sel.max, piece)
        setText(value, sel.min + piece.length)
    }
    val submit: (String) -> Unit = { raw ->
        val cmd = raw.trim()
        if (cmd.isNotEmpty() && !session.running) {
            setText("", 0)
            historyIndex = -1
            follow = true
            when (cmd) {
                "clear", "cls" -> {
                    session.addHistory(cmd)
                    session.clear()
                }
                "exit" -> onClose()
                else -> session.run(cmd)
            }
        }
    }
    val historyUp = {
        val history = session.history
        if (history.isNotEmpty()) {
            if (historyIndex == -1) draft = field.text
            historyIndex = if (historyIndex == -1) history.size - 1 else (historyIndex - 1).coerceAtLeast(0)
            setText(history[historyIndex], history[historyIndex].length)
        }
    }
    val historyDown = {
        if (historyIndex != -1) {
            historyIndex++
            if (historyIndex >= session.history.size) {
                historyIndex = -1
                setText(draft, draft.length)
            } else {
                setText(session.history[historyIndex], session.history[historyIndex].length)
            }
        }
    }
    val pageHeight = with(density) { (LocalConfiguration.current.screenHeightDp * 0.6f).dp.toPx() }
    // Ctrl+chữ như terminal thật (không có PTY nên chỉ các phím hữu ích với ô nhập): C dừng lệnh / xóa ô, L xóa màn hình, D thoát (ô trống), U xóa tới đầu, K xóa tới cuối, A / E về đầu / cuối, W xóa từ trước con trỏ.
    val ctrlKey = { c: Char ->
        val cur = field.selection.min
        when (c.lowercaseChar()) {
            'c' -> if (session.running) session.cancel() else setText("", 0)
            'l' -> session.clear()
            'd' -> if (field.text.isEmpty()) onClose()
            'u' -> setText(field.text.substring(cur), 0)
            'k' -> setText(field.text.substring(0, cur), cur)
            'a' -> setText(field.text, 0)
            'e' -> setText(field.text, field.text.length)
            'w' -> {
                val head = field.text.substring(0, cur).trimEnd()
                val keep = head.lastIndexOf(' ') + 1
                setText(field.text.substring(0, keep) + field.text.substring(cur), keep)
            }
            else -> Unit
        }
    }
    val onKey: (TermKey) -> Unit = { key ->
        when (key) {
            TermKey.Esc -> {
                ctrl = false
                historyIndex = -1
                setText("", 0)
            }
            TermKey.Slash -> insert("/")
            TermKey.Dash -> insert("-")
            TermKey.Pipe -> insert("|")
            TermKey.Home -> setText(field.text, 0)
            TermKey.End -> setText(field.text, field.text.length)
            TermKey.Left -> setText(field.text, field.selection.min - 1)
            TermKey.Right -> setText(field.text, field.selection.max + 1)
            TermKey.Up -> historyUp()
            TermKey.Down -> historyDown()
            TermKey.PgUp -> scope.launch { scroll.animateScrollBy(-pageHeight) }
            TermKey.PgDn -> scope.launch { scroll.animateScrollBy(pageHeight) }
            TermKey.Ctrl -> ctrl = !ctrl
            TermKey.Tab -> scope.launch {
                val done = session.complete(field.text, field.selection.min)
                if (done != null) {
                    val value = field.text.replaceRange(done.start, done.end, done.replacement)
                    setText(value, done.start + done.replacement.length)
                }
            }
        }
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
                    var barHeightPx by remember { mutableIntStateOf(0) }
                    val barHeight = with(density) { barHeightPx.toDp() }
                    val scrolled = scroll.value > with(density) { 8.dp.toPx() }

                    Box(Modifier.fillMaxSize().background(scheme.surface)) {
                        Box(Modifier.fillMaxSize().then(if (listBackdrop != null) Modifier.layerBackdrop(listBackdrop) else Modifier)) {
                            Column(
                                Modifier
                                    .fillMaxSize()
                                    .verticalScroll(scroll)
                                    .padding(top = topInset + TopAppBarDefaults.CollapsedHeight, bottom = barHeight + 8.dp)
                                    .padding(horizontal = 12.dp),
                            ) {
                                SelectionContainer {
                                    Text(
                                        text = styled,
                                        color = scheme.onSurface,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 12.sp,
                                        modifier = Modifier.fillMaxWidth(),
                                    )
                                }
                                Text(
                                    text = session.cwd + " $",
                                    color = scheme.onSurfaceVariantSummary,
                                    style = MiuixTheme.textStyles.body2,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.StartEllipsis,
                                    modifier = Modifier.padding(top = 8.dp),
                                )
                                Row(
                                    Modifier.fillMaxWidth().padding(top = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AppTextField(
                                        value = field,
                                        onValueChange = { v ->
                                            val old = field
                                            val at = v.selection.min - 1
                                            val inserted = if (v.text.length == old.text.length + 1 && at >= 0 && v.selection.collapsed) v.text[at] else null
                                            val onlyInsert = inserted != null && StringBuilder(v.text).deleteCharAt(at).toString() == old.text
                                            when {
                                                // Enter trên bàn phím mềm thêm một dòng mới: coi là gửi lệnh (dán nhiều dòng thì giữ nguyên).
                                                onlyInsert && inserted == '\n' -> submit(old.text)
                                                onlyInsert && ctrl -> {
                                                    ctrl = false
                                                    ctrlKey(inserted!!)
                                                }
                                                else -> field = v
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        label = stringResource(R.string.terminal_hint),
                                        maxLines = 4,
                                        insideMargin = DpSize(16.dp, 12.dp),
                                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false),
                                    )
                                    SendButton(running = session.running) {
                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                        if (session.running) session.cancel() else submit(field.text)
                                    }
                                }
                            }
                        }

                        AppTopBar(
                            title = title,
                            onBack = onClose,
                            backdrop = listBackdrop,
                            scrolled = scrolled,
                            actions = {
                                TopBarIcon(
                                    icon = AppIcons.BarCopy,
                                    description = stringResource(R.string.terminal_copy),
                                    onClick = {
                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cm.setPrimaryClip(ClipData.newPlainText("terminal", session.term.plainText()))
                                        Toast.makeText(context, R.string.files_copied, Toast.LENGTH_SHORT).show()
                                    },
                                )
                                TopBarIcon(
                                    icon = AppIcons.BarDelete,
                                    description = stringResource(R.string.terminal_clear),
                                    onClick = { session.clear() },
                                )
                            },
                        )

                        // Chỉ còn hàng phím phụ ghim ở đáy, nâng lên theo bàn phím; ô nhập nằm cuối vùng đầu ra.
                        Column(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .onSizeChanged { barHeightPx = it.height }
                                .background(scheme.surface)
                                .imePadding()
                                .navigationBarsPadding(),
                        ) {
                            ExtraKeys(ctrl = ctrl, onKey = { key ->
                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                onKey(key)
                            })
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
                if (fullBackdrop != null) DialogBlurScrim(blurRequests, fullBackdrop)
            }
        }
    }
}

/** Phím của hàng phím phụ (giống Termux): [Ctrl] là phím dính, [repeat] là phím giữ để lặp (mũi tên). */
private enum class TermKey(val label: String, val repeat: Boolean = false) {
    Esc("ESC"), Slash("/"), Dash("-"), Home("HOME"), Up("↑", true), End("END"), PgUp("PGUP"),
    Tab("TAB"), Ctrl("CTRL"), Pipe("|"), Left("←", true), Down("↓", true), Right("→", true), PgDn("PGDN"),
}

private val KEY_ROWS = listOf(
    listOf(TermKey.Esc, TermKey.Slash, TermKey.Dash, TermKey.Home, TermKey.Up, TermKey.End, TermKey.PgUp),
    listOf(TermKey.Tab, TermKey.Ctrl, TermKey.Pipe, TermKey.Left, TermKey.Down, TermKey.Right, TermKey.PgDn),
)

/**
 * Hàng phím phụ kiểu Termux (hai hàng bảy phím đều nhau) phía trên ô nhập, vì bàn phím điện thoại khó gõ ký hiệu và mũi tên.
 * ESC xóa ô nhập; ↑ ↓ duyệt lịch sử; ← → HOME END đưa con trỏ; PGUP / PGDN cuộn đầu ra; TAB hoàn tất tên tệp; CTRL dính (sáng khi bật) rồi gõ một chữ (C, L, D, U, K, A, E, W).
 */
@Composable
private fun ExtraKeys(ctrl: Boolean, onKey: (TermKey) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 8.dp, end = 8.dp, top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        KEY_ROWS.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                row.forEach { key -> ExtraKey(key, active = key == TermKey.Ctrl && ctrl, modifier = Modifier.weight(1f), onKey = onKey) }
            }
        }
    }
}

@Composable
private fun ExtraKey(key: TermKey, active: Boolean, modifier: Modifier, onKey: (TermKey) -> Unit) {
    val scheme = MiuixTheme.colorScheme
    var pressed by remember { mutableStateOf(false) }
    val currentOnKey by rememberUpdatedState(onKey)
    val background = when {
        active -> scheme.primary
        pressed -> scheme.onSurface.copy(alpha = 0.18f)
        else -> scheme.onSurface.copy(alpha = 0.08f)
    }
    Box(
        modifier
            .height(38.dp)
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
            color = if (active) scheme.onPrimary else scheme.onSurface,
            fontSize = if (key.label.length > 1 && key.label[0].isLetter()) 12.sp else 16.sp,
        )
    }
}

/** Nút tròn màu chính: Gửi (tam giác) khi rảnh, Dừng (dấu X) khi đang chạy lệnh. */
@Composable
private fun SendButton(running: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(MiuixTheme.colorScheme.primary)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = Util.iconModel(if (running) AppIcons.BarClose else AppIcons.BarRun),
            contentDescription = stringResource(if (running) R.string.terminal_stop else R.string.terminal_send),
            modifier = Modifier.size(22.dp),
            colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onPrimary),
        )
    }
}

private const val REFRESH_MS = 80L
