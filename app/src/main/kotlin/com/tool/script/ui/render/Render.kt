package com.tool.script.ui.render

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.res.painterResource
import com.tool.script.R
import com.tool.script.ChatActivity
import com.tool.script.ui.search.LocalSearchFlash
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import com.tool.script.ui.chat.ChatMenu
import com.tool.script.TerminalActivity
import com.tool.script.HtmlActivity
import com.tool.script.ui.html.HtmlContext
import com.tool.script.ui.html.HtmlSource
import com.tool.script.ui.html.createHtmlWebView
import com.tool.script.ui.html.rememberHtmlTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.res.stringResource
import com.tool.script.util.AppIcons
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.layout
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import com.tool.script.ui.html.HtmlWebHolder
import com.tool.script.config.Item
import com.tool.script.config.SelectOption
import com.tool.script.config.pageKey
import coil3.compose.AsyncImage
import com.tool.script.util.InstalledApps
import com.tool.script.config.ItemType
import com.tool.script.config.TextLevel
import com.tool.script.secret.SecretMask
import com.tool.script.secret.SecretStore
import com.tool.script.state.ShellFlags
import com.tool.script.config.ShellMode
import com.tool.script.crash.CrashDemo
import com.tool.script.executor.ExecResult
import com.tool.script.executor.ExecutorManager
import com.tool.script.executor.ShellExecutor
import com.tool.script.subapp.AppShortcut
import com.tool.script.subapp.SubApp
import com.tool.script.state.VariableStore
import com.tool.script.ui.feedback.FeedbackHost
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import android.app.Activity
import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import com.tool.script.util.Util
import com.tool.script.util.ShellText
import com.tool.script.util.formatNumber
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.first
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.TextButton
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.glass.GlassCardDefaults
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.glassPopupAnchorRow
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.basic.Card
import top.yukonga.miuix.kmp.basic.CardDefaults
import com.tool.script.ui.main.LocalTranslucentCards
import com.tool.script.ui.main.SettingsRowDivider
import com.tool.script.ui.main.settingsCardColor
import top.yukonga.miuix.kmp.basic.Checkbox
import com.tool.script.ui.theme.appCheckboxColors
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.LinearProgressIndicator
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.Slider
import top.yukonga.miuix.kmp.basic.SliderDefaults
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.SwitchDefaults
import top.yukonga.miuix.kmp.basic.Text
import com.tool.script.ui.main.BlurDialog
import com.tool.script.ui.main.LocalGlassBackdrop
import com.tool.script.ui.main.LocalPageSettled
import top.yukonga.miuix.kmp.theme.MiuixTheme
import com.tool.script.ui.theme.AppTextField
import com.tool.script.ui.theme.DialogButton
import com.tool.script.ui.theme.LocalGlassEnabled
import com.tool.script.ui.theme.LocalMonetEnabled
import kotlin.math.roundToInt

// Renderer: ánh xạ type trong TOML sang composable Miuix.
// Lề 2 bên 16dp, khoảng cách giữa các thẻ 16dp (do trang đặt). Áp dụng visible (ẩn / hiện), readonly (mờ, không bấm được) và lock (bấm thì hiện snackbar lý do).

// Nền nhạt của thẻ trong hộp thoại chọn (thẻ không viền), giữ nguyên cả khi đã chọn.
private const val UNSELECTED_ALPHA = 0.06f

// Độ đậm nền nút Chạy (0 = trong suốt, 1 = đặc). Muốn nhạt hơn nữa thì giảm số này.
internal const val RUN_BUTTON_ALPHA = 0.16f

// Lệnh `get` (đọc trạng thái) không khai báo timeout vẫn giới hạn 30 giây để không treo giao diện; lệnh script thì không giới hạn.
private const val GET_TIMEOUT_SEC = 30

// Lệnh `visible-sh` / `readonly-sh` / `lock-sh` chạy mỗi khi biến đổi nên giới hạn ngắn.
private const val FLAG_TIMEOUT_SEC = 5

// Số app đọc tên mỗi nhóm khi nạp danh sách applist (mỗi nhóm xong thì cập nhật giao diện một lần).
private const val APPLIST_CHUNK = 25

// Nút Chạy trong ô nhập: ô cao khoảng 56dp (đệm 16dp + một dòng chữ), nút cao 40dp nên hở trên và dưới còn 8dp, bằng hở bên phải.
// Muốn hở nhỏ hơn thì tăng chiều cao nút; RUN_BUTTON_GAP_START là khoảng cách từ chữ đang nhập tới nút.
private val RUN_BUTTON_HEIGHT = 40.dp

/** Đệm trong ô nhập: Miuix mặc định DpSize(16.dp, 16.dp), hạ đệm dọc còn 15dp để ô thấp hơn 2dp. */
internal val TEXT_FIELD_MARGIN = DpSize(16.dp, 15.dp)

/** Số dòng tối đa ô nhập chữ của `input` mở rộng ra trước khi cuộn trong ô. */
private const val INPUT_MAX_LINES = 6
private val RUN_BUTTON_GAP = 8.dp
private val RUN_BUTTON_GAP_START = 12.dp
private val EYE_RUN_GAP = 0.dp // Icon 22dp giữa ô 40dp đã hở sẵn 9dp tới nút Chạy.

// Bọc onClick của item: rung nhẹ khi chạm rồi mới chạy hành động.
@Composable
private fun withTapHaptic(onClick: () -> Unit): () -> Unit {
    val haptic = LocalHapticFeedback.current
    return {
        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        onClick()
    }
}

class ConfirmRequest(val message: String, val onConfirm: () -> Unit)

/** Kết quả lệnh với giá trị bí mật đã bị thay bằng `***` (không có bí mật thì giữ nguyên). */
private fun ExecResult.masked(mask: SecretMask): ExecResult = if (mask.active) copy(output = mask.maskAll(output)) else this

/** Mọi thứ item cần để chạy lệnh, đọc/ghi biến và hiện kết quả. */
class RenderEnv(
    val store: VariableStore,
    val feedback: FeedbackHost,
    private val scope: CoroutineScope,
    val openTab: (String) -> Unit,
    val openPage: (String) -> Unit,
    /** true = chỉ truyền biến (trang dialog): item không chạy lệnh, lệnh do nút Xác nhận của dialog chạy. */
    val varsOnly: Boolean = false,
    /** Bộ chạy lệnh của app này: app phụ (type `subapp`) nạp env.sh / `[app] env` riêng nên không dùng chung với app chính. */
    val executor: ShellExecutor = ExecutorManager.current,
    /** Kho bí mật (type `password`) của app này; null = không có (thẻ khai báo `secrets` thì các biến để trống). */
    val secrets: SecretStore? = null,
    /** Kết quả các lệnh `-sh` (visible / readonly / lock). Dialog dùng chung bản của trang để không chạy lại. */
    val flags: ShellFlags = ShellFlags(store, scope) { executor.exec(it, FLAG_TIMEOUT_SEC) },
    /** Trang con theo khóa [pageKey] (thẻ `chat` lấy trang menu của nó). */
    val pageOf: (String) -> com.tool.script.config.SubPage? = { null },
) {
    var confirm by mutableStateOf<ConfirmRequest?>(null)

    /** Bản dùng trong dialog: cùng kho biến, nhưng item chỉ đổi biến, không chạy lệnh. */
    fun asVarsOnly() = RenderEnv(store, feedback, scope, openTab, openPage, varsOnly = true, executor = executor, secrets = secrets, flags = flags, pageOf = pageOf)

    /** `refresh` đã được gộp lúc đọc TOML thành các id và lệnh `-sh` trong cùng trang: đọc lại `get` và chạy lại `-sh` của chúng. */
    private fun refresh(item: Item) {
        if (item.refreshIds.isNotEmpty()) store.refresh(item.refreshIds)
        if (item.refreshSh.isNotEmpty()) flags.refresh(item.refreshSh)
    }

    /**
     * Chạy [command] của [item] với các biến trong kho cộng [extra]; hiện kết quả theo `shell`.
     * Có `confirm` thì hỏi trước. [onDone] chạy sau khi lệnh xong (kể cả lỗi).
     */
    fun run(
        item: Item,
        command: String?,
        extra: Map<String, String> = emptyMap(),
        /** true = nơi gọi đã hỏi `confirm` rồi. */
        skipConfirm: Boolean = false,
        /** Chạy đúng một lần khi lượt này kết thúc theo bất kỳ cách nào (xong, lỗi, bị hủy, không chạy được); dùng để dọn tệp tạm. */
        onEnd: () -> Unit = {},
        onDone: (ExecResult) -> Unit = {},
    ) {
        if (varsOnly) {
            onEnd()
            onDone(ExecResult(0, ""))
            return
        }
        // Lệnh xong thành công (hoặc item không có lệnh, chỉ đổi giá trị) thì làm mới theo `refresh` của item, sau onDone.
        val finish: (ExecResult) -> Unit = { result ->
            onDone(result)
            if (result.ok) refresh(item)
        }
        if (command.isNullOrBlank()) {
            finish(ExecResult(0, ""))
            onEnd()
            return
        }
        val notifies = item.shell == ShellMode.Banner || item.shell == ShellMode.Notice
        val action: () -> Unit = action@{
            // Lệnh demo `@crash` / `@crash-thread`: cố ý làm app crash để xem Trung tâm lỗi (xem crash/CrashDemo.kt).
            if (CrashDemo.trigger(command) || (notifies && feedback.isBusy(item))) {
                onEnd()
                return@action
            }
            val runId = if (notifies) feedback.beginRun(item) else 0
            val job = scope.launch {
                // Chỉ `script` của thẻ khai báo `secrets` được đọc bí mật (không áp cho get, desc-sh, visible-sh... hay lệnh khác).
                // Đọc vào biến môi trường của lệnh (script con cũng nhận được); giá trị thật bị thay bằng *** trong mọi đầu ra, nên `env` hay `echo` cũng không in ra màn hình.
                val secretRun = if (command == item.script && item.secrets.isNotEmpty()) secrets?.prepare(item.secrets) else null
                val mask = SecretMask(secretRun?.values.orEmpty())
                try {
                    val vars = store.snapshot() + extra
                    val body = if (secretRun != null && secretRun.prefix.isNotEmpty()) secretRun.prefix + "\n" + command else command
                    val full = ShellText.withEnv(body, vars)
                    val result = if (item.shell == ShellMode.Live || item.shell == ShellMode.Full) {
                        val entry = feedback.startLive(item.title, command, full = item.shell == ShellMode.Full, desc = item.desc)
                        // Nút Hủy của log toàn màn hình: hủy coroutine đang chạy lệnh này.
                        entry.cancelAction = { coroutineContext[Job]?.cancel() }
                        try {
                            executor.exec(full, item.timeoutSec) { chunk -> entry.append(mask.feed(chunk)) }
                                .also {
                                    mask.flush().takeIf { rest -> rest.isNotEmpty() }?.let { rest -> entry.append(rest) }
                                }
                                .masked(mask)
                                .also { entry.finish(it) }
                        } finally {
                            // Coroutine bị hủy giữa chừng (vd thoát ứng dụng) mà log chưa chốt: chốt là "Đã hủy", để log ẩn / thông báo không treo ở "Đang chạy".
                            if (entry.running) entry.cancel()
                        }
                    } else {
                        // Banner / Notice: đọc dòng `@progress N` để thanh tiến trình của banner hiện đúng %, giống log shell.
                        val onOutput: ((String) -> Unit)? = if (notifies) {
                            { chunk -> ShellText.parseProgress(chunk)?.let { feedback.setBannerProgress(runId, it / 100f) } }
                        } else {
                            null
                        }
                        executor.exec(full, item.timeoutSec, onOutput).masked(mask)
                    }
                    feedback.report(item, command, result, runId)
                    finish(result)
                } finally {
                    secretRun?.cleanup()
                    if (notifies) feedback.endRun(runId)
                }
            }
            job.invokeOnCompletion { onEnd() }
            if (notifies) feedback.attachJob(runId, job)
        }
        val message = if (skipConfirm) null else item.confirm
        if (message != null) confirm = ConfirmRequest(message, action) else action()
    }
}

