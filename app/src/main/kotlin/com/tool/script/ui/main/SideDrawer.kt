package com.tool.script.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tool.script.ui.theme.LocalGlassEnabled
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.layout.DialogDefaults
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlin.math.abs

/** Trạng thái vuốt từ mép trái để mở ngăn kéo: [dragPx] là độ kéo (px, 0..bề rộng ngăn), [dragging] là đang có ngón tay kéo. */
@Stable
class DrawerEdgeState {
    var dragPx by mutableFloatStateOf(0f)
    var dragging by mutableStateOf(false)
}

/**
 * Vuốt ngang sang phải trong dải [zoneStartPx]..[zoneEndPx] (tính từ mép trái cửa sổ) để mở ngăn kéo theo ngón tay.
 * Bắt ở pass Initial nên chạm thường vẫn tới con bên dưới và cuộn dọc không bị chặn; chỉ khi đã rõ là vuốt ngang sang phải mới nuốt sự kiện (pager không bắt được nữa).
 * Dải bắt đầu từ sau vùng cử chỉ Quay lại của hệ thống ([zoneStartPx]) nên vuốt Quay lại luôn được ưu tiên.
 * Thả: đủ nhanh hoặc kéo quá ~1/3 ngăn thì gọi [onOpen], ngược lại hủy.
 */
fun Modifier.drawerEdgeSwipe(
    state: DrawerEdgeState,
    enabled: Boolean,
    zoneStartPx: Float,
    zoneEndPx: Float,
    panelWidthPx: Float,
    onOpen: () -> Unit,
): Modifier = pointerInput(state, enabled, zoneStartPx, zoneEndPx, panelWidthPx, onOpen) {
    if (!enabled || panelWidthPx <= 0f) return@pointerInput
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        if (down.position.x < zoneStartPx || down.position.x > zoneEndPx) return@awaitEachGesture
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        var total = Offset.Zero
        var started = false
        var openOnEnd = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                tracker.addPosition(change.uptimeMillis, change.position)
                val delta = change.positionChange()
                total += delta
                if (!change.pressed) {
                    if (started) {
                        val vx = tracker.calculateVelocity().x
                        openOnEnd = if (abs(vx) > 1200f) vx > 0f else state.dragPx > panelWidthPx / 3f
                    }
                    break
                }
                if (!started) {
                    if (abs(total.y) > slop && abs(total.y) > abs(total.x)) break
                    if (total.x < -slop) break
                    if (total.x > slop) {
                        started = true
                        state.dragPx = (total.x - slop).coerceIn(0f, panelWidthPx)
                        state.dragging = true
                        change.consume()
                    }
                } else {
                    state.dragPx = (state.dragPx + delta.x).coerceIn(0f, panelWidthPx)
                    change.consume()
                }
            }
        } finally {
            if (started) {
                state.dragging = false
                if (openOnEnd) onOpen()
            }
        }
    }
}

/**
 * Ngăn kéo trượt từ mép TRÁI sang phải (menu màn hình chính): cao hết màn hình, rộng [widthFraction] chiều rộng; chỉ bo góc bên phải.
 * Nền mờ phía sau đăng ký qua [LocalBlurRequests] như [FitDialog] (không có blur thì tự vẽ lớp tối). Chạm vào vùng ngoài ngăn (bên phải) hoặc Back gọi [onDismissRequest].
 * [edge] khác null: ngăn mở theo ngón tay khi vuốt từ mép trái (xem [drawerEdgeSwipe]).
 * Nội dung nằm trong [ColumnScope] có chiều cao cố định, dùng weight(1f) cho vùng cuộn.
 */
