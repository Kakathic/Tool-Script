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
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.platform.LocalConfiguration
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

/**
 * Dialog giữa màn hình tự vẽ cho dialog nhỏ gọn: bỏ giới hạn 2/3 chiều cao của OverlayDialog / GlassDialog (Miuix).
 * Nội dung ít thì ôm vừa nội dung; nhiều thì mở rộng tới hết vùng khả dụng (xoay dọc chừa lề 16dp trên / trái / phải và 12dp đáy; xoay ngang chỉ chừa lề 16dp hai bên, trên / dưới chỉ trừ thanh hệ thống) rồi mới cuộn (cuộn do [content] đảm nhiệm, hãy dùng weight(1f, fill = false)).
 * Có 2 kiểu: thường (squircle đặc) và glass (khi [LocalGlassEnabled]); nền mờ phía sau ở cả hai kiểu (đăng ký qua [LocalBlurRequests] như [BlurDialog]); không có blur thì chỉ tự vẽ lớp tối.
 * Chạm ra ngoài hoặc Back gọi [onDismissRequest].
 *
 * [windowFraction] khác null thì là dạng cửa sổ: khung luôn chiếm đúng tỉ lệ đó của vùng khả dụng (trừ thanh hệ thống) theo cả chiều rộng lẫn chiều cao
 * (0.9f = 90%), không còn ôm nội dung và không giới hạn bề rộng tối đa của dialog. Khung có chiều cao cố định nên [content] nên dùng weight(1f) cho vùng cuộn.
 */
@Composable
fun FitDialog(
    show: Boolean,
    onDismissRequest: () -> Unit,
    title: String? = null,
    windowFraction: Float? = null,
    blur: Boolean = true,
    // true = lề đáy tự động theo kiểu Miuix ([autoBottomGap] phía trên thanh hệ thống, safeDrawing đã cộng thanh hệ thống và bàn phím); mặc định giữ 12dp như cũ.
    autoBottomMargin: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val glass = LocalGlassEnabled.current
    // blur = false: không làm mờ nền, chỉ tự vẽ lớp tối (bảng log thường).
    val requests = LocalBlurRequests.current.takeIf { blur }
    if (requests != null) {
        DisposableEffect(show) {
            if (show) requests.dialogs++
            onDispose { if (show) requests.dialogs-- }
        }
    }
    BackHandler(enabled = show) { onDismissRequest() }
    // Xoay ngang: không chừa lề trên / dưới, chỉ trừ thanh hệ thống (safeDrawing); xoay dọc giữ lề 16dp.
    val config = LocalConfiguration.current
    // Dạng cửa sổ: tỉ lệ đã tạo lề quanh khung nên không chừa thêm lề cố định.
    val noVerticalMargin = windowFraction != null || config.screenWidthDp > config.screenHeightDp
    val topMargin = if (noVerticalMargin) 0.dp else 16.dp
    // Lề đáy khung dialog: 12dp (cùng [AppDialogOutsideMargin]); autoBottomMargin thì [autoBottomGap] (kiểu Miuix) phía trên thanh hệ thống.
    val systemBottom = rememberSystemBottomInset()
    val bottomMargin = if (noVerticalMargin) 0.dp else if (autoBottomMargin) autoBottomGap(systemBottom) else AppDialogOutsideMargin.height
    val horizontalMargin = if (windowFraction != null) 0.dp else 16.dp

    // Không có blur: tự vẽ lớp tối nhẹ như OverlayDialog.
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
                .padding(start = horizontalMargin, end = horizontalMargin, top = topMargin, bottom = bottomMargin),
            contentAlignment = Alignment.Center,
        ) {
            val backdrop = LocalGlassBackdrop.current
            val shape = GlassShape(AppDialogCornerRadius)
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
                Modifier.squircleSurface(color = DialogDefaults.backgroundColor(), cornerRadius = AppDialogCornerRadius)
            }
            val frameSize = if (windowFraction != null) {
                Modifier.fillMaxWidth(windowFraction).fillMaxHeight(windowFraction)
            } else {
                Modifier.widthIn(max = DialogDefaults.MaxWidth).fillMaxWidth().heightIn(max = maxHeight)
            }
            Column(
                modifier = frameSize
                    // Nuốt chạm bên trong khung để không bị tính là chạm ra ngoài.
                    .pointerInput(Unit) { detectTapGestures { } }
                    .then(surface)
                    // Có tiêu đề thì đệm trên 16dp (sát mép trên hơn), không có tiêu đề giữ 24dp như cũ; trái / phải / dưới vẫn 24dp.
                    .padding(start = 24.dp, end = 24.dp, bottom = 24.dp, top = if (title != null) 16.dp else 24.dp),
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