/**
 * Item có được vẽ không: `visible` và `visible-sh` (có cả hai thì phải đúng cả hai). `visible-sh` chưa có kết quả
 * hoặc lệnh lỗi thì coi như hiện. Đọc kho biến và kết quả `-sh` nên tự vẽ lại khi chúng đổi.
 */
fun isShown(item: com.tool.script.config.Conditions, env: RenderEnv): Boolean {
    val visible = item.visible
    if (visible != null && !env.store.evaluate(visible)) return false
    val sh = item.visibleSh
    if (sh != null && env.flags.get(sh)?.on == false) return false
    return true
}

/**
 * Áp `title-sh` (dòng đầu của đầu ra) và `desc-sh` (cả đầu ra) lên [item]. Chưa có kết quả, lệnh lỗi hoặc in ra rỗng thì giữ
 * `title` / `desc` khai báo sẵn. Item không dùng hai khóa này được trả về nguyên bản (không sao chép).
 */
internal fun withShellText(item: Item, env: RenderEnv): Item {
    if (item.titleSh == null && item.descSh == null) return item
    val title = item.titleSh?.let { env.flags.text(it)?.lineSequence()?.firstOrNull { line -> line.isNotBlank() }?.trim() }
    val desc = item.descSh?.let { env.flags.text(it) }
    if (title == null && desc == null) return item
    return item.copy(title = title ?: item.title, desc = desc ?: item.desc)
}

/** `readonly` hoặc `readonly-sh` đúng thì item mờ và không bấm được. */
fun isReadonly(item: com.tool.script.config.Conditions, env: RenderEnv): Boolean {
    val cond = item.readonly
    if (cond != null && env.store.evaluate(cond)) return true
    val sh = item.readonlySh
    return sh != null && env.flags.get(sh)?.on == true
}

/** Item bị `lock` thì trả lý do ("" = dùng câu mặc định), không bị khóa thì null. */
fun lockMessage(item: com.tool.script.config.Conditions, env: RenderEnv): String? {
    val cond = item.lock
    if (cond != null && env.store.evaluate(cond)) return item.lockMsg.orEmpty()
    val sh = item.lockSh
    if (sh != null) {
        val result = env.flags.get(sh)
        if (result?.on == true) return result.message ?: item.lockMsg.orEmpty()
    }
    return null
}

/**
 * Vẽ một item. [parentReadonly] / [parentLock] là trạng thái kế thừa từ `[[group]]` chứa nó:
 * group `readonly` thì mọi con mờ; group `lock` thì bấm vào con nào cũng hiện lý do (lý do của con ưu tiên hơn).
 */
@Composable
fun ItemRenderer(rawItem: Item, env: RenderEnv, inGroup: Boolean = false, parentReadonly: Boolean = false, parentLock: String? = null) {
    // title-sh / desc-sh: thay title / desc bằng kết quả lệnh để mọi type và mọi chỗ dùng item.title (log, banner, dialog) đều đổi theo.
    val item = withShellText(rawItem, env)
    val readonly = parentReadonly || isReadonly(item, env)
    // readonly thắng lock: item mờ và không bấm được thì không cần hiện lý do.
    val lockMsg = if (readonly) null else (lockMessage(item, env) ?: parentLock)
    if (item.type == ItemType.Group) {
        GroupItem(item, env, readonly, lockMsg)
        return
    }
    // Item mờ khi readonly, hoặc khi banner của chính nó còn hiện (đang chạy tới hết đếm ngược 5 giây); item banner khác vẫn bấm được.
    val bannerBusy = (item.shell == ShellMode.Banner || item.shell == ShellMode.Notice) && env.feedback.isBusy(item)
    val enabled = !readonly && !bannerBusy
    val modifier = Modifier
        .fillMaxWidth()
        .alpha(if (enabled) 1f else 0.4f)
    // Tìm kiếm: chỉ chính item khớp nháy sáng (item trong group thì chỉ dòng đó, không phủ cả group và tiêu đề group).
    val flashing = LocalSearchFlash.current === rawItem
    val flash by animateFloatAsState(if (flashing) 1f else 0f, tween(if (flashing) 220 else 700), label = "searchFlash")
    val flashColor = MiuixTheme.colorScheme.primary
    val flashRadius = if (inGroup) 10.dp else 16.dp
    Box(
        Modifier.fillMaxWidth().drawWithContent {
            drawContent()
            if (flash > 0f) drawRoundRect(flashColor.copy(alpha = 0.22f * flash), cornerRadius = CornerRadius(flashRadius.toPx()))
        },
    ) {
        when (item.type) {
            ItemType.Text -> TextItem(item, modifier, inGroup)
            ItemType.Group -> Unit
            ItemType.Button -> ButtonItem(item, env, modifier, enabled, inGroup)
            ItemType.Switch -> SwitchItem(item, env, modifier, enabled, inGroup)
            ItemType.Input -> InputItem(item, env, modifier, enabled, inGroup)
            ItemType.Select ->
                if (item.multi) MultiSelectItem(item, env, modifier, enabled, inGroup) else SingleSelectItem(item, env, modifier, enabled, inGroup)
            ItemType.AppList -> AppListItem(item, env, modifier, enabled, inGroup)
            ItemType.File, ItemType.Folder -> PathItem(item, env, modifier, enabled, inGroup)
            ItemType.Dropdown -> DropdownItem(item, env, modifier, enabled, inGroup)
            ItemType.Slider -> SliderItem(item, env, modifier, enabled, inGroup)
            ItemType.Link -> LinkItem(item, env, modifier, enabled, inGroup)
            ItemType.SubApp -> SubAppItem(item, env, modifier, enabled, inGroup)
            ItemType.Url -> UrlItem(item, env, modifier, enabled, inGroup)
            ItemType.Terminal -> TerminalItem(item, modifier, enabled, inGroup)
            ItemType.Chat -> ChatItem(item, env, modifier, enabled, inGroup)
            ItemType.WebPage -> WebPageItem(item, env, modifier, enabled, inGroup)
            ItemType.Html -> HtmlCardItem(item, env, modifier, inGroup)
            ItemType.Checkbox -> CheckboxItem(item, env, modifier, enabled, inGroup)
            ItemType.Radio -> RadioItem(item, env, modifier, enabled, inGroup)
            ItemType.Progress -> ProgressItem(item, env, modifier, inGroup)
            ItemType.Password -> PasswordItem(item, env, modifier, enabled, inGroup)
            ItemType.Download -> DownloadItem(item, env, modifier, enabled, inGroup)
        }
        // Item bị lock: vẫn vẽ bình thường nhưng một lớp trong suốt nuốt mọi chạm và hiện snackbar lý do.
        if (lockMsg != null) {
            val message = lockMsg.ifBlank { stringResource(R.string.lock_default_msg) }
            val haptic = LocalHapticFeedback.current
            Box(
                Modifier
                    .matchParentSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                        env.feedback.showSnackbar(message)
                    },
            )
        }
    }
}

/** Đệm bên trong thẻ (từ mép thẻ tới nội dung), dùng cho mọi item: trái, phải 16dp, trên và dưới 12dp. */
internal val CardInsideMargin = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 12.dp)

/** Màu thẻ item: trong dialog ([LocalTranslucentCards]) là nền trong suốt nhẹ giống thẻ Cài đặt, ngoài dialog giữ nền đặc mặc định của Card. */
@Composable
internal fun itemCardColors() =
    if (LocalTranslucentCards.current) {
        CardDefaults.defaultColors(color = settingsCardColor(), contentColor = MiuixTheme.colorScheme.onSurface)
    } else {
        CardDefaults.defaultColors()
    }

/** Đường kẻ trong thẻ item: trong dialog ([LocalTranslucentCards]) dùng vạch nhạt của trang Cài đặt cho khớp màu thẻ, ngoài dialog giữ HorizontalDivider mặc định. Lề 16dp hai bên. */
@Composable
private fun ItemDivider() {
    if (LocalTranslucentCards.current) SettingsRowDivider() else HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
}

