package com.tool.script.ui.main

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.captionBar
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import com.tool.script.ui.theme.LocalGlassEnabled
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.overlay.OverlayDialog

// Làm mờ nền phía sau dialog (OverlayDialog của Miuix, vẽ ở lớp popup của Scaffold gốc) bật nền mờ riêng thay cho lớp tối của Miuix.
// Đăng ký qua [BlurRequests], chỉ có khi MainScreen bật blur ([LocalBlurRequests] = null thì mọi thứ chạy như cũ).

/** Bán kính bo góc chung cho mọi dialog (BlurDialog, FitDialog): cố định, không theo độ bo góc màn hình máy như mặc định của Miuix với dialog trượt từ đáy. */
val AppDialogCornerRadius = 16.dp

/** Lề ngoài của khung dialog (BlurDialog): rộng 16dp cách mép trái / phải, cao 12dp cách đáy (Miuix chỉ dùng chiều cao cho lề đáy). */
val AppDialogOutsideMargin = DpSize(16.dp, 12.dp)

/**
 * Lề đáy tự động theo kiểu Miuix (quy tắc của GlassNavigationBar): TỔNG khoảng cách từ mép dưới màn hình tới đáy phần tử nổi, theo chiều cao thanh hệ thống [systemBottom]
 * (thanh điều hướng / vùng cử chỉ / caption bar): <= 16dp thì 20dp, >= 28dp thì bằng đúng thanh hệ thống, ở giữa thì 12dp + thanh.
 * Dùng chung cho viên thuốc kính ([FloatingGlassTabBar]), dialog nhỏ bật `autoBottomMargin` và thanh nút đáy của dialog toàn màn hình, để các đáy thẳng hàng nhau.
 */
fun autoBottomOffset(systemBottom: Dp): Dp = when {
    systemBottom <= 16.dp -> 20.dp
    systemBottom >= 28.dp -> systemBottom
    else -> 12.dp + systemBottom
}

/**
 * Phần lề cộng THÊM phía trên thanh hệ thống = [autoBottomOffset] trừ chính thanh hệ thống. Dùng cho chỗ mà insets đã tự cộng thanh hệ thống
 * (Miuix với dialog, windowInsets với [FitDialog] và thanh nút Hủy / Xác nhận), nên chỉ cần thêm phần còn lại.
 */
fun autoBottomGap(systemBottom: Dp): Dp = autoBottomOffset(systemBottom) - systemBottom

/** Chiều cao thanh hệ thống ở đáy (thanh điều hướng hoặc caption bar, lấy lớn hơn); không tính bàn phím. */
@Composable
fun rememberSystemBottomInset(): Dp {
    val density = LocalDensity.current
    val navBottom = WindowInsets.navigationBars.getBottom(density)
    val captionBottom = WindowInsets.captionBar.getBottom(density)
    return with(density) { maxOf(navBottom, captionBottom).toDp() }
}

/** Số lớp phủ đang yêu cầu làm mờ nền. */
@Stable
class BlurRequests {
    var dialogs by mutableIntStateOf(0)
}

val LocalBlurRequests = staticCompositionLocalOf<BlurRequests?> { null }

/** Backdrop của cả trang (không gồm lớp popup của Scaffold gốc) để các thành phần glass làm mờ phần phía sau; null thì glass dùng nền đặc. */
val LocalGlassBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/** true = đang nằm trong [BlurDialog]: các thẻ item (Render.kt) dùng nền trong suốt nhẹ thay cho nền đặc của Card. */
val LocalTranslucentCards = compositionLocalOf { false }

/**
 * Thay cho OverlayDialog: có blur thì tắt lớp tối của Miuix và đăng ký để [DialogBlurScrim] vẽ nền mờ,
 * không có blur thì y hệt OverlayDialog.
 * Có blur thì luôn vẽ ở lớp popup của Scaffold gốc (trên nền mờ), nếu không dialog nằm trong trang và bị [DialogBlurScrim] phủ mờ theo.
 * [centered] = true: dialog hiện giữa màn hình (phóng to / mờ dần) kể cả trên điện thoại, thay cho kiểu trượt lên từ đáy mặc định của Miuix.
 */
