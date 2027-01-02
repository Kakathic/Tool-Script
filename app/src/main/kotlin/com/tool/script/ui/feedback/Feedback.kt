package com.tool.script.ui.feedback

import androidx.annotation.StringRes
import androidx.compose.ui.res.stringResource
import com.tool.script.util.AppIcons
import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.FileProvider
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tool.script.R
import coil3.compose.AsyncImage
import com.tool.script.config.Item
import com.tool.script.config.ShellMode
import com.tool.script.ui.main.BlurDialog
import com.tool.script.ui.theme.DialogButton
import com.tool.script.ui.theme.LocalGlassEnabled
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.glassSurface
import com.tool.script.ui.main.BottomSheet
import com.tool.script.ui.main.FitDialog
import com.tool.script.ui.main.LocalBlurRequests
import com.tool.script.ui.main.autoBottomGap
import com.tool.script.ui.main.cardBlur
import com.tool.script.ui.main.rememberSystemBottomInset
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import com.tool.script.executor.ExecResult
import com.tool.script.util.AnsiTerminal
import com.tool.script.util.CopyResult
import com.tool.script.util.copyToClipboard
import com.tool.script.util.ShellText
import com.tool.script.util.Util
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CardDefaults
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.SnackbarHostState
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.theme.MiuixTheme


enum class LogStatus { Running, Done, Failed, TimedOut, Cancelled }

/** Số log tối đa giữ trong [FeedbackHost.history]. */
private const val MAX_HISTORY = 10

class LogEntry(
    val title: String,
    val command: String,
    initialResult: ExecResult? = null,
    startFull: Boolean = false,
    val desc: String? = null,
    initialWrap: Boolean = false,
    initialMono: Boolean = true,
    /** Chỉ dùng khi khôi phục log đã lưu ([LogHistoryStore]): log đó đã bị hủy. */
    initialCancelled: Boolean = false,
    /** Thời điểm chạy (ms); log khôi phục giữ lại giá trị đã lưu. */
    val time: Long = System.currentTimeMillis(),
    /** Tên tệp lưu lịch sử của log này; null = tự đặt theo [time] và [id]. */
    storeKey: String? = null,
) {
    /** Mã riêng của log: cũng là mã thông báo Android khi log bị ẩn, và mã để mở lại log từ thông báo (xem [LogCenter]). */
    val id: Int = nextId.getAndIncrement()

    /** Khóa tệp lưu lịch sử trong [LogHistoryStore]. */
    val storeKey: String = storeKey ?: "${time}_$id"

    /** Gọi một lần khi log vừa chốt (xong, lỗi, hết giờ hoặc bị hủy); [FeedbackHost] dùng để lưu lịch sử. */
    internal var onSettled: ((LogEntry) -> Unit)? = null

    /** Vòng cập nhật thông báo khi log đang ẩn (do [LogCenter] quản lý). */
    internal var notifyJob: Job? = null

    private val terminal = AnsiTerminal(MAX_LIVE_LINES)

    /** Tệp log đầy đủ (không bị cắt) cho nút Chia sẻ; màn hình chỉ giữ [MAX_LIVE_LINES] dòng cuối. */
    private val logWriter = PlainLogWriter(LogFiles.fileFor(id))

    private val uiHandler = Handler(Looper.getMainLooper())
    private val flushRunnable = Runnable { synchronized(this) { if (dirty) publish(SystemClock.elapsedRealtime()) } }
    private var dirty = false
    private var newLines = 0
    private var lastPublish = 0L

    /** Tăng sau mỗi lần nội dung log đổi (kể cả ghi đè bằng `\r`), để giao diện vẽ lại và tự cuộn xuống. */
    var revision by mutableIntStateOf(0)
        private set

    /** Bật: ngắt dòng dài trong khung log; tắt (mặc định): giữ nguyên một dòng và cuộn ngang. */
    var wrap by mutableStateOf(initialWrap)

    /** Bật (mặc định): font monospace; tắt: font mặc định. Giá trị ban đầu của [wrap] và [mono] đọc từ [LogPrefs]. */
    var mono by mutableStateOf(initialMono)
    var result by mutableStateOf(initialResult)
        private set

    var progress by mutableStateOf<Float?>(null)
        private set

    var full by mutableStateOf(startFull)

    /** Dừng lệnh đang chạy của log này (do nơi chạy lệnh gắn vào); null nếu không hủy được. */
    var cancelAction: (() -> Unit)? = null

    val running: Boolean get() = result == null

    /**
     * Hủy lệnh nếu còn đang chạy: dừng lệnh và chốt log ngay với phần đã in ra (không đợi lệnh kết thúc,
     * vì backend root không dừng được ngay). Log vẫn mở, người dùng tự thoát.
     */
    fun cancel() {
        if (!running) return
        cancelled = true
        cancelAction?.invoke()
        result = ExecResult(code = -1, output = terminal.plainText())
        synchronized(this) {
            publish(SystemClock.elapsedRealtime())
            logWriter.close()
        }
        onSettled?.invoke(this)
    }

    /** true khi người dùng bấm Hủy: log chốt lại ngay, giữ phần đã in ra. */
    var cancelled by mutableStateOf(initialCancelled)
        private set

    val status: LogStatus
        get() {
            val r = result ?: return LogStatus.Running
            return when {
                cancelled -> LogStatus.Cancelled
                r.timedOut -> LogStatus.TimedOut
                // Lệnh lỗi ở giữa script cũng tính là lỗi dù lệnh cuối chạy được (xem ExecResult.codes).
                r.clean -> LogStatus.Done
                else -> LogStatus.Failed
            }
        }

    /**
     * Mã thoát để hiện trên nút / trạng thái: mã của mọi lệnh lỗi trong script, cách nhau dấu phẩy ("1, 2, 3");
     * null khi hết giờ hoặc bị hủy.
     */
    val exitCodes: String?
        get() {
            val r = result?.takeIf { !it.timedOut && !cancelled } ?: return null
            return r.codes.ifEmpty { listOf(r.code) }.joinToString(", ")
        }

    /** Các dòng đang hiện; không có dòng nào được phát trực tiếp thì dùng đầu ra gom lại khi xong. */
    private fun shownRows(): List<List<AnsiTerminal.Run>> {
        revision
        val live = terminal.snapshot()
        if (live.isNotEmpty()) return live
        val r = result ?: return emptyList()
        val fallback = AnsiTerminal(MAX_LIVE_LINES)
        r.output.lineSequence()
            .filter { ShellText.parseProgress(it) == null }
            .forEach { fallback.write(it + "\n") }
        return fallback.snapshot()
    }

    /** Tối đa [maxChars] ký tự cuối của log (văn bản thuần), cắt thừa thì thêm "…" ở đầu; dùng cho nội dung thông báo. */
    fun tail(maxChars: Int): String {
        val text = output
        return if (text.length > maxChars) "…" + text.takeLast(maxChars) else text
    }

    /** Văn bản thuần của log (không mã ANSI); dùng cho nút Chia sẻ. */
    val output: String
        get() = shownRows().joinToString("\n") { row -> row.joinToString("") { it.text } }

    /**
     * Cùng nội dung với [output] kèm màu: mã ANSI theo bảng màu sáng / tối ([dark]), stderr mặc định màu [errorColor],
     * chữ không có màu riêng dùng [textColor], nền đảo màu dùng [backgroundColor].
     */
    fun styled(errorColor: Color, textColor: Color, backgroundColor: Color, dark: Boolean): AnnotatedString {
        val rows = shownRows()
        return buildAnnotatedString {
            rows.forEachIndexed { i, row ->
                if (i > 0) append('\n')
                for (run in row) {
                    val style = spanOf(run.style, errorColor, textColor, backgroundColor, dark)
                    if (style == null) append(run.text) else withStyle(style) { append(run.text) }
                }
            }
        }
    }

    /**
     * Ghi một đoạn đầu ra (kết thúc bằng `\n` hoặc `\r`, hoặc đoạn dở); đầu ra đã gộp một pipe nên đến đúng thứ tự. Gọi từ luồng nền nên cần khóa.
     * Mọi dòng vào tệp log và terminal ngay, nhưng giao diện chỉ vẽ lại theo nhịp (xem [intervalFor]) để log dồn dập không làm giật máy.
     */
    @Synchronized
    fun append(chunk: String) {
        val p = ShellText.parseProgress(chunk)
        if (p != null) {
            progress = p / 100f
            return
        }
        terminal.write(chunk)
        logWriter.write(chunk)
        dirty = true
        newLines += chunk.count { it == '\n' }
        val now = SystemClock.elapsedRealtime()
        val wait = intervalFor(newLines) - (now - lastPublish)
        if (wait <= 0L) {
            publish(now)
        } else {
            uiHandler.removeCallbacks(flushRunnable)
            uiHandler.postDelayed(flushRunnable, wait)
        }
    }

    /** Báo giao diện vẽ lại với nội dung terminal hiện tại; gọi khi đang giữ khóa. */
    private fun publish(now: Long) {
        uiHandler.removeCallbacks(flushRunnable)
        revision++
        dirty = false
        newLines = 0
        lastPublish = now
    }

    fun finish(result: ExecResult) {
        // Đã bị hủy (log đã chốt): bỏ kết quả muộn của lệnh.
        if (this.result != null) return
        if (result.ok) progress = 1f
        this.result = result
        synchronized(this) {
            publish(SystemClock.elapsedRealtime())
            logWriter.close()
        }
        onSettled?.invoke(this)
    }

    /**
     * Sao log đầy đủ ra một tệp riêng trong cache/logs/share để chia sẻ (log đang chạy thì lấy phần đã có tới lúc này).
     * Chạy ở luồng nền: tệp có thể lớn.
     */
    fun exportFile(context: Context): File {
        val dir = File(context.cacheDir, "logs/share").apply { mkdirs() }
        val safe = title.replace(Regex("[^\\p{L}\\p{N}]+"), "_").trim('_').take(40).ifEmpty { "log" }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val dest = File(dir, "${safe}_$stamp.txt")
        val pending = synchronized(this) { logWriter.flushAndPending() }
        val src = LogFiles.fileFor(id)
        if (src != null && src.exists() && src.length() > 0L) {
            src.copyTo(dest, overwrite = true)
            if (pending.isNotEmpty()) dest.appendText(pending + "\n")
        } else {
            dest.writeText(output.ifBlank { context.getString(R.string.log_no_output_file) })
        }
        return dest
    }

    private companion object {
        /** Số dòng tối đa giữ trên màn hình; log đầy đủ nằm trong tệp (xem [exportFile]). */
        const val MAX_LIVE_LINES = 1000

        /** Nhịp vẽ lại tối thiểu theo số dòng mới từ lần vẽ trước: bình thường 100ms, từ 100 dòng trở lên 250ms, từ 1000 dòng trở lên 500ms. */
        fun intervalFor(newLines: Int): Long = when {
            newLines >= 1000 -> 500L
            newLines >= 100 -> 250L
            else -> 100L
        }
        val nextId = AtomicInteger(1000)
    }
}

