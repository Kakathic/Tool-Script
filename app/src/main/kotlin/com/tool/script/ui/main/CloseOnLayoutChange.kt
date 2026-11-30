package com.tool.script.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalWindowInfo

/**
 * Tự đóng menu / dropdown kính đang mở khi bố cục đổi (xoay màn hình, đổi kích thước cửa sổ, đổi mật độ điểm ảnh).
 *
 * Activity không dựng lại khi xoay (xem configChanges trong AndroidManifest) nên menu kính đang mở vẫn giữ tọa độ neo đã đo lúc bấm
 * (rowBounds trong GlassDropdownRow / SettingsGlassDropdownRow, bộ nhớ đệm của GlassPopupAnchor) và nằm sai chỗ ở hướng mới.
 * Đóng như dropdown mặc định của Android; mở lại sau khi xoay thì đọc tọa độ mới nên đúng vị trí.
 *
 * [open] là trạng thái mở hiện tại, [onClose] đóng menu (nên bỏ luôn lớp popup đang giữ, không chờ hiệu ứng thu lại ở tọa độ cũ).
 */
@Composable
fun CloseOnLayoutChange(open: Boolean, onClose: () -> Unit) {
    val config = LocalConfiguration.current
    val container = LocalWindowInfo.current.containerSize
    val key = "${config.orientation}-${config.screenWidthDp}x${config.screenHeightDp}-${config.densityDpi}-${container.width}x${container.height}"
    val initialKey = remember { key }
    val currentOpen by rememberUpdatedState(open)
    val currentClose by rememberUpdatedState(onClose)
    LaunchedEffect(key) {
        if (key != initialKey && currentOpen) currentClose()
    }
}
