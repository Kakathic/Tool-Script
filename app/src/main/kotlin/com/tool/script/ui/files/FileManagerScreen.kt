package com.tool.script.ui.files

import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.os.Environment
import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidedValue
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import coil3.compose.AsyncImage
import com.tool.script.R
import com.tool.script.executor.ExecutorManager
import com.tool.script.ui.main.AppTopBar
import com.tool.script.ui.main.BlurDialog
import com.tool.script.ui.main.BlurRequests
import com.tool.script.ui.main.DialogBlurScrim
import com.tool.script.ui.main.FabBottomGap
import com.tool.script.ui.main.FabSideMargin
import com.tool.script.ui.main.rememberPageMenuState
import com.tool.script.ui.main.GlassBarBandOverhang
import com.tool.script.ui.main.LocalBackdropEpoch
import com.tool.script.ui.main.LocalBlurRequests
import com.tool.script.ui.main.LocalGlassBackdrop
import com.tool.script.ui.main.ProvideCorrectWindowSize
import com.tool.script.ui.main.SettingsRowDivider
import com.tool.script.ui.main.TopBarIcon
import com.tool.script.ui.main.cardBlur
import com.tool.script.ui.main.autoBottomGap
import com.tool.script.ui.main.isBlurSupported
import com.tool.script.ui.main.rememberBarBackdrop
import com.tool.script.ui.main.rememberSystemBottomInset
import com.tool.script.ui.render.listScrollbar
import com.tool.script.ui.theme.AppTextField
import com.tool.script.ui.theme.BottomFadeBand
import com.tool.script.ui.theme.DialogButton
import com.tool.script.ui.theme.LocalGlassEnabled
import com.tool.script.ui.theme.ThemePrefs
import com.tool.script.ui.theme.ToolScriptTheme
import com.tool.script.ui.theme.appCheckboxColors
import com.tool.script.ui.theme.isDarkTheme
import com.tool.script.util.AppIcons
import com.tool.script.util.LanguagePrefs
import com.tool.script.util.Util
import java.io.File
import java.text.DateFormat
import java.text.NumberFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.BasicComponentDefaults
import top.yukonga.miuix.kmp.basic.Checkbox
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.RadioButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Trình Quản lý file (menu 3 gạch -> "Quản lý file"): duyệt thư mục, chọn nhiều mục (nhấn giữ), đổi tên, xóa, sao chép, di chuyển, tạo thư mục / tệp.
// Dùng java.io.File với quyền "Truy cập tất cả tệp" nên chưa vào được thư mục cần root. Chạm vào tệp chưa làm gì (xem / mở tệp để các bước sau).

private val ScreenMargin = 16.dp
private val ControlHeight = 50.dp

/** Chiều cao thẻ hành động khi đang chọn: một hàng bốn nút icon + nhãn (số mục đã chọn và bỏ chọn nằm ở thanh trên). */
private val SelectionCardHeight = 72.dp
private val RowMargin = PaddingValues(start = ScreenMargin + 12.dp, top = 12.dp, end = ScreenMargin + 12.dp, bottom = 12.dp)

/** Tệp tùy chọn của trình (sắp xếp, hiện tệp ẩn). */
private const val PREFS = "file_manager_prefs"
private const val KEY_SORT = "sort"
private const val KEY_ASC = "asc"
private const val KEY_HIDDEN = "hidden"

private enum class TaskKind(@StringRes val titleRes: Int) {
    Delete(R.string.files_progress_delete),
    Copy(R.string.files_progress_copy),
    Move(R.string.files_progress_move),
}

/** Việc đang chạy nền: [index] là mục đang xử lý (từ 0), [name] là tên mục đó. [cancelled] do nút Hủy đặt, luồng nền đọc giữa các mục / khối dữ liệu. */
@Stable
private class FileTask(val kind: TaskKind, val total: Int) {
    var index by mutableIntStateOf(0)
    var name by mutableStateOf("")

    @Volatile
    var cancelled = false
}

/** Câu hỏi khi dán gặp mục trùng tên: [existing] là mục đã có ở đích; luồng nền chờ [reply]. */
private class ConflictAsk(val existing: File, val reply: CompletableDeferred<ConflictReply>)

/** Trả lời của người dùng: [choice] null là Hủy cả thao tác (Ghi đè kèm ô .bak thì đã đổi thành OverwriteBackup); [all] true là áp dụng cho các mục trùng còn lại. */
private class ConflictReply(val choice: Conflict?, val all: Boolean)

/** Các mục đã chọn để sao chép / di chuyển, chờ người dùng mở thư mục đích rồi bấm Dán. */
private class FileClip(val files: List<File>, val move: Boolean)

private enum class NameKind { Folder, File, Rename }

private class NameDialog(val kind: NameKind, val initial: String, val target: File?)

/**
 * Khung của [com.tool.script.FileManagerActivity]: ngôn ngữ, chủ đề, thanh hệ thống rồi tới [FileManagerScreen].
 * Cùng cách dựng với [com.tool.script.ui.main.AppHost] (đọc lựa chọn đã lưu trong Cài đặt), nhưng không qua luồng khởi động.
 */
@Composable
fun FileManagerHost(activity: ComponentActivity, backdropEpoch: Int, prefsEpoch: Int, onClose: () -> Unit) {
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
                FileManagerScreen(blurEnabled = blur, glassEnabled = glass, onClose = onClose)
            }
        }
    }
}

/** Thư mục mở đầu: `ToolScript` trong bộ nhớ trong (cùng `@EXT_DIR@`), tự tạo nếu chưa có; không tạo được thì gốc bộ nhớ trong. */
private fun defaultStartDir(): File {
    val root = Environment.getExternalStorageDirectory()
    val work = File(root, "ToolScript")
    return if (work.isDirectory || work.mkdirs()) work else root
}

