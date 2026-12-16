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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.utils.MiuixIndication

// Menu thả xuống và nút nổi của Quản lý file (không đi qua TOML như PageMenu / PageFab): cùng kiểu với menu ba chấm và nút nổi của các trang,
// dùng lại [PageMenuState] cho trạng thái mở và điểm neo của menu kính.

/**
 * Một dòng của menu: [selected] đánh dấu mục đang chọn (dấu tick của Miuix); [dividerBefore] chèn một dải ngăn cách phía trên dòng này;
 * [enabled] = false: dòng mờ và không bấm được (menu không đóng khi chạm). [icon] (đường dẫn kiểu AppIcons, tùy chọn): icon bên trái nhãn, hiện ở cả popup thường và menu kính (menu kính có icon vẽ bằng IconGlassMenu).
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
    val anchorContent: @Composable () -> Unit = {
        AsyncImage(
            model = Util.iconModel(icon),
            contentDescription = null,
            modifier = Modifier.size(iconSize),
            colorFilter = ColorFilter.tint(
                if (icon == AppIcons.FabAdd) MiuixTheme.colorScheme.onPrimary else MiuixTheme.colorScheme.onSurface,
            ),
        )
    }
    // GlassIconDropdownMenu của Miuix bỏ qua icon của dòng (GlassPopupItem chỉ nhận ImageVector): menu có icon tự vẽ bằng GlassTransformPopup.
    if (rows.any { it.icon != null }) {
        IconGlassMenu(rows, state, backdrop, anchorContent)
        return
    }
    GlassIconDropdownMenu(
        show = state.open,
        onDismissRequest = { state.open = false },
        anchor = state.anchor,
        anchorContent = anchorContent,
        entries = rows.toEntries(state),
        backdrop = backdrop,
    )
}

/** Khoảng đệm trên / dưới vạch ngăn nhóm của [IconGlassMenu] (mặc định Miuix 7.75dp làm vạch cách xa dòng; mỗi dòng đã có đệm 10dp). */
private val IconMenuDividerGap = 0.dp

/** Menu kính có icon bên trái nhãn: cùng popup, khoảng cách và vạch ngăn nhóm với GlassIconDropdownMenu, không có menu con. */
@Composable
private fun BoxScope.IconGlassMenu(rows: List<MenuRow>, state: PageMenuState, backdrop: Backdrop?, anchorContent: @Composable () -> Unit) {
    var hasOpened by remember { mutableStateOf(state.open) }
    if (state.open) hasOpened = true
    if (!hasOpened) return
    var popupShow by remember { mutableStateOf(false) }
    LaunchedEffect(state.open) { popupShow = state.open }
    GlassTransformPopup(
        show = popupShow,
        onDismissRequest = { state.open = false },
        anchor = state.anchor,
        backdrop = backdrop,
        anchorContent = anchorContent,
    ) {
        rows.forEachIndexed { index, row ->
            if (row.dividerBefore && index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(
                        horizontal = GlassPopupDefaults.DividerPaddingHorizontal,
                        vertical = IconMenuDividerGap,
                    ),
                    thickness = GlassPopupDefaults.DividerThickness,
                )
            }
            IconGlassItem(row) {
                state.open = false
                row.onClick()
            }
        }
    }
}

/** Một dòng của [IconGlassMenu]: kích thước, lề và hiệu ứng nhấn theo GlassPopupItem; icon vẽ bằng AsyncImage cùng màu chữ. */
@Composable
private fun IconGlassItem(row: MenuRow, onClick: () -> Unit) {
    val pressedColor = GlassPopupDefaults.itemPressedColor()
    val itemShape = remember { RoundedCornerShape(GlassPopupDefaults.ItemPressRadius) }
    val indication = remember(pressedColor) { MiuixIndication(color = pressedColor.copy(alpha = 1f), pressAlpha = pressedColor.alpha) }
    val base = MiuixTheme.colorScheme.onSurfaceContainer
    val color = when {
        !row.enabled -> base.copy(alpha = 0.4f)
        row.selected -> MiuixTheme.colorScheme.primary
        else -> base
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = GlassPopupDefaults.ItemMinHeight)
            .padding(horizontal = GlassPopupDefaults.ItemPressInset)
            .clip(itemShape)
            .selectable(selected = row.selected, enabled = row.enabled, interactionSource = remember { MutableInteractionSource() }, indication = indication) { onClick() }
            .padding(
                horizontal = GlassPopupDefaults.ItemPaddingHorizontal - GlassPopupDefaults.ItemPressInset,
                vertical = GlassPopupDefaults.ItemPaddingVertical,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = Util.iconModel(row.icon.orEmpty()),
            contentDescription = null,
            modifier = Modifier.padding(end = GlassPopupDefaults.ItemIconGap + 4.dp).size(22.dp),
            colorFilter = ColorFilter.tint(color),
        )
        Text(
            text = row.text,
            fontSize = MiuixTheme.textStyles.body1.fontSize,
            fontWeight = FontWeight.Medium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
