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
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassTopAppBarDefaults
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import androidx.compose.ui.graphics.Color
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
import top.yukonga.miuix.kmp.glass.GlassPopupSizing
import top.yukonga.miuix.kmp.glass.GlassTransformPopup
import top.yukonga.miuix.kmp.utils.MiuixIndication

// Menu thả xuống và nút nổi của Quản lý file (không đi qua TOML như PageMenu / PageFab): cùng kiểu với menu ba chấm và nút nổi của các trang,
// dùng lại [PageMenuState] cho trạng thái mở và điểm neo của menu kính.

/**
 * Một dòng của menu: [selected] đánh dấu mục đang chọn (dấu tick của Miuix); [dividerBefore] chèn một dải ngăn cách phía trên dòng này;
 * [enabled] = false: dòng mờ và không bấm được (menu không đóng khi chạm). [icon] (đường dẫn kiểu AppIcons, tùy chọn): icon bên trái nhãn, hiện ở cả popup thường và menu kính (menu kính có icon vẽ bằng IconGlassMenu).
 */
internal class MenuRow(val text: String, val selected: Boolean = false, val dividerBefore: Boolean = false, val enabled: Boolean = true, val icon: String? = null, val onClick: () -> Unit)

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
    // Mọi menu kính tự vẽ bằng GlassTransformPopup: GlassIconDropdownMenu của Miuix bỏ qua icon của dòng và cố định đệm quanh vạch ngăn nhóm.
    IconGlassMenu(rows, state, backdrop, anchorContent)
}

/** Khoảng đệm trên / dưới vạch ngăn nhóm của [IconGlassMenu] (mặc định Miuix 7.75dp làm vạch cách xa dòng; mỗi dòng đã có đệm 10dp). */
private val IconMenuDividerGap = 2.dp

/** Chiều rộng tối đa của menu kính [IconGlassMenu] (mặc định Miuix 288dp); popup vẫn tự co theo dòng dài nhất và vùng an toàn của màn hình. */
private val IconMenuMaxWidth = 400.dp

/** Đệm của dòng phía sát vạch ngăn nhóm (dòng ngay trên: đệm dưới; dòng ngay dưới: đệm trên); các phía khác giữ đệm mặc định của Miuix. */
private val IconMenuDividerSideGap = 10.dp

/** Menu kính (icon bên trái nhãn nếu có, dấu tick bên phải cho mục đang chọn): cùng popup, khoảng cách và vạch ngăn nhóm với GlassIconDropdownMenu, không có menu con. */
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
        // Miuix giới hạn popup 288dp: dòng dài (icon + chữ + chỗ dấu tick) bị cắt "…" dù màn hình còn rộng; nâng trần lên, popup vẫn ôm theo dòng dài nhất.
        sizing = GlassPopupSizing(maxWidth = IconMenuMaxWidth),
    ) {
        // Chỗ dấu tick chỉ chừa khi menu có mục đang chọn (menu Nguồn không có thì khỏi tốn ~32dp bên phải).
        val reserveTick = rows.any { it.selected }
        rows.forEachIndexed { index, row ->
            if (row.dividerBefore && index > 0) {
                HorizontalDivider(
                    modifier = Modifier.padding(
                        horizontal = GlassPopupDefaults.DividerPaddingHorizontal,
                        vertical = IconMenuDividerGap,
                    ),
                    thickness = 1.dp,
                )
            }
            IconGlassItem(
                row = row,
                tightTop = row.dividerBefore && index > 0,
                tightBottom = rows.getOrNull(index + 1)?.dividerBefore == true,
                reserveTick = reserveTick,
            ) {
                state.open = false
                row.onClick()
            }
        }
    }
}

/** Một dòng của [IconGlassMenu]: kích thước, lề và hiệu ứng nhấn theo GlassPopupItem; icon vẽ bằng AsyncImage cùng màu chữ. */
@Composable
private fun IconGlassItem(row: MenuRow, tightTop: Boolean, tightBottom: Boolean, reserveTick: Boolean, onClick: () -> Unit) {
    val topPad = if (tightTop) IconMenuDividerSideGap else GlassPopupDefaults.ItemPaddingVertical
    val bottomPad = if (tightBottom) IconMenuDividerSideGap else GlassPopupDefaults.ItemPaddingVertical
    // Chiều cao tối thiểu giảm đúng phần đệm bớt đi, nếu không chữ vẫn bị căn giữa trong 44dp và khoảng trống không đổi.
    val minHeight = GlassPopupDefaults.ItemMinHeight - (GlassPopupDefaults.ItemPaddingVertical - topPad) - (GlassPopupDefaults.ItemPaddingVertical - bottomPad)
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
            .heightIn(min = minHeight)
            .padding(horizontal = GlassPopupDefaults.ItemPressInset)
            .clip(itemShape)
            .selectable(selected = row.selected, enabled = row.enabled, interactionSource = remember { MutableInteractionSource() }, indication = indication) { onClick() }
            .padding(
                start = GlassPopupDefaults.ItemPaddingHorizontal - GlassPopupDefaults.ItemPressInset,
                end = GlassPopupDefaults.ItemPaddingHorizontal - GlassPopupDefaults.ItemPressInset,
                top = topPad,
                bottom = bottomPad,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (row.icon != null) {
            AsyncImage(
                model = Util.iconModel(row.icon),
                contentDescription = null,
                modifier = Modifier.padding(end = GlassPopupDefaults.ItemIconGap + 4.dp).size(22.dp),
                colorFilter = ColorFilter.tint(color),
            )
        }
        Text(
            text = row.text,
            fontSize = MiuixTheme.textStyles.body1.fontSize,
            fontWeight = FontWeight.Medium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (reserveTick) {
            AsyncImage(
                model = Util.iconModel(AppIcons.BarCheck),
                contentDescription = null,
                modifier = Modifier.padding(start = GlassPopupDefaults.ItemIconGap).size(GlassPopupDefaults.ItemTickSize),
                colorFilter = ColorFilter.tint(if (row.selected) MiuixTheme.colorScheme.primary else Color.Transparent),
            )
        }
    }
}