@Composable
private fun FileManagerScreen(blurEnabled: Boolean, glassEnabled: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val prefs = remember { context.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }
    val startDir = remember { defaultStartDir() }
    val dateFormat = remember { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT) }

    var dir by remember { mutableStateOf(startDir) }
    var sort by remember { mutableStateOf(FileSort.fromKey(prefs.getString(KEY_SORT, null))) }
    var ascending by remember { mutableStateOf(prefs.getBoolean(KEY_ASC, true)) }
    var showHidden by remember { mutableStateOf(prefs.getBoolean(KEY_HIDDEN, false)) }
    var entries by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var failed by remember { mutableStateOf(false) }
    var shellError by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
    var clip by remember { mutableStateOf<FileClip?>(null) }

    val menuState = rememberPageMenuState()
    val fabState = rememberPageMenuState()
    var nameDialog by remember { mutableStateOf<NameDialog?>(null) }
    var lastNameDialog by remember { mutableStateOf<NameDialog?>(null) }
    nameDialog?.let { lastNameDialog = it }
    var pendingDelete by remember { mutableStateOf<List<FileItem>?>(null) }
    var errorReport by remember { mutableStateOf<String?>(null) }
    var errorCount by remember { mutableStateOf(0) }
    var lastErrorReport by remember { mutableStateOf("") }
    errorReport?.let { lastErrorReport = it }
    var lastDelete by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    pendingDelete?.let { lastDelete = it }
    var infoItems by remember { mutableStateOf<List<FileItem>?>(null) }
    var lastInfo by remember { mutableStateOf<List<FileItem>>(emptyList()) }
    infoItems?.let { lastInfo = it }
    var moreOpen by remember { mutableStateOf(false) }
    var fileMenu by remember { mutableStateOf<FileItem?>(null) }
    var lastFileMenu by remember { mutableStateOf<FileItem?>(null) }
    fileMenu?.let { lastFileMenu = it }
    var infoStat by remember { mutableStateOf<FileStat?>(null) }
    var infoDetail by remember { mutableStateOf<FileDetail?>(null) }
    var infoSelinux by remember { mutableStateOf<String?>(null) }
    var attrReload by remember { mutableIntStateOf(0) }
    var checksumItem by remember { mutableStateOf<FileItem?>(null) }
    var editAttr by remember { mutableStateOf<AttrEdit?>(null) }
    var task by remember { mutableStateOf<FileTask?>(null) }
    var lastTask by remember { mutableStateOf<FileTask?>(null) }
    var conflictAsk by remember { mutableStateOf<ConflictAsk?>(null) }
    // Thoát màn hình khi đang hỏi: trả lời Hủy để luồng nền không chờ mãi.
    DisposableEffect(Unit) { onDispose { conflictAsk?.reply?.complete(ConflictReply(null, false)) } }
    task?.let { lastTask = it }

    // Mở thư mục / đổi cách sắp xếp / sau mỗi thao tác ([tick]) thì đọc lại danh sách ở luồng nền.
    LaunchedEffect(dir, sort, ascending, showHidden, tick) {
        loading = true
        var result = withContext(Dispatchers.IO) { FileOps.list(dir, sort, ascending, showHidden) }
        // java.io.File không đọc được hoặc cho danh sách rỗng (hệ thống có thể ẩn nội dung với app): liệt kê lại bằng lệnh qua trình thực thi của app.
        shellError = null
        if (result.isNullOrEmpty()) {
            // listViaShell chặn luồng gọi (runBlocking trong FileShell): chạy ở luồng nền.
            val listing = withContext(Dispatchers.IO) { FileOps.listViaShell(dir, sort, ascending, showHidden) }
            if (listing.items != null) result = listing.items else shellError = listing.error
        }
        failed = result == null
        entries = result.orEmpty()
        // Bỏ chọn các mục đã không còn trong danh sách (xóa, đổi tên, đổi thư mục).
        val present = entries.mapTo(HashSet()) { it.path }
        if (selected.any { it !in present }) selected = selected.filterTo(HashSet()) { it in present }
        loading = false
    }

    // Hộp thoại Thông tin: duyệt thư mục (tính dung lượng) ở luồng nền; đóng hộp thoại thì hủy.
    LaunchedEffect(infoItems) {
        infoStat = null
        checksumItem = null
        editAttr = null
        val items = infoItems ?: return@LaunchedEffect
        infoStat = withContext(Dispatchers.IO) { FileOps.scan(items.map { it.file }) { !isActive } }
    }
    // Quyền, chủ sở hữu, SELinux của một mục; đọc lại sau khi sửa ([attrReload]).
    LaunchedEffect(infoItems, attrReload) {
        val single = infoItems?.singleOrNull()
        if (single == null) {
            infoDetail = null
            infoSelinux = null
            return@LaunchedEffect
        }
        infoDetail = withContext(Dispatchers.IO) { FileOps.detail(single.file) }
        infoSelinux = FileAttrs.selinux(single.file)
    }

    val listState = rememberLazyListState()
    LaunchedEffect(dir) { listState.scrollToItem(0) }

    val go: (File) -> Unit = { target ->
        selected = emptySet()
        dir = target
    }
    val selecting = selected.isNotEmpty()
    val selectedItems = entries.filter { it.path in selected }
    val toggle: (String) -> Unit = { path ->
        haptic.performHapticFeedback(if (path in selected) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
        selected = if (path in selected) selected - path else selected + path
    }
    val allState = when {
        entries.isEmpty() || selected.isEmpty() -> ToggleableState.Off
        selected.size >= entries.size -> ToggleableState.On
        else -> ToggleableState.Indeterminate
    }
    val toggleAll = {
        haptic.performHapticFeedback(if (allState == ToggleableState.On) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
        selected = if (allState == ToggleableState.On) emptySet() else entries.mapTo(HashSet()) { it.path }
    }

    val startTask: (TaskKind, List<File>, File) -> Unit = { kind, sources, dest ->
        val t = FileTask(kind, sources.size)
        task = t
        scope.launch {
            val onItem: (Int, String) -> Unit = { index, name ->
                t.index = index
                t.name = name
            }
            val cancelled: () -> Boolean = { t.cancelled }
            // "Áp dụng cho tất cả": lần chọn đó dùng cho mọi mục trùng còn lại của lần dán này.
            var applyAll: Conflict? = null
            val onConflict: (File) -> Conflict = { existing ->
                if (t.cancelled) Conflict.Skip else applyAll ?: runBlocking {
                    val ask = ConflictAsk(existing, CompletableDeferred())
                    conflictAsk = ask
                    val reply = ask.reply.await()
                    conflictAsk = null
                    if (reply.choice == null) t.cancelled = true
                    if (reply.all) applyAll = reply.choice
                    reply.choice ?: Conflict.Skip
                }
            }
            val result = withContext(Dispatchers.IO) {
                when (kind) {
                    TaskKind.Delete -> FileOps.delete(sources, onItem, cancelled)
                    TaskKind.Copy -> FileOps.copy(sources, dest, onItem, cancelled, onConflict)
                    TaskKind.Move -> FileOps.move(sources, dest, onItem, cancelled, onConflict)
                }
            }
            task = null
            selected = emptySet()
            tick++
            if (result.errors.isNotEmpty()) {
                // Lỗi hiện đủ trong hộp thoại (tên mục + lý do + nội dung lỗi của lệnh) thay cho Toast bị cắt.
                errorReport = result.errors.joinToString("\n\n") { e ->
                    val reason = context.getString(
                        when (e.reason) {
                            Reason.Shell, Reason.Failed -> R.string.files_err_failed
                            Reason.NoSource -> R.string.files_reason_no_source
                            Reason.Unreadable -> R.string.files_reason_unreadable
                            Reason.DestReadOnly -> R.string.files_reason_dest_readonly
                            Reason.IntoItself -> R.string.files_reason_into_itself
                        },
                    )
                    "• " + e.name + ": " + reason + (e.detail?.let { "\n" + it } ?: "")
                }
                errorCount = result.errors.size
            } else if (result.cancelled) {
                Toast.makeText(context, context.getString(R.string.files_op_cancelled), Toast.LENGTH_LONG).show()
            }
        }
    }

    val anyDialog = errorReport != null || menuState.open || fabState.open || nameDialog != null || pendingDelete != null || infoItems != null || task != null || conflictAsk != null || editAttr != null
    BackHandler(enabled = !anyDialog) {
        val parent = dir.parentFile
        when {
            selecting -> selected = emptySet()
            // Giống chọn tệp/thư mục: Back luôn lùi lên thư mục cha; tới thư mục mở đầu hoặc "/" thì đóng.
            parent == null || dir == startDir -> onClose()
            else -> go(parent)
        }
    }

    // Menu ba chấm: sắp xếp (chọn lại mục đang dùng thì đảo chiều) và hiện tệp ẩn.
    val arrow = if (ascending) "↑" else "↓"
    val menuRows = listOf(
        FileSort.Name to R.string.files_sort_name,
        FileSort.Date to R.string.files_sort_date,
        FileSort.Size to R.string.files_sort_size,
    ).map { (key, label) ->
        MenuRow(
            text = stringResource(label) + if (sort == key) " $arrow" else "",
            selected = sort == key,
            onClick = {
                if (sort == key) ascending = !ascending else {
                    sort = key
                    ascending = true
                }
                prefs.edit().putString(KEY_SORT, sort.key).putBoolean(KEY_ASC, ascending).apply()
            },
        )
    } + MenuRow(
        text = stringResource(R.string.files_show_hidden),
        selected = showHidden,
        dividerBefore = true,
        onClick = {
            showHidden = !showHidden
            prefs.edit().putBoolean(KEY_HIDDEN, showHidden).apply()
        },
    )
    // Nút nổi: tạo thư mục / tạo tệp.
    val fabRows = listOf(
        MenuRow(stringResource(R.string.files_new_folder)) { nameDialog = NameDialog(NameKind.Folder, "", null) },
        MenuRow(stringResource(R.string.files_new_file)) { nameDialog = NameDialog(NameKind.File, "", null) },
    )
    val fullBackdrop = rememberBarBackdrop(blurEnabled)
    val listBackdrop = rememberBarBackdrop(blurEnabled)
    val blurRequests = remember { BlurRequests() }
    CompositionLocalProvider(
        LocalBlurRequests provides (if (fullBackdrop != null) blurRequests else null),
        LocalGlassEnabled provides (glassEnabled && isBlurSupported()),
        LocalGlassBackdrop provides fullBackdrop,
    ) {
        // Scaffold gốc: BlurDialog vẽ ở lớp popup của nó, nằm trên cả thanh trên và thanh nút ở đáy.
        Scaffold { _ ->
            Box(Modifier.fillMaxSize()) {
                Box(Modifier.fillMaxSize().then(if (fullBackdrop != null) Modifier.layerBackdrop(fullBackdrop) else Modifier)) {
                    val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
                    val bottomGap = autoBottomGap(rememberSystemBottomInset())
                    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                    val bottomVisible = selecting || clip != null
                    // Vùng thanh nút ở đáy (nút + lề + thanh điều hướng, thêm dòng ghi chú khi đang chờ dán): dải mờ phủ đúng vùng này, danh sách chừa đệm cuối bằng nó.
                    val bandHeight = (if (selecting) SelectionCardHeight else ControlHeight) + ScreenMargin + bottomGap + navBottom + if (clip != null && !selecting) 24.dp else 0.dp
                    val listBottom = if (bottomVisible) bandHeight else navBottom + ScreenMargin
                    val density = LocalDensity.current
                    val scrolled by remember(listState) {
                        derivedStateOf {
                            listState.firstVisibleItemIndex > 0 ||
                                listState.firstVisibleItemScrollOffset > with(density) { GlassBarBandOverhang.toPx() }
                        }
                    }

                    Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.surface)) {
                        Box(Modifier.fillMaxSize().then(if (listBackdrop != null) Modifier.layerBackdrop(listBackdrop) else Modifier)) {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize().listScrollbar(listState, listBottom),
                                state = listState,
                                contentPadding = PaddingValues(
                                    top = topInset + TopAppBarDefaults.CollapsedHeight,
                                    bottom = listBottom,
                                ),
                            ) {
                                item(key = "crumbs") {
                                    Box(Modifier.padding(horizontal = ScreenMargin)) {
                                        Breadcrumbs(dir, haptic = { haptic.performHapticFeedback(HapticFeedbackType.SegmentTick) }, onGo = go)
                                    }
                                }
                                val parent = dir.parentFile
                                if (parent != null) {
                                    item(key = "up") {
                                      Column {
                                        BasicComponent(
                                            insideMargin = RowMargin,
                                            modifier = Modifier.fillMaxWidth(),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                go(parent)
                                            },
                                            title = "..",
                                            startAction = { FileIcon(AppIcons.BarFolder) },
                                        )
                                        HorizontalDivider(Modifier.padding(horizontal = ScreenMargin))
                                      }
                                    }
                                }
                                when {
                                    loading -> item(key = "note") { Note(stringResource(R.string.path_loading)) }
                                    // "/" không đọc được hoặc rỗng (thường do chưa có root): hiện lối vào cố định sdcard và thư mục dữ liệu của app.
                                    dir.absolutePath == "/" && (failed || entries.isEmpty()) -> {
                                        item(key = "quick_title") {
                                            Text(
                                                text = stringResource(R.string.path_quick_open),
                                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                                style = MiuixTheme.textStyles.body2,
                                                modifier = Modifier.padding(horizontal = ScreenMargin, vertical = 8.dp),
                                            )
                                        }
                                        items(listOf("/sdcard", context.applicationInfo.dataDir).distinct(), key = { "quick:$it" }) { shortcut ->
                                            Column {
                                                BasicComponent(
                                                    insideMargin = RowMargin,
                                                    modifier = Modifier.fillMaxWidth(),
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                        go(File(shortcut))
                                                    },
                                                    title = shortcut,
                                                    startAction = { FileIcon(AppIcons.BarFolder) },
                                                )
                                                HorizontalDivider(Modifier.padding(horizontal = ScreenMargin))
                                            }
                                        }
                                    }
                                    failed -> item(key = "note") {
                                        Note(stringResource(R.string.path_read_failed) + (shellError?.let { "\n[" + ExecutorManager.current.rootMode + "] " + it } ?: ""))
                                    }
                                    entries.isEmpty() -> item(key = "note") { Note(stringResource(R.string.path_empty)) }
                                    else -> items(entries, key = { it.path }) { entry ->
                                        val checked = entry.path in selected
                                        // Hiệu ứng nhấn của Miuix chạy theo nguồn tương tác này; detectTapGestures không tự phát Press nên phát tay trong onPress.
                                        val pressSource = remember { MutableInteractionSource() }
                                        // Đọc selecting qua state cập nhật: không đưa vào khóa pointerInput, tránh khởi động lại khối cử chỉ giữa lúc đang nhấn giữ (làm hiệu ứng nhấn kẹt).
                                        val selectingNow by rememberUpdatedState(selecting)
                                        BasicComponent(
                                            insideMargin = RowMargin,
                                            interactionSource = pressSource,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .pointerInput(entry.path) {
                                                    detectTapGestures(
                                                        onPress = { offset ->
                                                            val press = PressInteraction.Press(offset)
                                                            pressSource.emit(press)
                                                            val released = tryAwaitRelease()
                                                            pressSource.emit(if (released) PressInteraction.Release(press) else PressInteraction.Cancel(press))
                                                        },
                                                        onLongPress = {
                                                            if (!selectingNow) toggle(entry.path)
                                                        },
                                                        onTap = {
                                                            when {
                                                                selectingNow -> toggle(entry.path)
                                                                entry.isDir -> {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                                    go(entry.file)
                                                                }
                                                                else -> {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                                                                    fileMenu = entry
                                                                }
                                                            }
                                                        },
                                                    )
                                                },
                                            title = entry.name,
                                            // Dòng đã chọn (một hoặc nhiều): chỉ đổi chữ tiêu đề sang màu chủ đạo (giống trình chọn tệp), không tô khung.
                                            titleColor = if (checked) {
                                                BasicComponentDefaults.titleColor(color = MiuixTheme.colorScheme.primary)
                                            } else {
                                                BasicComponentDefaults.titleColor()
                                            },
                                            summary = if (entry.isDir) {
                                                dateFormat.format(Date(entry.modified))
                                            } else {
                                                "${Formatter.formatShortFileSize(context, entry.size)} • ${dateFormat.format(Date(entry.modified))}"
                                            },
                                            startAction = { FileIcon(if (entry.isDir) AppIcons.BarFolder else AppIcons.BarFile) },
                                            endActions = {
                                                // Liên kết mềm: ký tự -> ở góc phải dòng.
                                                if (entry.isLink) {
                                                    Text(text = "->", color = MiuixTheme.colorScheme.onSurfaceVariantActions, style = MiuixTheme.textStyles.body2)
                                                }
                                                if (selecting) {
                                                    Checkbox(
                                                        state = if (checked) ToggleableState.On else ToggleableState.Off,
                                                        colors = appCheckboxColors(),
                                                        onClick = { toggle(entry.path) },
                                                    )
                                                }
                                            },
                                        )
                                    }
                                }
                            }
                        }

                        AppTopBar(
                            title = if (selecting) stringResource(R.string.path_selected, selected.size) else stringResource(R.string.files_title),
                            onBack = if (selecting) ({ selected = emptySet() }) else onClose,
                            closeStyle = selecting,
                            backdrop = listBackdrop,
                            scrolled = scrolled,
                            actions = {
                                if (selecting) {
                                    TopBarIcon(icon = AppIcons.BarCheck, description = stringResource(R.string.select_all), onClick = toggleAll)
                                } else {
                                    FileMenuButton(menuRows, menuState, stringResource(R.string.files_options))
                                }
                            },
                        )

                        // Menu kính của nút ba chấm và của nút nổi: cùng Box với hai nút, ngoài vùng ghi listBackdrop.
                        FileGlassMenuHost(menuRows, menuState, listBackdrop, AppIcons.FabMenu, 22.dp)
                        if (!selecting && clip == null) {
                            FileFab(
                                rows = fabRows,
                                state = fabState,
                                backdrop = listBackdrop,
                                description = stringResource(R.string.files_new),
                                modifier = Modifier.align(Alignment.BottomEnd).padding(end = FabSideMargin, bottom = navBottom + bottomGap + FabBottomGap),
                            )
                            FileGlassMenuHost(fabRows, fabState, listBackdrop, AppIcons.FabAdd, 24.dp)
                        }

                        if (bottomVisible) {
                            BottomFadeBand(height = bandHeight + ScreenMargin, modifier = Modifier.align(Alignment.BottomCenter), color = MiuixTheme.colorScheme.surface)
                            Column(Modifier.align(Alignment.BottomCenter).navigationBarsPadding()) {
                                val pending = clip
                                if (pending != null && !selecting) {
                                    Text(
                                        text = stringResource(
                                            if (pending.move) R.string.files_pending_move else R.string.files_pending_copy,
                                            pending.files.size,
                                        ),
                                        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                        style = MiuixTheme.textStyles.body2,
                                        modifier = Modifier.padding(horizontal = ScreenMargin).height(24.dp),
                                    )
                                }
                                if (selecting) {
                                    SelectionCard(
                                        // Dùng listBackdrop (chỉ ghi danh sách), KHÔNG dùng fullBackdrop: thẻ nằm trong lớp fullBackdrop nên tự làm mờ chính nó sẽ crash.
                                        backdrop = listBackdrop,
                                        onCopy = {
                                            clip = FileClip(selectedItems.map { it.file }, move = false)
                                            selected = emptySet()
                                        },
                                        onMove = {
                                            clip = FileClip(selectedItems.map { it.file }, move = true)
                                            selected = emptySet()
                                        },
                                        onDelete = { pendingDelete = selectedItems },
                                        onMore = { moreOpen = true },
                                        modifier = Modifier.padding(start = ScreenMargin, end = ScreenMargin, top = ScreenMargin / 2, bottom = bottomGap).align(Alignment.CenterHorizontally),
                                    )
                                } else if (clip != null) {
                                    Row(
                                        Modifier.padding(start = ScreenMargin, end = ScreenMargin, top = ScreenMargin, bottom = bottomGap),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        DialogButton(
                                            text = stringResource(R.string.action_cancel),
                                            onClick = { clip = null },
                                            modifier = Modifier.weight(1f).height(ControlHeight),
                                        )
                                        DialogButton(
                                            text = stringResource(R.string.files_paste_here),
                                            onClick = {
                                                val pending = clip
                                                if (pending != null) {
                                                    clip = null
                                                    startTask(if (pending.move) TaskKind.Move else TaskKind.Copy, pending.files, dir)
                                                }
                                            },
                                            modifier = Modifier.weight(1f).height(ControlHeight),
                                            primary = true,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (fullBackdrop != null) DialogBlurScrim(blurRequests, fullBackdrop)
            }

        // Các hộp thoại nằm TRONG Scaffold gốc: BlurDialog vẽ ở lớp popup của Scaffold, đặt ngoài thì chỉ thấy nền mờ mà không thấy hộp thoại.
        // Tạo thư mục / tạo tệp / đổi tên.
        BlurDialog(
            show = nameDialog != null,
            onDismissRequest = { nameDialog = null },
            title = lastNameDialog?.let {
                stringResource(
                    when (it.kind) {
                        NameKind.Folder -> R.string.files_new_folder
                        NameKind.File -> R.string.files_new_file
                        NameKind.Rename -> R.string.files_rename
                    },
                )
            },
            centered = true,
            fullScreen = true,
        ) {
            lastNameDialog?.let { d ->
                NameInput(
                    dialog = d,
                    onCancel = { nameDialog = null },
                    onConfirm = { name ->
                        val error = when (d.kind) {
                            NameKind.Folder -> FileOps.createFolder(dir, name)
                            NameKind.File -> FileOps.createFile(dir, name)
                            NameKind.Rename -> if (d.target != null) FileOps.rename(d.target, name) else FileOps.NameFail(FileOps.NameError.Failed)
                        }
                        if (error == null) {
                            nameDialog = null
                            selected = emptySet()
                            tick++
                        }
                        error
                    },
                )
            }
        }

        // Lỗi thao tác tệp: liệt kê từng mục kèm lý do và nội dung lỗi của lệnh.
        BlurDialog(
            show = errorReport != null,
            onDismissRequest = { errorReport = null },
            title = stringResource(R.string.files_errors_title, errorCount),
            centered = true,
            fullScreen = true,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = lastErrorReport,
                    color = Color(0xFFE5484D),
                    style = MiuixTheme.textStyles.body2,
                    modifier = Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.5f).dp).verticalScroll(rememberScrollState()),
                )
                DialogButton(text = stringResource(R.string.action_close), onClick = { errorReport = null }, modifier = Modifier.fillMaxWidth(), primary = true)
            }
        }

        // Xác nhận xóa.
        BlurDialog(
            show = pendingDelete != null,
            onDismissRequest = { pendingDelete = null },
            title = stringResource(R.string.action_confirm),
            summary = if (lastDelete.size == 1) {
                stringResource(R.string.files_confirm_delete_one, lastDelete.first().name)
            } else {
                stringResource(R.string.files_confirm_delete_many, lastDelete.size)
            },
            centered = true,
            fullScreen = true,
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogButton(text = stringResource(R.string.action_cancel), onClick = { pendingDelete = null }, modifier = Modifier.weight(1f))
                DialogButton(
                    text = stringResource(R.string.action_delete),
                    onClick = {
                        val toDelete = pendingDelete
                        pendingDelete = null
                        if (toDelete != null) startTask(TaskKind.Delete, toDelete.map { it.file }, dir)
                    },
                    modifier = Modifier.weight(1f),
                    primary = true,
                )
            }
        }

        // Thông tin: một mục thì đầy đủ (đường dẫn, loại, dung lượng, ngày sửa, quyền, chủ sở hữu, SELinux); nhiều mục thì tổng hợp.
        // Bấm Sửa hoặc Checksum thì cùng hộp thoại này đổi sang form sửa (chmod / chown / chcon qua trình thực thi của app) hoặc màn hình mã băm; Hủy / Đóng / Back quay lại Thông tin.
        // Không dùng hai BlurDialog cùng lúc: chúng chung một chỗ ở Scaffold gốc nên nội dung bị trộn.
        val editing = editAttr
        val summing = checksumItem
        val copyText: (String) -> Unit = { text ->
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("text", text))
            Toast.makeText(context, R.string.files_copied, Toast.LENGTH_SHORT).show()
        }
        BlurDialog(
            show = infoItems != null,
            onDismissRequest = {
                when {
                    editAttr != null -> editAttr = null
                    checksumItem != null -> checksumItem = null
                    else -> infoItems = null
                }
            },
            title = if (editing != null) {
                stringResource(
                    when (editing.kind) {
                        AttrKind.Perms -> R.string.files_edit_perms
                        AttrKind.Owner -> R.string.files_edit_owner
                        AttrKind.Selinux -> R.string.files_edit_selinux
                    },
                )
            } else if (summing != null) {
                stringResource(R.string.files_info_checksum)
            } else if (lastInfo.size == 1) {
                lastInfo.first().name
            } else {
                stringResource(R.string.files_info_many, lastInfo.size)
            },
            summary = editing?.item?.name ?: summing?.name,
            centered = true,
            fullScreen = true,
        ) {
            when {
                editing != null -> AttrEditContent(
                    edit = editing,
                    onCancel = { editAttr = null },
                    onDone = {
                        editAttr = null
                        attrReload++
                    },
                )
                summing != null -> ChecksumContent(item = summing, onCopy = copyText, onBack = { checksumItem = null })
                else -> InfoContent(
                    items = lastInfo,
                    parentDir = dir,
                    stat = infoStat,
                    detail = infoDetail,
                    selinux = infoSelinux,
                    dateFormat = dateFormat,
                    onCopy = copyText,
                    onEdit = { kind -> lastInfo.singleOrNull()?.let { editAttr = AttrEdit(kind, it, infoDetail, infoSelinux) } },
                    onChecksum = { lastInfo.singleOrNull()?.let { checksumItem = it } },
                    onClose = { infoItems = null },
                )
            }
        }

        // Chạm một tệp: danh sách hành động. Thêm tính năng mới = thêm một FileAction vào danh sách bên dưới.
        val fileActions = lastFileMenu?.let { item ->
            fileActionsFor(
                item = item,
                onInfo = { infoItems = listOf(item) },
                onRename = {
                    // Đợi animation đóng của hộp thoại menu xong rồi mới mở hộp thoại tên, tránh bàn phím bị tắt theo lúc menu bị gỡ.
                    scope.launch {
                        delay(RENAME_OPEN_DELAY_MILLIS)
                        nameDialog = NameDialog(NameKind.Rename, item.name, item.file)
                    }
                },
                onSelectMulti = { toggle(item.path) },
            )
        }.orEmpty()
        BlurDialog(
            show = fileMenu != null,
            onDismissRequest = { fileMenu = null },
            title = lastFileMenu?.name,
            centered = true,
            fullScreen = true,
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.5f).dp).verticalScroll(rememberScrollState())) {
                fileActions.forEach { action ->
                    MoreRow(action.icon, action.label, true) {
                        fileMenu = null
                        action.onClick()
                    }
                }
            }
        }

        // Mục "Khác" của thẻ hành động: chọn đúng một mục thì đủ hành động như khi chạm tệp (thư mục chỉ có Thông tin / Đổi tên); chọn nhiều thì Đổi tên (mờ) và Thông tin.
        val moreSingle = selectedItems.singleOrNull()
        val moreActions = moreSingle?.let { item ->
            fileActionsFor(
                item = item,
                onInfo = { infoItems = listOf(item) },
                onRename = {
                    // Đợi animation đóng của hộp thoại menu xong rồi mới mở hộp thoại tên, tránh bàn phím bị tắt theo lúc menu bị gỡ.
                    scope.launch {
                        delay(RENAME_OPEN_DELAY_MILLIS)
                        nameDialog = NameDialog(NameKind.Rename, item.name, item.file)
                    }
                },
                onSelectMulti = null,
            )
        }.orEmpty()
        BlurDialog(
            show = moreOpen,
            onDismissRequest = { moreOpen = false },
            title = stringResource(R.string.files_more),
            centered = true,
            fullScreen = true,
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.5f).dp).verticalScroll(rememberScrollState())) {
                if (moreSingle != null) {
                    moreActions.forEach { action ->
                        MoreRow(action.icon, action.label, true) {
                            moreOpen = false
                            action.onClick()
                        }
                    }
                } else {
                    MoreRow(AppIcons.BarEdit, stringResource(R.string.files_rename), false) {}
                    MoreRow(AppIcons.BarInfo, stringResource(R.string.files_info), true) {
                        moreOpen = false
                        infoItems = selectedItems
                    }
                }
            }
        }

        // Tiến trình xóa / sao chép / di chuyển; khi dán gặp mục trùng tên thì cùng hộp thoại này đổi sang câu hỏi Ghi đè / Ghi đè và đổi bản cũ thành .bak / Bỏ qua / Hủy
        // (hai BlurDialog không hiện chồng được: chúng dùng chung một chỗ ở Scaffold gốc nên nội dung bị trộn). Không đóng được bằng Back hay chạm ra ngoài.
        val asking = conflictAsk
        BlurDialog(
            show = task != null,
            onDismissRequest = null,
            title = if (asking != null) {
                stringResource(R.string.files_conflict_title)
            } else {
                lastTask?.let { stringResource(it.kind.titleRes) }
            },
            summary = if (asking != null) {
                stringResource(if (asking.existing.isDirectory) R.string.files_conflict_dir else R.string.files_conflict_file, asking.existing.name)
            } else {
                lastTask?.let { "${(it.index + 1).coerceAtMost(it.total)}/${it.total} • ${it.name}" }
            },
            centered = true,
            fullScreen = true,
        ) {
            if (asking != null) {
                ConflictContent(asking)
            } else {
                val current = lastTask
                Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    LinearProgressIndicator(
                        progress = if (current == null || current.total == 0) 0f else (current.index.toFloat() / current.total).coerceIn(0f, 1f),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DialogButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = { current?.cancelled = true },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        }
    }
}

