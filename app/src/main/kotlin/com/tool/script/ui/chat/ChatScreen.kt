package com.tool.script.ui.chat

import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.FocusRequester
import com.tool.script.ui.main.barBlur
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import coil3.compose.AsyncImage
import com.tool.script.R
import com.tool.script.ui.feedback.spanOf
import com.tool.script.ui.files.FileGlassMenuHost
import com.tool.script.ui.files.FileMenuButton
import com.tool.script.ui.files.MenuRow
import com.tool.script.ui.main.AppTopBar
import com.tool.script.ui.main.BlurRequests
import com.tool.script.ui.main.BottomBlurEnd
import com.tool.script.ui.main.BottomBlurFrame
import com.tool.script.ui.main.DialogBlurScrim
import com.tool.script.ui.main.FitDialog
import com.tool.script.ui.main.LocalBackdropEpoch
import com.tool.script.ui.main.LocalBlurRequests
import com.tool.script.ui.main.LocalGlassBackdrop
import com.tool.script.ui.main.ProvideCorrectWindowSize
import com.tool.script.ui.main.isBlurSupported
import com.tool.script.ui.main.rememberBarBackdrop
import com.tool.script.ui.main.rememberPageMenuState
import com.tool.script.ui.render.ItemRenderer
import com.tool.script.ui.render.LocalFilePickerHost
import com.tool.script.ui.render.LocalSelectHost
import com.tool.script.ui.render.isShown
import com.tool.script.ui.theme.AppTextField
import com.tool.script.ui.theme.DialogButton
import com.tool.script.ui.theme.LocalGlassEnabled
import com.tool.script.ui.theme.ThemePrefs
import com.tool.script.ui.theme.ToolScriptTheme
import com.tool.script.ui.theme.isDarkTheme
import com.tool.script.util.AppIcons
import com.tool.script.util.LanguagePrefs
import com.tool.script.util.Util
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Khung của [com.tool.script.ChatActivity]: ngôn ngữ, chủ đề, thanh hệ thống rồi tới [ChatScreen] (cùng cách dựng với TerminalHost). */
@Composable
fun ChatHost(activity: ComponentActivity, backdropEpoch: Int, prefsEpoch: Int, group: ChatGroup, onClose: () -> Unit) {
    val activityContext = LocalContext.current
    val systemConfig = LocalConfiguration.current
    val language by remember(systemConfig, prefsEpoch) { mutableStateOf(LanguagePrefs.load(activityContext)) }
    val context = remember(language, activityContext, systemConfig) { LanguagePrefs.localize(activityContext, language) }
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
                ChatScreen(group = group, dark = dark, blurEnabled = blur, glassEnabled = glass, onClose = onClose)
            }
        }
    }
}

