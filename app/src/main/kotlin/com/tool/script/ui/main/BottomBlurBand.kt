package com.tool.script.ui.main

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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

// Dải blur của thanh dưới (thanh nhập chat): đối xứng với [TopBlurFrame], mờ đều suốt chiều cao thanh rồi giảm dần về trong suốt
// trong đoạn "end" kéo dài thêm PHÍA TRÊN đỉnh thanh.

/** Chiều cao đoạn "end" của dải blur thanh dưới (phần mờ dần nằm trên đỉnh thanh). */
val BottomBlurEnd = 8.dp

private const val BottomBlurRadius = 25f

/**
 * Khung thanh dưới có dải blur: dải nằm SAU [content] và kéo dài thêm [end] lên trên đỉnh khung, không đổi chiều cao khung.
 * [backdrop] = null thì thanh vẽ nền đặc (surface).
 */
@Composable
fun BottomBlurFrame(
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
    end: Dp = BottomBlurEnd,
    tint: Float = TopBlurGlassTint,
    content: @Composable () -> Unit,
) {
    if (backdrop == null) {
        Box(modifier.background(MiuixTheme.colorScheme.surface)) { content() }
        return
    }
    if (end <= 0.dp) {
        // Không có đoạn mờ dần (giao diện thường): blur đều suốt thanh, mép trên cắt thẳng.
        Box(modifier.barBlur(backdrop)) { content() }
        return
    }
    var barPx by remember { mutableIntStateOf(0) }
    val endPx = with(LocalDensity.current) { end.roundToPx().coerceAtLeast(0) }
    Layout(
        modifier = modifier,
        content = {
            BottomBlurBand(backdrop = backdrop, tint = tint)
            Box(Modifier.onSizeChanged { barPx = it.height }) { content() }
        },
    ) { measurables, constraints ->
        val bar = measurables[1].measure(constraints.copy(minWidth = 0, minHeight = 0))
        val width = constraints.constrainWidth(bar.width)
        val height = constraints.constrainHeight(bar.height)
        val band = measurables[0].measure(Constraints.fixed(width, height + endPx))
        layout(width, height) {
            band.placeRelative(0, -endPx)
            bar.placeRelative(0, 0)
        }
    }
}

@Composable
private fun BottomBlurBand(backdrop: LayerBackdrop, tint: Float) {
    val surface = MiuixTheme.colorScheme.surface
    // Nhẹ ở đỉnh dải (chỗ bắt đầu mờ) đến đậm / đặc dần về đáy.
    val gradient = remember { ProgressiveBlur(angle = 270f, startFraction = 0f, endFraction = 1f, curve = 0.8f) }
    val colors = BlurDefaults.blurColors(blendColors = listOf(BlendColorEntry(surface.copy(alpha = 0.2f))))
    val scrim = remember(surface, tint) {
        Brush.verticalGradient(
            0f to Color.Transparent,
            0.12f to surface.copy(alpha = tint * 0.12f),
            0.35f to surface.copy(alpha = tint * 0.45f),
            0.65f to surface.copy(alpha = tint * 0.85f),
            1f to surface.copy(alpha = tint),
        )
    }
    Box(
        Modifier
            .progressiveTextureBlur(
                backdrop = backdrop,
                shape = RectangleShape,
                gradient = gradient,
                blurRadius = BottomBlurRadius,
                colors = colors,
            )
            .drawWithContent {
                drawContent()
                drawRect(brush = scrim)
            },
    )
}