@Composable
fun BlurDialog(
    show: Boolean,
    onDismissRequest: (() -> Unit)?,
    title: String? = null,
    summary: String? = null,
    centered: Boolean = false,
    fullScreen: Boolean = false,
    // Làm mờ nền toàn màn hình phía sau; mặc định chỉ dialog giữa màn hình ([centered]). Dialog nhỏ kiểu trượt từ dưới có thể bật tay (bảng log).
    blur: Boolean = centered,
    // Cho phép dùng GlassDialog khi bật Giao diện kính. Mặc định chỉ dialog nhỏ; CompactDialog đặt fullScreen = true (để vẽ ở Scaffold gốc) nhưng vẫn là dialog nhỏ nên bật tay.
    glassStyle: Boolean = !fullScreen,
    // true = lề đáy tự động theo kiểu Miuix ([autoBottomGap], thẳng hàng với viên thuốc kính); mặc định giữ 12dp như cũ.
    autoBottomMargin: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemBottom = rememberSystemBottomInset()
    val outsideMargin = if (autoBottomMargin) DpSize(AppDialogOutsideMargin.width, autoBottomGap(systemBottom)) else AppDialogOutsideMargin
    val rawContent = content
    // Mọi thẻ item bên trong dialog dùng nền trong suốt (xem LocalTranslucentCards).
    val content: @Composable () -> Unit = { CompositionLocalProvider(LocalTranslucentCards provides true) { rawContent() } }
    val allRequests = LocalBlurRequests.current
    // Chỉ dialog giữa màn hình ([centered]) làm mờ nền toàn màn hình; dialog nhỏ kiểu trượt từ dưới chỉ dùng lớp tối (dim) của Miuix.
    val requests = allRequests.takeIf { blur }
    // Giao diện kính: dialog nhỏ là GlassDialog của Miuix (nền kính tự làm mờ phần phía sau chính nó). Phần nền cả trang phía sau cũng đăng ký [DialogBlurScrim]
    // để được làm mờ thay cho lớp tối nhẹ mặc định của GlassDialog (tắt bằng enableWindowDim bên dưới khi có blur).
    // Dialog full màn hình giữ bản cũ (nội dung tự vẽ, xem SubPageScreen / SheetGlassAlpha).
    val glass = LocalGlassEnabled.current && glassStyle
    if (requests != null) {
        DisposableEffect(show) {
            if (show) requests.dialogs++
            onDispose { if (show) requests.dialogs-- }
        }
    }
    if (glass) {
        GlassDialog(
            show = show,
            title = title,
            summary = summary,
            // onDismissRequest = null nghĩa là không cho đóng bằng chạm ngoài / Back (log đang chạy): GlassDialog bắt buộc có callback nên truyền hàm rỗng.
            onDismissRequest = onDismissRequest ?: {},
            // Có blur: nền phía sau do DialogBlurScrim làm mờ nên bỏ lớp tối của GlassDialog; không blur thì giữ lớp tối như cũ.
            enableWindowDim = requests == null,
            backdrop = LocalGlassBackdrop.current,
            largeScreen = if (centered) true else null,
            outsideMargin = outsideMargin,
            cornerRadius = AppDialogCornerRadius,
            content = content,
        )
        return
    }
    OverlayDialog(
        show = show,
        title = title,
        summary = summary,
        enableWindowDim = requests == null,
        onDismissRequest = onDismissRequest,
        largeScreen = if (centered) true else null,
        renderInRootScaffold = fullScreen || allRequests != null,
        outsideMargin = outsideMargin,
        cornerRadius = AppDialogCornerRadius,
        content = content,
    )
}

/** Nền mờ phía sau dialog, hiện / ẩn dần cùng dialog. Đặt trên trang, dưới lớp popup của Scaffold gốc. */
@Composable
fun DialogBlurScrim(requests: BlurRequests, backdrop: LayerBackdrop) {
    val progress by animateFloatAsState(if (requests.dialogs > 0) 1f else 0f, tween(260), label = "dialogScrim")
    if (progress > 0f) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = progress }.scrimBlur(backdrop))
    }
}