@Composable
private fun ChatScreen(group: ChatGroup, dark: Boolean, blurEnabled: Boolean, glassEnabled: Boolean, onClose: () -> Unit) {
    val scheme = MiuixTheme.colorScheme
    val session = group.current

    // Đang xem trang: phiên hiện tại không bị đánh dấu chưa đọc và không bắn thông báo khi xong.
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle, group) {
        val observer = LifecycleEventObserver { _, _ ->
            group.watching = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
            if (group.watching) group.current.unread = false
        }
        group.watching = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            group.watching = false
        }
    }
    LaunchedEffect(group.selectedId) { group.current.unread = false }
    LaunchedEffect(group) { group.loadGreeting() }

    val density = LocalDensity.current
    var inputHeight by remember { mutableIntStateOf(0) }
    var scrolled by remember { mutableStateOf(false) }
    var downAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var showMenu by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showClose by remember { mutableStateOf(false) }

    val menuState = rememberPageMenuState()
    val sessionRows = buildList {
        add(MenuRow(stringResource(R.string.chat_new), icon = AppIcons.BarAdd) { group.create() })
        add(MenuRow(stringResource(R.string.chat_rename), icon = AppIcons.BarEdit) { showRename = true })
        add(MenuRow(stringResource(R.string.chat_close), icon = AppIcons.BarClose) { showClose = true })
        group.sorted().forEachIndexed { i, s ->
            val label = if (s.unread && s.chatId != group.selectedId) "● " + s.name else s.name
            add(
                MenuRow(
                    label,
                    selected = s.chatId == group.selectedId,
                    dividerBefore = i == 0,
                    icon = if (s.busy) AppIcons.BarRestart else AppIcons.BarTerminal,
                ) { group.select(s) },
            )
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
                    Box(Modifier.fillMaxSize().background(scheme.surface)) {
                        // Danh sách tràn xuống dưới cả thanh trên và thanh nhập (chừa đệm) để lớp kính có nội dung phía sau để làm mờ.
                        Box(Modifier.fillMaxSize().then(if (listBackdrop != null) Modifier.layerBackdrop(listBackdrop) else Modifier)) {
                            MessageList(
                                group = group,
                                session = session,
                                dark = dark,
                                topPad = topInset + TopAppBarDefaults.CollapsedHeight,
                                bottomPad = with(density) { (inputHeight + WindowInsets.ime.getBottom(density)).toDp() },
                                onScrolled = { scrolled = it },
                                onDown = { downAction = it },
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Box(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .imePadding()
                                .onSizeChanged { inputHeight = it.height },
                        ) {
                            // Giao diện kính: dải mờ dần phía trên thanh; giao diện thường: blur đều, mép cắt thẳng (giống thanh trên).
                            BottomBlurFrame(listBackdrop, Modifier.fillMaxWidth(), end = if (LocalGlassEnabled.current) BottomBlurEnd else 0.dp) {
                                Column(Modifier.navigationBarsPadding()) {
                                    InputBar(group, session, onMenu = { showMenu = true })
                                }
                            }
                        }
                        // Nút xuống tin mới nhất: vẽ trên dải blur của thanh nhập (không nằm trong lớp bị làm mờ).
                        AnimatedVisibility(
                            visible = downAction != null,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = with(density) { (inputHeight + WindowInsets.ime.getBottom(density)).toDp() } + 8.dp),
                        ) {
                            Box(
                                Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(scheme.surfaceContainerHighest)
                                    .clickable { downAction?.invoke() },
                                contentAlignment = Alignment.Center,
                            ) {
                                AsyncImage(
                                    model = Util.iconModel(AppIcons.BarChevron),
                                    contentDescription = null,
                                    modifier = Modifier.size(22.dp),
                                    colorFilter = ColorFilter.tint(scheme.onSurface),
                                )
                            }
                        }
                        AppTopBar(
                            title = group.def.title,
                            onBack = onClose,
                            backdrop = listBackdrop,
                            scrolled = scrolled,
                            actions = { FileMenuButton(sessionRows, menuState, stringResource(R.string.chat_sessions)) },
                        )
                        FileGlassMenuHost(sessionRows, menuState, listBackdrop, AppIcons.FabMenu, 22.dp)
                    }
                }
                if (fullBackdrop != null) DialogBlurScrim(blurRequests, fullBackdrop)
            }
        }
        MenuDialog(showMenu, group) { showMenu = false }
        RenameDialog(showRename, session) { name ->
            showRename = false
            if (name != null) group.rename(session, name)
        }
        CloseDialog(showClose, session) { ok ->
            showClose = false
            if (ok) group.close(session)
        }
    }
}

