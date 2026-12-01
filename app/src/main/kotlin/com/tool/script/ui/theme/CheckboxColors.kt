package com.tool.script.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import top.yukonga.miuix.kmp.basic.CheckboxColors
import top.yukonga.miuix.kmp.basic.CheckboxDefaults
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Màu nền ô checkbox chưa chọn ở chế độ sáng (không Màu động): đậm hơn chút so với mặc định E6E6E6 của Miuix để ô rõ hơn trên nền thẻ sáng. */
private val LightUncheckedCheckbox = Color(0xFFD4D4D4)

/**
 * Màu checkbox dùng chung cho mọi nơi trong app. Chỉ chế độ sáng và KHÔNG bật Màu động ([LocalMonetEnabled]) mới đổi màu ô chưa chọn;
 * tối và các chế độ Màu động giữ nguyên màu Miuix.
 */
@Composable
fun appCheckboxColors(): CheckboxColors {
    val light = MiuixTheme.colorScheme.background.luminance() > 0.5f
    return if (light && !LocalMonetEnabled.current) {
        CheckboxDefaults.checkboxColors(
            uncheckedBackgroundColor = LightUncheckedCheckbox,
            uncheckedForegroundColor = LightUncheckedCheckbox,
        )
    } else {
        CheckboxDefaults.checkboxColors()
    }
}
