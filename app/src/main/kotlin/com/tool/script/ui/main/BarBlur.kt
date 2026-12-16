package com.tool.script.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.BlendColorEntry
import top.yukonga.miuix.kmp.blur.BlurDefaults
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.material.isRuntimeShaderSupported
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlur
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Làm mờ nền thanh trên và thanh tab khi thẻ cuộn qua phía dưới (miuix-blur, theo ví dụ của Miuix).
// Cách dùng: [rememberBarBackdrop] tạo backdrop, gắn `Modifier.layerBackdrop(backdrop)` vào vùng nội dung,
// thêm `Modifier.barBlur(backdrop)` vào mỗi thanh và để nền thanh trong suốt khi backdrop khác null.
// Nền sau dialog dùng `Modifier.scrimBlur(backdrop)` với backdrop của cả trang; banner thông báo nổi dùng `Modifier.cardBlur`.

private const val BarBlurRadius = 25f
private const val BarBlurTint = 0.8f

/**
 * Dải mờ của thanh trên kính kéo dài thêm bao nhiêu dưới đáy thanh. Miuix 0.9.5-rc01 mặc định 32dp; đặt 16dp để thẻ chạm mép thanh bớt bị mờ / phủ nền.
 * Dùng chung cho ngưỡng kích hoạt: ở màn hình chính, nút chuyển sang viên kính tròn và dải mờ bật khi danh sách cuộn quá đúng chừng này (Main.kt),
 * nên đổi số này thì cả chiều cao blur lẫn chiều cao kích hoạt đổi theo.
 */
val GlassBarBandOverhang = 20.dp

/**
 * Như [GlassBarBandOverhang] nhưng riêng cho thanh trên của dialog full màn hình (SheetTopBar), hiện đang bằng nhau (giống Cài đặt).
 * Cũng là ngưỡng cuộn để thanh trên của dialog bật chất liệu kính. Giảm số này thì dải ngắn lại (0.dp = dải kết thúc đúng đáy thanh).
 */
val DialogGlassBarBandOverhang = GlassBarBandOverhang

/** Máy có hỗ trợ blur không (Android 13+). Dưới mức này thanh giữ nền đặc như cũ và công tắc "Làm mờ nền" bị ẩn. */
fun isBlurSupported(): Boolean = isRuntimeShaderSupported()

/** Tăng khi đổi bố cục (xoay màn hình, đổi cỡ cửa sổ); đổi thì mọi [rememberBarBackdrop] dựng lại lớp đồ họa. */
val LocalBackdropEpoch = compositionLocalOf { 0 }

/** Tăng (sau 2 frame) mỗi lần app quay lại từ nền; [PageList] dựng lại item theo số này để thẻ không biến mất khi HWUI hủy tài nguyên GPU. */
val LocalResumeEpoch = compositionLocalOf { 0 }

/** false trong lúc trang con đang trượt vào; true khi animation chuyển trang đã xong. Thẻ `html` chờ tới lúc đó mới tạo WebView. */
val LocalPageSettled = compositionLocalOf { true }

/**
 * Backdrop ghi lại nội dung để làm mờ; null khi [enabled] = false hoặc máy không hỗ trợ blur.
 * [baseAlpha]: độ đục của lớp nền `surface` vẽ sau nội dung trong backdrop (mặc định 1 = nền đặc, khớp nền đặc của trang).
 * Dialog full màn hình kính có nền thật là surface mờ đặt trên trang đã làm mờ, nên truyền 0: dải blur chỉ lấy các thẻ và để lộ nền thật bên dưới,
 * không phủ thêm một lớp nền đặc tối hơn (nguyên nhân của mép tối ở đáy dải).
 */
@Composable
fun rememberBarBackdrop(enabled: Boolean, baseAlpha: Float = 1f): LayerBackdrop? {
    if (!enabled || !isBlurSupported()) return null
    val surface = MiuixTheme.colorScheme.surface
    // Đổi bố cục: dựng lớp đồ họa mới để ghi lại nội dung theo kích thước mới (xem [LocalBackdropEpoch]).
    val epoch = LocalBackdropEpoch.current
    val layer = key(epoch) { rememberGraphicsLayer() }
    return rememberLayerBackdrop(graphicsLayer = layer) {
        if (baseAlpha > 0f) drawRect(surface.copy(alpha = baseAlpha))
        drawContent()
    }
}

/** Làm mờ phần nội dung nằm sau thanh mang modifier này. [backdrop] = null thì không làm gì (thanh tự vẽ nền đặc). */
@Composable
fun Modifier.barBlur(backdrop: LayerBackdrop?): Modifier {
    if (backdrop == null) return this
    val colors = BlurDefaults.blurColors(
        blendColors = listOf(BlendColorEntry(color = MiuixTheme.colorScheme.surface.copy(alpha = BarBlurTint))),
    )
    return textureBlur(
        backdrop = backdrop,
        shape = RectangleShape,
        blurRadius = BarBlurRadius,
        colors = colors,
    )
}

private const val ScrimBlurRadius = 20f
private const val ScrimDim = 0.35f

/** Nền phía sau dialog: trang bên dưới làm mờ rồi phủ lớp tối nhẹ, thay cho lớp đen đặc. */
@Composable
fun Modifier.scrimBlur(backdrop: LayerBackdrop): Modifier {
    val colors = BlurDefaults.blurColors(
        blendColors = listOf(BlendColorEntry(color = Color.Black.copy(alpha = ScrimDim))),
    )
    return textureBlur(
        backdrop = backdrop,
        shape = RectangleShape,
        blurRadius = ScrimBlurRadius,
        colors = colors,
    )
}

private const val CardBlurRadius = 20f
private const val CardBlurTint = 0.72f

/** Nền kính cho thẻ nổi (banner thông báo): làm mờ phần phía sau theo [shape] rồi phủ [tint] trong suốt một phần. [backdrop] = null thì không làm gì. */
@Composable
fun Modifier.cardBlur(backdrop: LayerBackdrop?, shape: Shape, tint: Color): Modifier {
    if (backdrop == null) return this
    val colors = BlurDefaults.blurColors(
        blendColors = listOf(BlendColorEntry(color = tint.copy(alpha = CardBlurTint))),
    )
    return textureBlur(
        backdrop = backdrop,
        shape = shape,
        blurRadius = CardBlurRadius,
        colors = colors,
    )
}