/** Danh sách tin: lời chào, câu hỏi (bên phải), câu trả lời (bên trái). Tự cuộn xuống đáy khi có chữ mới, trừ khi người dùng đã cuộn lên xem. */
@Composable
private fun MessageList(group: ChatGroup, session: ChatSession, dark: Boolean, topPad: Dp, bottomPad: Dp, onScrolled: (Boolean) -> Unit, onDown: ((() -> Unit)?) -> Unit, modifier: Modifier) {
    val state = rememberLazyListState()
    val greeting = group.greeting
    val offset = if (greeting != null) 1 else 0
    var stick by remember(session.chatId) { mutableStateOf(true) }
    LaunchedEffect(session.chatId) {
        snapshotFlow { state.isScrollInProgress }.collect { moving -> if (!moving) stick = !state.canScrollForward }
    }
    LaunchedEffect(state) { snapshotFlow { state.firstVisibleItemIndex > 0 || state.firstVisibleItemScrollOffset > 0 }.collect { onScrolled(it) } }
    val last = session.messages.lastOrNull()
    val tick = (last?.rev ?: 0) + session.messages.size
    // Gửi tin mới hoặc có câu trả lời đầu tiên: luôn kéo xuống cuối, kể cả khi đang cuộn lên xem.
    val answered = last?.answered == true
    LaunchedEffect(session.chatId, session.messages.size, answered) { stick = true }
    LaunchedEffect(session.chatId, tick, stick) {
        if (stick) {
            val count = session.messages.size + offset
            if (count > 0) state.scrollToItem(count - 1)
            state.scrollBy(10_000_000f)
        }
    }
    val scope = rememberCoroutineScope()
    // Nút xuống cuối: hiện khi người dùng cuộn lên xem tin cũ (còn tin phía dưới). Nút vẽ ở ChatScreen (ngoài lớp làm mờ), ở đây chỉ báo trạng thái và hành động.
    val showDown = !stick && state.canScrollForward
    val goDown = remember(session.chatId) {
        {
            stick = true
            scope.launch {
                val count = state.layoutInfo.totalItemsCount
                if (count > 0) state.scrollToItem(count - 1)
                state.scrollBy(10_000_000f)
            }
            Unit
        }
    }
    LaunchedEffect(showDown, session.chatId) { onDown(if (showDown) goDown else null) }
    DisposableEffect(session.chatId) { onDispose { onDown(null) } }
    LazyColumn(
        modifier = modifier,
        state = state,
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = topPad + 12.dp, bottom = bottomPad + 12.dp),
    ) {
        if (greeting != null) item(key = "greeting") { Bubble(user = false, name = group.botName) { Text(greeting, color = MiuixTheme.colorScheme.onSurface, fontSize = 15.sp) } }
        items(session.messages) { message ->
            if (message.user) UserBubble(message) else AnswerBubble(message, group.botName, group.def.foldStderr, dark)
        }
    }
}

/** [name] hiện nhỏ phía trên. Người dùng: bong bóng ôm theo nội dung, nằm bên phải; bot: không đóng khung, rộng hết vùng danh sách. */
@Composable
private fun Bubble(user: Boolean, name: String, content: @Composable () -> Unit) {
    val scheme = MiuixTheme.colorScheme
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (user) Alignment.End else Alignment.Start) {
        Text(name, color = scheme.onSurfaceVariantSummary, fontSize = 12.sp, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
        val frame = if (user) {
            Modifier.clip(RoundedCornerShape(16.dp)).background(scheme.primary).padding(horizontal = 14.dp, vertical = 10.dp)
        } else {
            Modifier.fillMaxWidth().padding(horizontal = 4.dp)
        }
        Column(frame) { content() }
    }
}

@Composable
private fun UserBubble(message: ChatMessage) {
    Box(Modifier.fillMaxWidth().alpha(if (message.inbox) 0.7f else 1f)) {
        Bubble(user = true, name = stringResource(R.string.chat_you)) {
            SelectionContainer { Text(message.text, color = MiuixTheme.colorScheme.onPrimary, fontSize = 15.sp) }
        }
    }
}

@Composable
private fun AnswerBubble(message: ChatMessage, name: String, fold: Boolean, dark: Boolean) {
    val scheme = MiuixTheme.colorScheme
    var expanded by remember(message) { mutableStateOf(!fold) }
    // Thời gian chạy: đang chạy thì đếm mỗi giây, xong thì dùng giá trị đã chốt.
    var now by remember(message) { mutableLongStateOf(System.currentTimeMillis()) }
    if (message.running) {
        LaunchedEffect(message) {
            while (true) {
                now = System.currentTimeMillis()
                delay(1000)
            }
        }
    }
    val elapsed = if (message.running) (now - message.startedAt).coerceAtLeast(0) else message.elapsedMs
    val answer = styled(message, message.rev, message.answer, dark)
    val log = styled(message, message.rev, message.log, dark)
    Bubble(user = false, name = name) {
        if (log.isNotBlank()) {
            val chip = RoundedCornerShape(10.dp)
            Row(
                Modifier
                    .clip(chip)
                    .background(scheme.surfaceContainerHighest)
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    stringResource(if (message.running) R.string.chat_progress_running else R.string.chat_progress) + " • " + formatElapsed(elapsed),
                    color = scheme.onSurfaceVariantSummary,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.width(8.dp))
                AsyncImage(
                    model = Util.iconModel(AppIcons.BarChevron),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp).rotate(if (expanded) 180f else 0f),
                    colorFilter = ColorFilter.tint(scheme.onSurfaceVariantSummary),
                )
            }
            Spacer(Modifier.height(6.dp))
            if (expanded || message.failed) {
                SelectionContainer { Text(log, color = scheme.onSurfaceVariantSummary, fontSize = 12.sp, lineHeight = 16.sp) }
            } else if (message.running) {
                val line = log.text.lineSequence().lastOrNull { it.isNotBlank() }.orEmpty()
                if (line.isNotEmpty()) Text(line, color = scheme.onSurfaceVariantSummary, fontSize = 12.sp, maxLines = 1)
            }
            Spacer(Modifier.height(8.dp))
        } else if (message.running && answer.isBlank()) {
            Text(stringResource(R.string.chat_progress_running), color = scheme.onSurfaceVariantSummary, fontSize = 14.sp)
        }
        if (answer.isNotBlank()) {
            SelectionContainer { Text(answer, color = scheme.onSurface, fontSize = 15.sp) }
        }
        message.note?.let {
            Spacer(Modifier.height(6.dp))
            Text(it, color = if (message.failed) scheme.error else scheme.onSurfaceVariantSummary, fontSize = 12.sp)
        }
    }
}

