package com.tool.script.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.tool.script.ui.theme.LocalGlassEnabled
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.layout.DialogDefaults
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
    widthFraction: Float = 0.9f,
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
                .pointerInput(Unit) { detectTapGestures(onTap = { onDismissRequest() }) },
        ) {
            val container = if (glass) GlassDialogDefaults.containerColor() else DialogDefaults.backgroundColor()
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .fillMaxHeight()
                    .fillMaxWidth(widthFraction)
                    // Nuốt chạm bên trong ngăn để không bị tính là chạm ra ngoài.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .clip(RoundedCornerShape(topEnd = AppDialogCornerRadius, bottomEnd = AppDialogCornerRadius))
                    .background(container)
                    // Nền kéo dài dưới thanh hệ thống, nội dung thì chừa thanh trạng thái / điều hướng.
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
            ) {
                title?.let {
                    Text(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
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
