package com.tool.script.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.tool.script.R
import com.tool.script.config.Fab
import com.tool.script.config.FabEntry
import com.tool.script.config.FabType
import com.tool.script.ui.render.RenderEnv
import com.tool.script.ui.render.isReadonly
import com.tool.script.ui.render.isShown
import com.tool.script.ui.render.lockMessage
import com.tool.script.ui.theme.LocalGlassEnabled
import com.tool.script.util.AppIcons
import com.tool.script.util.Util
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassPopupAnchor
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Độ mờ của icon menu khi `[menu]` ở trạng thái chỉ đọc. */
private const val MenuReadonlyAlpha = 0.4f

/**
 * Trạng thái menu ba chấm của một trang con, đặt ở [SubPageScreen] vì nút nằm ở thanh trên còn menu kính phải nằm ở Box gốc của trang:
 * [open] = menu đang mở, [picking] = mục file / folder đang mở trình chọn, [anchor] = điểm neo để menu kính phóng ra từ chính nút ba chấm.
 */
@Stable
class PageMenuState(val anchor: GlassPopupAnchor, val ref: OpenPopupRef) {
    // Mở / đóng = ghi xóa nhận diện popup trong OpenPopups: trạng thái sống qua xoay, sau khi xoay menu tự mở lại theo vị trí nút mới.
    var open: Boolean
        get() = OpenPopups.current == ref
        set(value) {
            if (value) OpenPopups.open(ref) else OpenPopups.close(ref)
        }
    var picking by mutableStateOf<FabEntry?>(null)
}

@Composable
fun rememberPageMenuState(ref: OpenPopupRef): PageMenuState {
    val anchor = rememberGlassPopupAnchor()
    return remember(anchor, ref) { PageMenuState(anchor, ref) }
}

/** Mục file / folder mở trình chọn tệp, các mục khác chạy qua [onEntry] (xem runFabEntry). */
internal fun PageMenuState.choose(entry: FabEntry, onEntry: (FabEntry) -> Unit) {
    open = false
    if (entry.type == FabType.File || entry.type == FabType.Folder) picking = entry else onEntry(entry)
}

/**
 * Nút ba chấm ở góc phải thanh trên của trang con (khai báo `[menu]` trong file trang, cùng dạng và cùng các type với `[fab]`). Đặt trong `actions` của thanh trên.
 * Chỉ tính các mục đang hiện; không còn mục nào hoặc `[menu]` bị ẩn thì không vẽ nút. Điều kiện của `[menu]` áp cho cả nút
 * (`readonly`: mờ và không bấm được, `lock`: bấm hiện lý do), của từng `[[menu.item]]` áp cho dòng đó.
 * Giao diện kính: nút là viên kính gắn điểm neo, menu là [GlassIconDropdownMenu] phóng ra / thu lại tại chỗ (vẽ ở [PageMenuHost]).
 * Giao diện thường: icon trần, mở popup Miuix neo theo nút.
 */
@Composable
fun PageMenuButton(menu: Fab, env: RenderEnv, state: PageMenuState, onEntry: (FabEntry) -> Unit) {
    val defaultLock = stringResource(R.string.lock_default_msg)
    val description = stringResource(R.string.menu_more)
    val shown = menu.entries.filter { isShown(it.cond, env) }
    if (!isShown(menu.cond, env) || shown.isEmpty()) return
    val readonly = isReadonly(menu.cond, env)
    val lockText = if (readonly) null else lockMessage(menu.cond, env)?.ifBlank { defaultLock }
    val onClick: () -> Unit = {
        if (!readonly) {
            if (lockText != null) env.feedback.showSnackbar(lockText) else state.open = !state.open
        }
    }
    Box(Modifier.graphicsLayer { alpha = if (readonly) MenuReadonlyAlpha else 1f }) {
        if (LocalGlassEnabled.current && LocalInGlassBar.current) {
            GlassIconButton(
                onClick = onClick,
                modifier = Modifier.glassPopupAnchor(
                    anchor = state.anchor,
                    cornerRadius = GlassTopAppBarDefaults.ButtonSize / 2,
                    floating = true,
                ),
            ) {
                AsyncImage(
                    model = Util.iconModel(AppIcons.FabMenu),
                    contentDescription = description,
                    modifier = Modifier.size(22.dp).glassPopupAnchorContent(state.anchor),
                    colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
                )
            }
        } else {
            TopBarIcon(icon = AppIcons.FabMenu, description = description, onClick = onClick)
            FabEntryPopup(show = state.open, onDismiss = { state.open = false }, shown = shown, env = env) { entry -> state.choose(entry, onEntry) }
        }
    }
}

/**
 * Phần của menu ba chấm nằm ở Box gốc của trang con (cùng chỗ với nút nổi, ngoài vùng ghi backdrop): trình chọn file / folder,
 * và ở giao diện kính là [GlassIconDropdownMenu] (menu kính phóng ra từ nút ba chấm rồi thu lại tại chỗ, mẫu của Miuix). Một cấp, không có menu con.
 * Dòng `readonly` mờ và không chọn được, dòng `lock` chọn thì hiện lý do. [backdrop] là cảnh để menu kính làm mờ (null: nền kính phẳng).
 */
@Composable
fun BoxScope.PageMenuHost(menu: Fab, env: RenderEnv, state: PageMenuState, backdrop: Backdrop?, onEntry: (FabEntry) -> Unit) {
    FabPickerSlot(state.picking, env) { state.picking = null }
    if (!LocalGlassEnabled.current) return
    val shown = menu.entries.filter { isShown(it.cond, env) }
    if (!isShown(menu.cond, env) || shown.isEmpty()) return
    GlassEntryMenu(AppIcons.FabMenu, 22.dp, shown, env, state, backdrop, onEntry)
}

/**
 * Menu kính Miuix ([GlassIconDropdownMenu]) phóng ra từ nút neo [PageMenuState.anchor] rồi thu lại tại chỗ; một cấp, không có menu con. Dùng chung cho menu ba chấm
 * và nút nổi. Phải gọi trong Box gốc của trang (cùng chỗ với nút, ngoài lớp ghi backdrop). Dòng `readonly` mờ và không chọn được, dòng `lock` chọn thì hiện lý do.
 * [icon] / [iconSize] là bản sao icon của nút dùng trong hiệu ứng phóng ra.
 */
@Composable
internal fun BoxScope.GlassEntryMenu(
    icon: String,
    iconSize: androidx.compose.ui.unit.Dp,
    shown: List<FabEntry>,
    env: RenderEnv,
    state: PageMenuState,
    backdrop: Backdrop?,
    onEntry: (FabEntry) -> Unit,
) {
    val defaultLock = stringResource(R.string.lock_default_msg)
    val items = shown.map { entry ->
        val rowReadonly = isReadonly(entry.cond, env)
        val rowLock = if (rowReadonly) null else lockMessage(entry.cond, env)?.ifBlank { defaultLock }
        DropdownItem(
            text = fabTitle(entry, env),
            enabled = !rowReadonly,
            onClick = {
                if (rowLock != null) {
                    state.open = false
                    env.feedback.showSnackbar(rowLock)
                } else {
                    state.choose(entry, onEntry)
                }
            },
        )
    }
    GlassIconDropdownMenu(
        show = state.open,
        onDismissRequest = { state.open = false },
        anchor = state.anchor,
        anchorContent = {
            AsyncImage(
                model = Util.iconModel(icon),
                contentDescription = null,
                modifier = Modifier.size(iconSize),
                colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
            )
        },
        entries = listOf(DropdownEntry(items)),
        backdrop = backdrop,
    )
}