private const val RENAME_OPEN_DELAY_MILLIS = 300L

/** Ô nhập tên trong hộp thoại tạo mới / đổi tên. [onConfirm] trả lỗi (hiện dưới ô nhập) hoặc null khi xong. */
@Composable
private fun NameInput(dialog: NameDialog, onCancel: () -> Unit, onConfirm: (String) -> FileOps.NameFail?) {
    var text by remember(dialog) { mutableStateOf(dialog.initial) }
    var error by remember(dialog) { mutableStateOf<FileOps.NameFail?>(null) }
    val focus = remember(dialog) { FocusRequester() }
    LaunchedEffect(dialog) {
        withFrameNanos { }
        runCatching { focus.requestFocus() }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        AppTextField(
            value = text,
            onValueChange = {
                text = it
                error = null
            },
            modifier = Modifier.fillMaxWidth().focusRequester(focus),
            label = stringResource(R.string.files_name_hint),
            singleLine = true,
            insideMargin = DpSize(16.dp, 13.dp),
        )
        error?.let {
            val message = stringResource(
                when (it.kind) {
                    FileOps.NameError.Empty -> R.string.files_err_empty
                    FileOps.NameError.Invalid -> R.string.files_err_invalid
                    FileOps.NameError.TooLong -> R.string.files_err_too_long
                    FileOps.NameError.Exists -> R.string.files_err_exists
                    FileOps.NameError.Failed -> R.string.files_err_failed
                },
            )
            Text(
                text = if (it.detail.isNullOrBlank()) message else message + "\n" + it.detail,
                color = Color(0xFFE5484D),
                style = MiuixTheme.textStyles.body2,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DialogButton(text = stringResource(R.string.action_cancel), onClick = onCancel, modifier = Modifier.weight(1f))
            DialogButton(
                text = stringResource(R.string.action_confirm),
                onClick = { error = onConfirm(text.trim()) },
                modifier = Modifier.weight(1f),
                primary = true,
            )
        }
    }
}

/** Đường dẫn thư mục đang mở dạng breadcrumb: bấm một đoạn để về thư mục đó. Một dòng, cuộn ngang, tự cuộn tới cuối. */
@Composable
private fun Breadcrumbs(dir: File, haptic: () -> Unit, onGo: (File) -> Unit) {
    val scroll = rememberScrollState()
    LaunchedEffect(dir) {
        withFrameNanos { }
        scroll.scrollTo(scroll.maxValue)
    }
    val parts = remember(dir) { dir.absolutePath.split('/').filter { it.isNotEmpty() } }
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        val crumb: @Composable (String, String, Boolean) -> Unit = { label, path, last ->
            Text(
                text = label,
                fontSize = 13.sp,
                maxLines = 1,
                color = if (last) MiuixTheme.colorScheme.onSurfaceVariantSummary else MiuixTheme.colorScheme.primary,
                modifier = Modifier
                    .clickable(enabled = !last, interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        haptic()
                        onGo(File(path))
                    }
                    .padding(vertical = 4.dp),
            )
        }
        crumb("root", "/", parts.isEmpty())
        var acc = ""
        parts.forEachIndexed { index, name ->
            Text("/", fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, modifier = Modifier.padding(horizontal = 4.dp))
            acc += "/$name"
            crumb(name, acc, index == parts.lastIndex)
        }
    }
}

