package com.tool.script.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/** Bề rộng tối đa của một ô tab trên thanh tab nổi ở màn hình rộng. */
val WideTabSlotMaxWidth = 88.dp

/** Từ bề rộng này trở lên (chế độ ngang, máy tính bảng) thanh tab nổi không dài ra theo màn hình nữa mà thu về giữa. */
val WideTabBarBreakpoint = 600.dp

/**
 * Bề rộng tối đa của thanh tab nổi có [slots] ô: [WideTabSlotMaxWidth] mỗi ô cộng [extra] (phần đệm trong / lề của riêng từng kiểu thanh).
 * Màn hình hẹp (chế độ dọc trên điện thoại) trả về [Dp.Unspecified] = không giới hạn, thanh vẫn rộng hết chiều ngang trừ lề 16dp.
 * Dùng với `Modifier.widthIn(max = ...)`.
 */
@Composable
fun wideTabBarMaxWidth(slots: Int, extra: Dp): Dp =
    if (LocalConfiguration.current.screenWidthDp.dp >= WideTabBarBreakpoint) WideTabSlotMaxWidth * slots + extra else Dp.Unspecified

/**
 * Số tab hiện cùng lúc trên thanh tab nổi, tối thiểu 1 và không quá [total].
 * - Màn hình hẹp (chế độ dọc trên điện thoại): tối đa [MAX_VISIBLE_TABS].
 * - Màn hình rộng ([WideTabBarBreakpoint] trở lên): tự tính theo chiều ngang, bằng số ô [WideTabSlotMaxWidth] vừa trong bề rộng màn hình sau khi
 *   trừ lề 16dp hai bên và đệm 24dp của thanh (nhưng không ít hơn [MAX_VISIBLE_TABS]). Số tab ít hơn số ô vừa thì hiện hết, không còn trượt.
 */
@Composable
fun autoVisibleTabs(total: Int): Int {
    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val fit = if (screenWidth >= WideTabBarBreakpoint) {
        max(MAX_VISIBLE_TABS, ((screenWidth - 32.dp - 24.dp) / WideTabSlotMaxWidth).toInt())
    } else {
        MAX_VISIBLE_TABS
    }
    return min(fit, total).coerceAtLeast(1)
}