/**
 * Nền của một item. Item đứng riêng (ngoài group) có thẻ của mình;
 * item trong group không vẽ thẻ, vì cả group dùng chung một thẻ lớn (xem [GroupItem]).
 */
@Composable
private fun ItemSurface(modifier: Modifier, inGroup: Boolean, content: @Composable ColumnScope.() -> Unit) {
    if (inGroup) {
        Column(modifier) { content() }
    } else {
        Card(modifier, colors = itemCardColors()) { content() }
    }
}

/** Màu nền của `text` theo `style`; null = normal (không đổi nền). Cảnh báo dùng màu hổ phách riêng vì Miuix không có màu vàng. */
@Composable
private fun textAccent(level: TextLevel): Color? = when (level) {
    TextLevel.Normal -> null
    TextLevel.Info -> MiuixTheme.colorScheme.primary
    TextLevel.Warning -> if (MiuixTheme.colorScheme.surface.luminance() < 0.5f) Color(0xFFFFB74D) else Color(0xFFB26A00)
    TextLevel.Error -> MiuixTheme.colorScheme.error
}

/** Độ đậm của màu nền phủ lên hàng `text` có style (chồng lên nền thẻ nên dùng được cả giao diện thường lẫn kính). */
private const val TextLevelTintAlpha = 0.16f

/**
 * `password`: ô nhập một dòng giống `input` (có `script` thì có nút Chạy trong ô), chữ bị che, nút con mắt để hiện / ẩn.
 * Gõ tới đâu lưu mã hóa tới đó theo `id` ([SecretStore]) và chữ vẫn nằm trong ô (mở lại vẫn còn); xóa hết chữ thì xóa giá trị đã lưu.
 * Giá trị không đi qua kho biến. Trong dialog của `link` cũng lưu ngay (Hủy của dialog không hoàn tác).
 */
@Composable
private fun PasswordItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val id = item.id ?: return
    val secrets = env.secrets ?: return
    var draft by remember(id, secrets) { mutableStateOf(secrets.get(id).orEmpty()) }
    var visible by remember { mutableStateOf(false) }
    // Cùng id có thể được sửa ở nơi khác (trang và dialog): đọc lại khi kho đổi.
    val revision = secrets.revision
    LaunchedEffect(id, secrets, revision) {
        val stored = secrets.get(id).orEmpty()
        if (stored != draft) draft = stored
    }
    val focus = LocalFocusManager.current
    ItemSurface(modifier, inGroup) {
        Column(Modifier.padding(CardInsideMargin)) {
            TitleRow(item) { Text(item.title, style = MiuixTheme.textStyles.headline1) }
            item.desc?.let {
                Text(it, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MiuixTheme.textStyles.body2)
            }
            Spacer(Modifier.height(12.dp))
            AppTextField(
                value = draft,
                onValueChange = { text ->
                    val value = text.replace("\n", "").replace("\r", "")
                    if (value != draft) {
                        draft = value
                        if (value.isEmpty()) secrets.delete(id) else secrets.set(id, value)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                label = item.hint.orEmpty(),
                enabled = enabled,
                singleLine = true,
                insideMargin = TEXT_FIELD_MARGIN,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Nút Chạy chỉ có khi thẻ khai báo script (và không ở trong dialog).
                        val hasRun = !env.varsOnly && !item.script.isNullOrBlank()
                        // Vùng bấm vuông, icon ở giữa để hiệu ứng nhấn cân. Đứng một mình thì có nền; cạnh nút Chạy thì không nền.
                        Box(
                            modifier = Modifier
                                .padding(start = RUN_BUTTON_GAP_START, end = if (hasRun) 0.dp else RUN_BUTTON_GAP)
                                .size(RUN_BUTTON_HEIGHT)
                                .alpha(if (enabled) 1f else 0.4f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (hasRun) Color.Transparent else MiuixTheme.colorScheme.primary.copy(alpha = RUN_BUTTON_ALPHA))
                                .clickable(enabled = enabled) { visible = !visible },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                painter = painterResource(if (visible) R.drawable.ic_eye_off else R.drawable.ic_eye),
                                contentDescription = stringResource(if (visible) R.string.password_hide else R.string.password_show),
                                modifier = Modifier.size(22.dp),
                                tint = MiuixTheme.colorScheme.primary,
                            )
                        }
                        if (hasRun) InputRunButton(item, env, enabled, gapStart = EYE_RUN_GAP)
                    }
                },
            )
        }
    }
}

/** Nút Chạy nằm ngay trong ô nhập (`input`, `password`), sát mép phải. */
@Composable
private fun InputRunButton(item: Item, env: RenderEnv, enabled: Boolean, gapStart: Dp = RUN_BUTTON_GAP_START) {
    val onRun = withTapHaptic { env.run(item, item.script) }
    Box(
        modifier = Modifier
            .padding(start = gapStart, end = RUN_BUTTON_GAP)
            .height(RUN_BUTTON_HEIGHT)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(RoundedCornerShape(10.dp))
            .background(MiuixTheme.colorScheme.primary.copy(alpha = RUN_BUTTON_ALPHA))
            .clickable(enabled = enabled, onClick = onRun)
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.action_run),
            color = MiuixTheme.colorScheme.primary,
            style = MiuixTheme.textStyles.body2,
        )
    }
}

@Composable
private fun TextItem(item: Item, modifier: Modifier, inGroup: Boolean) {
    val accent = textAccent(item.textLevel)
    ItemSurface(modifier, inGroup) {
        // Có style: chỉ đổi màu nền hàng (trong group chỉ tô hàng này); chữ giữ nguyên màu.
        val tint = if (accent == null) Modifier else Modifier.fillMaxWidth().background(accent.copy(alpha = TextLevelTintAlpha))
        Box(tint) {
            BasicComponent(insideMargin = CardInsideMargin, title = item.title.takeIf { it.isNotBlank() }, summary = item.desc)
        }
    }
}

/** Cắt bớt phần hở phía trên tiêu đề group: khoảng cách thẻ giữa các mục là 16dp, cắt 12dp để tiêu đề cách thẻ phía trên 12dp. */
private val GroupTitleTrimTop = 12.dp

/** Dời tiêu đề group sang trái, để thẳng hàng với chữ trong thẻ. */
private val GroupTitleShiftLeft = 12.dp

/** Cắt bớt phần hở phía dưới tiêu đề group để tiêu đề sát thẻ của nó hơn. Tăng số này để sát hơn nữa. */
private val GroupTitleTrimBottom = 4.dp

@Composable
private fun GroupItem(item: Item, env: RenderEnv, readonly: Boolean, lockMsg: String?) {
    val children = item.children.filter { isShown(it, env) }
    if (children.isEmpty()) return // group trống (con bị ẩn hết) thì ẩn luôn cả tiêu đề
    Column {
        // Group không có title thì không vẽ tiêu đề, chỉ còn thẻ.
        if (item.title.isNotBlank()) {
            SmallTitle(
                text = item.title,
                modifier = Modifier.layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    val trim = GroupTitleTrimTop.roundToPx().coerceAtMost(placeable.height)
                    val shift = GroupTitleShiftLeft.roundToPx()
                    val trimBottom = GroupTitleTrimBottom.roundToPx().coerceAtMost((placeable.height - trim).coerceAtLeast(0))
                    layout(placeable.width, placeable.height - trim - trimBottom) { placeable.place(-shift, -trim) }
                },
            )
        }
        // Mọi item con gộp chung trong một thẻ lớn, tiêu đề dính sát thẻ.
        Card(Modifier.fillMaxWidth(), colors = itemCardColors()) {
            children.forEachIndexed { index, child ->
                ItemRenderer(child, env, inGroup = true, parentReadonly = readonly, parentLock = lockMsg)
                // Đường kẻ chỉ vẽ giữa hai item đang hiện: item cuối (kể cả khi các item sau bị ẩn) và group chỉ có một item thì bỏ qua.
                if (child.divider && index < children.lastIndex) {
                    ItemDivider()
                }
            }
        }
    }
}

@Composable
private fun ButtonItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            endActions = { EndIcon(AppIcons.BarRun) },
            enabled = enabled,
            onClick = withTapHaptic { env.run(item, item.script) },
        )
    }
}

// download: bấm hàng (hoặc "Tải" / "Thử lại") thì tải rồi chạy `script`; đang tải thì có thanh tiến trình và nút Hủy.
@Composable
private fun DownloadItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val context = LocalContext.current.applicationContext
    val state = Downloads.state(env, item)
    val phase = state?.phase
    val idle = phase == null || phase == DownloadPhase.Failed
    val start = withTapHaptic {
        val begin = { Downloads.start(context, env, item) }
        val message = item.confirm
        if (message != null) env.confirm = ConfirmRequest(message, begin) else begin()
    }
    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            enabled = enabled,
            endActions = {
                if (phase == DownloadPhase.Downloading) {
                    state?.progress?.let {
                        Text(
                            "${(it * 100).roundToInt()}%",
                            modifier = Modifier.align(Alignment.CenterVertically).padding(end = 8.dp),
                            color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                            style = MiuixTheme.textStyles.body2,
                        )
                    }
                    TextButton(text = stringResource(R.string.action_cancel), onClick = { Downloads.cancel(env, item) })
                } else {
                    Text(
                        stringResource(
                            when (phase) {
                                DownloadPhase.Running -> R.string.download_running
                                DownloadPhase.Failed -> R.string.download_retry
                                else -> R.string.download_start
                            },
                        ),
                        modifier = Modifier.align(Alignment.CenterVertically),
                        color = if (phase == DownloadPhase.Failed) MiuixTheme.colorScheme.error else MiuixTheme.colorScheme.primary,
                        style = MiuixTheme.textStyles.body2,
                    )
                }
            },
            onClick = if (idle) start else null,
        )
        if (phase == DownloadPhase.Downloading) {
            LinearProgressIndicator(
                progress = state?.progress,
                modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
            )
        }
    }
}