private val DarkPalette = intArrayOf(
    0x6E7681, 0xF47067, 0x57AB5A, 0xC69026, 0x6CB6FF, 0xDCBDFB, 0x39C5CF, 0xCDD9E5,
    0x909DAB, 0xFF938A, 0x6BC46D, 0xDAAA3F, 0x96D0FF, 0xDCBDFB, 0x56D4DD, 0xFFFFFF,
)

private val LightPalette = intArrayOf(
    0x24292F, 0xCF222E, 0x116329, 0x9A6700, 0x0969DA, 0x8250DF, 0x1B7C83, 0x6E7781,
    0x57606A, 0xA40E26, 0x1A7F37, 0x7D4E00, 0x218BFF, 0xA475F9, 0x3192AA, 0x8C959F,
)

private fun ansiColor(c: AnsiTerminal.Color, dark: Boolean): Color {
    val rgb = if (c.isPalette) (if (dark) DarkPalette else LightPalette)[c.palette] else c.rgb
    return Color(0xFF000000.toInt() or rgb)
}

/** Kiểu Compose của một ô chữ; null khi là chữ thường không cần kiểu riêng. */
internal fun spanOf(style: AnsiTerminal.Style, errorColor: Color, textColor: Color, backgroundColor: Color, dark: Boolean): SpanStyle? {
    if (style == AnsiTerminal.Style.DEFAULT) return null
    var fg = style.fg?.let { ansiColor(it, dark) } ?: if (style.error) errorColor else null
    var bg = style.bg?.let { ansiColor(it, dark) }
    if (style.inverse) {
        val newBg = fg ?: textColor
        fg = bg ?: backgroundColor
        bg = newBg
    }
    return SpanStyle(
        color = fg ?: Color.Unspecified,
        background = bg ?: Color.Unspecified,
        fontWeight = if (style.bold) FontWeight.Bold else null,
        fontStyle = if (style.italic) FontStyle.Italic else null,
        textDecoration = if (style.underline) TextDecoration.Underline else null,
    )
}

class FeedbackHost(private val context: Context) {
    var log by mutableStateOf<LogEntry?>(null)

    /**
     * Các log đã chạy (cũ → mới), tối đa [MAX_HISTORY]: Cài đặt liệt kê để mở lại hoặc xóa.
     * Log đã xong được lưu xuống bộ nhớ app ([LogHistoryStore]) nên vẫn còn sau khi khởi động lại ứng dụng
     * (log khôi phục chỉ còn chữ thuần, mất màu ANSI); log đang chạy khi app bị tắt thì không được lưu.
     * Quá số lượng thì bỏ log đã xong cũ nhất (log đang chạy không bị bỏ).
     */
    val history = mutableStateListOf<LogEntry>()

