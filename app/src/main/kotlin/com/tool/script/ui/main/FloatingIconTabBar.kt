package com.tool.script.ui.main

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import coil3.compose.AsyncImage
import com.tool.script.config.PageRef
import com.tool.script.util.Util
import kotlin.math.roundToInt
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarDefaults
import top.yukonga.miuix.kmp.basic.FloatingToolbarDefaults
import top.yukonga.miuix.kmp.basic.NavigationBarDefaults
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.material.EdgeStrokes
import top.yukonga.miuix.kmp.material.edgeStroke
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Thanh tab nổi kiểu "Gốc" của Miuix (FloatingNavigationBar): viên thuốc chỉ có icon, không có tiêu đề, tab đang chọn đậm, tab còn lại mờ.
 * Có blur ([backdrop] khác null): nền trong suốt, làm mờ nội dung phía sau kèm viền sáng (giống app mẫu Miuix); không thì nền đặc surfaceContainer.
 *
 * Khác FloatingNavigationBarItem của Miuix: icon là SVG / ảnh trong assets (AsyncImage) thay cho ImageVector, và chiều rộng theo cửa sổ tab
 * (visibleTabs / windowStart, xem TabWindow.kt): viên thuốc chỉ rộng bằng [visibleTabs] ô, cả hàng tab trượt trong khung cắt theo windowStart.
 */
@Composable
fun FloatingIconTabBar(
    items: List<PageRef>,
    visibleTabs: Int,
    windowStart: Int,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    backdrop: LayerBackdrop?,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val slots = visibleTabs.coerceIn(1, items.size)
    val slide by animateFloatAsState(
        targetValue = windowStart.toFloat(),
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "iconTabWindowSlide",
    )
    val itemSize = FloatingNavigationBarDefaults.IconSize + FloatingNavigationBarDefaults.IconPadding * 2
    val spacing = FloatingNavigationBarDefaults.ItemSpacing
    val windowWidth = itemSize * slots + spacing * (slots - 1)
    val pitchPx = with(LocalDensity.current) { (itemSize + spacing).toPx() }

    val shape = remember { RoundedCornerShape(FloatingToolbarDefaults.CornerRadius) }
    val surfaceContainer = MiuixTheme.colorScheme.surfaceContainer
    val stroke = if (MiuixTheme.colorScheme.background.luminance() < 0.5f) EdgeStrokes.MiddleDark else EdgeStrokes.MiddleLight
    val barModifier = if (backdrop != null) {
        Modifier
            .textureBlur(
                backdrop = backdrop,
                shape = shape,
                blurRadius = 25f,
                colors = BlurDefaults.blurColors(
                    blendColors = listOf(BlendColorEntry(color = surfaceContainer.copy(0.6f))),
                ),
            )
            .edgeStroke(shape = shape, stroke = stroke)
    } else {
        Modifier
    }

    // FloatingNavigationBar áp `modifier` của nó vào chính viên thuốc (không phải vỏ ngoài), nên modifier của người gọi nằm ở Box bọc ngoài.
    Box(modifier) {
        FloatingNavigationBar(
            modifier = barModifier,
            color = if (backdrop != null) Color.Transparent else surfaceContainer,
        ) {
            Box(Modifier.width(windowWidth).clipToBounds()) {
                Row(
                    modifier = Modifier
                        .wrapContentWidth(Alignment.Start, unbounded = true)
                        .offset { IntOffset((-slide * pitchPx).roundToInt(), 0) },
                    horizontalArrangement = Arrangement.spacedBy(spacing),
                ) {
                    items.forEachIndexed { index, item ->
                        IconTabItem(
                            item = item,
                            selected = index == selectedIndex,
                            onClick = { onSelect(index) },
                            size = itemSize,
                        )
                    }
                }
            }
        }
    }
}

/** Một ô icon của [FloatingIconTabBar]: màu và độ mờ theo FloatingNavigationBarItem của Miuix (chọn: đậm; không chọn: 0.4; đang nhấn: 0.5 / 0.6). */
@Composable
private fun IconTabItem(item: PageRef, selected: Boolean, onClick: () -> Unit, size: androidx.compose.ui.unit.Dp) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val base = MiuixTheme.colorScheme.onSurfaceContainer
    val tint = when {
        pressed -> base.copy(alpha = base.alpha * if (selected) NavigationBarDefaults.SelectedPressedAlpha else NavigationBarDefaults.UnselectedPressedAlpha)
        selected -> base
        else -> base.copy(alpha = base.alpha * NavigationBarDefaults.UnselectedAlpha)
    }
    Box(
        modifier = Modifier
            .size(size)
            .selectable(
                selected = selected,
                onClick = onClick,
                role = Role.Tab,
                interactionSource = interactionSource,
                indication = null,
            ),
        contentAlignment = Alignment.Center,
    ) {
        AsyncImage(
            model = Util.iconModel(item.icon),
            contentDescription = item.title,
            modifier = Modifier.size(FloatingNavigationBarDefaults.IconSize),
            colorFilter = ColorFilter.tint(tint),
        )
    }
}