@Composable
private fun SwitchItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    // Bấm cả hàng (tiêu đề / mô tả) cũng đổi trạng thái; bấm trực tiếp vào công tắc thì dùng rung riêng của Switch.
    BinaryItem(item, env, modifier, enabled, inGroup, rowClickable = true, hapticOnControl = false) { checked, isEnabled, onChange ->
        // Màu động: nút tròn lúc tắt bị Miuix pha xám, trông như bị khóa; dùng màu chủ đạo nhạt cho sáng hơn.
        val colors = if (LocalMonetEnabled.current) {
            SwitchDefaults.switchColors(uncheckedThumbColor = MiuixTheme.colorScheme.primary.copy(alpha = 0.6f))
        } else {
            SwitchDefaults.switchColors()
        }
        Switch(checked = checked, enabled = isEnabled, onCheckedChange = onChange, colors = colors)
    }
}

/** Giống switch (on / off / get) nhưng hiện ô tick; bấm cả hàng cũng đổi trạng thái. */
@Composable
private fun CheckboxItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    BinaryItem(item, env, modifier, enabled, inGroup, rowClickable = true) { checked, isEnabled, onChange ->
        Checkbox(
            state = if (checked) ToggleableState.On else ToggleableState.Off,
            enabled = isEnabled,
            colors = appCheckboxColors(),
            onClick = { onChange(!checked) },
        )
    }
}

/**
 * Khung chung cho item bật / tắt: giá trị lấy từ file đã lưu (xem Boot), chạy `on` / `off`, chỉ đổi trạng thái khi lệnh thành công.
 * `get` là tùy chọn: có khai báo thì vẫn chạy lúc item xuất hiện và ghi đè giá trị (rồi được lưu lại như mọi lần đổi).
 */
@Composable
private fun BinaryItem(
    item: Item,
    env: RenderEnv,
    modifier: Modifier,
    enabled: Boolean,
    inGroup: Boolean,
    rowClickable: Boolean,
    hapticOnControl: Boolean = true,
    control: @Composable (checked: Boolean, enabled: Boolean, onChange: (Boolean) -> Unit) -> Unit,
) {
    val id = item.id ?: return
    val checked = env.store[id] == "1"
    val haptic = LocalHapticFeedback.current

    // Tùy chọn: có `get` thì đọc trạng thái thật bằng shell khi item xuất hiện lần đầu (bản đo của dialog không đọc; đọc lỗi thì lần hiện sau đọc lại).
    LaunchedEffect(id, env.store.refreshVersion(id)) {
        val get = item.get
        if (env.varsOnly || get.isNullOrBlank() || !env.store.claimFetch(id)) return@LaunchedEffect
        var done = false
        try {
            val before = env.store[id]
            val result = env.executor.exec(ShellText.silenceStderr(ShellText.withEnv(get, env.store.snapshot())), item.timeoutSec ?: GET_TIMEOUT_SEC)
            if (result.ok) {
                done = true
                val out = result.output.trim().lowercase()
                // Người dùng đã đổi giá trị trong lúc chờ thì không ghi đè.
                if (env.store[id] == before) env.store[id] = if (out == "1" || out == "true" || out == "on") "1" else "0"
            }
        } finally {
            if (!done) env.store.releaseFetch(id)
        }
    }

    val apply: (Boolean) -> Unit = { newValue ->
        val value = if (newValue) "1" else "0"
        val command = item.script
        // Chỉ đổi trạng thái khi lệnh thành công (hoặc item không có lệnh).
        env.run(item, command, mapOf(id to value)) { result ->
            if (result.ok) env.store[id] = value
        }
    }
    // Bấm vào hàng: rung rồi đổi trạng thái.
    val change: (Boolean) -> Unit = { newValue ->
        haptic.performHapticFeedback(if (newValue) HapticFeedbackType.ToggleOn else HapticFeedbackType.ToggleOff)
        apply(newValue)
    }

    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            enabled = enabled,
            endActions = { control(checked, enabled, if (hapticOnControl) change else apply) },
            onClick = if (rowClickable) ({ change(!checked) }) else null,
        )
    }
}

/** Chọn một trong nhiều `options` nhưng hiện sẵn tất cả lựa chọn, mỗi dòng một nút tròn. */
@Composable
private fun RadioItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val id = item.id ?: return
    val current = env.store[id]
    val haptic = LocalHapticFeedback.current
    ItemSurface(modifier, inGroup) {
        BasicComponent(insideMargin = CardInsideMargin, title = item.title, summary = item.desc, enabled = enabled, startAction = itemIcon(item))
        // Đường kẻ ngăn cách giữa tiêu đề và danh sách lựa chọn
        if (item.options.isNotEmpty()) {
            ItemDivider()
        }
        item.options.forEach { option ->
            val select = {
                if (option.value != current) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                env.run(item, item.script, mapOf(id to option.value)) { result ->
                    if (result.ok) env.store[id] = option.value
                }
            }
            BasicComponent(
                insideMargin = CardInsideMargin,
                title = option.label,
                enabled = enabled,
                endActions = {
                    RadioDot(selected = option.value == current)
                },
                onClick = { select() },
            )
        }
    }
}

/** Thanh tiến trình chỉ để xem: đọc giá trị (số trong khoảng min..max) từ lệnh `get` khi item xuất hiện. */
@Composable
private fun ProgressItem(item: Item, env: RenderEnv, modifier: Modifier, inGroup: Boolean) {
    val id = item.id ?: return

    LaunchedEffect(id, env.store.refreshVersion(id)) {
        val get = item.get
        if (env.varsOnly || get.isNullOrBlank() || !env.store.claimFetch(id)) return@LaunchedEffect
        var done = false
        try {
            val result = env.executor.exec(ShellText.silenceStderr(ShellText.withEnv(get, env.store.snapshot())), item.timeoutSec ?: GET_TIMEOUT_SEC)
            val number = result.output.trim().toFloatOrNull()
            if (result.ok && number != null && number.isFinite()) {
                done = true
                env.store[id] = formatNumber(number.coerceIn(item.min, item.max))
            }
        } finally {
            if (!done) env.store.releaseFetch(id)
        }
    }

    val value = (env.store[id].toFloatOrNull() ?: item.min).coerceIn(item.min, item.max)
    val fraction = if (item.max > item.min) (value - item.min) / (item.max - item.min) else 0f

    ItemSurface(modifier, inGroup) {
        Column(Modifier.padding(CardInsideMargin)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ItemIconInline(item)
                Text(item.title, modifier = Modifier.weight(1f), style = MiuixTheme.textStyles.headline1)
                Text(
                    "${(fraction * 100).roundToInt()}%",
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    style = MiuixTheme.textStyles.body2,
                )
            }
            item.desc?.let {
                Text(it, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MiuixTheme.textStyles.body2)
            }
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(progress = fraction, modifier = Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun InputItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val id = item.id ?: return
    ItemSurface(modifier, inGroup) {
        Column(Modifier.padding(CardInsideMargin)) {
            TitleRow(item) { Text(item.title, style = MiuixTheme.textStyles.headline1) }
            item.desc?.let {
                Text(it, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MiuixTheme.textStyles.body2)
            }
            Spacer(Modifier.height(12.dp))
            AppTextField(
                value = env.store[id],
                onValueChange = { env.store[id] = it },
                modifier = Modifier.fillMaxWidth(),
                label = item.hint.orEmpty(),
                enabled = enabled,
                // Nhập chữ: xuống dòng được (tối đa INPUT_MAX_LINES dòng rồi cuộn trong ô); nhập số vẫn một dòng.
                singleLine = item.numberInput,
                maxLines = if (item.numberInput) 1 else INPUT_MAX_LINES,
                insideMargin = TEXT_FIELD_MARGIN,
                keyboardOptions = KeyboardOptions(
                    keyboardType = if (item.numberInput) KeyboardType.Number else KeyboardType.Text,
                ),
                // Nút Chạy nằm ngay trong ô nhập, sát mép phải (trang dialog không có nút).
                trailingIcon = if (env.varsOnly || item.script.isNullOrBlank()) null else {
                    { InputRunButton(item, env, enabled) }
                },
            )
        }
    }
}

// Chọn nhiều: hàng hiện các mục đã chọn; hộp thoại (hoặc toàn màn hình khi từ 6 mục) có ô tích, bấm Xác nhận mới lưu và chạy `script` (chỉ khi có thay đổi).
@Composable
private fun MultiSelectItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val id = item.id ?: return
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var draft by remember { mutableStateOf(emptySet<String>()) }
    val haptic = LocalHapticFeedback.current
    val current = env.store[id]
    val currentSet = current.split(item.separator).map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    val selectedCount = item.options.count { it.value in currentSet }
    val summary = if (selectedCount == 0) stringResource(R.string.selection_none) else stringResource(R.string.selection_count, selectedCount)

    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            enabled = enabled,
            endActions = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        summary,
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        style = MiuixTheme.textStyles.body2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 160.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    UpDownIcon()
                }
            },
            onClick = withTapHaptic {
                draft = currentSet
                showDialog = true
            },
        )
    }
    // Từ FULLSCREEN_MIN_OPTIONS mục trở lên: chọn toàn màn hình (có ô tìm và Chọn tất cả); ít hơn thì hộp thoại nhỏ.
    val fullScreen = item.options.size >= FULLSCREEN_MIN_OPTIONS
    SelectFullScreenSlot(
        show = fullScreen && showDialog,
        title = item.title,
        desc = item.desc,
        options = item.options,
        multi = true,
        selected = currentSet,
        instant = env.varsOnly,
        onDismiss = { showDialog = false },
        onConfirm = { chosen ->
            if (!env.varsOnly) showDialog = false
            val newValue = item.options.filter { it.value in chosen }.joinToString(item.separator) { it.value }
            if (newValue != current) {
                env.run(item, item.script, mapOf(id to newValue)) { result ->
                    if (result.ok) env.store[id] = newValue
                }
            }
        },
    )
    BlurDialog(show = showDialog && !fullScreen, title = item.title, onDismissRequest = { showDialog = false }, autoBottomMargin = true) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item.options.chunked(item.columns).forEach { rowOptions ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowOptions.forEach { option ->
                        // Trong dialog: không có Xác nhận, đổi là ghi vào biến ngay (Hủy của dialog khôi phục).
                        val checked = option.value in (if (env.varsOnly) currentSet else draft)
                        val toggle = {
                            haptic.performHapticFeedback(if (checked) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn)
                            val next = if (checked) draft - option.value else draft + option.value
                            draft = next
                            if (env.varsOnly) env.store[id] = item.options.filter { it.value in next }.joinToString(item.separator) { it.value }
                        }
                        // 1 cột: không nền (chỉ chữ + ô tích); 2 cột: giữ thẻ có nền như cũ.
                        ChoiceCard(option.label, checked, toggle, Modifier.weight(1f), framed = item.columns > 1)
                    }
                    repeat(item.columns - rowOptions.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            if (!env.varsOnly) Spacer(Modifier.height(8.dp))
            if (!env.varsOnly) Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                DialogButton(text = stringResource(R.string.action_cancel), onClick = { showDialog = false }, modifier = Modifier.weight(1f))
                DialogButton(
                    text = stringResource(R.string.action_confirm),
                    modifier = Modifier.weight(1f),
                    primary = true,
                    onClick = {
                        showDialog = false
                        val newValue = item.options.filter { it.value in draft }.joinToString(item.separator) { it.value }
                        if (newValue != current) {
                            env.run(item, item.script, mapOf(id to newValue)) { result ->
                                if (result.ok) env.store[id] = newValue
                            }
                        }
                    },
                )
            }
        }
    }
}