    /** Mở lại log [entry] từ danh sách Nhật ký trong menu, ưu tiên dạng tấm trượt từ đáy (bảng log thường, không blur nền; bấm Toàn màn hình thì mới có blur): log đang ẩn chạy nền thì lấy lại, log đang xem khác còn chạy thì ẩn đi. */
    fun openLog(entry: LogEntry) {
        if (!showHiddenLog(entry.id)) {
            log?.takeIf { it !== entry && it.running }?.let { LogCenter.hide(it) }
            log = entry
        }
        entry.full = false
    }

    /** Xóa một log đã xong khỏi danh sách Nhật ký (log đang chạy không xóa được). */
    fun deleteLog(entry: LogEntry) {
        if (entry.running) return
        history.remove(entry)
        LogHistoryStore.delete(context, entry)
    }

    /** Danh sách banner đang hiện, xếp chồng từ trên xuống (mỗi lượt chạy `banner` là một banner riêng). */
    val banners = mutableStateListOf<BannerEntry>()
    private var lastRun = 0

    /**
     * Item này còn banner của lượt chạy trước không (đang chạy, hoặc đã xong nhưng chưa hết đếm ngược 5 giây / chưa bị ẩn):
     * item đó bị khóa tới khi banner biến mất, các item khác vẫn bấm được.
     */
    fun isBusy(item: Item): Boolean = banners.any { it.item === item && !it.closing }

    /** Bắt đầu một lượt chạy: thêm banner "Đang chạy script…" của riêng [item]; trả về mã lượt cho [attachJob] / [endRun] / [report]. */
    fun beginRun(item: Item): Int {
        val entry = BannerEntry(++lastRun, item, context.getString(R.string.banner_running), warning = false, running = true)
        banners.add(entry)
        return entry.id
    }

    /** Cập nhật % của banner lượt [id] (0..1) khi lệnh in `@progress N`; bỏ qua nếu banner đã bị hủy / ẩn. */
    fun setBannerProgress(id: Int, value: Float) {
        banners.firstOrNull { it.id == id }?.progress = value
    }

    fun attachJob(id: Int, job: Job) {
        banners.firstOrNull { it.id == id }?.job = job
    }

    /** Đổi banner của lượt [id] sang kết quả và bắt đầu đếm ngược; bỏ qua nếu banner đã bị hủy / ẩn. */
    private fun finishBanner(id: Int, message: String, warning: Boolean) {
        val entry = banners.firstOrNull { it.id == id } ?: return
        if (entry.closing) return
        entry.message = message
        entry.warning = warning
        entry.running = false
        entry.token++
    }

    /** Lượt chạy kết thúc (kể cả lỗi / bị hủy): banner nào còn "đang chạy" thì ẩn đi. */
    fun endRun(id: Int) {
        val entry = banners.firstOrNull { it.id == id } ?: return
        if (entry.running) dismissBanner(entry)
    }

    /** Hủy lượt đang chạy của [entry]: dừng coroutine, ẩn banner và mở khóa item ngay (kết quả của lượt bị bỏ). */
    fun cancelBanner(entry: BannerEntry) {
        if (entry.closing || !entry.running) return
        entry.job?.cancel()
        entry.job = null
        dismissBanner(entry)
        toast(R.string.status_cancelled)
    }

    /** Ẩn banner: chạy hiệu ứng thu lại rồi mới gỡ khỏi danh sách. Banner coi như hết "đang chạy" ngay. */
    fun dismissBanner(entry: BannerEntry) {
        entry.running = false
        entry.closing = true
    }

    /** Banner độc lập (không gắn item), ví dụ báo khi không có quyền gửi thông báo. */
    fun showBanner(message: String, warning: Boolean = false) {
        banners.add(BannerEntry(++lastRun, null, message, warning, running = false))
    }

    internal var requestNoticePermission: (() -> Unit)? = null
    private var pendingNotice: Triple<String, String, Boolean>? = null

    /** Snackbar có sẵn của Miuix, hiện ở đáy màn hình (host đặt trong Scaffold), có nút đóng; lỗi thì hiện lâu hơn. */
    val snackbarState = SnackbarHostState()
    private val snackbarScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    init {
        // Nạp lịch sử đã lưu từ lần chạy trước (đọc tệp ở luồng nền); log mới chạy trong lúc chờ nằm sau các log cũ.
        snackbarScope.launch {
            val saved = withContext(Dispatchers.IO) { LogHistoryStore.load(context) }
            val known = history.map { it.storeKey }.toSet()
            history.addAll(0, saved.filter { it.storeKey !in known })
            trimHistory()
        }
    }

    /** Bỏ bớt log đã xong cũ nhất cho đủ [MAX_HISTORY] (xóa luôn tệp đã lưu); log đang chạy không bị bỏ. */
    private fun trimHistory() {
        while (history.size > MAX_HISTORY) {
            val index = history.indexOfFirst { e -> !e.running }
            if (index < 0) break
            LogHistoryStore.delete(context, history.removeAt(index))
        }
    }

    fun showSnackbar(message: String, long: Boolean = false) {
        snackbarScope.launch {
            snackbarState.showSnackbar(
                message = message,
                withDismissAction = true,
                duration = if (long) SnackbarDuration.Long else SnackbarDuration.Short,
            )
        }
    }

