package com.tool.script.ui.search

import androidx.compose.runtime.compositionLocalOf
import com.tool.script.config.Item

/** Yêu cầu cuộn tới một mục sau khi chọn kết quả tìm kiếm: trang [file], item cấp cao nhất [top]; [nonce] để hai lần chọn giống nhau vẫn là hai yêu cầu. */
class SearchFocus(val file: String, val top: Item, val nonce: Int)

/** Cầu nối tới [PageList]: trang đúng [SearchFocus.file] tự cuộn, nháy sáng mục rồi gọi [onDone]. */
class SearchFocusHost(val focus: SearchFocus?, val onDone: (SearchFocus) -> Unit)

val LocalSearchFocus = compositionLocalOf<SearchFocusHost?> { null }