/**
 * Một lựa chọn dạng thẻ trong hộp thoại `select`: thẻ bo góc không viền, chữ bên trái,
 * ô tích bên phải. Khung luôn là nền xám nhạt (kể cả khi đã chọn); mục đã chọn chỉ đổi chữ sang màu chủ đạo.
 * [framed] = false: bỏ nền, chỉ còn chữ và ô tích / nút tròn; dùng khi 1 cột. [radio] = true (chọn một): nút tròn thay ô tích, dòng đã chọn đổi chữ sang màu chủ đạo.
 */
@Composable
private fun ChoiceCard(
    label: String,
    checked: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    framed: Boolean = true,
    radio: Boolean = false,
) {
    val shape = RoundedCornerShape(12.dp)
    val primary = MiuixTheme.colorScheme.primary
    // Giao diện kính: khung dùng nền thẻ kính của Miuix (GlassCardDefaults).
    val unselected = if (LocalGlassEnabled.current) GlassCardDefaults.color() else MiuixTheme.colorScheme.onSurface.copy(alpha = UNSELECTED_ALPHA)
    Row(
        modifier = modifier
            .clip(shape)
            .background(
                // Khung luôn giữ màu lúc chưa chọn; mục đã chọn chỉ đổi màu chữ.
                if (framed) unselected else Color.Transparent,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            // Mục đã chọn (chọn nhiều hoặc chọn một, 1 hoặc 2 cột) đổi chữ sang màu chủ đạo.
            color = if (checked) primary else MiuixTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.width(8.dp))
        if (radio) {
            RadioDot(selected = checked)
        } else {
            Checkbox(
                state = if (checked) ToggleableState.On else ToggleableState.Off,
                colors = appCheckboxColors(),
                onClick = onClick,
            )
        }
    }
}

// Danh sách app: hàng hiện số app đã chọn (`multi = true`) hoặc tên app đang chọn (`multi = false`); bấm mở màn hình chọn toàn màn hình
// (luôn toàn màn hình, có ô tìm theo tên hoặc package, mỗi dòng có icon). Danh sách package do lệnh `get` in ra, chạy lại mỗi lần mở.
// Có package thì màn hình mở ngay với các dòng khung xương, tên app đọc dần (nhóm 25) và thay đúng vị trí khung xương; đọc xong thì sắp theo tên.
// Bấm Xác nhận mới lưu và chạy `script` (chỉ khi có thay đổi).
@Composable
private fun AppListItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val id = item.id ?: return
    val context = LocalContext.current
    // showPicker: đã bấm hàng (đang chạy `options-sh` hoặc màn hình đang mở); opened: màn hình chọn đang hiện. Hàng bên ngoài không hiện chữ đang tải, chỉ trong màn hình chọn.
    var showPicker by rememberSaveable { mutableStateOf(false) }
    var opened by rememberSaveable { mutableStateOf(false) }
    val live = remember { LiveOptions() }
    val current = env.store[id]
    val currentSet = current.split(item.separator).map { it.trim() }.filter { it.isNotEmpty() }.toSet()
    // Chọn một: tên app (không còn cài thì hiện package). Chỉ một lần gọi PackageManager cho một package nên chạy thẳng trong khi vẽ.
    val singleLabel = remember(current, item.multi) {
        if (item.multi || current.isEmpty()) null else InstalledApps.label(context, current) ?: current
    }
    val summary = when {
        !item.multi -> singleLabel ?: stringResource(R.string.selection_none)
        currentSet.isEmpty() -> stringResource(R.string.selection_none)
        else -> stringResource(R.string.selection_count, currentSet.size)
    }

    LaunchedEffect(showPicker) {
        if (!showPicker) {
            opened = false
            live.options = emptyList()
            live.loading = false
            return@LaunchedEffect
        }
        // Danh sách package do lệnh `get` in ra (mỗi dòng một package); biến của các item (`$id`) dùng được trong lệnh.
        val command = ShellText.withEnv(item.optionsSh.orEmpty(), env.store.snapshot())
        val result = InstalledApps.loadPackages(context, command, item.timeoutSec ?: InstalledApps.DEFAULT_TIMEOUT_SEC, env.executor)
        if (result.error != null || result.packages.isEmpty()) {
            val message = result.error?.let { context.getString(R.string.applist_get_failed, it) } ?: context.getString(R.string.applist_empty)
            env.feedback.showSnackbar(message)
            showPicker = false
            return@LaunchedEffect
        }
        // Mở ngay với khung xương rồi đọc tên theo nhóm; mỗi nhóm xong thì app thật thay đúng vị trí khung xương của nó.
        live.options = result.packages.map { SelectOption(it, it, app = true, placeholder = true) }
        live.loading = true
        opened = true
        val resolved = HashMap<String, SelectOption>()
        for (chunk in result.packages.chunked(APPLIST_CHUNK)) {
            InstalledApps.labelsOf(context, chunk).forEach { resolved[it.value] = it }
            live.options = live.options.map { resolved[it.value] ?: it }
        }
        live.options = live.options.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        live.loading = false
    }

    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            enabled = enabled,
            endActions = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        summary,
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        style = MiuixTheme.textStyles.body2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 160.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    UpDownIcon()
                }
            },
            onClick = withTapHaptic { showPicker = true },
        )
    }
    SelectFullScreenSlot(
        show = opened,
        title = item.title,
        desc = item.desc,
        options = emptyList(),
        live = live,
        multi = item.multi,
        selected = if (item.multi) currentSet else setOf(current),
        instant = env.varsOnly,
        onDismiss = { showPicker = false },
        onConfirm = { chosen ->
            if (!item.multi || !env.varsOnly) showPicker = false
            // Chọn nhiều: theo thứ tự danh sách app; package đã gỡ không còn trong danh sách nên bị bỏ khi xác nhận.
            val newValue = if (item.multi) {
                live.options.filter { it.value in chosen }.joinToString(item.separator) { it.value }
            } else {
                chosen.firstOrNull() ?: current
            }
            if (newValue != current) {
                env.run(item, item.script, mapOf(id to newValue)) { result ->
                    if (result.ok) env.store[id] = newValue
                }
            }
        },
    )
}

// file / folder: ô nhập đường dẫn với một nút mở trình quản lý tệp (FilePicker.kt). Chọn xong (Xác nhận) thì chạy `script` luôn,
// $id là đường dẫn (nhiều mục nối bằng separator); có `confirm` thì hỏi xác nhận trước khi chạy. Gõ tay vào ô chỉ lưu giá trị.
@Composable
private fun PathItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val id = item.id ?: return
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val current = env.store[id]
    ItemSurface(modifier, inGroup) {
        Column(Modifier.padding(CardInsideMargin)) {
            TitleRow(item) { Text(item.title, style = MiuixTheme.textStyles.headline1) }
            item.desc?.let {
                Text(it, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MiuixTheme.textStyles.body2)
            }
            Spacer(Modifier.height(12.dp))
            AppTextField(
                value = current,
                onValueChange = { env.store[id] = it },
                modifier = Modifier.fillMaxWidth(),
                label = item.hint ?: stringResource(if (item.type == ItemType.Folder) R.string.path_hint_folder else R.string.path_hint_file),
                enabled = enabled,
                singleLine = !item.multi,
                insideMargin = TEXT_FIELD_MARGIN,
                trailingIcon = {
                    val open = withTapHaptic { showPicker = true }
                    Box(
                        modifier = Modifier
                            .padding(start = RUN_BUTTON_GAP_START, end = RUN_BUTTON_GAP)
                            .size(RUN_BUTTON_HEIGHT)
                            .alpha(if (enabled) 1f else 0.4f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MiuixTheme.colorScheme.primary.copy(alpha = RUN_BUTTON_ALPHA))
                            .clickable(enabled = enabled, onClick = open),
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = Util.iconModel(if (item.type == ItemType.Folder) AppIcons.BarFolder else AppIcons.BarFile),
                            contentDescription = null,
                            modifier = Modifier.size(22.dp),
                            colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.primary),
                        )
                    }
                },
            )
        }
    }
    FilePickerSlot(
        show = showPicker,
        title = item.title,
        folder = item.type == ItemType.Folder,
        multi = item.multi,
        ext = item.ext,
        start = item.start ?: "/sdcard",
        separator = item.separator,
        current = current,
        onDismiss = { showPicker = false },
        onConfirm = { newValue ->
            showPicker = false
            env.run(item, item.script, mapOf(id to newValue)) { result ->
                if (result.ok) env.store[id] = newValue
            }
        },
    )
}