@Composable
private fun FileIcon(icon: String) {
    AsyncImage(
        model = Util.iconModel(icon),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurfaceVariantActions),
    )
}

@Composable
private fun Note(text: String) {
    Box(Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
        Text(text, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MiuixTheme.textStyles.body2)
    }
}


/**
 * Thẻ hành động nổi ở đáy khi đang chọn mục: một hàng bốn nút Sao chép / Di chuyển / Xóa / Khác (icon trên, nhãn dưới); số mục đã chọn và bỏ chọn nằm ở thanh trên.
 * Có [backdrop]: nền kính mờ; không có thì nền đặc surfaceContainer. Rộng tối đa 480dp (màn ngang không kéo giãn bốn nút).
 * Nhãn một dòng, tự co về tối thiểu 10sp khi cỡ chữ hệ thống lớn thay vì bị cắt.
 */
@Composable
private fun SelectionCard(
    backdrop: LayerBackdrop?,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onDelete: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(24.dp)
    val base = MiuixTheme.colorScheme.surfaceContainer
    Column(
        modifier
            .widthIn(max = 560.dp)
            .fillMaxWidth()
            .height(SelectionCardHeight)
            .cardBlur(backdrop, shape, base)
            .then(if (backdrop == null) Modifier.background(base, shape) else Modifier)
            .clip(shape),
    ) {
        Row(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 6.dp)) {
            SelectionAction(AppIcons.BarCopy, stringResource(R.string.files_copy), true, false, onCopy, Modifier.weight(1f))
            SelectionAction(AppIcons.BarMove, stringResource(R.string.files_move), true, false, onMove, Modifier.weight(1f))
            SelectionAction(AppIcons.BarDelete, stringResource(R.string.action_delete), true, true, onDelete, Modifier.weight(1f))
            SelectionAction(AppIcons.BarMore, stringResource(R.string.files_more), true, false, onMore, Modifier.weight(1f))
        }
    }
}

