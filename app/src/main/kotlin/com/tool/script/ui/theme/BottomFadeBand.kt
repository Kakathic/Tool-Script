package com.tool.script.ui.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Dải mờ dần từ trong suốt sang màu nền phía sau các nút nổi ở đáy màn hình, để chữ của danh sách cuộn bên dưới không lẫn vào nút.
// Dùng chung cho trình chọn tệp và màn hình chọn của select. Giao diện sáng nhạt hơn giao diện tối một chút.
// Không nhận chạm nên danh sách bên dưới vẫn cuộn được.

/** Độ đục giữa dải / đáy dải ở giao diện tối. */
private const val BAND_MID_ALPHA_DARK = 0.92f
private const val BAND_END_ALPHA_DARK = 1f

/** Độ đục giữa dải / đáy dải ở giao diện sáng. */
private const val BAND_MID_ALPHA_LIGHT = 0.6f
private const val BAND_END_ALPHA_LIGHT = 0.8f

/** Đặt ở đáy (`Modifier.align(Alignment.BottomCenter)`), [height] gồm cả nút, lề và thanh điều hướng. [color] là màu nền phía sau (mặc định màu nền trang; dialog sheet dùng màu surface). */
@Composable
fun BottomFadeBand(height: Dp, modifier: Modifier = Modifier, color: Color = MiuixTheme.colorScheme.background) {
    val bg = color
    val light = bg.luminance() > 0.5f
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.4f to bg.copy(alpha = if (light) BAND_MID_ALPHA_LIGHT else BAND_MID_ALPHA_DARK),
                    1f to bg.copy(alpha = if (light) BAND_END_ALPHA_LIGHT else BAND_END_ALPHA_DARK),
                ),
            ),
    )
}

/**
 * Đối xứng với [BottomFadeBand]: đặt ở đỉnh (`Modifier.align(Alignment.TopCenter)`), nằm sau thanh trên của dialog full màn hình.
 * [height] gồm cả thanh trạng thái, thanh trên và đoạn mờ dần [fade] ở cuối: phần trên gần đặc, chỉ [fade] cuối cùng mới mờ xuống trong suốt nên dải không lan xuống sâu.
 */
@Composable
fun TopFadeBand(height: Dp, modifier: Modifier = Modifier, fade: Dp = 12.dp, color: Color = MiuixTheme.colorScheme.background) {
    val bg = color
    val light = bg.luminance() > 0.5f
    val end = bg.copy(alpha = if (light) BAND_END_ALPHA_LIGHT else BAND_END_ALPHA_DARK)
    val mid = bg.copy(alpha = if (light) BAND_MID_ALPHA_LIGHT else BAND_MID_ALPHA_DARK)
    val fadeLength = fade.coerceAtMost(height)
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(height - fadeLength).background(Brush.verticalGradient(listOf(end, mid))))
        Box(Modifier.fillMaxWidth().height(fadeLength).background(Brush.verticalGradient(listOf(mid, Color.Transparent))))
    }
}

/** Độ đục của dải phủ nhẹ dưới thanh trên kính ở mép trên (mờ dần về trong suốt ở đáy dải). */
private const val GLASS_TOP_VEIL_ALPHA = 0.4f

/** Độ đục của đoạn đệm đậm đúng phần thanh trạng thái (che blur / nội dung cuộn qua phía sau thanh trạng thái). */
private const val GLASS_STATUS_VEIL_ALPHA = 0.7f

/** Đoạn chuyển mượt từ đệm đậm của thanh trạng thái sang dải phủ nhẹ bên dưới. */
private val GlassStatusVeilBlend = 12.dp

/**
 * Dải phủ nhẹ che phần nội dung bị thanh trên kính làm mờ (màn hình chính, trang con ở giao diện kính). Đặt ở đỉnh (`Modifier.align(Alignment.TopCenter)`),
 * NGOÀI lớp backdrop để thanh kính không lấy mẫu chính dải này; nằm dưới thanh, không nhận chạm. [height] gồm thanh trạng thái, thanh trên và đoạn dải mờ thêm.
 * [visible] = false thì mờ đi (dùng khi danh sách chưa cuộn khỏi đầu: lúc đó thanh chưa có chất liệu kính).
 * [statusHeight] là chiều cao thanh trạng thái (mặc định theo inset hệ thống): đoạn này đệm đậm hơn ([GLASS_STATUS_VEIL_ALPHA]) rồi chuyển mượt sang dải nhẹ ở dưới.
 */
@Composable
fun GlassTopVeil(
    height: Dp,
    visible: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MiuixTheme.colorScheme.surface,
    statusHeight: Dp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding(),
) {
    val shown by animateFloatAsState(if (visible) 1f else 0f, tween(180), label = "glassTopVeil")
    if (shown <= 0f) return
    val total = height.value.coerceAtLeast(1f)
    val statusEnd = (statusHeight.value / total).coerceIn(0f, 1f)
    val blendEnd = ((statusHeight + GlassStatusVeilBlend).value / total).coerceIn(statusEnd, 1f)
    // Dải nhẹ gốc: GLASS_TOP_VEIL_ALPHA ở đỉnh, giảm tuyến tính về trong suốt ở đáy; đoạn chuyển nối vào đúng giá trị của nó.
    val lightAtBlend = GLASS_TOP_VEIL_ALPHA * (1f - blendEnd)
    val brush = Brush.verticalGradient(
        0f to color.copy(alpha = GLASS_STATUS_VEIL_ALPHA),
        statusEnd to color.copy(alpha = GLASS_STATUS_VEIL_ALPHA),
        blendEnd to color.copy(alpha = lightAtBlend),
        1f to Color.Transparent,
    )
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .alpha(shown)
            .background(brush),
    )
}
