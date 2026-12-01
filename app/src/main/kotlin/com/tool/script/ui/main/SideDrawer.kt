package com.tool.script.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tool.script.ui.theme.LocalGlassEnabled
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.layout.DialogDefaults
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Ngăn kéo trượt từ mép TRÁI sang phải (menu màn hình chính): cao hết màn hình, rộng [widthFraction] chiều rộng; chỉ bo góc bên phải.
 * Nền mờ phía sau đăng ký qua [LocalBlurRequests] như [FitDialog] (không có blur thì tự vẽ lớp tối). Chạm vào vùng ngoài ngăn (bên phải) hoặc Back gọi [onDismissRequest].
 * Nội dung nằm trong [ColumnScope] có chiều cao cố định, dùng weight(1f) cho vùng cuộn.
 */
@Composable
fun SideDrawer(
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    widthFraction: Float = 0.8f,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalGlassEnabled.current
    val requests = LocalBlurRequests.current
    if (requests != null) {
        DisposableEffect(show) {
            if (show) requests.dialogs++
            onDispose { if (show) requests.dialogs-- }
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

    // Không có blur: tự vẽ lớp tối nhẹ.
    if (requests == null) {
        AnimatedVisibility(visible = show, enter = fadeIn(tween(220)), exit = fadeOut(tween(220))) {
            Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.windowDimming))
        }
    }

    AnimatedVisibility(
        visible = show,
        enter = slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it },
        exit = slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it },
    ) {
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
                    .graphicsLayer { translationX = shownX }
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
                    Text(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                        text = it,
                        fontSize = MiuixTheme.textStyles.title4.fontSize,
                        fontWeight = FontWeight.Medium,
                        color = DialogDefaults.titleColor(),
                    )
                }
                CompositionLocalProvider(LocalTranslucentCards provides true) { content() }
            }
        }
    }
}
