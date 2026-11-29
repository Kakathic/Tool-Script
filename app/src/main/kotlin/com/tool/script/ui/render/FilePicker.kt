package com.tool.script.ui.render

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import top.yukonga.miuix.kmp.blur.layerBackdrop
import com.tool.script.R
import com.tool.script.executor.ExecutorManager
import com.tool.script.ui.main.LocalBlurRequests
import com.tool.script.ui.main.barBlur
import com.tool.script.ui.main.isBlurSupported
import com.tool.script.ui.main.rememberBarBackdrop
import com.tool.script.ui.theme.LocalGlassEnabled
import com.tool.script.ui.theme.AppTextField
import com.tool.script.ui.theme.DialogButton
import com.tool.script.util.AppIcons
import com.tool.script.util.ShellText
import com.tool.script.util.Util
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Trình quản lý tệp cho type `file` / `folder` (docs/schema.md mục 7). Duyệt thư mục bằng `ls` qua backend shell
// (có root thì xem được cả "/"), nên đường dẫn trả về là đường dẫn thật chứ không phải content:// của hệ thống.

private val PICKER_MARGIN = 16.dp
private val PICKER_CONTROL_HEIGHT = 50.dp
private val PICKER_ROW_MARGIN = PaddingValues(start = 12.dp, top = 12.dp, end = 12.dp, bottom = 12.dp)
private const val LIST_TIMEOUT_SEC = 15

/** Độ đục của nền trình chọn tệp khi có blur: phần còn lại là trang phía sau đã làm mờ (cùng mức với màn hình chọn của select). */
private const val PICKER_GLASS_ALPHA = 0.6f

private data class PathEntry(val name: String, val isDir: Boolean)

private fun joinPath(dir: String, name: String) = if (dir == "/") "/$name" else "$dir/$name"

private fun parentOf(path: String): String = path.trimEnd('/').substringBeforeLast('/').ifEmpty { "/" }

/** Một lần mở trình chọn tệp, gửi lên [FilePickerHost] để vẽ ở gốc cây giao diện (dùng chung nền mờ của trang). */
@Stable
internal class FilePickerRequest(
    val title: String,
    val folder: Boolean,
    val multi: Boolean,
    val ext: List<String>,
    val start: String,
    val separator: String,
    val current: String,
    val onDismiss: () -> Unit,
    val onConfirm: (String) -> Unit,
)

@Stable
class FilePickerHost {
    internal var request by mutableStateOf<FilePickerRequest?>(null)
}

/** [FilePickerHost] của Main; null (không có host) thì trình chọn mở bằng cửa sổ riêng, nền đặc như trước. */
val LocalFilePickerHost = staticCompositionLocalOf<FilePickerHost?> { null }

/** Chỗ item `file` / `folder` gọi: [show] = true thì mở trình chọn (qua [LocalFilePickerHost], không có thì mở cửa sổ riêng), false hoặc item rời khỏi cây thì đóng. */
@Composable
internal fun FilePickerSlot(
    show: Boolean,
    title: String,
    folder: Boolean,
    multi: Boolean,
    ext: List<String>,
    start: String,
    separator: String,
    current: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val host = LocalFilePickerHost.current
    if (host == null) {
        if (show) FilePicker(title, folder, multi, ext, start, separator, current, onDismiss, onConfirm)
    } else {
        val latestDismiss by rememberUpdatedState(onDismiss)
        val latestConfirm by rememberUpdatedState(onConfirm)
        DisposableEffect(show) {
            if (!show) return@DisposableEffect onDispose {}
            val request = FilePickerRequest(title, folder, multi, ext, start, separator, current, { latestDismiss() }, { latestConfirm(it) })
            host.request = request
            onDispose { if (host.request === request) host.request = null }
        }
    }
}

/** Đặt ở gốc Main, trên trang và dưới các popup: vẽ trình chọn tệp đang được yêu cầu (nếu có). */
@Composable
fun FilePickerFullScreenHost(host: FilePickerHost) {
    val request = host.request ?: return
    key(request) {
        FilePicker(
            title = request.title,
            folder = request.folder,
            multi = request.multi,
            ext = request.ext,
            start = request.start,
            separator = request.separator,
            current = request.current,
            onDismiss = request.onDismiss,
            onConfirm = request.onConfirm,
            inline = true,
        )
    }
}