    fun toast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    }

    fun toast(@StringRes message: Int) = toast(context.getString(message))

    fun startLive(title: String, command: String, full: Boolean = false, desc: String? = null): LogEntry =
        LogEntry(
            title, command, startFull = full, desc = desc,
            initialWrap = LogPrefs.loadWrap(context),
            initialMono = LogPrefs.loadMono(context),
        ).also {
            it.onSettled = { settled -> LogHistoryStore.save(context, settled) }
            log = it
            history.add(it)
            trimHistory()
        }

    /**
     * Ẩn log đang xem: đóng màn hình log, lệnh vẫn chạy nền để làm việc khác; mọi dòng log gửi lên thông báo Android
     * (tiêu đề = tên tính năng), chạm vào thông báo thì mở lại ([showHiddenLog]). Chưa có quyền thông báo (Android 13+) thì xin luôn.
     */
    fun hideLog(entry: LogEntry) {
        if (log === entry) log = null
        if (Build.VERSION.SDK_INT >= 33 && !notificationsAllowed()) {
            requestNoticePermission?.invoke()
        }
        LogCenter.hide(entry)
    }

    /** Mở lại log đã ẩn có mã [id] (từ thông báo). false nếu không còn (đã bị bỏ, hoặc ứng dụng đã khởi động lại). */
    fun showHiddenLog(id: Int): Boolean {
        // Log đang hiển thị (chạm lại thông báo của chính nó) thì không có gì phải mở, cũng không báo "không còn".
        if (log?.id == id) return true
        val entry = LogCenter.take(id) ?: return false
        // Đang xem một log khác còn chạy thì ẩn nó đi, khỏi mất dấu.
        log?.takeIf { it !== entry && it.running }?.let { LogCenter.hide(it) }
        log = entry
        return true
    }

    fun report(item: Item, command: String, result: ExecResult, runId: Int = 0) {
        val summary = summaryOf(item.title, result)
        when (item.shell) {
            ShellMode.Live, ShellMode.Full -> Unit
            ShellMode.Hidden -> if (!result.ok) toast(summary)
            ShellMode.Banner -> finishBanner(runId, summary, warning = !result.ok)
            ShellMode.Notice -> {
                banners.firstOrNull { it.id == runId }?.let { dismissBanner(it) }
                notice(item.title, summary, warning = !result.ok)
            }
            ShellMode.Snackbar -> showSnackbar(summary, long = !result.ok)
        }
    }

    private fun summaryOf(title: String, result: ExecResult): String = when {
        result.timedOut -> withOutput(context.getString(R.string.result_timed_out, title), result)
        result.ok -> outputOf(result.output) ?: context.getString(R.string.result_done, title)
        else -> withOutput(context.getString(R.string.result_error, title, result.code.toString()), result)
    }

    /** Tiêu đề lỗi, xuống dòng rồi tới toàn bộ phần lệnh in ra nếu có. */
    private fun withOutput(head: String, result: ExecResult): String =
        outputOf(result.output)?.let { "$head\n$it" } ?: head

    /** Phần lệnh in ra để làm nội dung banner / thông báo (bỏ dòng `@progress`); null nếu không có gì. */
    private fun outputOf(text: String): String? =
        text.lineSequence()
            .filterNot { it.startsWith("@progress") }
            .joinToString("\n")
            .trim()
            .takeIf { it.isNotEmpty() }
            ?.take(OUTPUT_MAX_CHARS)

    /**
     * Thông báo của app có được phép hiện không. Dùng [NotificationManagerCompat.areNotificationsEnabled] thay cho
     * `checkSelfPermission(POST_NOTIFICATIONS)`: app target SDK 28 nên với quyền này Android 13+ không trả đúng trạng thái,
     * còn hàm này đúng cho mọi bản (kể cả khi người dùng tắt thông báo của app trong Cài đặt).
     */
    internal fun notificationsAllowed(): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Tạo kênh thông báo (Android 8+). Với app target < 33 trên Android 13+, lần tạo kênh đầu tiên là lúc hệ thống hiện hộp xin quyền thông báo. */
    internal fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, context.getString(R.string.notice_channel_result), NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
    }

    fun notice(title: String, text: String, warning: Boolean = false) {
        if (!notificationsAllowed()) {
            val ask = requestNoticePermission
            // Android 12 trở xuống không có hộp xin quyền: thông báo đang bị tắt thì báo lỗi luôn.
            if (Build.VERSION.SDK_INT < 33 || ask == null) {
                showBanner(noPermissionMessage(title), warning = true)
            } else {
                pendingNotice = Triple(title, text, warning)
                ask()
            }
            return
        }
        post(title, text)
    }

    private fun noPermissionMessage(title: String): String =
        context.getString(R.string.notice_no_permission, title)

    internal fun onNoticePermissionResult(granted: Boolean) {
        val pending = pendingNotice
        pendingNotice = null
        if (granted) {
            LogCenter.repostMissed()
            if (pending != null) post(pending.first, pending.second)
            return
        }
        // Từ chối quyền: báo lỗi dạng banner. Nếu vừa ẩn log thì nói rõ hệ quả (không có thông báo để mở lại log).
        if (pending != null) {
            showBanner(noPermissionMessage(pending.first), warning = true)
        } else if (LogCenter.hasHidden()) {
            showBanner(context.getString(R.string.notice_no_permission_hidden_log), warning = true)
        }
    }

    private fun post(title: String, text: String) {
        val nm = context.getSystemService(NotificationManager::class.java)
        // Kênh thông báo chỉ có từ Android 8 (API 26); máy thấp hơn dùng NotificationCompat không cần kênh.
        ensureChannel()
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        nm.notify(System.currentTimeMillis().toInt(), notification)
    }

    private companion object {
        const val CHANNEL_ID = "tool_script_result"
    }
}

@Composable
fun rememberFeedbackHost(): FeedbackHost {
    val context = LocalContext.current
    val host = remember { FeedbackHost(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        host.onNoticePermissionResult(granted)
    }
    host.requestNoticePermission = {
        if (context.applicationInfo.targetSdkVersion >= 33) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            // App target < 33: requestPermissions không hiện hộp thoại (bị từ chối ngay), phải xin qua việc tạo kênh thông báo.
            scope.launch { host.onNoticePermissionResult(requestLegacyNotificationPermission(host, lifecycle)) }
        }
    }
    return host
}

/**
 * Xin quyền thông báo cho app target SDK < 33 chạy trên Android 13+: tạo kênh thông báo để hệ thống hiện hộp xin quyền,
 * rồi chờ kết quả (không có callback nên theo dõi vòng đời Activity: hộp hiện ra thì Activity tạm dừng, đóng hộp thì tiếp tục).
 * Hộp không hiện (người dùng đã từ chối trước đó) thì coi như bị từ chối.
 */
private suspend fun requestLegacyNotificationPermission(host: FeedbackHost, lifecycle: Lifecycle): Boolean {
    host.ensureChannel()
    val start = SystemClock.elapsedRealtime()
    var dialogShown = false
    while (SystemClock.elapsedRealtime() - start < 120_000L) {
        delay(150)
        if (host.notificationsAllowed()) return true
        val resumed = lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        if (!resumed) {
            dialogShown = true
        } else if (dialogShown) {
            delay(250)
            return host.notificationsAllowed()
        } else if (SystemClock.elapsedRealtime() - start > 2500L) {
            return false
        }
    }
    return host.notificationsAllowed()
}

/** Khoảng cách giữa các khối của bảng log thường ở dialog giữa màn hình (xoay ngang). */
private val LogDialogMargin = 12.dp

/** Mọi lề và khoảng cách giữa các khối của log toàn màn hình (trên, dưới, trái, phải, giữa các khối); cũng là khoảng cách giữa hai nút ở hàng dưới cùng. */
private val LogFullMargin = 16.dp

/** Chiều cao ô giữ chỗ của thanh tiến trình. */
private val LogProgressHeight = 3.dp


private val LogYellow = Color(0xFFFFC107)

/** Màu dòng stderr trong log. */
private val LogRed = Color(0xFFE5534B)