/** Một hành động trong hộp thoại chạm tệp / hộp thoại "Khác". */
private class FileAction(val icon: String, val label: String, val onClick: () -> Unit)

/**
 * Danh sách hành động cho một mục, dùng chung cho hộp thoại chạm tệp và hộp thoại "Khác" (chọn đúng một mục). Thêm tính năng mới = thêm một FileAction ở đây.
 * Mở nhanh / Chỉnh sửa chỉ có với tệp; Chia sẻ tệp thì gửi tệp, thư mục thì gửi đường dẫn dạng văn bản; [onSelectMulti] null thì bỏ dòng "Chọn nhiều" (mục đã được chọn sẵn).
 */
@Composable
private fun fileActionsFor(item: FileItem, onInfo: () -> Unit, onRename: () -> Unit, onSelectMulti: (() -> Unit)?): List<FileAction> {
    val context = LocalContext.current
    val openTitle = stringResource(R.string.files_open_quick)
    val installTitle = stringResource(R.string.update_install)
    val editTitle = stringResource(R.string.files_edit)
    val shareTitle = stringResource(R.string.files_share)
    val infoTitle = stringResource(R.string.files_info)
    val renameTitle = stringResource(R.string.files_rename)
    val multiTitle = stringResource(R.string.files_select_multi)
    val noApp = stringResource(R.string.files_no_app)
    val tryStart = { ok: Boolean -> if (!ok) Toast.makeText(context, noApp, Toast.LENGTH_SHORT).show() }
    return buildList {
        if (!item.isDir && item.file.extension.equals("apk", ignoreCase = true)) {
            add(FileAction(AppIcons.BarExternal, installTitle) { tryStart(FileIntents.install(context, item.file)) })
        }
        if (!item.isDir) {
            add(FileAction(AppIcons.BarExternal, openTitle) { tryStart(FileIntents.open(context, item.file, openTitle)) })
            add(FileAction(AppIcons.BarEdit, editTitle) { tryStart(FileIntents.edit(context, item.file, editTitle)) })
        }
        add(FileAction(AppIcons.BarInfo, infoTitle, onInfo))
        add(FileAction(AppIcons.BarShare, shareTitle) {
            tryStart(if (item.isDir) FileIntents.sharePath(context, item.file, shareTitle) else FileIntents.share(context, item.file, shareTitle))
        })
        add(FileAction(AppIcons.BarEdit, renameTitle, onRename))
        if (onSelectMulti != null) add(FileAction(AppIcons.BarCheck, multiTitle, onSelectMulti))
    }
}

