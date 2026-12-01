package com.tool.script.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import com.tool.script.ui.theme.LocalGlassEnabled
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Tấm trượt từ ĐÁY màn hình lên (bảng log live thu nhỏ). Dính đáy, bo hai góc trên; nền kéo dài dưới thanh điều hướng,
 * nội dung chừa thanh hệ thống và lề 16dp (khớp log toàn màn hình).
 * - Xoay dọc: cao [portraitFraction] chiều cao màn hình.
 * - Xoay ngang: lấp đầy CHIỀU CAO màn hình (chỉ chừa thanh hệ thống), chiều rộng [landscapeWidthFraction] và căn giữa đáy.
 * Mở thì trượt từ dưới lên, đóng thì trượt xuống. Nền phía sau chỉ phủ lớp tối (không làm mờ). Chạm ra ngoài hoặc Back gọi [onDismissRequest].
 * Khung có chiều cao cố định nên [content] nên dùng weight(1f) cho vùng cuộn.
 */
@Composable
fun BottomSheet(
    show: Boolean,
    onDismissRequest: () -> Unit,
    portraitFraction: Float = 0.6f,
    landscapeWidthFraction: Float = 0.6f,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalGlassEnabled.current
    val currentDismiss by rememberUpdatedState(onDismissRequest)
    BackHandler(enabled = show) { currentDismiss() }

    val config = LocalConfiguration.current
    val landscape = config.screenWidthDp > config.screenHeightDp

    // Chỉ vẽ khi đang hiện hoặc đang chạy hiệu ứng đóng; ẩn hẳn thì không chiếm chỗ.
    val state = remember { MutableTransitionState(false) }
    state.targetState = show
    if (!state.currentState && !state.targetState) return

    Box(Modifier.fillMaxSize()) {
        // Lớp tối phía sau, chạm vào để đóng.
        AnimatedVisibility(visibleState = state, enter = fadeIn(tween(220)), exit = fadeOut(tween(220))) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(MiuixTheme.colorScheme.windowDimming)
                    .pointerInput(Unit) { detectTapGestures(onTap = { currentDismiss() }) },
            )
        }
        AnimatedVisibility(
            visibleState = state,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it },
            exit = slideOutVertically(tween(220, easing = FastOutSlowInEasing)) { it },
        ) {
            val corner = AppDialogCornerRadius
            val backdrop = LocalGlassBackdrop.current
            val surface = if (glass) {
                val shape = GlassShape(topStart = corner, topEnd = corner, bottomEnd = 0.dp, bottomStart = 0.dp)
                val fallbackNeeded = backdrop == null || !isRuntimeShaderSupported()
                val containerColor = GlassDialogDefaults.containerColor()
                Modifier.glassPanel(
                    backdrop = backdrop,
                    shape = shape,
                    material = GlassDialogDefaults.material(),
                    stroke = GlassDialogDefaults.stroke(),
                    shadow = null,
                    shading = false,
                    fallback = if (fallbackNeeded) Modifier.clip(shape).background(containerColor) else null,
                )
            } else {
                Modifier
                    .clip(RoundedCornerShape(topStart = corner, topEnd = corner))
                    .background(DialogDefaults.backgroundColor())
            }
            // Dọc: rộng hết, cao theo tỉ lệ, chỉ chừa thanh điều hướng ở đáy. Ngang: cao hết màn hình, rộng theo tỉ lệ (căn giữa đáy), chừa mọi thanh hệ thống / tai thỏ.
            val frame = if (landscape) Modifier.fillMaxWidth(landscapeWidthFraction).fillMaxHeight() else Modifier.fillMaxWidth().fillMaxHeight(portraitFraction)
            val insets = if (landscape) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier.navigationBarsPadding()
            Column(
                modifier = frame
                    // Nuốt chạm bên trong tấm để không bị tính là chạm ra ngoài.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .then(surface)
                    // Nền kéo dài dưới thanh hệ thống, nội dung thì chừa thanh đó rồi mới đến lề 16dp.
                    .then(insets)
                    .padding(16.dp),
            ) {
                // Thẻ bên trong trong suốt một phần như mọi dialog khác.
                CompositionLocalProvider(LocalTranslucentCards provides true) { content() }
            }
        }
    }
}
