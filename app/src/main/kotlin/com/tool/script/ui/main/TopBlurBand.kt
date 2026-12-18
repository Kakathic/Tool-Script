package com.tool.script.ui.main

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.constrainWidth
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.ProgressiveBlur
import top.yukonga.miuix.kmp.blur.progressiveTextureBlur
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Dải blur của thanh trên (thay dải mặc định của GlassTopAppBar): mờ đều suốt chiều cao thanh rồi giảm dần về trong suốt trong đoạn "end"
// kéo dài thêm dưới đáy thanh. Chiều cao đoạn end chỉnh bằng [TopBlurEnd]; dùng chung cho giao diện kính lẫn giao diện thường.

/**
 * Chiều cao đoạn "end" của dải blur thanh trên: phần mờ giảm dần nằm DƯỚI đáy thanh.
 * 0.dp = blur đều suốt thanh rồi dừng đúng đáy thanh (mép cắt cứng, không mờ dần); tăng số này thì dải mờ dần dài hơn, thẻ cuộn qua bị mờ sâu hơn xuống dưới.
 */
val TopBlurEnd = 14.dp

/** Bán kính blur tối đa của dải (cùng cỡ blur thanh cũ). */
private const val TopBlurRadius = 25f

/** Độ đục lớp màu nền (surface) ở ĐỈNH dải, giao diện kính; giảm dần về 0 ở đáy dải (càng gần đỉnh càng đặc). */
const val TopBlurGlassTint = 0.9f

/** Như [TopBlurGlassTint] cho giao diện thường. */
const val TopBlurNormalTint = 0.95f

/**
 * Khung thanh trên có dải blur: dải nằm SAU [content] và kéo dài thêm [end] dưới đáy khung nhưng không làm đổi chiều cao khung
 * (Scaffold vẫn tính chiều cao thanh như cũ, dải tràn xuống nội dung).
 * [backdrop] = null thì không vẽ dải. [visible] = false thì dải mờ đi (giao diện kính: chỉ hiện khi danh sách đã cuộn khỏi đầu).
 * [tint]: độ đục lớp màu nền phủ trên phần mờ đều (đoạn end mờ dần về 0).
 */
@Composable
fun TopBlurFrame(
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    end: Dp = TopBlurEnd,
    tint: Float = TopBlurGlassTint,
    content: @Composable () -> Unit,
) {
    if (end <= 0.dp) {
        // Không có đoạn mờ dần (giao diện thường): blur đều suốt thanh, mép dưới cắt thẳng (không có backdrop thì để nguyên, thanh tự có nền).
        Box(if (backdrop != null) modifier.barBlur(backdrop) else modifier) { content() }
        return
    }
    val shown by animateFloatAsState(if (visible) 1f else 0f, tween(100, easing = LinearEasing), label = "topBlurBand")
    var barPx by remember { mutableIntStateOf(0) }
    val endPx = with(LocalDensity.current) { end.roundToPx().coerceAtLeast(0) }
    Layout(
        modifier = modifier,
        content = {
            // Tắt "Làm mờ nền" (không có backdrop): vẫn phủ màu nền mờ dần ở đỉnh thanh, không blur.
            if (backdrop != null) TopBlurBand(backdrop = backdrop, shown = shown, barPx = barPx, endPx = endPx, tint = tint) else TopScrimBand(shown = shown, barPx = barPx, endPx = endPx)
            Box(Modifier.onSizeChanged { barPx = it.height }) { content() }
        },
    ) { measurables, constraints ->
        val bar = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val width = constraints.constrainWidth(bar.width)
        val height = constraints.constrainHeight(bar.height)
        val band = measurables[0].measure(Constraints.fixed(width, height + endPx))
        layout(width, height) {
            band.placeRelative(0, 0)
            bar.placeRelative(0, 0)
        }
    }
}

/** Dải phủ màu nền (surface) không blur ([TopBlurBand] khi tắt làm mờ nền): đặc gần như hoàn toàn suốt chiều cao thanh rồi mờ dần về trong suốt ở đoạn end dưới đáy thanh. */
@Composable
private fun TopScrimBand(shown: Float, barPx: Int, endPx: Int) {
    val surface = MiuixTheme.colorScheme.surface
    val barFraction = if (barPx > 0) barPx.toFloat() / (barPx + endPx) else 0.8f
    val scrim = remember(surface, barFraction) {
        Brush.verticalGradient(
            0f to surface,
            barFraction to surface.copy(alpha = 0.96f),
            1f to Color.Transparent,
        )
    }
    Box(
        Modifier
            .graphicsLayer { alpha = shown }
            .drawBehind { if (shown > 0.001f) drawRect(brush = scrim) },
    )
}

@Composable
private fun TopBlurBand(backdrop: LayerBackdrop, shown: Float, barPx: Int, endPx: Int, tint: Float) {
    val surface = MiuixTheme.colorScheme.surface
    // Blur và lớp phủ đều đi từ nhẹ ở đáy dải (chỗ bắt đầu mờ) đến đậm / đặc dần về đỉnh; cả dải dài bằng thanh + [endPx].
    val gradient = remember { ProgressiveBlur(angle = 90f, startFraction = 0f, endFraction = 1f, curve = 0.8f) }
    val colors = BlurDefaults.blurColors(blendColors = listOf(BlendColorEntry(surface.copy(alpha = 0.2f))))
    val scrim = remember(surface, tint) {
        Brush.verticalGradient(
            0f to surface.copy(alpha = tint),
            0.35f to surface.copy(alpha = tint * 0.85f),
            0.65f to surface.copy(alpha = tint * 0.45f),
            0.88f to surface.copy(alpha = tint * 0.12f),
            1f to Color.Transparent,
        )
    }
    Box(
        Modifier
            .graphicsLayer { alpha = shown }
            .progressiveTextureBlur(
                backdrop = backdrop,
                shape = RectangleShape,
                gradient = gradient,
                blurRadius = TopBlurRadius,
                colors = colors,
                enabled = shown > 0.001f,
            )
            .drawWithContent {
                drawContent()
                if (shown > 0.001f) drawRect(brush = scrim)
            },
    )
}