/** Một dòng trong hộp thoại "Khác": icon + nhãn, hiệu ứng nhấn đầy chiều ngang; mờ và không bấm được khi [enabled] = false. */
@Composable
private fun MoreRow(icon: String, label: String, enabled: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .alpha(if (enabled) 1f else 0.38f)
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = Util.iconModel(icon),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
        )
        Spacer(Modifier.width(16.dp))
        Text(text = label, color = MiuixTheme.colorScheme.onSurface, style = MiuixTheme.textStyles.body1)
    }
}

@Composable
private fun SelectionAction(icon: String, label: String, enabled: Boolean, danger: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = if (danger) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.onSurface
    Column(
        modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(16.dp))
            .alpha(if (enabled) 1f else 0.38f)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        AsyncImage(
            model = Util.iconModel(icon),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
            colorFilter = ColorFilter.tint(color),
        )
        Spacer(Modifier.height(4.dp))
        // Nhãn một dòng; thu nhỏ dần tới 10sp nếu quá rộng thay vì bị cắt.
        var size by remember(label) { mutableStateOf(12f) }
        Text(
            text = label,
            fontSize = size.sp,
            color = color,
            maxLines = 1,
            softWrap = false,
            onTextLayout = { if (it.hasVisualOverflow && size > 10f) size -= 0.5f },
        )
    }
}


