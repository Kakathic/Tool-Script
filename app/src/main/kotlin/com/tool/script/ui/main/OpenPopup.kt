package com.tool.script.ui.main

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Nhận diện một popup / dropdown đang mở: [kind] là loại (dropdown item, dòng Cài đặt, nút nổi, menu ba chấm, menu log)
 * và [key] là vị trí của hàng / nút đã bấm. So sánh theo giá trị nên sau khi xoay màn hình dựng lại giao diện, hàng được tạo lại
 * vẫn khớp với nhận diện cũ và tự mở lại popup của mình.
 */
data class OpenPopupRef(val kind: String, val key: String)

/**
 * Nơi lưu popup đang mở, sống qua xoay màn hình: không nằm trong phần giao diện bị dựng lại theo khóa bố cục (xem screenKey trong Main.kt).
 *
 * Khi xoay, phần giao diện (kể cả hàng / nút neo và trạng thái mở của từng popup) được dựng lại; nhờ [current], popup đang mở tự mở lại
 * neo theo vị trí mới của hàng / nút đã bấm, thay vì bị đóng hoặc nằm nguyên ở chỗ màn hình dọc. Mở popup mới thì ghi đè nhận diện cũ,
 * nên cùng một lúc chỉ một popup mở, như hành vi cũ.
 *
 * Dùng object (giống ExecutorManager) vì các popup nằm sâu trong cây giao diện ở nhiều tệp khác nhau, không truyền trạng thái qua từng lớp được.
 */
object OpenPopups {
    var current by mutableStateOf<OpenPopupRef?>(null)

    fun open(ref: OpenPopupRef) {
        current = ref
    }

    fun close(ref: OpenPopupRef) {
        if (current == ref) current = null
    }
}

/**
 * Đường dẫn vị trí của item đang được vẽ, ví dụ "wifi.toml#3" hoặc "wifi.toml#3/g1" (item trong group), cấp từ PageList,
 * dialog nhỏ gọn và GroupItem. Dùng làm khóa nhận diện dropdown để hai item dùng chung một id vẫn là hai popup riêng biệt.
 */
val LocalItemPath = staticCompositionLocalOf { "" }
