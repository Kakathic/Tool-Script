package com.tool.script.ui.files

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.tool.script.ui.main.FabSize
import com.tool.script.ui.main.LocalInGlassBar
import com.tool.script.ui.main.PageMenuState
import com.tool.script.ui.main.TopBarIcon
import com.tool.script.ui.theme.LocalGlassEnabled
import com.tool.script.util.AppIcons
import com.tool.script.util.Util
import top.yukonga.miuix.kmp.basic.DropdownEntry
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.DropdownItem
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassIconDropdownMenu
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Menu thả xuống và nút nổi của Quản lý file (không đi qua TOML như PageMenu / PageFab): cùng kiểu với menu ba chấm và nút nổi của các trang,
// dùng lại [PageMenuState] cho trạng thái mở và điểm neo của menu kính.

/** Một dòng của menu: [selected] đánh dấu mục đang chọn (dấu tick của Miuix); [dividerBefore] chèn một dải ngăn cách phía trên dòng này. */
internal class MenuRow(val text: String, val selected: Boolean = false, val dividerBefore: Boolean = false, val onClick: () -> Unit)

// Kính: mỗi dòng có dividerBefore mở một nhóm mới, Miuix tự vẽ vạch giữa các nhóm.
private fun List<MenuRow>.toEntries(state: PageMenuState): List<DropdownEntry> {
    val groups = mutableListOf<MutableList<MenuRow>>()
    forEachIndexed { index, row ->
        if (index == 0 || row.dividerBefore) groups.add(mutableListOf())
        groups.last().add(row)
    }
    return groups.map { group ->
        DropdownEntry(
            group.map { row ->
                DropdownItem(
                    text = row.text,
                    selected = row.selected,
                    onClick = {
                        state.open = false
                        row.onClick()
                    },
                )
            },
        )
    }
}

/** Popup Miuix thường (không kính), neo theo nơi gọi và căn mép phải. */
@Composable
private fun RowsPopup(rows: List<MenuRow>, state: PageMenuState) {
    OverlayListPopup(
        show = state.open,
        alignment = PopupPositionProvider.Align.End,
        onDismissRequest = { state.open = false },
    ) {
        ListPopupColumn {
            rows.forEachIndexed { index, row ->
                if (row.dividerBefore && index > 0) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp), thickness = 1.5.dp)
                }
                DropdownImpl(
                    text = row.text,
                    optionSize = rows.size,
                    isSelected = row.selected,
                    index = index,
                    onSelectedIndexChange = {
                        state.open = false
                        row.onClick()
                    },
                )
            }
        }
    }
}

/** Nút ba chấm trên thanh trên. Kính: viên kính gắn điểm neo (menu vẽ ở [FileGlassMenuHost]); thường: icon trần mở popup. */
@Composable
internal fun FileMenuButton(rows: List<MenuRow>, state: PageMenuState, description: String, icon: String = AppIcons.FabMenu) {
    val onClick: () -> Unit = { state.open = !state.open }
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
                model = Util.iconModel(icon),
                contentDescription = description,
                modifier = Modifier.size(22.dp).glassPopupAnchorContent(state.anchor),
                colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
            )
        }
    } else {
        Box {
            TopBarIcon(icon = icon, description = description, onClick = onClick)
            RowsPopup(rows, state)
        }
    }
}

/**
 * Nút nổi góc dưới phải. Bấm mở menu [rows]. Kính: viên kính Miuix phủ màu chính (menu vẽ ở [FileGlassMenuHost]); thường: nút tròn màu chính có bóng, popup neo theo nút.
 */
@Composable
internal fun FileFab(rows: List<MenuRow>, state: PageMenuState, backdrop: Backdrop?, description: String, modifier: Modifier = Modifier) {
    val haptic = LocalHapticFeedback.current
    val onClick: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        state.open = !state.open
    }
    Box(modifier) {
        if (LocalGlassEnabled.current) {
            GlassFloatingActionButton(
                onClick = onClick,
                modifier = Modifier.glassPopupAnchor(state.anchor, FabSize / 2, floating = true),
                backdrop = backdrop,
                size = FabSize,
            ) {
                AsyncImage(
                    model = Util.iconModel(AppIcons.FabAdd),
                    contentDescription = description,
                    modifier = Modifier.size(24.dp).glassPopupAnchorContent(state.anchor),
                    colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onPrimary),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(FabSize)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = onClick),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = Util.iconModel(AppIcons.FabAdd),
                    contentDescription = description,
                    modifier = Modifier.size(24.dp),
                    colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onPrimary),
                )
            }
            RowsPopup(rows, state)
        }
    }
}

/** Cỡ nút nổi nhỏ [FileFloatingButton]. */
internal val FloatButtonSize = 44.dp

/**
 * Nút tròn nổi nhỏ (cùng kiểu với [FileFab] nhưng gọn hơn, icon tùy chọn), dùng cho Terminal thay cho thanh trên.
 * [state] != null: bấm mở menu [rows] (kính: menu kính vẽ ở [FileGlassMenuHost] với `onPrimary = true`; thường: popup neo theo nút);
 * [state] == null: bấm chạy [onClick]. Kính: viên kính Miuix làm mờ nội dung phía sau qua [backdrop]; thường: nút tròn màu chính có bóng.
 */
@Composable
internal fun FileFloatingButton(
    icon: String,
    description: String,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    rows: List<MenuRow> = emptyList(),
    state: PageMenuState? = null,
    onClick: () -> Unit = {},
) {
    val haptic = LocalHapticFeedback.current
    val click: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        if (state != null) state.open = !state.open else onClick()
    }
    Box(modifier) {
        if (LocalGlassEnabled.current) {
            GlassFloatingActionButton(
                onClick = click,
                modifier = if (state != null) Modifier.glassPopupAnchor(state.anchor, FloatButtonSize / 2, floating = true) else Modifier,
                backdrop = backdrop,
                size = FloatButtonSize,
            ) {
                AsyncImage(
                    model = Util.iconModel(icon),
                    contentDescription = description,
                    modifier = Modifier.size(22.dp).then(if (state != null) Modifier.glassPopupAnchorContent(state.anchor) else Modifier),
                    colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onPrimary),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(FloatButtonSize)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, role = Role.Button, onClick = click),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = Util.iconModel(icon),
                    contentDescription = description,
                    modifier = Modifier.size(22.dp),
                    colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onPrimary),
                )
            }
            if (state != null) RowsPopup(rows, state)
        }
    }
}

/** Menu kính phóng ra từ nút neo [state]; chỉ vẽ khi bật giao diện kính. Đặt ở Box gốc, cùng chỗ với nút, ngoài vùng ghi [backdrop]. */
@Composable
internal fun BoxScope.FileGlassMenuHost(
    rows: List<MenuRow>,
    state: PageMenuState,
    backdrop: Backdrop?,
    icon: String,
    iconSize: Dp,
    onPrimary: Boolean = icon == AppIcons.FabAdd,
) {
    if (!LocalGlassEnabled.current) return
    GlassIconDropdownMenu(
        show = state.open,
        onDismissRequest = { state.open = false },
        anchor = state.anchor,
        anchorContent = {
            AsyncImage(
                model = Util.iconModel(icon),
                contentDescription = null,
                modifier = Modifier.size(iconSize),
                colorFilter = ColorFilter.tint(
                    if (onPrimary) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
                ),
            )
        },
        entries = rows.toEntries(state),
        backdrop = backdrop,
    )
}