/** Câu hỏi khi dán gặp mục trùng tên: một hàng radio (Ghi đè / Đổi tên thêm 1 / Bỏ qua), ô ".bak" (đổi bản bị đè thành .bak, chỉ với Ghi đè), ô "Áp dụng cho tất cả", rồi Hủy | Xác nhận. */
@Composable
private fun ConflictContent(ask: ConflictAsk) {
    var choice by remember(ask) { mutableStateOf(Conflict.Overwrite) }
    var backup by remember(ask) { mutableStateOf(false) }
    var applyAll by remember(ask) { mutableStateOf(false) }
    val options = listOf(
        Conflict.Overwrite to R.string.files_conflict_overwrite,
        Conflict.Rename to R.string.files_conflict_rename,
        Conflict.Skip to R.string.files_conflict_skip,
    )
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { (value, label) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { choice = value }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                RadioButton(selected = choice == value, onClick = { choice = value })
                Text(stringResource(label), color = MiuixTheme.colorScheme.onSurface)
            }
        }
        // Chỉ có nghĩa khi chọn Ghi đè: mờ đi và không bấm được với lựa chọn khác.
        val backupEnabled = choice == Conflict.Overwrite
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .alpha(if (backupEnabled) 1f else 0.38f)
                .clickable(enabled = backupEnabled) { backup = !backup }
                .heightIn(min = 48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(
                state = if (backup && backupEnabled) ToggleableState.On else ToggleableState.Off,
                colors = appCheckboxColors(),
                onClick = { backup = !backup },
                enabled = backupEnabled,
            )
            Text(stringResource(R.string.files_conflict_backup), color = MiuixTheme.colorScheme.onSurface)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .clickable { applyAll = !applyAll }
                .heightIn(min = 48.dp)
                .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Checkbox(
                state = if (applyAll) ToggleableState.On else ToggleableState.Off,
                colors = appCheckboxColors(),
                onClick = { applyAll = !applyAll },
            )
            Text(stringResource(R.string.files_conflict_all), color = MiuixTheme.colorScheme.onSurface)
        }
        Spacer(Modifier.height(4.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DialogButton(
                text = stringResource(R.string.action_cancel),
                onClick = { ask.reply.complete(ConflictReply(null, false)) },
                modifier = Modifier.weight(1f),
            )
            DialogButton(
                text = stringResource(R.string.action_confirm),
                onClick = {
                    val result = if (choice == Conflict.Overwrite && backup) Conflict.OverwriteBackup else choice
                    ask.reply.complete(ConflictReply(result, applyAll))
                },
                modifier = Modifier.weight(1f),
                primary = true,
            )
        }
    }
}

/** Màn hình mã băm của một tệp: tự tính MD5, SHA-1, SHA-256 khi mở; nhấn giữ một mã để sao chép; Hủy / Đóng quay lại Thông tin (đang tính thì dừng). */
@Composable
private fun ChecksumContent(item: FileItem, onCopy: (String) -> Unit, onBack: () -> Unit) {
    var sums by remember(item.path) { mutableStateOf<FileChecksums?>(null) }
    var failed by remember(item.path) { mutableStateOf(false) }
    var running by remember(item.path) { mutableStateOf(true) }
    LaunchedEffect(item.path) {
        running = true
        val result = withContext(Dispatchers.IO) { FileOps.checksum(item.file) { !isActive } }
        sums = result
        failed = result == null
        running = false
    }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (running) InfoRow(stringResource(R.string.files_info_checksum), stringResource(R.string.files_info_calculating))
            if (failed) InfoRow(stringResource(R.string.files_info_checksum), stringResource(R.string.files_info_checksum_failed))
            sums?.let {
                InfoRow("MD5", it.md5, onLongClick = { onCopy(it.md5) })
                InfoRow("SHA-1", it.sha1, onLongClick = { onCopy(it.sha1) })
                InfoRow("SHA-256", it.sha256, onLongClick = { onCopy(it.sha256) })
            }
        }
        DialogButton(
            text = stringResource(if (running) R.string.action_cancel else R.string.action_close),
            onClick = onBack,
            modifier = Modifier.fillMaxWidth(),
            primary = !running,
        )
    }
}

/** Mục thuộc tính có thể sửa trong hộp thoại Thông tin. */
private enum class AttrKind { Perms, Owner, Selinux }

/** Yêu cầu sửa một thuộc tính của [item]; [detail] và [selinux] là giá trị hiện tại (điền sẵn vào ô nhập). */
private class AttrEdit(val kind: AttrKind, val item: FileItem, val detail: FileDetail?, val selinux: String?)

