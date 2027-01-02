package com.tool.script.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.background
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding

/**
 * Sửa lỗi popup / dropdown / menu nổi lệch vị trí neo sau khi xoay màn hình.
 *
 * Activity không dựng lại khi xoay (configChanges trong AndroidManifest) và `LocalWindowInfo.containerSize` vẫn giữ kích thước của hướng CŨ
 * (đo trên máy: view 2340x1080 nhưng containerSize 1080x2340). Miuix tính vùng đặt popup (ListPopupLayout, GlassPopupSurface, dialog, sheet)
 * từ containerSize nên bị kẹp vào khung của hướng cũ. Bọc nội dung bằng [WindowInfo] lấy containerSize từ kích thước thật của gốc Compose
 * (cập nhật theo từng lần đo), các thuộc tính còn lại giữ nguyên từ WindowInfo thật.
 */
@Composable
fun ProvideCorrectWindowSize(content: @Composable () -> Unit) {
    val real = LocalWindowInfo.current
    val density = LocalDensity.current
    val info = remember(real, density) { CorrectedWindowInfo(real, density) }
    Box(Modifier.fillMaxSize().onSizeChanged { info.measured = it }) {
        // Xoay ngang trên máy có cutout: chừa hai bên cho mọi màn hình, dải chừa ra cùng màu nền.
        Box(
            Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.surface)
                .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)),
        ) {
            CompositionLocalProvider(LocalWindowInfo provides info) { content() }
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
private class CorrectedWindowInfo(private val real: WindowInfo, private val density: Density) : WindowInfo by real {
    var measured by mutableStateOf(IntSize.Zero)

    override val containerSize: IntSize
        get() = if (measured == IntSize.Zero) real.containerSize else measured

    override val containerDpSize: DpSize
        get() = with(density) { DpSize(containerSize.width.toDp(), containerSize.height.toDp()) }
}