// Bảng log thường (shell = "live", hoặc Thu nhỏ từ toàn màn hình). Bố cục y hệt toàn màn hình: hàng tiêu đề có icon Toàn màn hình và icon menu,
// nhãn trạng thái + thanh tiến trình (chỉ khi đang chạy hoặc lỗi), khung log chọn / sao chép được, hàng nút Sao chép và Hủy / Thoát.
// Xoay DỌC: tấm trượt từ ĐÁY màn hình lên (BottomSheet, nổi cách mép trái / phải 16dp, cách đáy 12dp, cao 60% màn hình).
// Xoay NGANG: dialog giữa màn hình như dialog nhỏ gọn (FitDialog), khung log giãn hết chiều cao khả dụng.
@Composable
fun LogDialog(entry: LogEntry?, onDismiss: () -> Unit, onCancel: () -> Unit, onHide: () -> Unit) {
    var last by remember { mutableStateOf(entry) }
    if (entry != null) last = entry
    val config = LocalConfiguration.current
    val landscape = config.screenWidthDp > config.screenHeightDp
    val visible = entry != null && !entry.full
    // Đang chạy: chạm ra ngoài và Back đều không đóng log (một callback dùng chung cho cả hai);
    // chỉ đóng bằng nút Hủy rồi Thoát. Lệnh xong thì chạm ngoài / Back đóng như cũ.
    val dismissRequest: () -> Unit = { if (last?.running != true) onDismiss() }
    BottomSheet(show = visible && !landscape, onDismissRequest = dismissRequest) {
        last?.let { shown -> LogBody(shown, LogFullMargin, onCancel, onDismiss, onHide) }
    }
    FitDialog(show = visible && landscape, onDismissRequest = dismissRequest, blur = false, autoBottomMargin = true) {
        last?.let { shown -> LogBody(shown, LogDialogMargin, onCancel, onDismiss, onHide) }
    }
}

/** Nội dung bảng log thường (dùng chung cho tấm đáy và dialog giữa màn hình); [margin] là khoảng cách giữa các khối. Khung log giãn hết phần còn lại, thêm dòng thì cuộn. */
@Composable
private fun ColumnScope.LogBody(shown: LogEntry, margin: Dp, onCancel: () -> Unit, onDismiss: () -> Unit, onHide: () -> Unit) {
    LogHeader(shown, onHide)
    // Ô giữ chỗ cao đúng [margin]: thanh tiến trình nằm giữa, ẩn đi thì khoảng cách tiêu đề - khung log vẫn là [margin].
    Box(Modifier.fillMaxWidth().height(margin), contentAlignment = Alignment.Center) {
        LogProgress(shown)
    }
    LogSelectableCard(shown, shown.output, Modifier.weight(1f), full = false)
    Spacer(Modifier.height(margin))
    LogActionRow(shown, onCancel = onCancel, onDismiss = onDismiss)
}

// Log live toàn màn hình: mở khi shell = "full" hoặc bấm "Toàn màn hình". Vẽ thẳng trong cây giao diện chính (không phải cửa sổ riêng)
// để dùng chung nền mờ của DialogBlurScrim: có blur thì trang phía sau mờ và tối nhẹ, phủ thêm lớp màu nền trong suốt một phần cho dễ đọc;
// không có blur thì nền đặc như cũ. Đặt ở gốc Main, trên lớp scrim và dưới lớp popup của Scaffold (menu, hộp xác nhận vẫn nổi lên trên).
// Nút cuối: đang chạy là Hủy (vàng, chỉ dừng lệnh, log vẫn mở), xong hoặc đã hủy là Thoát (xanh dương), lỗi là "Thoát: <mã>" (đỏ nhạt).
// Back của máy: lệnh đang chạy thì không đóng log (giống chạm ra ngoài ở bảng log thường; muốn rời thì bấm Hủy rồi Thoát, hoặc Ẩn để chạy nền);
// lệnh xong thì Back đóng log.
@Composable
fun LogFullScreen(entry: LogEntry?, onDismiss: () -> Unit, onCancel: () -> Unit, onHide: () -> Unit) {
    var last by remember { mutableStateOf(entry) }
    if (entry != null) last = entry
    val show = entry != null && entry.full
    val requests = LocalBlurRequests.current
    if (requests != null) {
        DisposableEffect(show) {
            if (show) requests.dialogs++
            onDispose { if (show) requests.dialogs-- }
        }
    }
    // Bật khi log đang hiện để Back không lọt xuống trang phía sau; đang chạy thì chỉ chặn, không đóng.
    BackHandler(enabled = show) { if (entry?.running != true) onDismiss() }
    // Đóng log (Thoát, Hủy rồi Thoát, Back, Ẩn): trượt xuống như các màn hình toàn màn hình khác.
    // Chỉ khi "Thu nhỏ" (entry vẫn còn, chuyển sang bảng log thường) thì mờ dần để không chồng với hộp thoại hiện ra.
    val exit = if (entry == null) slideOutVertically(tween(220)) { it } else fadeOut(tween(180))
    AnimatedVisibility(visible = show, enter = fadeIn(tween(220)), exit = exit) {
        val shown = last ?: return@AnimatedVisibility
        val output = shown.output
        val base = MiuixTheme.colorScheme.background
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(if (requests != null) base.copy(alpha = 0.6f) else base)
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // Lề đáy tự động (autoBottomGap, thẳng hàng với viên thuốc kính và dialog); trái / phải / trên vẫn là LogFullMargin.
                    .padding(start = LogFullMargin, end = LogFullMargin, top = LogFullMargin, bottom = autoBottomGap(rememberSystemBottomInset())),
            ) {
                LogHeader(shown, onHide)
                // Ô giữ chỗ cao đúng [LogFullMargin]: thanh tiến trình nằm giữa, ẩn đi thì khoảng cách tiêu đề - khung log vẫn là 16dp.
                Box(Modifier.fillMaxWidth().height(LogFullMargin), contentAlignment = Alignment.Center) {
                    LogProgress(shown)
                }
                LogSelectableCard(shown, output, Modifier.weight(1f), full = true)
                Spacer(Modifier.height(LogFullMargin))
                LogActionRow(shown, onCancel = onCancel, onDismiss = onDismiss)
            }
        }
    }
}

/**
 * Hàng tiêu đề dùng chung: tên lệnh bên trái, bên phải là một thanh công cụ dạng viên thuốc gom các icon Ẩn (đang chạy) / Chia sẻ (xong),
 * Toàn màn hình / Thu nhỏ và menu (ba chấm). Menu thả xuống ngay dưới icon; các tính năng của log thêm vào đây bằng DropdownImpl của Miuix.
 */
