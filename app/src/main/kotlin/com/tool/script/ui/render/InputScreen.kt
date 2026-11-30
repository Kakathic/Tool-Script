package com.tool.script.ui.render

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tool.script.R
import com.tool.script.ui.main.LocalBlurRequests
import com.tool.script.ui.theme.AppTextField
import com.tool.script.ui.theme.DialogButton
import com.tool.script.ui.theme.horizontalSafeInsets
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Nhập chữ toàn màn hình cho item `input` khi xoay ngang: màn hình ngang rất thấp, bàn phím che ô nhập ngay trong thẻ nên mở một màn hình riêng
// (cùng cách với select toàn màn hình, xem SelectScreen.kt). Tiêu đề và hai nút Hủy / Xác nhận nằm cùng một hàng để nhường chiều cao cho ô nhập.

/** Độ đục của nền khi có blur (cùng mức với log và chọn toàn màn hình). */
private const val INPUT_GLASS_ALPHA = 0.6f

private val INPUT_BUTTON_HEIGHT = 44.dp
private val INPUT_BUTTON_WIDTH = 104.dp
private val INPUT_MARGIN = 16.dp

/** Một lần mở màn hình nhập, gửi lên [InputHost] để vẽ ở gốc cây giao diện. */
@Stable
internal class InputRequest(
    val title: String,
    val desc: String?,
    val hint: String,
    val value: String,
    val numberInput: Boolean,
    val onDismiss: () -> Unit,
    val onConfirm: (String) -> Unit,
)

@Stable
class InputHost {
    internal var request by mutableStateOf<InputRequest?>(null)
}

/** [InputHost] của Main; null (không có host, vd trong dialog) thì màn hình nhập mở bằng cửa sổ riêng. */
val LocalInputHost = staticCompositionLocalOf<InputHost?> { null }

/** Chỗ item `input` gọi: [show] = true thì mở màn hình nhập toàn màn hình, false hoặc item rời khỏi cây thì đóng. Mỗi lần mở bắt đầu lại từ [value]. */
@Composable
internal fun InputFullScreenSlot(
    show: Boolean,
    title: String,
    desc: String?,
    hint: String,
    value: String,
    numberInput: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val host = LocalInputHost.current
    if (host == null) {
        if (show) InputFullScreen(title, desc, hint, value, numberInput, onDismiss, onConfirm)
    } else {
        val latestDismiss by rememberUpdatedState(onDismiss)
        val latestConfirm by rememberUpdatedState(onConfirm)
        DisposableEffect(show) {
            if (!show) return@DisposableEffect onDispose {}
            val request = InputRequest(title, desc, hint, value, numberInput, { latestDismiss() }, { latestConfirm(it) })
            host.request = request
            onDispose { if (host.request === request) host.request = null }
        }
    }
}

/** Đặt ở gốc Main, cạnh SelectFullScreenHost: vẽ màn hình nhập đang được yêu cầu (nếu có). */
@Composable
fun InputFullScreenHost(host: InputHost) {
    val request = host.request ?: return
    key(request) {
        InputFullScreen(
            title = request.title,
            desc = request.desc,
            hint = request.hint,
            value = request.value,
            numberInput = request.numberInput,
            onDismiss = request.onDismiss,
            onConfirm = request.onConfirm,
            inline = true,
        )
    }
}

@Composable
internal fun InputFullScreen(
    title: String,
    desc: String?,
    hint: String,
    value: String,
    numberInput: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
    inline: Boolean = false,
) {
    var draft by remember { mutableStateOf(value) }

    // Trượt từ dưới lên khi mở; đóng thì trượt xuống xong mới gọi onDismiss / onConfirm.
    val transition = remember { MutableTransitionState(false).apply { targetState = true } }
    var afterClose by remember { mutableStateOf<(() -> Unit)?>(null) }
    val close: (() -> Unit) -> Unit = { after ->
        if (afterClose == null) {
            afterClose = after
            transition.targetState = false
        }
    }
    LaunchedEffect(afterClose, transition.currentState) {
        val after = afterClose
        if (after != null && !transition.currentState && transition.isIdle) after()
    }

    val requests = LocalBlurRequests.current
    val glass = inline && requests != null
    if (glass && requests != null) {
        val open = transition.targetState
        DisposableEffect(open) {
            if (open) requests.dialogs++
            onDispose { if (open) requests.dialogs-- }
        }
    }

    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    val screen: @Composable () -> Unit = {
        AnimatedVisibility(
            visibleState = transition,
            enter = slideInVertically(animationSpec = tween(300)) { it },
            exit = slideOutVertically(animationSpec = tween(220)) { it },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.background.let { if (glass) it.copy(alpha = INPUT_GLASS_ALPHA) else it })
                    .then(
                        if (inline) {
                            Modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                        } else {
                            Modifier
                        },
                    )
                    .statusBarsPadding()
                    .horizontalSafeInsets()
                    // imePadding trước navigationBarsPadding: bàn phím hiện thì imePadding đã tính cả thanh điều hướng, không cộng đôi.
                    .imePadding()
                    .navigationBarsPadding()
                    .padding(INPUT_MARGIN),
                verticalArrangement = Arrangement.spacedBy(INPUT_MARGIN),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text(text = title, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        desc?.takeIf { it.isNotBlank() }?.let {
                            Text(
                                text = it,
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    DialogButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = { close(onDismiss) },
                        modifier = Modifier.width(INPUT_BUTTON_WIDTH).height(INPUT_BUTTON_HEIGHT),
                    )
                    DialogButton(
                        text = stringResource(R.string.action_confirm),
                        onClick = {
                            val result = draft
                            close { onConfirm(result) }
                        },
                        modifier = Modifier.width(INPUT_BUTTON_WIDTH).height(INPUT_BUTTON_HEIGHT),
                        primary = true,
                    )
                }
                // Ô nhập chiếm hết chiều cao còn lại (trên bàn phím), nhập nhiều dòng thì cuộn trong ô.
                AppTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    modifier = Modifier.fillMaxWidth().weight(1f).focusRequester(focus),
                    label = hint,
                    singleLine = numberInput,
                    maxLines = if (numberInput) 1 else Int.MAX_VALUE,
                    insideMargin = TEXT_FIELD_MARGIN,
                    keyboardOptions = KeyboardOptions(keyboardType = if (numberInput) KeyboardType.Number else KeyboardType.Text),
                )
            }
        }
    }

    if (inline) {
        BackHandler { close(onDismiss) }
        screen()
    } else {
        Dialog(
            onDismissRequest = { close(onDismiss) },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
        ) { screen() }
    }
}
