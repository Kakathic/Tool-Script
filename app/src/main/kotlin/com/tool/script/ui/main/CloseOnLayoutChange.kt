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
 * Chưa còn chỗ dùng: kể từ bản vá giữ popup qua xoay (OpenPopups), menu / dropdown đang mở không bị đóng khi xoay mà tự mở lại
 * neo theo vị trí mới của nút hoặc hàng đã bấm. Giữ lại phòng khi cần đóng nhanh một lớp phủ theo bố cục trong tương lai.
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