/**
 * Màn hình chọn tệp / thư mục toàn màn hình.
 * - `file`: bấm thư mục để mở, bấm tệp để chọn (multi = true chọn nhiều, có thể chọn ở nhiều thư mục khác nhau).
 * - `folder`: bấm thư mục để mở, ô chọn ở cuối dòng để chọn thư mục đó; không chọn gì thì Xác nhận lấy thư mục đang mở.
 * [onConfirm] nhận các đường dẫn nối bằng [separator]. [ext] rỗng = mọi tệp.
 */
@Composable
internal fun FilePicker(
    title: String,
    folder: Boolean,
    multi: Boolean,
    ext: List<String>,
    start: String,
    separator: String,
    current: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    inline: Boolean = false,
) {
    val initial = remember { current.split(separator).map { it.trim() }.filter { it.startsWith("/") } }
    var dir by remember { mutableStateOf(initial.firstOrNull()?.let(::parentOf) ?: start.ifBlank { "/" }) }
    var selected by remember { mutableStateOf(if (multi) initial.toSet() else initial.take(1).toSet()) }
    var entries by remember { mutableStateOf<List<PathEntry>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val startDir = start.ifBlank { "/" }
    // Thư mục cuối cùng trước khi vào "/": ở "/" hiện lại thành một dòng để quay về, tránh kẹt khi "/" không liệt kê được.
    var lastBeforeRoot by remember { mutableStateOf<String?>(null) }
    val go: (String) -> Unit = { target ->
        if (target != dir) {
            if (target == "/") lastBeforeRoot = dir
            query = ""
            dir = target
        }
    }
    val haptic = LocalHapticFeedback.current
    val context = LocalContext.current

    // Inline: trượt từ dưới lên khi mở; khi đóng (Hủy, Xác nhận, Back) thì trượt xuống xong mới gọi onDismiss / onConfirm. Cửa sổ riêng: gọi ngay.
    val transition = remember { MutableTransitionState(false).apply { targetState = true } }
    var afterClose by remember { mutableStateOf<(() -> Unit)?>(null) }
    val close: (() -> Unit) -> Unit = { after ->
        if (!inline) {
            after()
        } else if (afterClose == null) {
            afterClose = after
            transition.targetState = false
        }
    }
    LaunchedEffect(afterClose, transition.currentState) {
        val after = afterClose
        if (after != null && !transition.currentState && transition.isIdle) after()
    }
    // Có blur (chỉ ở chế độ inline): đăng ký để DialogBlurScrim làm mờ trang phía sau; bỏ đăng ký ngay khi bắt đầu đóng để nền mờ tan cùng lúc màn hình trượt xuống.
    val requests = LocalBlurRequests.current
    val glass = inline && requests != null
    if (glass && requests != null) {
        val open = transition.targetState
        DisposableEffect(open) {
            if (open) requests.dialogs++
            onDispose { if (open) requests.dialogs-- }
        }
    }
    // Giao diện kính (và có blur): dải phía sau hai nút là blur thật của danh sách phía dưới (backdrop ghi lại vùng danh sách), không phải gradient đặc.
    val glassBand = glass && LocalGlassEnabled.current && isBlurSupported()
    val listBackdrop = rememberBarBackdrop(glassBand)
    val bgColor = MiuixTheme.colorScheme.background.let { if (glass) it.copy(alpha = PICKER_GLASS_ALPHA) else it }

    val listState = rememberLazyListState()
    // Sang thư mục khác thì danh sách về đầu.
    LaunchedEffect(dir) { listState.scrollToItem(0) }

    LaunchedEffect(dir) {
        loading = true
        failed = false
        val result = try {
            ExecutorManager.current.exec(ShellText.silenceStderr("ls -1ALp -- ${ShellText.quote(dir)}"), LIST_TIMEOUT_SEC)
        } catch (_: Exception) {
            null
        }
        if (result == null || !result.ok) {
            entries = emptyList()
            failed = true
        } else {
            entries = result.output.lineSequence()
                .map { it.trimEnd('\r') }
                .filter { it.isNotEmpty() }
                .map { if (it.endsWith("/")) PathEntry(it.dropLast(1), true) else PathEntry(it, false) }
                .filter { folder.not() || it.isDir }
                .filter { it.isDir || ext.isEmpty() || it.name.substringAfterLast('.', "").lowercase() in ext }
                .sortedWith(compareBy<PathEntry> { !it.isDir }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                .toList()
        }
        loading = false
    }

    val shown = remember(entries, query) {
        val q = foldSearch(query.trim())
        if (q.isEmpty()) entries else entries.filter { foldSearch(it.name).contains(q) }
    }
    val toggle: (String) -> Unit = { path ->
        haptic.performHapticFeedback(if (path in selected) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
        selected = if (multi) {
            if (path in selected) selected - path else selected + path
        } else {
            if (path in selected) emptySet() else setOf(path)
        }
    }
    // Chọn tất cả (multi): các mục chọn được đang hiện (đã qua ô tìm) trong thư mục này; mục ở thư mục khác giữ nguyên.
    val selectablePaths = remember(shown, dir) { shown.filter { it.isDir == folder }.map { joinPath(dir, it.name) } }
    val checkedHere = selectablePaths.count { it in selected }
    val allState = when {
        selectablePaths.isEmpty() || checkedHere == 0 -> ToggleableState.Off
        checkedHere == selectablePaths.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    val toggleAll = {
        if (allState == ToggleableState.On) {
            haptic.performHapticFeedback(HapticFeedbackType.ToggleOff)
            selected = selected - selectablePaths.toSet()
        } else {
            haptic.performHapticFeedback(HapticFeedbackType.ToggleOn)
            selected = selected + selectablePaths
        }
    }
    val confirm = {
        // Thư mục: không chọn gì thì lấy thư mục đang mở. Tệp: phải chọn ít nhất một.
        val result = if (selected.isNotEmpty()) selected.toList() else if (folder) listOf(dir) else emptyList()
        if (result.isNotEmpty()) {
            val value = result.joinToString(separator)
            close { onConfirm(value) }
        }
    }
    val canConfirm = selected.isNotEmpty() || folder

    // Chiều cao vùng hai nút ở đáy (nút + lề trên dưới + thanh điều hướng): dải mờ phủ bằng đúng vùng này, danh sách chừa đệm cuối bằng nó để dòng cuối cuộn lên được trên nút.
    val buttonBandHeight = PICKER_CONTROL_HEIGHT + PICKER_MARGIN * 2 + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val listBottomPadding = buttonBandHeight
    // Dialog là cửa sổ riêng nên phím Back vào thẳng cửa sổ này (gọi onDismissRequest), BackHandler của Activity không nhận được.
    // Back lùi từng cấp lên thư mục cha; tới thư mục `start` (hoặc "/") thì Back đóng màn hình chọn.
    val onBack = {
        if (dir == startDir || dir == "/") close(onDismiss) else go(parentOf(dir))
    }
    val pickerBody: @Composable () -> Unit = {
        // Danh sách kéo dài xuống tận đáy, cuộn xuyên qua phía sau hai nút; hai nút nổi ở đáy trên một dải chuyển dần sang màu nền.
        Box(
            Modifier
                .fillMaxSize()
                .background(bgColor)
                // Inline: chặn chạm xuyên xuống trang phía sau qua phần nền bán trong suốt.
                .then(
                    if (inline) {
                        Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    } else {
                        Modifier
                    },
                )
                .statusBarsPadding()
                .imePadding(),
        ) {
        Column(Modifier.fillMaxSize()) {
            Row(Modifier.fillMaxWidth().padding(PICKER_MARGIN), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    // Đường dẫn thư mục đang mở nằm ở chỗ mô tả, dạng breadcrumb: bấm một đoạn để về đúng thư mục đó. Một dòng, cuộn ngang, tự cuộn tới cuối.
                    val crumbScroll = rememberScrollState()
                    LaunchedEffect(dir) {
                        withFrameNanos { }
                        crumbScroll.scrollTo(crumbScroll.maxValue)
                    }
                    val parts = remember(dir) { dir.split('/').filter { it.isNotEmpty() } }
                    Row(Modifier.fillMaxWidth().horizontalScroll(crumbScroll), verticalAlignment = Alignment.CenterVertically) {
                        val crumb: @Composable (String, String, Boolean) -> Unit = { label, target, last ->
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                maxLines = 1,
                                color = if (last) MiuixTheme.colorScheme.onSurfaceVariantSummary else MiuixTheme.colorScheme.primary,
                                modifier = Modifier.clickable(
                                    enabled = !last,
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    go(target)
                                }.padding(vertical = 4.dp),
                            )
                        }
                        // Gốc hiện là "root", các đoạn cách nhau bằng dấu "/": root / sdcard / Download
                        crumb("root", "/", parts.isEmpty())
                        var acc = ""
                        parts.forEachIndexed { index, name ->
                            Text("/", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.padding(horizontal = 4.dp))
                            acc += "/$name"
                            crumb(name, acc, index == parts.lastIndex)
                        }
                    }
                }
                val topRight = when {
                    loading -> stringResource(R.string.path_loading)
                    multi && selected.isNotEmpty() -> stringResource(R.string.path_selected, selected.size)
                    else -> null
                }
                if (topRight != null) {
                    // Ô "Đã chọn n": chạm có nền đậm hơn; nhấn giữ thì rung và bỏ chọn tất cả (kể cả mục ở thư mục khác).
                    var chipPressed by remember { mutableStateOf(false) }
                    val canClear = !loading && multi && selected.isNotEmpty()
                    Text(
                        text = topRight,
                        color = MiuixTheme.colorScheme.primary,
                        style = MiuixTheme.textStyles.body2,
                        maxLines = 1,
                        modifier = Modifier
                            .padding(start = 12.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(MiuixTheme.colorScheme.primary.copy(alpha = if (chipPressed) 0.32f else RUN_BUTTON_ALPHA))
                            .pointerInput(canClear) {
                                detectTapGestures(
                                    onPress = {
                                        chipPressed = canClear
                                        try {
                                            tryAwaitRelease()
                                        } finally {
                                            chipPressed = false
                                        }
                                    },
                                    onLongPress = {
                                        if (canClear) {
                                            vibrateConfirm(context)
                                            selected = emptySet()
                                        }
                                    },
                                )
                            }
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }
            AppTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = PICKER_MARGIN).height(PICKER_CONTROL_HEIGHT),
                label = stringResource(R.string.select_search),
                singleLine = true,
                insideMargin = DpSize(16.dp, 13.dp),
            )
            Spacer(Modifier.height(PICKER_MARGIN - PICKER_ROW_MARGIN.calculateTopPadding()))
            // Không có lề ngang ở đây: lề do từng dòng giữ (contentPadding của danh sách), để danh sách (và vùng kéo thanh cuộn) phủ tới mép màn hình.
            Column(Modifier.weight(1f).fillMaxWidth().then(if (listBackdrop != null) Modifier.layerBackdrop(listBackdrop) else Modifier)) {
                // Dòng đầu: ".." (lên thư mục cha) bên trái; multi thì "Chọn tất cả" và ô chọn sát lề phải cùng dòng.
                if (dir != "/" || multi || lastBeforeRoot != null) {
                    val canSelectAll = selectablePaths.isNotEmpty() && !loading
                    BasicComponent(
                        insideMargin = PICKER_ROW_MARGIN,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = PICKER_MARGIN).clickable(
                            enabled = dir != "/" || lastBeforeRoot != null,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            go(if (dir != "/") parentOf(dir) else lastBeforeRoot ?: dir)
                        },
                        // Ở "/" không có thư mục cha nên dòng này hiện thư mục cuối trước khi vào "/".
                        title = if (dir != "/") ".." else lastBeforeRoot,
                        startAction = if (dir != "/" || lastBeforeRoot != null) ({ PathIcon(AppIcons.BarFolder) }) else null,
                        endActions = {
                            if (multi) {
                                Row(
                                    Modifier.clickable(
                                        enabled = canSelectAll,
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { toggleAll() },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(R.string.select_all),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                                        style = MiuixTheme.textStyles.body2,
                                        modifier = Modifier.padding(end = 8.dp),
                                    )
                                    Checkbox(state = allState, enabled = canSelectAll, onClick = { toggleAll() })
                                }
                            }
                        },
                    )
                    HorizontalDivider(Modifier.padding(horizontal = PICKER_MARGIN))
                }
                when {
                    loading -> Unit
                    // "/" trống hoặc không đọc được (thường do chưa có root): gắn lối vào nhanh sdcard và thư mục dữ liệu của app.
                    dir == "/" && (failed || entries.isEmpty()) -> Column(Modifier.fillMaxWidth().padding(horizontal = PICKER_MARGIN)) {
                        Text(
                            text = stringResource(R.string.path_quick_open),
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.body2,
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                        listOf("/sdcard", context.applicationInfo.dataDir).distinct().forEach { shortcut ->
                            BasicComponent(
                                insideMargin = PICKER_ROW_MARGIN,
                                modifier = Modifier.fillMaxWidth().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                    go(shortcut)
                                },
                                title = shortcut,
                                startAction = { PathIcon(AppIcons.BarFolder) },
                            )
                        }
                    }
                    failed -> CenterNote(stringResource(R.string.path_read_failed))
                    shown.isEmpty() -> CenterNote(stringResource(if (query.isBlank()) R.string.path_empty else R.string.select_no_match))
                    else -> LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth().listScrollbar(listState, listBottomPadding),
                        state = listState,
                        contentPadding = PaddingValues(start = PICKER_MARGIN, end = PICKER_MARGIN, bottom = listBottomPadding),
                    ) {
                        items(shown, key = { it.name }) { entry ->
                            val path = joinPath(dir, entry.name)
                            val checked = path in selected
                            val selectable = if (folder) entry.isDir else !entry.isDir
                            BasicComponent(
                                insideMargin = PICKER_ROW_MARGIN,
                                // Chạm: mở thư mục / chọn tệp. type = "folder": nhấn giữ một thư mục để chọn hoặc bỏ chọn nó (không mở).
                                modifier = Modifier.fillMaxWidth().pointerInput(path, selectable, folder) {
                                    detectTapGestures(
                                        onLongPress = { if (folder && selectable) toggle(path) },
                                        onTap = {
                                            when {
                                                entry.isDir -> {
                                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                    go(path)
                                                }
                                                selectable -> toggle(path)
                                            }
                                        },
                                    )
                                },
                                title = entry.name,
                                titleColor = if (!multi && checked) {
                                    BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.primary)
                                } else {
                                    BasicComponentDefaults.titleColor()
                                },
                                startAction = { PathIcon(if (entry.isDir) AppIcons.BarFolder else AppIcons.BarFile) },
                                endActions = {
                                    if (selectable) {
                                        if (multi) {
                                            Checkbox(state = if (checked) ToggleableState.On else ToggleableState.Off, onClick = { toggle(path) })
                                        } else {
                                            RadioDot(selected = checked)
                                        }
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
        // Dải mờ dần từ trong suốt sang màu nền ĐẶC phía sau hai nút (kể cả khi có blur, để nút và phần đệm dưới rõ hơn nền bán trong suốt) (giống dải sau nút cập nhật ở Cài đặt); không nhận chạm nên danh sách bên dưới vẫn cuộn được.
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(buttonBandHeight + PICKER_MARGIN)
                .then(
                    if (listBackdrop != null) {
                        // Blur kính: làm mờ phần danh sách chui xuống dưới nút, mép trên mờ dần vào danh sách (mặt nạ DstIn) nên không có đường cắt cứng.
                        Modifier
                            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                            .drawWithContent {
                                drawContent()
                                drawRect(
                                    brush = Brush.verticalGradient(0f to Color.Transparent, 0.45f to Color.Black),
                                    blendMode = BlendMode.DstIn,
                                )
                            }
                            .barBlur(listBackdrop)
                    } else {
                        Modifier.background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.4f to MiuixTheme.colorScheme.background.copy(alpha = 0.92f),
                                1f to MiuixTheme.colorScheme.background,
                            ),
                        )
                    },
                ),
        )
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(PICKER_MARGIN),
            horizontalArrangement = Arrangement.spacedBy(PICKER_MARGIN),
        ) {
            DialogButton(text = stringResource(R.string.action_cancel), onClick = { close(onDismiss) }, modifier = Modifier.weight(1f).height(PICKER_CONTROL_HEIGHT))
            DialogButton(
                text = stringResource(if (folder && selected.isEmpty()) R.string.path_pick_here else R.string.action_confirm),
                onClick = { if (canConfirm) confirm() },
                modifier = Modifier.weight(1f).height(PICKER_CONTROL_HEIGHT).alpha(if (canConfirm) 1f else 0.4f),
                primary = true,
            )
        }
        }
    }
    if (inline) {
        BackHandler { onBack() }
        AnimatedVisibility(
            visibleState = transition,
            enter = slideInVertically(animationSpec = tween(300)) { it },
            exit = slideOutVertically(animationSpec = tween(220)) { it },
        ) {
            pickerBody()
        }
    } else {
        // Dialog là cửa sổ riêng nên phím Back vào thẳng cửa sổ này (gọi onDismissRequest).
        Dialog(
            onDismissRequest = onBack,
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) {
            pickerBody()
        }
    }
}

/** Rung ngắn xác nhận bỏ chọn tất cả (cần quyền VIBRATE; lỗi hoặc máy không có rung thì bỏ qua). */
private fun vibrateConfirm(context: Context) {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= 31) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }
        if (!vibrator.hasVibrator()) return
        if (Build.VERSION.SDK_INT >= 26) {
            vibrator.vibrate(VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE))
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(45L)
        }
    } catch (_: Exception) {
    }
}