/** Nội dung hộp thoại Thông tin. Một mục: chi tiết; nhiều mục: số mục, vị trí và tổng dung lượng. [stat] / [detail] null nghĩa là đang tính. */
@Composable
private fun InfoContent(
    items: List<FileItem>,
    parentDir: File,
    stat: FileStat?,
    detail: FileDetail?,
    selinux: String?,
    dateFormat: DateFormat,
    onCopy: (String) -> Unit,
    onEdit: (AttrKind) -> Unit,
    onChecksum: () -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val maxHeight = (LocalConfiguration.current.screenHeightDp * 0.5f).dp
    val single = items.singleOrNull()
    val calculating = stringResource(R.string.files_info_calculating)
    // Checksum chỉ cho một tệp.
    val canSum = single != null && !single.isDir
    val copyAllPaths = { onCopy(items.joinToString("\n") { it.path }) }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Column(
            Modifier.fillMaxWidth().heightIn(max = maxHeight).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (single != null) {
                InfoRow(stringResource(R.string.files_info_path), single.path, onLongClick = copyAllPaths)
                val link = detail?.isLink == true
                InfoRow(
                    stringResource(R.string.files_info_type),
                    stringResource(
                        when {
                            link -> R.string.files_type_link
                            single.isDir -> R.string.files_type_folder
                            else -> R.string.files_type_file
                        },
                    ),
                )
                detail?.linkTarget?.let { InfoRow(stringResource(R.string.files_info_target), it) }
            } else {
                InfoRow(stringResource(R.string.files_info_location), parentDir.absolutePath, onLongClick = copyAllPaths)
            }
            InfoRow(
                stringResource(R.string.files_info_size),
                if (stat == null) {
                    calculating
                } else {
                    stringResource(
                        R.string.files_info_size_value,
                        Formatter.formatFileSize(context, stat.bytes),
                        NumberFormat.getIntegerInstance().format(stat.bytes),
                    )
                },
            )
            // Có thư mục: thêm số tệp / thư mục bên trong (bỏ chính các thư mục gốc được chọn khỏi số thư mục).
            if (items.any { it.isDir }) {
                InfoRow(
                    stringResource(R.string.files_info_contents),
                    if (stat == null) {
                        calculating
                    } else {
                        stringResource(R.string.files_info_contents_value, stat.files, (stat.dirs - items.count { it.isDir }).coerceAtLeast(0))
                    },
                )
            }
            if (single != null) {
                InfoRow(stringResource(R.string.files_info_modified), dateFormat.format(Date(single.modified)))
                if (detail?.perms != null) {
                    InfoRow(stringResource(R.string.files_info_perms), "${detail.perms} (${detail.octal})", onEdit = { onEdit(AttrKind.Perms) })
                }
                if (detail != null && detail.uid >= 0) {
                    InfoRow(stringResource(R.string.files_info_owner), "uid ${detail.uid} / gid ${detail.gid}", onEdit = { onEdit(AttrKind.Owner) })
                }
                if (selinux != null) {
                    InfoRow(stringResource(R.string.files_info_selinux), selinux, onEdit = { onEdit(AttrKind.Selinux) })
                }
            }
            if (stat != null && stat.unreadable > 0) {
                Text(
                    text = stringResource(R.string.files_info_unreadable, stat.unreadable),
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    style = MiuixTheme.textStyles.body2,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (canSum) DialogButton(text = stringResource(R.string.files_info_checksum), onClick = onChecksum, modifier = Modifier.weight(1f))
            DialogButton(text = stringResource(R.string.action_close), onClick = onClose, modifier = Modifier.weight(1f), primary = true)
        }
    }
}

/** Một cặp nhãn nhỏ (màu phụ) và giá trị bên dưới trong hộp thoại Thông tin. [onLongClick] (nhấn giữ giá trị) thường là sao chép; [onEdit] hiện nút Sửa ở cuối dòng. */
@Composable
private fun InfoRow(label: String, value: String, onLongClick: (() -> Unit)? = null, onEdit: (() -> Unit)? = null) {
    val haptic = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier
                .weight(1f)
                .then(
                    if (onLongClick != null) {
                        Modifier.pointerInput(onLongClick) {
                            detectTapGestures(onLongPress = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onLongClick()
                            })
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            Text(text = label, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MiuixTheme.textStyles.body2)
            Text(text = value, color = MiuixTheme.colorScheme.onSurface, fontSize = 16.sp)
        }
        if (onEdit != null) {
            Text(
                text = stringResource(R.string.files_info_edit),
                color = MiuixTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(onClick = onEdit)
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

private val OCTAL_MODE = Regex("[0-7]{3,4}")
private val OWNER_NAME = Regex("[A-Za-z0-9_.-]+")

/** Nội dung hộp thoại sửa: quyền (lưới rwx + octal), chủ sở hữu (uid / gid) hoặc ngữ cảnh SELinux; thư mục có thêm ô áp dụng cho cả bên trong. */
@Composable
private fun AttrEditContent(edit: AttrEdit, onCancel: () -> Unit, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember(edit) { mutableStateOf(false) }
    var recursive by remember(edit) { mutableStateOf(false) }
    var octal by remember(edit) { mutableStateOf(edit.detail?.octal ?: "0644") }
    var uid by remember(edit) { mutableStateOf(edit.detail?.uid?.takeIf { it >= 0 }?.toString().orEmpty()) }
    var gid by remember(edit) { mutableStateOf(edit.detail?.gid?.takeIf { it >= 0 }?.toString().orEmpty()) }
    var ctx by remember(edit) { mutableStateOf(edit.selinux.orEmpty()) }
    val mode = octal.takeIf { OCTAL_MODE.matches(it) }?.toInt(8)
    val valid = when (edit.kind) {
        AttrKind.Perms -> mode != null
        AttrKind.Owner -> OWNER_NAME.matches(uid) && OWNER_NAME.matches(gid)
        AttrKind.Selinux -> ctx.isNotBlank() && ctx.none { it.isWhitespace() }
    }
    val fieldMargin = DpSize(16.dp, 13.dp)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (edit.kind) {
            AttrKind.Perms -> {
                val cols = listOf(R.string.files_perm_read to 4, R.string.files_perm_write to 2, R.string.files_perm_exec to 1)
                val rows = listOf(R.string.files_perm_user to 6, R.string.files_perm_group to 3, R.string.files_perm_other to 0)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1.3f))
                    cols.forEach { (label, _) ->
                        Text(
                            stringResource(label),
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                }
                rows.forEach { (rowLabel, shift) ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(rowLabel), modifier = Modifier.weight(1.3f), color = MiuixTheme.colorScheme.onSurface)
                        cols.forEach { (_, bit) ->
                            val mask = bit shl shift
                            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                                Checkbox(
                                    state = if (mode != null && (mode and mask) != 0) ToggleableState.On else ToggleableState.Off,
                                    colors = appCheckboxColors(),
                                    onClick = {
                                        val next = (mode ?: 0) xor mask
                                        octal = String.format(Locale.ROOT, if (octal.length == 4) "%04o" else "%03o", next)
                                    },
                                )
                            }
                        }
                    }
                }
                AppTextField(
                    value = octal,
                    onValueChange = { octal = it.filter { c -> c in '0'..'7' }.take(4) },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.files_edit_octal),
                    singleLine = true,
                    insideMargin = fieldMargin,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
            AttrKind.Owner -> {
                AppTextField(
                    value = uid,
                    onValueChange = { uid = it.trim() },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.files_edit_uid),
                    singleLine = true,
                    insideMargin = fieldMargin,
                )
                AppTextField(
                    value = gid,
                    onValueChange = { gid = it.trim() },
                    modifier = Modifier.fillMaxWidth(),
                    label = stringResource(R.string.files_edit_gid),
                    singleLine = true,
                    insideMargin = fieldMargin,
                )
            }
            AttrKind.Selinux -> AppTextField(
                value = ctx,
                onValueChange = { ctx = it.trim() },
                modifier = Modifier.fillMaxWidth(),
                label = stringResource(R.string.files_edit_context),
                singleLine = true,
                insideMargin = fieldMargin,
            )
        }
        if (edit.item.isDir) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { recursive = !recursive }
                    .heightIn(min = 48.dp)
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Checkbox(
                    state = if (recursive) ToggleableState.On else ToggleableState.Off,
                    colors = appCheckboxColors(),
                    onClick = { recursive = !recursive },
                )
                Text(stringResource(R.string.files_edit_recursive), color = MiuixTheme.colorScheme.onSurface)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DialogButton(text = stringResource(R.string.action_cancel), onClick = onCancel, modifier = Modifier.weight(1f))
            DialogButton(
                text = stringResource(R.string.files_edit_apply),
                onClick = {
                    if (valid && !busy) {
                        busy = true
                        scope.launch {
                            val file = edit.item.file
                            val error = when (edit.kind) {
                                AttrKind.Perms -> FileAttrs.chmod(file, octal, recursive)
                                AttrKind.Owner -> FileAttrs.chown(file, uid, gid, recursive)
                                AttrKind.Selinux -> FileAttrs.chcon(file, ctx, recursive)
                            }
                            busy = false
                            if (error == null) {
                                onDone()
                            } else {
                                Toast.makeText(context, context.getString(R.string.files_edit_failed, error), Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                },
                modifier = Modifier.weight(1f),
                primary = true,
            )
        }
    }
}