// Chọn một: hàng hiện mục đang chọn. Hộp nhỏ (dưới 6 mục): chạm mục là lưu và chạy `script` luôn (chỉ khi có thay đổi), không có nút. Toàn màn hình (từ 6 mục, có ô tìm): chọn rồi bấm Xác nhận mới lưu và chạy.
@Composable
private fun SingleSelectItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val id = item.id ?: return
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var draft by remember { mutableStateOf("") }
    val haptic = LocalHapticFeedback.current
    val current = env.store[id]
    val label = item.options.firstOrNull { it.value == current }?.label ?: current

    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            enabled = enabled,
            endActions = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        label,
                        color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                        style = MiuixTheme.textStyles.body2,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 160.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    UpDownIcon()
                }
            },
            onClick = withTapHaptic {
                draft = current
                showDialog = true
            },
        )
    }
    // Từ FULLSCREEN_MIN_OPTIONS mục trở lên: chọn toàn màn hình (có ô tìm); ít hơn thì hộp thoại nhỏ.
    val fullScreen = item.options.size >= FULLSCREEN_MIN_OPTIONS
    SelectFullScreenSlot(
        show = fullScreen && showDialog,
        title = item.title,
        desc = item.desc,
        options = item.options,
        multi = false,
        selected = setOf(current),
        instant = env.varsOnly,
        onDismiss = { showDialog = false },
        onConfirm = { chosen ->
            showDialog = false
            val newValue = chosen.firstOrNull() ?: current
            if (newValue != current) {
                env.run(item, item.script, mapOf(id to newValue)) { result ->
                    if (result.ok) env.store[id] = newValue
                }
            }
        },
    )
    BlurDialog(show = showDialog && !fullScreen, title = item.title, onDismissRequest = { showDialog = false }, autoBottomMargin = true) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item.options.chunked(item.columns).forEach { rowOptions ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowOptions.forEach { option ->
                        val selected = option.value == draft
                        val pick = {
                            if (!selected) haptic.performHapticFeedback(HapticFeedbackType.SegmentTick)
                            draft = option.value
                            // Hộp nhỏ: chạm là chọn luôn và đóng, không có Hủy / Xác nhận (chạm ra ngoài hoặc Back để thoát).
                            // Trong dialog thì chỉ ghi biến (Hủy của dialog khôi phục); ngoài dialog chạy `script` nếu giá trị đổi.
                            showDialog = false
                            if (option.value != current) {
                                env.run(item, item.script, mapOf(id to option.value)) { result ->
                                    if (result.ok) env.store[id] = option.value
                                }
                            }
                        }
                        ChoiceCard(option.label, selected, pick, Modifier.weight(1f), framed = item.columns > 1, radio = true)
                    }
                    repeat(item.columns - rowOptions.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** Icon bên trái của item (`icon` trong TOML): cỡ `icon_size`, tô màu theme nếu `icon_tint` bật, tắt thì giữ màu ảnh. */
@Composable
private fun ItemIconImage(item: Item, icon: String, balanceEnd: Boolean = true) {
    // Ô chứa icon rộng cố định tối thiểu 24dp và căn giữa: icon nhỏ/lớn đều cùng một trục,
    // chữ bên phải không bị xô lệch giữa các hàng. Miuix chỉ chừa khoảng cách nhỏ ở bên phải
    // startAction trong khi bên trái có padding 16dp của hàng, nên bù thêm 8dp ở đây cho cân.
    val slot = maxOf(item.iconSize, 24f).dp
    Box(
        modifier = Modifier
            .padding(end = if (balanceEnd) 8.dp else 0.dp)
            .size(slot),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = Util.iconModel(icon),
            contentDescription = null,
            modifier = Modifier.size(item.iconSize.dp),
            colorFilter = if (item.iconTint) ColorFilter.tint(MiuixTheme.colorScheme.onSurface) else null,
        )
    }
}

private fun itemIcon(item: Item): (@Composable () -> Unit)? =
    item.icon?.let { icon -> { ItemIconImage(item, icon) } }

/** Icon đứng trước tiêu đề cho các item tự dựng bố cục (input, slider, progress). */
@Composable
private fun ItemIconInline(item: Item) {
    val icon = item.icon ?: return
    ItemIconImage(item, icon, balanceEnd = false)
    Spacer(Modifier.width(12.dp))
}

@Composable
private fun TitleRow(item: Item, title: @Composable () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        ItemIconInline(item)
        title()
    }
}

// Nút tròn của radio / select chọn một: đĩa tròn đặc, chọn rồi thì nền màu chủ đạo và có chấm trắng ở giữa, chưa chọn thì đĩa xám.
private val RADIO_SIZE = 28.dp
private val RADIO_DOT_SIZE = 12.dp

/** Chỉ để hiển thị: bấm đã do cả hàng xử lý (dùng chung cho `radio`, hộp thoại và màn hình chọn một). */
@Composable
internal fun RadioDot(selected: Boolean) {
    val background by animateColorAsState(
        if (selected) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface.copy(alpha = 0.2f),
        label = "radioBackground",
    )
    val dot by animateDpAsState(if (selected) RADIO_DOT_SIZE else 0.dp, label = "radioDot")
    Box(
        modifier = Modifier.size(RADIO_SIZE).clip(CircleShape).background(background),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(dot).clip(CircleShape).background(Color.White))
    }
}

/** Icon nhỏ ở cuối hàng (bên phải), tô màu phụ của theme; mỗi type có icon riêng (trừ `text`). */
@Composable
private fun EndIcon(icon: String) {
    AsyncImage(
        model = Util.iconModel(icon),
        contentDescription = null,
        modifier = Modifier.size(20.dp),
        colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurfaceVariantActions),
    )
}

/** Icon mũi tên lên/xuống (icons/bar_updown.svg) ở cuối hàng chọn giá trị: dùng chung cho `select` và `dropdown`. */
@Composable
private fun UpDownIcon() = EndIcon(AppIcons.BarUpDown)

/** Bo góc menu dropdown kính (thư viện mặc định 24dp, giữ 16dp như menu phẳng). */
private val GlassDropdownCorner = 16.dp

/** Thời gian chờ hiệu ứng đóng của menu kính chạy xong trước khi gỡ popup khỏi Scaffold gốc. */
private const val GlassDropdownExitMillis = 450L

/**
 * Hàng dropdown dạng kính: dựng bằng [GlassDropdownPopup] (không dùng GlassDropdownPreference vì thư viện cố định bo 24dp),
 * popup vẽ ở lớp popup của Scaffold gốc, neo theo giá trị đang chọn, bo [GlassDropdownCorner].
 */
@Composable
private fun GlassDropdownRow(item: Item, current: String, enabled: Boolean, backdrop: Backdrop?, onSelect: (SelectOption) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    // Chỉ giữ tọa độ của hàng; vị trí trong cửa sổ đọc LÚC BẤM. onGloballyPositioned không chạy lại khi hàng bị dịch bằng hiệu ứng vẽ (dialog full màn trượt lên, trang Cài đặt trượt vào) nên vị trí lưu sẵn sẽ lệch.
    var rowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val anchor = rememberGlassPopupAnchor()
    val haptic = LocalHapticFeedback.current
    val actualEnabled = enabled && item.options.isNotEmpty()
    val actionColor = if (actualEnabled) MiuixTheme.colorScheme.onSurfaceVariantActions else MiuixTheme.colorScheme.disabledOnSecondaryVariant
    val selectedIndex = item.options.indexOfFirst { it.value == current }

    BasicComponent(
        modifier = Modifier
            .glassPopupAnchorRow(anchor)
            .onGloballyPositioned { coords ->
                rowCoords = coords
                // Menu đang mở: theo vị trí hàng liên tục như Miuix (trackBounds) nên xoay màn hình / đổi kích thước vẫn đúng neo, không cần đóng menu.
                if (mounted.value && coords.isAttached) rowBounds = coords.boundsInWindow()
            },
        insideMargin = CardInsideMargin,
        title = item.title,
        summary = item.desc,
        startAction = itemIcon(item),
        endActions = {
            Row(modifier = Modifier.glassPopupAnchorValue(anchor), verticalAlignment = Alignment.CenterVertically) {
                val value = item.options.getOrNull(selectedIndex)?.label
                if (!value.isNullOrEmpty()) {
                    Text(
                        text = value,
                        modifier = Modifier.padding(end = 8.dp).weight(1f, fill = false),
                        color = actionColor,
                        style = MiuixTheme.textStyles.body2,
                        textAlign = TextAlign.End,
                    )
                }
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
        onClick = {
            rowCoords?.takeIf { it.isAttached }?.let { rowBounds = it.boundsInWindow() }
            mounted.value = true
            expanded = true
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        },
        role = Role.DropdownList,
        holdDownState = mounted.value,
        enabled = actualEnabled,
    )

    LaunchedEffect(expanded) {
        if (!expanded && mounted.value) {
            delay(GlassDropdownExitMillis)
            if (!expanded) mounted.value = false
        }
    }
    if (!mounted.value) return

    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
    ) {
        Box(Modifier.fillMaxSize()) {
            GlassDropdownPopup(
                show = expanded && actualEnabled,
                onDismissRequest = { expanded = false },
                anchorBounds = rowBounds,
                backdrop = backdrop,
                anchor = anchor,
                cornerRadius = GlassDropdownCorner,
            ) {
                item.options.forEachIndexed { index, option ->
                    GlassPopupItem(
                        text = option.label,
                        selected = selectedIndex == index,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            expanded = false
                            onSelect(option)
                        },
                    )
                }
            }
        }
    }
}

/**
 * Chọn một trong `options` bằng menu thả xuống ngay dưới hàng (không dùng hộp thoại):
 * bên phải hiện giá trị đang chọn kèm mũi tên lên/xuống; mục đang chọn nổi nền, có dấu tích bên phải.
 * Bật Giao diện kính thì hàng và menu là bản kính ([GlassDropdownRow]).
 */
