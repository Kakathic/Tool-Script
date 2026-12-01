package com.tool.script.ui.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.TextStyle

/**
 * TẠM THỜI (chỉ để chẩn đoán lỗi popup lệch neo sau khi xoay màn hình): bảng số liệu nhỏ ở góc dưới trái, không nhận chạm.
 * Chụp màn hình lúc popup bị lệch rồi gửi lại. Xóa sau khi tìm ra nguyên nhân.
 */
@Composable
fun DebugOverlay(modifier: Modifier = Modifier) {
    val density = LocalDensity.current
    val view = LocalView.current
    val config = LocalConfiguration.current
    val container = LocalWindowInfo.current.containerSize
    val bars = WindowInsets.systemBars
    val cutout = WindowInsets.displayCutout
    var probePos by remember { mutableStateOf("?") }
    var rootSize by remember { mutableStateOf("?") }
    var tick by remember { mutableStateOf(0) }
    val onScreen = IntArray(2).also { view.getLocationOnScreen(it) }
    val inWindow = IntArray(2).also { view.getLocationInWindow(it) }
    val metrics = view.resources.displayMetrics
    val text = buildString {
        append("cfg ${config.orientation} ${config.screenWidthDp}x${config.screenHeightDp}dp d${config.densityDpi}\n")
        append("container ${container.width}x${container.height}  view ${view.width}x${view.height}\n")
        append("display ${metrics.widthPixels}x${metrics.heightPixels}\n")
        append("viewOnScreen ${onScreen[0]},${onScreen[1]}  viewInWindow ${inWindow[0]},${inWindow[1]}\n")
        append("bars L${bars.getLeft(density, androidx.compose.ui.unit.LayoutDirection.Ltr)} T${bars.getTop(density)} R${bars.getRight(density, androidx.compose.ui.unit.LayoutDirection.Ltr)} B${bars.getBottom(density)}\n")
        append("cutout L${cutout.getLeft(density, androidx.compose.ui.unit.LayoutDirection.Ltr)} T${cutout.getTop(density)} R${cutout.getRight(density, androidx.compose.ui.unit.LayoutDirection.Ltr)} B${cutout.getBottom(density)}\n")
        append("probe $probePos  root $rootSize  n$tick")
    }
    Box(modifier.fillMaxSize()) {
        Box(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 4.dp, bottom = 96.dp)
                .background(Color(0xCC000000))
                .padding(4.dp)
                .onGloballyPositioned { coords ->
                    val p = coords.positionInWindow()
                    probePos = "${p.x.toInt()},${p.y.toInt()}"
                    val r = coords.findRootSize()
                    rootSize = "${r.first}x${r.second}"
                    tick++
                },
        ) {
            BasicText(text, style = TextStyle(color = Color.White, fontSize = 9.sp, lineHeight = 11.sp))
        }
    }
}

private fun androidx.compose.ui.layout.LayoutCoordinates.findRootSize(): Pair<Int, Int> {
    var c = this
    while (true) c = c.parentLayoutCoordinates ?: break
    return c.size.width to c.size.height
}
