package com.tool.script.ui.files

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import top.yukonga.miuix.kmp.basic.Text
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

/**
 * Một dòng của menu: [selected] đánh dấu mục đang chọn (dấu tick của Miuix); [dividerBefore] chèn một dải ngăn cách phía trên dòng này;
 * [enabled] = false: dòng mờ và không bấm được (menu không đóng khi chạm). [icon] (đường dẫn kiểu AppIcons, tùy chọn): icon bên trái nhãn, hiện ở cả popup thường và menu kính.
 */
internal class MenuRow(val text: String, val selected: Boolean = false, val dividerBefore: Boolean = false, val enabled: Boolean = true, val icon: String? = null, val onClick: () -> Unit)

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
                    enabled = row.enabled,
                    onClick = {
                        state.open = false
                        row.onClick()
                    },
                    icon = row.icon?.let { path ->
                        { modifier ->
                            AsyncImage(
                                model = Util.iconModel(path),
                                contentDescription = null,
                                modifier = modifier.size(20.dp),
                                colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
                            )
                        }
                    },
                )
            },
        )
    }
}

/** Độ mờ của dòng menu bị khóa ([MenuRow.enabled] = false) trong popup thường. */
private const val DisabledRowAlpha = 0.4f

/** Dòng menu có icon bên trái nhãn ([MenuRow.icon]); cùng cỡ chữ và lề với dòng DropdownImpl, dòng đầu / cuối đệm thêm để khớp bo góc popup. */
@Composable
private fun IconMenuRow(row: MenuRow, index: Int, count: Int, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = row.enabled, onClick = onClick)
            .padding(
                start = 20.dp,
                end = 28.dp,
                top = if (index == 0) 16.dp else 12.dp,
                bottom = if (index == count - 1) 16.dp else 12.dp,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = Util.iconModel(row.icon.orEmpty()),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
        )
        Spacer(Modifier.width(14.dp))
        Text(text = row.text, fontSize = 16.sp, color = MiuixTheme.colorScheme.onSurface)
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
                Box(Modifier.graphicsLayer { alpha = if (row.enabled) 1f else DisabledRowAlpha }) {
                    if (row.icon != null) {
                        IconMenuRow(row, index, rows.size) {
                            if (row.enabled) {
                                state.open = false
                                row.onClick()
                            }
                        }
                    } else DropdownImpl(
                        text = row.text,
                        optionSize = rows.size,
                        isSelected = row.selected,
                        index = index,
                        onSelectedIndexChange = {
                            if (row.enabled) {
                                state.open = false
                                row.onClick()
                            }
                        },
                    )
                }
            }
        }
    }
}

/** Nút ba chấm trên thanh trên. Kính: viên kính gắn điểm neo (menu vẽ ở [FileGlassMenuHost]); thường: icon trần mở popup. */
@Composable
internal fun FileMenuButton(rows: List<MenuRow>, state: PageMenuState, description: String, icon: String = AppIcons.FabMenu, pressAlpha: Boolean = false) {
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
            TopBarIcon(icon = icon, description = description, onClick = onClick, pressAlpha = pressAlpha)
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

/** Menu kính phóng ra từ nút neo [state]; chỉ vẽ khi bật giao diện kính. Đặt ở Box gốc, cùng chỗ với nút, ngoài vùng ghi [backdrop]. */
@Composable
internal fun BoxScope.FileGlassMenuHost(rows: List<MenuRow>, state: PageMenuState, backdrop: Backdrop?, icon: String, iconSize: Dp) {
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
                    if (icon == AppIcons.FabAdd) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
                ),
            )
        },
        entries = rows.toEntries(state),
        backdrop = backdrop,
    )
}