@Composable
private fun DropdownItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val id = item.id ?: return
    val current = env.store[id]

    if (LocalGlassEnabled.current) {
        ItemSurface(modifier, inGroup) {
            GlassDropdownRow(item, current, enabled, LocalGlassBackdrop.current) { option ->
                env.run(item, item.script, mapOf(id to option.value)) { result ->
                    if (result.ok) env.store[id] = option.value
                }
            }
        }
        return
    }

    var expanded by remember { mutableStateOf(false) }
    var holdDown by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val selectedIndex = item.options.indexOfFirst { it.value == current }
    val label = item.options.getOrNull(selectedIndex)?.label ?: current
    val actualEnabled = enabled && item.options.isNotEmpty()
    val actionColor = if (actualEnabled) MiuixTheme.colorScheme.onSurfaceVariantActions else MiuixTheme.colorScheme.disabledOnSecondaryVariant

    // Dựng giống OverlayDropdownPreference của Miuix: cụm giá trị + mũi tên ở cuối hàng, menu là DropdownImpl trong ListPopupColumn.
    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            enabled = actualEnabled,
            endActions = {
                if (label.isNotEmpty()) {
                    Text(
                        text = label,
                        modifier = Modifier.padding(end = 8.dp).align(Alignment.CenterVertically).weight(1f, fill = false),
                        fontSize = MiuixTheme.textStyles.body2.fontSize,
                        color = actionColor,
                        textAlign = TextAlign.End,
                    )
                }
                DropdownArrowEndAction(actionColor = actionColor)
                // Popup đặt trong endActions (sau cụm giá trị + mũi tên) như Miuix: lấy cụm đó làm điểm neo, mép phải menu thẳng với mũi tên.
                OverlayListPopup(
                    show = expanded,
                    alignment = PopupPositionProvider.Align.End,
                    onDismissRequest = { expanded = false },
                    onDismissFinished = { holdDown = false },
                ) {
                    ListPopupColumn {
                        item.options.forEachIndexed { index, option ->
                            DropdownImpl(
                                text = option.label,
                                optionSize = item.options.size,
                                isSelected = index == selectedIndex,
                                index = index,
                                onSelectedIndexChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    expanded = false
                                    env.run(item, item.script, mapOf(id to option.value)) { result ->
                                        if (result.ok) env.store[id] = option.value
                                    }
                                },
                            )
                        }
                    }
                }
            },
            onClick = {
                if (actualEnabled) {
                    holdDown = true
                    expanded = !expanded
                    if (expanded) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                }
            },
            role = Role.DropdownList,
            holdDownState = holdDown,
        )
    }
}

@Composable
private fun SliderItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val id = item.id ?: return
    val value = (env.store[id].toFloatOrNull() ?: item.min).coerceIn(item.min, item.max)
    val steps = (((item.max - item.min) / item.step).roundToInt() - 1).coerceAtLeast(0)
    val haptic = LocalHapticFeedback.current

    ItemSurface(modifier, inGroup) {
        Column(Modifier.padding(CardInsideMargin)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ItemIconInline(item)
                Text(item.title, modifier = Modifier.weight(1f), style = MiuixTheme.textStyles.headline1)
                Text(
                    formatNumber(value),
                    color = MiuixTheme.colorScheme.onSurfaceVariantActions,
                    style = MiuixTheme.textStyles.body2,
                )
            }
            item.desc?.let {
                Text(it, color = MiuixTheme.colorScheme.onSurfaceVariantSummary, style = MiuixTheme.textStyles.body2)
            }
            Spacer(Modifier.height(8.dp))
            Slider(
                value = value,
                onValueChange = { raw ->
                    val snapped = item.min + ((raw - item.min) / item.step).roundToInt() * item.step
                    val text = formatNumber(snapped.coerceIn(item.min, item.max))
                    // Rung nhẹ mỗi lần giá trị nhích sang bước mới (không rung khi chỉ kéo trong cùng một bước).
                    // LocalHapticFeedback đã là bản không làm gì khi người dùng tắt "Rung khi chạm".
                    if (text != env.store[id]) {
                        haptic.performHapticFeedback(HapticFeedbackType.SegmentFrequentTick)
                        env.store[id] = text
                    }
                },
                enabled = enabled,
                valueRange = item.min..item.max,
                steps = steps,
                onValueChangeFinished = { env.run(item, item.script) },
                // Rung đã tự xử lý ở onValueChange; tắt rung có sẵn của Miuix để không bị rung đôi.
                hapticEffect = SliderDefaults.SliderHapticEffect.None,
            )
        }
    }
}

@Composable
private fun LinkItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            enabled = enabled,
            endActions = {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            },
            onClick = withTapHaptic {
                val tab = item.tab
                val page = item.pageKey()
                if (tab != null) env.openTab(tab) else if (page != null) env.openPage(page)
            },
        )
    }
}

/**
 * Thẻ `type = "url"`: bấm thì mở liên kết ngay trong app bằng Custom Tabs (thư viện androidx.browser).
 * Máy không có trình duyệt hỗ trợ Custom Tabs thì Custom Tabs tự rơi về trình duyệt mặc định; không có trình duyệt nào thì báo toast.
 */
@Composable
private fun UrlItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val url = item.url ?: return
    val context = LocalContext.current
    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            enabled = enabled,
            endActions = {
                Icon(
                    painter = painterResource(R.drawable.ic_open_in_new),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            },
            onClick = withTapHaptic {
                val intent = CustomTabsIntent.Builder().setShowTitle(true).build()
                // Context không phải Activity (hiếm) thì Custom Tabs cần cờ tác vụ mới mới mở được.
                if (context !is Activity) intent.intent.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                try {
                    intent.launchUrl(context, Uri.parse(url))
                } catch (_: ActivityNotFoundException) {
                    env.feedback.toast(R.string.url_open_failed)
                }
            },
        )
    }
}

/**
 * Thẻ `type = "terminal"`: bấm thì mở trang Terminal (Activity riêng). Mỗi thẻ một phiên theo `id` (không có id thì theo tiêu đề), giữ lại khi đóng trang;
 * `cwd` là thư mục mở đầu, `init` là lệnh chạy sẵn khi mở phiên lần đầu.
 */
@Composable
private fun TerminalItem(item: Item, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val context = LocalContext.current
    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            enabled = enabled,
            endActions = {
                Icon(
                    painter = painterResource(R.drawable.ic_terminal),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            },
            onClick = withTapHaptic {
                TerminalActivity.open(context, key = "type:" + (item.id ?: item.title), title = item.title, cwd = item.cwd, init = item.initCmd)
            },
        )
    }
}

/**
 * Thẻ `type = "chat"`: bấm thì mở trang Chat (Activity riêng). Mỗi thẻ một nhóm phiên theo `id` (không có id thì theo tiêu đề), giữ lại khi đóng trang;
 * các phiên đang chạy script vẫn chạy nền. Xem [ChatActivity].
 */
@Composable
private fun ChatItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val context = LocalContext.current
    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            enabled = enabled,
            endActions = {
                Icon(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            },
            onClick = withTapHaptic {
                // Trang menu (khai báo `page`): đưa kho biến và các item cho ChatActivity dựng dialog.
                val page = item.pageKey()?.let(env.pageOf)
                ChatActivity.open(context, item, page?.let { ChatMenu(env.asVarsOnly(), it.items) })
            },
        )
    }
}

private fun Item.htmlContext(env: RenderEnv) = HtmlContext(
    executor = env.executor,
    store = env.store,
    timeoutSec = timeoutSec,
    source = HtmlSource(file = htmlFile, text = htmlText, base = htmlBase),
    title = title,
    fullscreen = fullscreen,
    defaultShell = htmlShell?.name?.lowercase().orEmpty(),
)

/**
 * Thẻ `type = "webpage"`: bấm thì mở trang HTML toàn màn hình (Activity riêng, WebView, JS luôn bật).
 * Trang chạy lệnh shell bằng `ToolScript.exec(...)` hoặc `data-run`, dùng chung bộ chạy lệnh và kho biến với trang này.
 */
@Composable
private fun WebPageItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val context = LocalContext.current
    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            enabled = enabled,
            endActions = {
                Icon(
                    painter = painterResource(R.drawable.ic_web_page),
                    contentDescription = null,
                    tint = MiuixTheme.colorScheme.onSurfaceVariantActions,
                )
            },
            onClick = withTapHaptic { HtmlActivity.open(context, item.htmlContext(env)) },
        )
    }
}

/**
 * Thẻ `type = "html"`: WebView nhúng ngay trong trang (nền trong suốt, JS luôn bật). `height` (dp) cố định chiều cao;
 * không có thì thẻ tự co theo nội dung (trang báo chiều cao qua cầu nối). Có title thì hiện tiêu đề phía trên.
 */