/** Chiều cao nội dung ước lượng và chiều dài tay nắm của thanh cuộn; null khi danh sách chưa cuộn được. */
private fun scrollMetrics(state: LazyListState, viewport: Float, bottomPaddingPx: Float, minThumb: Float): Pair<Float, Float>? {
    val info = state.layoutInfo
    val visible = info.visibleItemsInfo
    if (visible.isEmpty()) return null
    val average = visible.sumOf { it.size }.toFloat() / visible.size
    val content = average * info.totalItemsCount + bottomPaddingPx
    if (content <= viewport) return null
    return content to (viewport * viewport / content).coerceAtLeast(minThumb)
}

/**
 * Thanh cuộn ở lề phải màn hình, vẽ đè (không chiếm chỗ nên không đổi bố cục): hiện khi đang cuộn hoặc đang kéo, ngừng thì mờ dần rồi ẩn.
 * Chạm và kéo dọc trong dải [ScrollbarTouchWidth] sát mép phải để cuộn nhanh (kể cả lúc thanh đang ẩn); kéo ở chỗ khác vẫn cuộn như thường.
 * Chiều dài tay nắm ước lượng từ chiều cao trung bình các dòng đang hiện. [bottomPadding] là đệm cuối của danh sách.
 */
@Composable
private fun Modifier.listScrollbar(state: LazyListState, bottomPadding: Dp): Modifier {
    var dragging by remember { mutableStateOf(false) }
    val active = state.isScrollInProgress || dragging
    val alpha = animateFloatAsState(
        targetValue = if (active) 1f else 0f,
        animationSpec = tween(durationMillis = if (active) 120 else 400, delayMillis = if (active) 0 else 700),
        label = "scrollbarAlpha",
    )
    val color = MiuixTheme.colorScheme.onSurfaceVariantSummary
    return this
        .pointerInput(state) {
            val zone = ScrollbarTouchWidth.toPx()
            val minThumb = 32.dp.toPx()
            awaitEachGesture {
                // Pass.Initial: nhận chạm trước danh sách, để kéo thanh không bị danh sách cuộn theo.
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (down.position.x < size.width - zone) return@awaitEachGesture
                val bottomPx = bottomPadding.toPx()
                if (scrollMetrics(state, size.height.toFloat(), bottomPx, minThumb) == null) return@awaitEachGesture
                down.consume()
                dragging = true
                try {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) {
                            change.consume()
                            break
                        }
                        val dy = change.positionChange().y
                        if (dy != 0f) {
                            val viewport = size.height.toFloat()
                            val metrics = scrollMetrics(state, viewport, bottomPx, minThumb)
                            if (metrics != null) {
                                val (content, thumb) = metrics
                                // Ngón tay đi hết (viewport - thumb) thì danh sách đi hết (content - viewport).
                                state.dispatchRawDelta(dy * (content - viewport) / (viewport - thumb))
                            }
                            change.consume()
                        }
                    }
                } finally {
                    dragging = false
                }
            }
        }
        .drawWithContent {
            drawContent()
            val a = alpha.value
            val viewport = size.height
            val (content, thumb) = scrollMetrics(state, viewport, bottomPadding.toPx(), 32.dp.toPx()) ?: return@drawWithContent
            if (a <= 0f) return@drawWithContent
            val info = state.layoutInfo
            val average = info.visibleItemsInfo.sumOf { it.size }.toFloat() / info.visibleItemsInfo.size
            val offset = state.firstVisibleItemIndex * average + state.firstVisibleItemScrollOffset
            val top = (offset / (content - viewport)).coerceIn(0f, 1f) * (viewport - thumb)
            val width = (if (dragging) 6.dp else 3.dp).toPx()
            val x = size.width - width - 2.dp.toPx()
            drawRoundRect(
                color = color.copy(alpha = (if (dragging) 0.8f else 0.55f) * a),
                topLeft = Offset(x, top),
                size = Size(width, thumb),
                cornerRadius = CornerRadius(width / 2, width / 2),
            )
        }
}

/** Bề rộng dải chạm kéo thanh cuộn, tính từ mép phải màn hình. */
private val ScrollbarTouchWidth = 24.dp

@Composable
private fun PathIcon(icon: String) {
    AsyncImage(
        model = Util.iconModel(icon),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurfaceVariantActions),
    )
}

@Composable
private fun CenterNote(text: String) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MiuixTheme.textStyles.body2, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = PICKER_MARGIN))
    }
}