@Composable
fun SideDrawer(
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    widthFraction: Float = 0.8f,
    edge: DrawerEdgeState? = null,
    titleAction: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalGlassEnabled.current
    val requests = LocalBlurRequests.current
    // Đang mở: [show] hoặc ngón tay đang kéo từ mép trái ([edge]); chuyển từ kéo sang show giữ nguyên một lần đăng ký nên nền mờ không nháy.
    val edgeDragging = edge?.dragging == true
    val active = show || edgeDragging
    if (requests != null) {
        DisposableEffect(active) {
            if (active) requests.dialogs++
            onDispose { if (active) requests.dialogs-- }
        }
    }
    BackHandler(enabled = show) { onDismissRequest() }

    // Vuốt ngược: [dragX] (<= 0) là độ kéo ngăn sang trái. Đang kéo thì theo ngón tay ngay (snap), thả mà chưa đủ ngưỡng thì bật lại có hiệu ứng.
    // Thả quá ngưỡng thì gọi onDismissRequest và giữ nguyên [dragX]: hiệu ứng đóng chạy tiếp từ vị trí đang kéo (không giật về 0 rồi mới trượt).
    // pointerInput(Unit) chạy suốt vòng đời nên đọc callback mới nhất qua rememberUpdatedState.
    val currentDismiss by rememberUpdatedState(onDismissRequest)
    var dragX by remember { mutableFloatStateOf(0f) }
    var dragging by remember { mutableStateOf(false) }
    var panelWidth by remember { mutableIntStateOf(0) }
    val shownX by animateFloatAsState(dragX, if (dragging) snap() else tween(200), label = "drawerDrag")
    // Đã đóng xong (hoặc mở lại khi còn dư độ kéo): đặt độ kéo về 0 không hiệu ứng để lần mở sau trượt vào đúng vị trí.
    LaunchedEffect(show) {
        if (!show) delay(300)
        if (dragX != 0f) {
            dragging = true
            dragX = 0f
        }
    }

    // Độ mở của ngăn (0 = ẩn, 1 = mở hết): theo ngón tay khi vuốt từ mép trái, còn lại chạy hiệu ứng mở / đóng.
    val fullWidthPx = with(LocalDensity.current) { LocalConfiguration.current.screenWidthDp.dp.toPx() } * widthFraction
    val target = when {
        edgeDragging -> ((edge?.dragPx ?: 0f) / fullWidthPx).coerceIn(0f, 1f)
        show -> 1f
        else -> 0f
    }
    val fraction by animateFloatAsState(
        target,
        when {
            edgeDragging -> snap()
            show -> tween(260, easing = FastOutSlowInEasing)
            else -> tween(220, easing = FastOutSlowInEasing)
        },
        label = "drawerSlide",
    )

    // Không có blur: tự vẽ lớp tối nhẹ, đậm dần theo độ mở.
    if (requests == null && fraction > 0f) {
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = fraction }.background(MiuixTheme.colorScheme.windowDimming))
    }

    if (show || edgeDragging || fraction > 0f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onTap = { onDismissRequest() }) }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures(
                        onDragStart = { dragging = true },
                        onDragEnd = {
                            dragging = false
                            if (dragX < -(if (panelWidth > 0) panelWidth / 4f else 200f)) currentDismiss() else dragX = 0f
                        },
                        onDragCancel = {
                            dragging = false
                            dragX = 0f
                        },
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            dragX = (dragX + amount).coerceAtMost(0f)
                        },
                    )
                },
        ) {
            val container = if (glass) GlassDialogDefaults.containerColor() else DialogDefaults.backgroundColor()
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .graphicsLayer { translationX = shownX - (1f - fraction) * fullWidthPx }
                    .onSizeChanged { panelWidth = it.width }
                    .fillMaxHeight()
                    .fillMaxWidth(widthFraction)
                    // Nuốt chạm bên trong ngăn để không bị tính là chạm ra ngoài.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .clip(RoundedCornerShape(topEnd = AppDialogCornerRadius, bottomEnd = AppDialogCornerRadius))
                    .background(container)
                    // Nền kéo dài dưới thanh hệ thống, nội dung thì chừa thanh trạng thái / điều hướng.
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    // Chỉ đệm dọc: lề ngang 16dp do tiêu đề và từng dòng trong content tự giữ (tránh cộng dồn thành 32dp).
                    .padding(vertical = 16.dp),
            ) {
                title?.let {
                    // Hàng tiêu đề: tên menu bên trái, [titleAction] (nút Tìm kiếm tròn) sát lề phải cùng hàng.
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = if (titleAction != null) 4.dp else 16.dp, bottom = if (titleAction != null) 4.dp else 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            modifier = Modifier.weight(1f),
                            text = it,
                            fontSize = (MiuixTheme.textStyles.title4.fontSize.value + 2f).sp,
                            fontWeight = FontWeight.Medium,
                            color = DialogDefaults.titleColor(),
                        )
                        titleAction?.invoke()
                    }
                }
                CompositionLocalProvider(LocalTranslucentCards provides true) { content() }
            }
        }
    }
}