@Composable
private fun HtmlCardItem(item: Item, env: RenderEnv, modifier: Modifier, inGroup: Boolean) {
    val context = LocalContext.current
    val theme = rememberHtmlTheme()
    val auto = item.heightDp == null
    var contentHeight by remember(item) { mutableIntStateOf(0) }
    val settled = rememberUpdatedState(LocalPageSettled.current)
    var loaded by remember(item, env) { mutableStateOf(false) }
    var holder by remember(item, env) { mutableStateOf<HtmlWebHolder?>(null) }
    // Tạo WebView sau khi trang đã vẽ 2 khung hình: tạo ngay lúc dựng sẽ làm đứng hình cả animation chuyển trang.
    LaunchedEffect(item, env) {
        // Chờ trang chuyển cảnh xong hẳn (xem LocalPageSettled) rồi thêm một khung hình, để việc tạo WebView không làm khựng animation.
        snapshotFlow { settled.value }.first { it }
        withFrameNanos { }
        holder = createHtmlWebView(
            context, item.htmlContext(env), theme, card = true, auto = auto, onClose = {}, onHeight = { contentHeight = it },
            // Lệnh có hiển thị chạy qua RenderEnv.run: đủ live, full, banner, notice, snackbar, hidden và nối vào lịch sử log của app.
            onRun = { r -> env.run(item.copy(shell = r.mode, title = r.title.ifBlank { item.title }, timeoutSec = r.timeoutSec ?: item.timeoutSec, confirm = null), r.command, onDone = r.done) },
            onLoaded = { loaded = true },
        ).also { it.load() }
    }
    DisposableEffect(item, env) { onDispose { holder?.destroy() } }
    SideEffect { holder?.setTheme(theme) }
    ItemSurface(modifier, inGroup) {
        if (item.title.isNotBlank()) {
            BasicComponent(insideMargin = CardInsideMargin, title = item.title, summary = item.desc)
        }
        val ready = loaded && (!auto || contentHeight > 0)
        // Chưa sẵn sàng: giữ chỗ cao [HtmlSkeletonHeight] (hoặc `height` nếu có) với khung xương; xong thì đổi sang chiều cao thật.
        val heightModifier = when {
            !auto -> Modifier.height(item.heightDp!!.dp)
            ready -> Modifier.height(contentHeight.dp)
            else -> Modifier.height(HtmlSkeletonHeight)
        }
        Box(Modifier.fillMaxWidth().then(heightModifier)) {
            holder?.let { h -> AndroidView(factory = { h.webView }, modifier = Modifier.fillMaxSize()) }
            if (!ready) HtmlSkeleton(Modifier.fillMaxSize())
        }
    }
}

private val HtmlSkeletonHeight = 84.dp

/** Khung xương của thẻ html: 3 thanh bo góc có dải sáng chạy ngang, hiện cho đến khi WebView nạp xong. */
@Composable
private fun HtmlSkeleton(modifier: Modifier) {
    val base = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f)
    val shine = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.16f)
    val transition = rememberInfiniteTransition(label = "htmlSkeleton")
    val phase by transition.animateFloat(
        initialValue = -0.6f,
        targetValue = 1.6f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing)),
        label = "htmlSkeletonPhase",
    )
    Column(
        modifier.clipToBounds().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        listOf(1f, 0.82f, 0.56f).forEach { fraction ->
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .height(12.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .drawBehind {
                        val w = size.width
                        drawRect(Brush.horizontalGradient(listOf(base, shine, base), startX = phase * w, endX = (phase + 0.6f) * w))
                    },
            )
        }
    }
}

/**
 * Hộp thoại báo thiếu quyền "Lối tắt" (ROM Xiaomi): hai nút "Vẫn tạo" / "Mở cài đặt". "Mở cài đặt" dẫn tới màn hình quyền của app;
 * "Vẫn tạo" vẫn gửi yêu cầu tạo lối tắt (phòng khi việc đọc quyền sai trên bản ROM lạ, vì mã app-op là API nội bộ).
 * Không có nút Hủy: chạm ra ngoài hoặc nhấn Back để đóng ([onDismiss]).
 */
@Composable
private fun ShortcutPermissionDialog(show: Boolean, onDismiss: () -> Unit, onOpenSettings: () -> Unit, onPinAnyway: () -> Unit) {
    BlurDialog(
        show = show,
        title = stringResource(R.string.subapp_shortcut_perm_title),
        summary = stringResource(R.string.subapp_shortcut_perm_message),
        onDismissRequest = onDismiss,
        autoBottomMargin = true,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DialogButton(text = stringResource(R.string.subapp_shortcut_perm_anyway), onClick = onPinAnyway, modifier = Modifier.weight(1f))
            DialogButton(
                text = stringResource(R.string.subapp_shortcut_perm_open),
                onClick = onOpenSettings,
                modifier = Modifier.weight(1f),
                primary = true,
            )
        }
    }
}

/**
 * Thẻ app phụ (`type = "subapp"`): bấm hiện menu thả xuống "Mở ứng dụng" / "Tạo lối tắt". Menu dựng giống [DropdownItem]
 * (bản kính [GlassSubAppRow] khi bật Giao diện kính). Mở ứng dụng chạy [com.tool.script.SubAppActivity] với `config` của item.
 */
@Composable
private fun SubAppItem(item: Item, env: RenderEnv, modifier: Modifier, enabled: Boolean, inGroup: Boolean) {
    val id = item.id ?: return
    val config = item.config ?: return
    val context = LocalContext.current
    val title = item.title
    val openLabel = stringResource(R.string.subapp_open)
    val shortcutLabel = stringResource(R.string.subapp_shortcut)
    // Thiếu quyền "Lối tắt" của ROM Xiaomi: hiện hộp thoại dẫn tới cài đặt (quyền này không xin được bằng hộp thoại hệ thống).
    var showPermissionDialog by remember { mutableStateOf(false) }
    val pinShortcut: () -> Unit = {
        // Launcher tự hiện hộp thoại xác nhận khi yêu cầu được nhận; chỉ báo khi không làm được.
        when (AppShortcut.pin(context, id, config, title)) {
            AppShortcut.Result.Requested -> Unit
            AppShortcut.Result.Unsupported -> env.feedback.toast(R.string.subapp_shortcut_unsupported)
            AppShortcut.Result.Failed -> env.feedback.toast(R.string.subapp_shortcut_failed)
        }
    }
    val actions = listOf<Pair<String, () -> Unit>>(
        openLabel to { SubApp.open(context, id, config, title) },
        shortcutLabel to {
            if (AppShortcut.permission(context) == AppShortcut.Permission.Denied) showPermissionDialog = true else pinShortcut()
        },
    )
    ShortcutPermissionDialog(
        show = showPermissionDialog,
        onDismiss = { showPermissionDialog = false },
        onOpenSettings = {
            showPermissionDialog = false
            if (!AppShortcut.openPermissionSettings(context)) env.feedback.toast(R.string.subapp_shortcut_settings_failed)
        },
        onPinAnyway = {
            showPermissionDialog = false
            pinShortcut()
        },
    )

    if (LocalGlassEnabled.current) {
        ItemSurface(modifier, inGroup) {
            GlassSubAppRow(item, actions, enabled, LocalGlassBackdrop.current)
        }
        return
    }

    var expanded by remember { mutableStateOf(false) }
    var holdDown by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val actionColor = if (enabled) MiuixTheme.colorScheme.onSurfaceVariantActions else MiuixTheme.colorScheme.disabledOnSecondaryVariant
    ItemSurface(modifier, inGroup) {
        BasicComponent(
            insideMargin = CardInsideMargin,
            title = item.title,
            summary = item.desc,
            startAction = itemIcon(item),
            enabled = enabled,
            endActions = {
                DropdownArrowEndAction(actionColor = actionColor)
                OverlayListPopup(
                    show = expanded,
                    alignment = PopupPositionProvider.Align.End,
                    onDismissRequest = { expanded = false },
                    onDismissFinished = { holdDown = false },
                ) {
                    ListPopupColumn {
                        actions.forEachIndexed { index, (label, action) ->
                            DropdownImpl(
                                text = label,
                                optionSize = actions.size,
                                isSelected = false,
                                index = index,
                                onSelectedIndexChange = {
                                    haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                    expanded = false
                                    action()
                                },
                            )
                        }
                    }
                }
            },
            onClick = {
                if (enabled) {
                    holdDown = true
                    expanded = !expanded
                    if (expanded) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
                }
            },
            role = Role.DropdownList,
            holdDownState = holdDown,
        )
    }
}

/** Hàng thẻ app phụ dạng kính: dựng như [GlassDropdownRow] nhưng menu là danh sách hành động [actions] (không có mục đang chọn). */
@Composable
private fun GlassSubAppRow(item: Item, actions: List<Pair<String, () -> Unit>>, enabled: Boolean, backdrop: Backdrop?) {
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    var rowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val anchor = rememberGlassPopupAnchor()
    val haptic = LocalHapticFeedback.current
    val actionColor = if (enabled) MiuixTheme.colorScheme.onSurfaceVariantActions else MiuixTheme.colorScheme.disabledOnSecondaryVariant

    BasicComponent(
        modifier = Modifier
            .glassPopupAnchorRow(anchor)
            .onGloballyPositioned { coords ->
                rowCoords = coords
                if (mounted.value && coords.isAttached) rowBounds = coords.boundsInWindow()
            },
        insideMargin = CardInsideMargin,
        title = item.title,
        summary = item.desc,
        startAction = itemIcon(item),
        endActions = {
            Row(modifier = Modifier.glassPopupAnchorValue(anchor), verticalAlignment = Alignment.CenterVertically) {
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
        onClick = {
            rowCoords?.takeIf { it.isAttached }?.let { rowBounds = it.boundsInWindow() }
            mounted.value = true
            expanded = true
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        },
        role = Role.DropdownList,
        holdDownState = mounted.value,
        enabled = enabled,
    )

    LaunchedEffect(expanded) {
        if (!expanded && mounted.value) {
            delay(GlassDropdownExitMillis)
            if (!expanded) mounted.value = false
        }
    }
    if (!mounted.value) return

    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
    ) {
        Box(Modifier.fillMaxSize()) {
            GlassDropdownPopup(
                show = expanded && enabled,
                onDismissRequest = { expanded = false },
                anchorBounds = rowBounds,
                backdrop = backdrop,
                anchor = anchor,
                cornerRadius = GlassDropdownCorner,
            ) {
                actions.forEach { (label, action) ->
                    GlassPopupItem(
                        text = label,
                        selected = false,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            expanded = false
                            action()
                        },
                    )
                }
            }
        }
    }
}

/** Thẻ báo file trang bị lỗi parse. */
@Composable
fun PageErrorCard(message: String, modifier: Modifier = Modifier) {
    Card(modifier.fillMaxWidth(), insideMargin = CardInsideMargin, colors = itemCardColors()) {
        Text(stringResource(R.string.page_error_title), style = MiuixTheme.textStyles.headline1, color = MiuixTheme.colorScheme.error)
        Spacer(Modifier.height(8.dp))
        Text(message, style = MiuixTheme.textStyles.body2)
    }
}