@Composable
private fun LogHeader(entry: LogEntry, onHide: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var menuOpen by remember { mutableStateOf(false) }
    // Toàn màn hình có blur: viên thuốc nằm trên lớp kính nên phủ trắng nhẹ cho nổi (tối 14%, sáng 60%); còn lại giữ nền onSurface 8%.
    val glass = entry.full && LocalBlurRequests.current != null
    val darkUi = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val pillColor = when {
        glass && darkUi -> Color.White.copy(alpha = 0.14f)
        glass -> Color.White.copy(alpha = 0.6f)
        else -> MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f)
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                text = entry.title,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            entry.desc?.takeIf { it.isNotBlank() }?.let { desc ->
                Text(
                    text = desc,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Spacer(Modifier.width(8.dp))
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(pillColor)
                .padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Ẩn: chỉ khi lệnh còn chạy (xong rồi thì đã có nút Thoát). Lệnh chạy nền, log gửi lên thông báo Android.
            if (entry.running) {
                LogIconButton(R.drawable.ic_hide, stringResource(R.string.log_hide_background), onClick = onHide)
                LogToolbarDivider()
            } else {
                // Lệnh xong: nút Ẩn biến mất, thay bằng nút chia sẻ log (nút Sao chép nằm ở hàng nút dưới cùng).
                LogIconButton(R.drawable.ic_share, stringResource(R.string.action_share), iconSize = 16.dp) {
                    scope.launch {
                        val file = withContext(Dispatchers.IO) { runCatching { entry.exportFile(context) }.getOrNull() }
                        if (file != null) shareFile(context, entry.title, file)
                        else Toast.makeText(context, context.getString(R.string.log_share_failed), Toast.LENGTH_LONG).show()
                    }
                }
                LogToolbarDivider()
            }
            if (entry.full) {
                LogIconButton(R.drawable.ic_fullscreen_exit, stringResource(R.string.log_minimize)) { entry.full = false }
            } else {
                LogIconButton(R.drawable.ic_fullscreen, stringResource(R.string.log_fullscreen)) { entry.full = true }
            }
            LogToolbarDivider()
            Box {
                LogIconButton(R.drawable.ic_more_vert, stringResource(R.string.log_menu)) { menuOpen = true }
                // Menu của Miuix (OverlayListPopup + DropdownImpl): neo theo icon ba chấm, căn mép phải; mục đang bật có nền chọn và dấu tích.
                OverlayListPopup(
                    show = menuOpen,
                    alignment = PopupPositionProvider.Align.End,
                    onDismissRequest = { menuOpen = false },
                ) {
                    ListPopupColumn {
                        DropdownImpl(
                            text = stringResource(R.string.log_wrap),
                            optionSize = 2,
                            isSelected = entry.wrap,
                            index = 0,
                            onSelectedIndexChange = {
                                entry.wrap = !entry.wrap
                                LogPrefs.saveWrap(context, entry.wrap)
                                menuOpen = false
                            },
                        )
                        DropdownImpl(
                            text = stringResource(R.string.log_mono),
                            optionSize = 2,
                            isSelected = entry.mono,
                            index = 1,
                            onSelectedIndexChange = {
                                entry.mono = !entry.mono
                                LogPrefs.saveMono(context, entry.mono)
                                menuOpen = false
                            },
                        )
                    }
                }
            }
        }
    }
}

/** Hàng nút dưới cùng: Sao chép, và nút Hủy (vàng) / Thoát (xanh dương) / Thoát: <mã> (đỏ nhạt) theo trạng thái. */
@Composable
private fun LogActionRow(entry: LogEntry, onCancel: () -> Unit, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val glassButtons = LocalGlassEnabled.current
    Row(horizontalArrangement = Arrangement.spacedBy(LogFullMargin)) {
        DialogButton(
            glass = glassButtons,
            text = stringResource(R.string.action_copy),
            onClick = {
                val copied = copyToClipboard(context, entry.title, entry.output)
                val message = when (copied) {
                    CopyResult.Full -> R.string.log_copied
                    CopyResult.Truncated -> R.string.log_copied_truncated
                    CopyResult.Failed -> R.string.log_copy_failed
                }
                Toast.makeText(context, context.getString(message), Toast.LENGTH_SHORT).show()
            },
            modifier = Modifier.weight(1f),
        )
        val label = when (entry.status) {
            LogStatus.Running -> stringResource(R.string.action_cancel)
            LogStatus.Done, LogStatus.Cancelled -> stringResource(R.string.action_exit)
            LogStatus.Failed, LogStatus.TimedOut -> stringResource(R.string.log_exit_code, entry.exitCodes ?: stringResource(R.string.log_exit_timeout))
        }
        val colors = when (entry.status) {
            LogStatus.Running -> ButtonDefaults.textButtonColors(color = LogYellow, textColor = Color(0xFF1F1F1F))
            LogStatus.Done, LogStatus.Cancelled -> ButtonDefaults.textButtonColorsPrimary()
            // Giao diện tối: errorContainer của Miuix là đỏ rất tối nên nút khó thấy; dùng đỏ sáng LogRed với chữ trắng. Giao diện sáng giữ errorContainer.
            LogStatus.Failed, LogStatus.TimedOut -> if (MiuixTheme.colorScheme.background.luminance() < 0.5f) {
                ButtonDefaults.textButtonColors(color = LogRed, textColor = Color.White)
            } else {
                ButtonDefaults.textButtonColors(
                    color = MiuixTheme.colorScheme.errorContainer,
                    textColor = MiuixTheme.colorScheme.onErrorContainer,
                )
            }
        }
        DialogButton(
            glass = glassButtons,
            text = label,
            onClick = if (entry.running) onCancel else onDismiss,
            modifier = Modifier.weight(1f),
            colors = colors,
        )
    }
}