/** 15s, 1m 05s, 1h 02m. */
private fun formatElapsed(ms: Long): String {
    val sec = ms / 1000
    return when {
        sec < 60 -> "${sec}s"
        sec < 3600 -> "${sec / 60}m %02ds".format(sec % 60)
        else -> "${sec / 3600}h %02dm".format(sec % 3600 / 60)
    }
}

/** Chữ có màu ANSI của một ô [AnsiTerminal]; tính lại khi [rev] đổi. */
@Composable
private fun styled(message: ChatMessage, rev: Int, term: com.tool.script.util.AnsiTerminal, dark: Boolean): AnnotatedString {
    val scheme = MiuixTheme.colorScheme
    val error = scheme.error
    val text = scheme.onSurface
    val background = scheme.surface
    return remember(message, rev, dark, error, text) {
        val rows = term.snapshot()
        // Bỏ dòng trống ở cuối (script hay in thêm \n).
        var end = rows.size
        while (end > 0 && rows[end - 1].all { it.text.isBlank() }) end--
        buildAnnotatedString {
            for (i in 0 until end) {
                if (i > 0) append('\n')
                for (run in rows[i]) {
                    val span = spanOf(run.style, error, text, background, dark)
                    if (span == null) append(run.text) else withStyle(span) { append(run.text) }
                }
            }
        }
    }
}

/** Thanh nhập: [menu / hủy] [ô nhập] [gửi]. Trạng thái nút theo [ChatSession.phase]. */
@Composable
private fun InputBar(group: ChatGroup, session: ChatSession, onMenu: () -> Unit) {
    val scheme = MiuixTheme.colorScheme
    var input by remember(session.chatId) { mutableStateOf("") }
    val idle = session.phase == ChatPhase.Idle
    val leftEnabled = if (idle) ChatManager.menu(group.def.key) != null else session.cancelOpen
    val rightEnabled = session.phase != ChatPhase.Locked && input.isNotBlank()
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        RoundButton(
            icon = if (idle) AppIcons.BarSettings else AppIcons.BarStop,
            description = stringResource(if (idle) R.string.chat_menu else R.string.chat_cancel),
            enabled = leftEnabled,
            background = if (idle) scheme.surfaceContainerHighest else scheme.errorContainer,
            tint = if (idle) scheme.onSurface else scheme.onErrorContainer,
        ) { if (idle) onMenu() else group.stop(session) }
        AppTextField(
            value = input,
            onValueChange = { input = it },
            modifier = Modifier.weight(1f),
            label = stringResource(R.string.chat_hint),
            maxLines = 5,
            insideMargin = DpSize(14.dp, 10.dp),
        )
        RoundButton(
            icon = AppIcons.BarSend,
            description = stringResource(R.string.chat_send),
            enabled = rightEnabled,
            background = scheme.primary,
            // Gửi được: màu onPrimary như cũ. Chưa có chữ: nền mờ nhưng icon vẫn trắng sáng (không mờ theo nền).
            tint = if (rightEnabled) scheme.onPrimary else Color.White.copy(alpha = 0.9f),
            fadeIcon = false,
        ) {
            val text = input
            input = ""
            group.send(session, text)
        }
    }
}

