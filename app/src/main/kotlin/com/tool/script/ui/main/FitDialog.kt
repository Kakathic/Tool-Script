package com.tool.script.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.tool.script.ui.theme.LocalGlassEnabled
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialogDefaults
import top.yukonga.miuix.kmp.glass.glassPanel
import top.yukonga.miuix.kmp.layout.DialogDefaults
import top.yukonga.miuix.kmp.material.GlassShape
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.squircle.squircleSurface
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Phần chiều cao tối đa của dialog so với vùng khả dụng (đã trừ thanh hệ thống và lề); cao hơn thì nội dung cuộn. */
private const val FIT_DIALOG_MAX_HEIGHT_FRACTION = 0.9f

/**
 * Dialog giữa màn hình tự vẽ cho dialog nhỏ gọn: bỏ giới hạn 2/3 chiều cao của OverlayDialog / GlassDialog (Miuix).
 * Nội dung ít thì ôm vừa nội dung; nhiều thì mở rộng tới [FIT_DIALOG_MAX_HEIGHT_FRACTION] vùng khả dụng rồi mới cuộn (cuộn do [content] đảm nhiệm, hãy dùng weight(1f, fill = false)).
 * Có 2 kiểu: thường (squircle đặc) và glass (khi [LocalGlassEnabled]); nền mờ phía sau chỉ ở kiểu glass (đăng ký qua [LocalBlurRequests] như [BlurDialog]), kiểu thường và khi không có blur chỉ tự vẽ lớp tối.
 * Chạm ra ngoài hoặc Back gọi [onDismissRequest].
 */
@Composable
fun FitDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    content: @Composable () -> Unit,
) {
    val glass = LocalGlassEnabled.current
    // Chỉ giao diện kính mới làm mờ nền toàn màn hình; chế độ thường chỉ dùng lớp tối.
    val requests = LocalBlurRequests.current.takeIf { glass }
    if (requests != null) {
        DisposableEffect(show) {
            if (show) requests.dialogs++
            onDispose { if (show) requests.dialogs-- }
        }
    }
    BackHandler(enabled = show) { onDismissRequest() }

    // Không làm mờ nền (chế độ thường hoặc tắt blur): tự vẽ lớp tối nhẹ như OverlayDialog.
    if (requests == null) {
        AnimatedVisibility(visible = show, enter = fadeIn(tween(220)), exit = fadeOut(tween(220))) {
            Box(Modifier.fillMaxSize().background(MiuixTheme.colorScheme.windowDimming))
        }
    }

    AnimatedVisibility(
        visible = show,
        enter = fadeIn(tween(220)) + scaleIn(tween(220), initialScale = 0.92f),
        exit = fadeOut(tween(180)) + scaleOut(tween(180), targetScale = 0.92f),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) { detectTapGestures(onTap = { onDismissRequest() }) }
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val backdrop = LocalGlassBackdrop.current
            val shape = GlassShape(DialogDefaults.CornerRadius)
            val surface = if (glass) {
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
                Modifier.squircleSurface(color = DialogDefaults.backgroundColor(), cornerRadius = DialogDefaults.CornerRadius)
            }
            Column(
                modifier = Modifier
                    .widthIn(max = DialogDefaults.MaxWidth)
                    .fillMaxWidth()
                    .heightIn(max = maxHeight * FIT_DIALOG_MAX_HEIGHT_FRACTION)
                    // Nuốt chạm bên trong khung để không bị tính là chạm ra ngoài.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .then(surface)
                    .padding(24.dp),
            ) {
                title?.let {
                    Text(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                        text = it,
                        fontSize = MiuixTheme.textStyles.title4.fontSize,
                        fontWeight = FontWeight.Medium,
                        textAlign = TextAlign.Center,
                        color = DialogDefaults.titleColor(),
                    )
                }
                CompositionLocalProvider(LocalTranslucentCards provides true) { content() }
            }
        }
    }
}
