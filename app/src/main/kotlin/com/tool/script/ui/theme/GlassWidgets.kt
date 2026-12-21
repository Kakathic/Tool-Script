package com.tool.script.ui.theme

import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.basic.ButtonColors
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.TextButtonColors
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.basic.TextField
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonDefaults
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.glass.GlassTextField
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Mỗi kiểu UI có 2 chế độ: thường và glass (quy tắc dự án). Các wrapper ở đây chọn bản theo [LocalGlassEnabled]:
// tắt "Giao diện kính" thì y hệt thành phần Miuix thường, bật thì dùng bản glass của miuix-glass.

/** Mức pha trắng làm sáng nền nút thường (Hủy) ở chế độ kính. */
private const val CancelBrighten = 0.12f

/** Giao diện sáng: pha xám thay vì trắng để nút Hủy không bị trắng bệch. */
private val CancelGrayLight = Color(0xFF9E9E9E)
private const val CancelGrayAmount = 0.26f

/**
 * Nút hành động trong dialog. Thường: [TextButton]. Glass: [GlassDialogButton] (nền mờ nhẹ, nút chính dùng màu chủ đạo).
 * [colors] != null (ví dụ nút Hủy vàng / Thoát đỏ của log) thì giữ nguyên màu đó ở cả hai chế độ.
 * [glass] cho phép tắt bản glass ở nơi không phải dialog kính (ví dụ log toàn màn hình).
 */
@Composable
fun DialogButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
    colors: TextButtonColors? = null,
    glass: Boolean = LocalGlassEnabled.current,
) {
    if (glass) {
        val role = if (primary) GlassDialogButtonRole.Primary else GlassDialogButtonRole.Normal
        val resolved = colors?.let { ButtonColors(it.color, it.disabledColor, it.textColor, it.disabledTextColor) }
            ?: GlassDialogButtonDefaults.buttonColors(role).let { base ->
                // Nút thường (Hủy): màu tonal của Miuix có alpha thấp nên nội dung cuộn phía sau lộ xuyên qua; phủ lên surface để nền đục, rồi pha thêm chút trắng (giao diện tối) hoặc chút xám (giao diện sáng) cho nổi hơn.
                if (primary) base else {
                    val surface = MiuixTheme.colorScheme.surface
                    val light = surface.luminance() > 0.5f
                    val tint = if (light) CancelGrayLight else Color.White
                    val amount = if (light) CancelGrayAmount else CancelBrighten
                    ButtonColors(
                        lerp(base.color.compositeOver(surface), tint, amount),
                        lerp(base.disabledColor.compositeOver(surface), tint, amount),
                        base.contentColor,
                        base.disabledContentColor,
                    )
                }
            }
        GlassDialogButton(onClick = onClick, modifier = modifier, role = role, colors = resolved) {
            GlassButtonLabel(text, resolved.contentColor)
        }
    } else {
        TextButton(
            text = text,
            onClick = onClick,
            modifier = modifier,
            colors = colors ?: if (primary) ButtonDefaults.textButtonColorsPrimary() else ButtonDefaults.textButtonColors(),
        )
    }
}

@Composable
private fun RowScope.GlassButtonLabel(text: String, color: androidx.compose.ui.graphics.Color) {
    Text(text = text, color = color, style = MiuixTheme.textStyles.button)
}

/** Bo góc mọi ô nhập chữ ([AppTextField]). */
val TextFieldCornerRadius = 14.dp

/**
 * Khi ô nhập nhiều dòng đang cuộn bên trong (nội dung dài hơn số dòng tối đa), phần cuộn dư ra ở mép trên / dưới không chuyển sang cuộn trang
 * trong cùng một lần vuốt. Ô chưa cuộn được (nội dung ngắn) hoặc vuốt bắt đầu ngoài ô thì trang cuộn bình thường.
 */
@Composable
private fun Modifier.guardNestedScroll(): Modifier {
    val connection = remember {
        object : NestedScrollConnection {
            private var scrolledInside = false

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (consumed.y != 0f) scrolledInside = true
                return if (scrolledInside) Offset(0f, available.y) else Offset.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                val taken = if (scrolledInside) Velocity(0f, available.y) else Velocity.Zero
                scrolledInside = false
                return taken
            }
        }
    }
    return nestedScroll(connection)
}

/**
 * Ô nhập chữ. Thường: [TextField]. Glass: [GlassTextField] (nền mờ trong suốt một phần, chữ nhãn tương phản cao).
 */
@Suppress("DEPRECATION")
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    enabled: Boolean = true,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    cornerRadius: Dp = TextFieldCornerRadius,
    insideMargin: DpSize,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    if (LocalGlassEnabled.current) {
        GlassTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.guardNestedScroll(),
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            label = label,
            enabled = enabled,
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
        )
    } else {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.guardNestedScroll(),
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            label = label,
            enabled = enabled,
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            trailingIcon = trailingIcon,
        )
    }
}

/** Như [AppTextField] bản chuỗi nhưng dùng [TextFieldValue] để đọc / đặt vị trí con trỏ (Terminal: phím ← → HOME END, Tab). */
@Suppress("DEPRECATION")
@Composable
fun AppTextField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    label: String = "",
    enabled: Boolean = true,
    singleLine: Boolean = false,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    cornerRadius: Dp = TextFieldCornerRadius,
    insideMargin: DpSize,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    trailingIcon: @Composable (() -> Unit)? = null,
) {
    if (LocalGlassEnabled.current) {
        GlassTextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.guardNestedScroll(),
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            label = label,
            enabled = enabled,
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions,
            trailingIcon = trailingIcon,
        )
    } else {
        TextField(
            value = value,
            onValueChange = onValueChange,
            modifier = modifier.guardNestedScroll(),
            cornerRadius = cornerRadius,
            insideMargin = insideMargin,
            label = label,
            enabled = enabled,
            singleLine = singleLine,
            maxLines = maxLines,
            keyboardOptions = keyboardOptions,
            trailingIcon = trailingIcon,
        )
    }
}