// Khung log: nhấn giữ để chọn chữ (thanh công cụ hệ thống có Sao chép), cuộn dọc và ngang (bật Ngắt dòng thì chỉ cuộn dọc), tự cuộn xuống dòng mới nhất khi đang chạy.
// Toàn màn hình có blur: khung trong suốt, phủ đen nhạt (chế độ tối) hoặc trắng nhạt (chế độ sáng) để thấy nền mờ phía sau, chữ đổi theo cho dễ đọc. Font mono bật mặc định, tắt được ở menu ba chấm.
// Khung có chiều cao cố định và nội dung luôn phủ kín khung, nên vuốt ở chỗ trống (kể cả log chỉ vài dòng) vẫn cuộn được; [full] = true là log toàn màn hình.
@Composable
private fun LogSelectableCard(entry: LogEntry, output: String, modifier: Modifier, full: Boolean) {
    val vertical = rememberScrollState()
    val horizontal = rememberScrollState()
    val revision = entry.revision
    LaunchedEffect(output, revision) {
        if (entry.running) vertical.scrollTo(vertical.maxValue)
    }
    val glass = full && LocalBlurRequests.current != null
    // Kính toàn màn hình theo sáng / tối: tối thì phủ đen nhạt + chữ sáng, sáng thì phủ trắng nhạt + chữ tối (không đen ở chế độ sáng).
    val darkUi = MiuixTheme.colorScheme.background.luminance() < 0.5f
    val glassText = if (darkUi) Color(0xFFE6EDF3) else Color(0xFF1F2328)
    val glassBack = if (darkUi) Color(0xFF161B22) else Color.White
    // Hộp log nhỏ trong dialog kính: thẻ kính của Miuix (GlassCardDefaults) thay cho thẻ trong suốt.
    val glassSmall = !full && LocalGlassEnabled.current
    val cardColors = if (glass) {
        CardDefaults.defaultColors(color = if (darkUi) Color.Black.copy(alpha = 0.35f) else Color.White.copy(alpha = 0.55f), contentColor = glassText)
    } else if (glassSmall) {
        GlassCardDefaults.colors()
    } else {
        // Bảng log nhỏ (thường): nền mờ nhẹ từ màu chữ, nổi lên vừa phải trên nền dialog, không đục.
        CardDefaults.defaultColors(color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.07f))
    }
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = cardColors,
        cornerRadius = if (glassSmall) GlassCardDefaults.CornerRadius else CardDefaults.CornerRadius,
        insideMargin = PaddingValues(0.dp),
    ) {
        val primary = MiuixTheme.colorScheme.primary
        CompositionLocalProvider(
            LocalTextSelectionColors provides TextSelectionColors(
                handleColor = primary,
                backgroundColor = primary.copy(alpha = 0.3f),
            ),
        ) {
            SelectionContainer(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(vertical)
                    .then(if (entry.wrap) Modifier else Modifier.horizontalScroll(horizontal))
                    .padding(12.dp),
            ) {
                val font = if (entry.mono) FontFamily.Monospace else FontFamily.Default
                if (output.isBlank()) {
                    Text(
                        text = if (entry.running) stringResource(R.string.log_waiting_output) else stringResource(R.string.log_no_output),
                        color = if (glass) glassText.copy(alpha = 0.6f) else MiuixTheme.colorScheme.onSurfaceVariantSummary,
                        fontFamily = font,
                        fontSize = 12.sp,
                    )
                } else {
                    val scheme = MiuixTheme.colorScheme
                    Text(
                        text = entry.styled(
                            errorColor = LogRed,
                            textColor = if (glass) glassText else scheme.onSurface,
                            backgroundColor = if (glass) glassBack else scheme.surface,
                            dark = if (glass) darkUi else scheme.background.luminance() < 0.5f,
                        ),
                        color = if (glass) glassText else scheme.onSurface,
                        fontFamily = font,
                        fontSize = 12.sp,
                        softWrap = entry.wrap,
                    )
                }
            }
        }
    }
}

/** Vạch dọc mảnh ngăn cách các nút trong thanh công cụ của hàng tiêu đề. */
@Composable
private fun LogToolbarDivider() {
    Box(
        Modifier
            .width(1.dp)
            .height(16.dp)
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.18f)),
    )
}

/** Nút icon tròn 32dp nằm trong thanh công cụ của hàng tiêu đề (nền chung do thanh vẽ); [icon] là vector drawable. Dùng IconButton của Miuix. */
@Composable
private fun LogIconButton(icon: Int, description: String, iconSize: Dp = 20.dp, onClick: () -> Unit) {
    IconButton(onClick = onClick, minWidth = 32.dp, minHeight = 32.dp, cornerRadius = 16.dp) {
        Icon(
            imageVector = ImageVector.vectorResource(icon),
            contentDescription = description,
            tint = MiuixTheme.colorScheme.onSurface,
            modifier = Modifier.size(iconSize),
        )
    }
}