@Composable
private fun RoundButton(icon: String, description: String, enabled: Boolean, background: Color, tint: Color, fadeIcon: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier
            .size(44.dp)
            .clip(CircleShape)
            // Chưa dùng được: chỉ làm mờ nền nút; icon mờ theo [fadeIcon] (nút gửi giữ icon trắng sáng).
            .background(if (enabled) background else background.copy(alpha = background.alpha * 0.4f))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = Util.iconModel(icon),
            contentDescription = description,
            modifier = Modifier.size(22.dp).alpha(if (enabled || !fadeIcon) 1f else 0.4f),
            colorFilter = ColorFilter.tint(tint),
        )
    }
}

/**
 * Dialog của nút Menu: các item trong trang `page` của thẻ chat (giống dialog của link `style = "dialog"`): item chỉ đổi biến, giá trị lưu chung với trang chính.
 * Xác nhận thì giữ giá trị; Hủy hoặc chạm ra ngoài thì khôi phục như lúc mở. Script nhận giá trị ở lượt chạy kế tiếp.
 */
@Composable
private fun MenuDialog(show: Boolean, group: ChatGroup, onDismiss: () -> Unit) {
    val menu = ChatManager.menu(group.def.key)
    val snapshot = remember(show) { menu?.let { m -> m.ids.associateWith { m.env.store[it] } }.orEmpty() }
    val cancel = {
        menu?.let { m -> snapshot.forEach { (id, value) -> m.env.store[id] = value } }
        onDismiss()
    }
    FitDialog(show = show && menu != null, onDismissRequest = cancel, title = group.def.title, autoBottomMargin = true) {
        if (menu == null) return@FitDialog
        val env = menu.env
        val scroll = rememberScrollState()
        Column(Modifier.fillMaxWidth()) {
            CompositionLocalProvider(LocalSelectHost provides null, LocalFilePickerHost provides null) {
                Column(
                    modifier = Modifier.fillMaxWidth().weight(1f, fill = false).verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    menu.items.filter { isShown(it, env) }.forEach { ItemRenderer(it, env) }
                }
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogButton(text = stringResource(R.string.action_cancel), onClick = cancel, modifier = Modifier.weight(1f))
                DialogButton(text = stringResource(R.string.action_confirm), onClick = onDismiss, modifier = Modifier.weight(1f), primary = true)
            }
        }
    }
}

@Composable
private fun RenameDialog(show: Boolean, session: ChatSession, onResult: (String?) -> Unit) {
    // Chọn sẵn toàn bộ tên cũ để gõ đè luôn.
    var name by remember(show, session.chatId) { mutableStateOf(TextFieldValue(session.name, TextRange(0, session.name.length))) }
    val focus = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // Hộp thoại hiện xong thì lấy focus và bật bàn phím.
    LaunchedEffect(show) {
        if (show) {
            delay(250)
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
    }
    FitDialog(show = show, onDismissRequest = { onResult(null) }, title = stringResource(R.string.chat_rename), autoBottomMargin = true) {
        Column(Modifier.fillMaxWidth()) {
            AppTextField(
                value = name,
                onValueChange = { name = it },
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
                label = stringResource(R.string.chat_rename_hint),
                singleLine = true,
                insideMargin = DpSize(14.dp, 12.dp),
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogButton(text = stringResource(R.string.action_cancel), onClick = { onResult(null) }, modifier = Modifier.weight(1f))
                DialogButton(text = stringResource(R.string.action_confirm), onClick = { onResult(name.text) }, modifier = Modifier.weight(1f), primary = true)
            }
        }
    }
}

@Composable
private fun CloseDialog(show: Boolean, session: ChatSession, onResult: (Boolean) -> Unit) {
    FitDialog(show = show, onDismissRequest = { onResult(false) }, title = stringResource(R.string.chat_close), autoBottomMargin = true) {
        Column(Modifier.fillMaxWidth()) {
            Text(
                stringResource(if (session.busy) R.string.chat_close_running_confirm else R.string.chat_close_confirm),
                color = MiuixTheme.colorScheme.onSurface,
                fontSize = 15.sp,
            )
            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogButton(text = stringResource(R.string.action_cancel), onClick = { onResult(false) }, modifier = Modifier.weight(1f))
                DialogButton(text = stringResource(R.string.action_confirm), onClick = { onResult(true) }, modifier = Modifier.weight(1f), primary = true)
            }
        }
    }
}
