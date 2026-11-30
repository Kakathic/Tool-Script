package com.tool.script.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