private fun shareFile(context: Context, subject: String, file: File) {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri(subject, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(send, context.getString(R.string.log_share_title))
    // Context không phải Activity thì bắt buộc cờ NEW_TASK.
    val hasActivity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.any { it is Activity }
    if (!hasActivity) chooser.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    context.startActivity(chooser)
}

// Thanh tiến trình: đang chạy chưa có "@progress N" thì chạy vô định, có thì hiện đúng %. Chạy xong (kể cả lỗi, hết giờ, đã hủy) thì thanh ẩn,
// nhưng ô giữ chỗ cao cố định [LogProgressHeight] nên bố cục bên dưới không bị xê dịch.
@Composable
private fun LogProgress(entry: LogEntry?) {
    Box(Modifier.fillMaxWidth().height(LogProgressHeight)) {
        if (entry != null && entry.running) {
            LinearProgressIndicator(progress = entry.progress, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
fun ConfirmDialog(message: String?, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    var last by remember { mutableStateOf(message) }
    if (message != null) last = message
    BlurDialog(
        show = message != null,
        title = stringResource(R.string.action_confirm),
        summary = last,
        onDismissRequest = onDismiss,
        autoBottomMargin = true,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DialogButton(text = stringResource(R.string.action_cancel), onClick = onDismiss, modifier = Modifier.weight(1f))
            DialogButton(
                text = stringResource(R.string.action_run),
                onClick = onConfirm,
                modifier = Modifier.weight(1f),
                primary = true,
            )
        }
    }
}

@Composable
fun Banner(
    message: String,
    warning: Boolean,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: () -> Unit = {},
    progress: Float? = null,
    indeterminate: Boolean = false,
    // Đang chạy (indeterminate = true): có giá trị thì hiện đúng % (từ dòng `@progress N` của lệnh), null thì chạy vô định, giống log shell.
    runProgress: Float? = null,
    maxLines: Int = 3,
    onDismiss: (() -> Unit)? = null,
    backdrop: LayerBackdrop? = null,
) {
    // Banner thông tin: nền trung tính (không xanh) đậm hơn nền thẻ (thẻ dùng surfaceContainer) để không trùng màu thẻ.
    val base = if (warning) MiuixTheme.colorScheme.errorContainer else MiuixTheme.colorScheme.surfaceContainerHighest
    // Giao diện kính (banner nổi có backdrop): nền kính của Miuix (glassSurface), chữ và icon cảnh báo dùng màu error cho dễ đọc trên kính.
    val glassBanner = LocalGlassEnabled.current && backdrop != null
    val content = when {
        glassBanner && warning -> MiuixTheme.colorScheme.error
        warning -> MiuixTheme.colorScheme.onErrorContainer
        else -> MiuixTheme.colorScheme.onSurface
    }
    // Có backdrop: nền kính mờ (làm mờ phần phía sau rồi phủ màu nền trong suốt một phần), Card để trong suốt.
    val colors = CardDefaults.defaultColors(color = if (backdrop != null) Color.Transparent else base, contentColor = content)
    val hasButtons = actionLabel != null || onDismiss != null
    val bannerShape = RoundedCornerShape(16.dp)
    val glassModifier = if (glassBanner) glassSurface(backdrop, GlassPopupDefaults.visuals(), 16.dp).invoke(bannerShape) else Modifier
    Card(
        modifier = modifier.fillMaxWidth().then(if (glassBanner) glassModifier else Modifier.cardBlur(backdrop, bannerShape, base)),
        colors = colors,
        insideMargin = PaddingValues(start = 14.dp, top = 12.dp, end = if (hasButtons) 8.dp else 14.dp, bottom = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(colors.contentColor.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = Util.iconModel(if (warning) AppIcons.BannerWarning else AppIcons.BannerInfo),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    colorFilter = ColorFilter.tint(colors.contentColor),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = message,
                modifier = Modifier.weight(1f),
                color = colors.contentColor,
                style = MiuixTheme.textStyles.body2,
                maxLines = maxLines,
                overflow = TextOverflow.Ellipsis,
            )
            if (hasButtons) {
                // Các nút (Xem, Ẩn, Hủy...) cách chữ và cách nhau 8dp; Banner dùng chung cho thông báo script và lỗi cấu hình.
                Spacer(Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Nền nút lấy từ màu chữ của banner (pha 14%) nên ở chế độ sáng vẫn tách khỏi nền banner, không trùng màu như mặc định của Miuix.
                    val buttonColors = ButtonDefaults.textButtonColors(color = content.copy(alpha = 0.14f), textColor = content)
                    if (actionLabel != null) TextButton(text = actionLabel, onClick = onAction, colors = buttonColors)
                    if (onDismiss != null) TextButton(text = stringResource(R.string.action_hide), onClick = onDismiss, colors = buttonColors)
                }
            }
        }
        if (indeterminate || progress != null) {
            Spacer(Modifier.height(10.dp))
            // Cùng thanh LinearProgressIndicator của Miuix và ô giữ chỗ cao [LogProgressHeight] như log shell.
            // Đang chạy: chưa có `@progress N` thì chạy vô định, có thì đúng %. Chạy xong: thanh đếm ngược 5 giây trước khi banner tự ẩn.
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(end = if (hasButtons) 6.dp else 0.dp)
                    .height(LogProgressHeight),
            ) {
                LinearProgressIndicator(
                    progress = if (indeterminate) runProgress else progress,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

const val BANNER_MILLIS = 5_000

private const val OUTPUT_MAX_CHARS = 300

/** Một banner: mỗi lượt chạy `banner` / `notice` có một cái, [item] là item đã chạy (null nếu là banner độc lập). */
@Stable
class BannerEntry(
    val id: Int,
    val item: Item?,
    message: String,
    warning: Boolean,
    running: Boolean,
) {
    var message by mutableStateOf(message)
    var warning by mutableStateOf(warning)

    /** true khi lệnh còn chạy: thanh chạy vô hạn, có nút Hủy; false thì đếm ngược 5 giây rồi tự ẩn. */
    var running by mutableStateOf(running)

    /** Tiến trình 0..1 từ dòng `@progress N` của lệnh; null = chưa có, thanh chạy vô định (giống log shell). */
    var progress by mutableStateOf<Float?>(null)

    /** true khi đang chạy hiệu ứng ẩn đi, sắp gỡ khỏi danh sách. */
    var closing by mutableStateOf(false)

    /** Tăng mỗi khi chuyển sang kết quả để đếm ngược chạy lại từ đầu. */
    var token by mutableIntStateOf(0)
    var job: Job? = null
}

/** Các banner xếp chồng ở đầu màn hình; chỉ chiếm chỗ của chính banner nên các item khác vẫn bấm được. */
@Composable
fun BannerOverlay(feedback: FeedbackHost, modifier: Modifier = Modifier, backdrop: LayerBackdrop? = null) {
    if (feedback.banners.isEmpty()) return
    Column(modifier.fillMaxWidth().statusBarsPadding().padding(top = 4.dp)) {
        for (entry in feedback.banners.toList()) {
            key(entry.id) { BannerEntryView(entry, feedback, backdrop) }
        }
    }
}

@Composable
private fun BannerEntryView(entry: BannerEntry, feedback: FeedbackHost, backdrop: LayerBackdrop?) {
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = !entry.closing

    val progress = remember { Animatable(1f) }
    LaunchedEffect(entry.token, entry.running, entry.closing) {
        if (!entry.running && !entry.closing) {
            progress.snapTo(1f)
            progress.animateTo(0f, tween(BANNER_MILLIS, easing = LinearEasing))
            feedback.dismissBanner(entry)
        }
    }

    // Vuốt ngang: đang chạy thì hủy script, đã xong thì ẩn banner. Banner chuyển sang kết quả thì về lại vị trí giữa.
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    var widthPx by remember { mutableIntStateOf(0) }
    LaunchedEffect(entry.token) { offsetX.snapTo(0f) }
    val dismiss: () -> Unit = {
        if (entry.running) feedback.cancelBanner(entry) else feedback.dismissBanner(entry)
    }

    AnimatedVisibility(
        visibleState = visibleState,
        enter = expandVertically(tween(BANNER_SLIDE_MILLIS)) + slideInVertically(tween(BANNER_SLIDE_MILLIS)) { -it } + fadeIn(tween(BANNER_SLIDE_MILLIS)),
        exit = shrinkVertically(tween(BANNER_SLIDE_MILLIS)) + slideOutVertically(tween(BANNER_SLIDE_MILLIS)) { -it } + fadeOut(tween(BANNER_SLIDE_MILLIS)),
    ) {
        Banner(
            message = entry.message,
            warning = entry.warning,
            modifier = Modifier
                .offset { IntOffset(offsetX.value.roundToInt(), 0) }
                .graphicsLayer { alpha = 1f - (abs(offsetX.value) / widthPx.coerceAtLeast(1)).coerceIn(0f, 1f) }
                .onSizeChanged { widthPx = it.width }
                .padding(horizontal = 16.dp, vertical = 4.dp)
                .shadow(elevation = 6.dp, shape = RoundedCornerShape(16.dp))
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            val width = widthPx.coerceAtLeast(1)
                            if (abs(offsetX.value) > width * SWIPE_DISMISS_FRACTION) {
                                val target = if (offsetX.value > 0f) width.toFloat() else -width.toFloat()
                                scope.launch {
                                    offsetX.animateTo(target, tween(SWIPE_OUT_MILLIS))
                                    dismiss()
                                }
                            } else {
                                scope.launch { offsetX.animateTo(0f) }
                            }
                        },
                        onDragCancel = { scope.launch { offsetX.animateTo(0f) } },
                    ) { change, dragAmount ->
                        change.consume()
                        scope.launch { offsetX.snapTo(offsetX.value + dragAmount) }
                    }
                },
            progress = progress.value,
            indeterminate = entry.running,
            runProgress = entry.progress,
            maxLines = BANNER_OUTPUT_MAX_LINES,
            actionLabel = if (entry.running) stringResource(R.string.action_cancel) else null,
            onAction = dismiss,
            onDismiss = if (entry.running) null else dismiss,
            backdrop = backdrop,
        )
    }

    if (entry.closing && visibleState.isIdle && !visibleState.currentState) {
        LaunchedEffect(entry) { feedback.banners.remove(entry) }
    }
}

private const val BANNER_OUTPUT_MAX_LINES = 8

private const val SWIPE_DISMISS_FRACTION = 0.3f

private const val SWIPE_OUT_MILLIS = 150

private const val BANNER_SLIDE_MILLIS = 300
