package com.tool.script.ui.theme

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

/**
 * Chừa lề hai bên cho vùng không an toàn: tai thỏ / camera đục lỗ (displayCutout) và thanh điều hướng 3 nút
 * (khi xoay ngang, thanh này nằm ở cạnh trái / phải). Xoay dọc cả hai đều bằng 0 nên không đổi gì.
 *
 * Dùng windowInsetsPadding nên phần đã được một lớp cha chừa (FitDialog, navigationBarsPadding...) được tính là đã nuốt:
 * gắn thêm ở lớp con không bị cộng đôi lề. Cùng quy tắc với GlassFloatingBar (thanh tab nổi).
 */
@Composable
fun Modifier.horizontalSafeInsets(): Modifier {
    val cutout = WindowInsets.displayCutout
    val navBars = WindowInsets.navigationBars
    val horizontal = remember(cutout, navBars) {
        cutout.union(navBars).only(WindowInsetsSides.Horizontal)
    }
    return windowInsetsPadding(horizontal)
}
