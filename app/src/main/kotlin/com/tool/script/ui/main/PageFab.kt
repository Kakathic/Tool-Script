package com.tool.script.ui.main

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.tool.script.R
import com.tool.script.config.Fab
import com.tool.script.config.FabEntry
import com.tool.script.config.FabType
import com.tool.script.config.ItemType
import com.tool.script.ui.render.FilePickerSlot
import com.tool.script.ui.render.RenderEnv
import com.tool.script.ui.render.isReadonly
import com.tool.script.ui.render.isShown
import com.tool.script.ui.render.lockMessage
import com.tool.script.ui.theme.LocalGlassEnabled
import com.tool.script.util.AppIcons
import com.tool.script.util.Util
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.glassPopupAnchor
import top.yukonga.miuix.kmp.glass.glassPopupAnchorContent
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme

/** Kích thước nút nổi và lề của nó so với mép phải / phía trên thanh tab (dùng ở Main.kt). */
internal val FabSize = 56.dp
internal val FabSideMargin = 16.dp
internal val FabBottomGap = 16.dp

private const val FabPressedAlpha = 0.6f

/** Hiệu ứng ẩn / hiện nút: thời gian, độ thu nhỏ khi ẩn và quãng trượt xuống (nhỏ để không chui sang thanh tab kính phía dưới). */
private const val FabHideMillis = 200
private const val FabHiddenScale = 0.7f
private val FabHideShift = 16.dp

/** Độ mờ của nút / dòng ở trạng thái chỉ đọc. */
private const val FabReadonlyAlpha = 0.4f

/** Icon mặc định của nút khi chỉ có một mục: theo loại của mục đó. */
private fun FabType.defaultIcon(): String = when (this) {
    FabType.Refresh -> AppIcons.BarRestart
    FabType.Top -> AppIcons.FabTop
    FabType.Button -> AppIcons.BarRun
    FabType.File -> AppIcons.BarFile
    FabType.Folder -> AppIcons.BarFolder
}

/** Nhãn của mục: có `title-sh` (button / file / folder) và đã có kết quả thì lấy dòng đầu của nó, không thì `title`. */
@Composable
internal fun fabTitle(entry: FabEntry, env: RenderEnv): String {
    val sh = entry.item?.titleSh ?: return entry.title
    return env.flags.text(sh)?.lineSequence()?.firstOrNull { it.isNotBlank() }?.trim() ?: entry.title
}

/**
 * Mục file / folder mở trình chọn tệp (như item cùng tên), chọn xong chạy `script` với `$id` là đường dẫn; mục button chạy `script` qua [onEntry].
 * Nút nổi của một trang. Chỉ tính các mục đang hiện (`visible` / `visible-sh`): một mục thì bấm là chạy luôn ([onEntry]); từ hai mục thì mở danh sách
 * (menu Miuix neo theo nút), chọn mục nào chạy mục đó. Không còn mục nào hoặc `[fab]` bị ẩn thì không vẽ nút.
 * Điều kiện của `[fab]` áp cho cả nút: `readonly` thì nút mờ và không bấm được, `lock` thì bấm hiện snackbar lý do.
 * Điều kiện của từng `[[fab.item]]`: `readonly` thì dòng mờ và không chọn được, `lock` thì chọn hiện lý do. Với một mục duy nhất, điều kiện của mục áp lên nút.
 * Icon nút: `icon` của `[fab]`, không có thì icon theo loại (một mục) hoặc icon menu (nhiều mục).
 * Có 2 kiểu: thường (nền màu chính, có bóng) và kính (khi [LocalGlassEnabled]: viên tròn kính Miuix làm mờ nội dung phía sau qua [backdrop], icon màu onPrimary; không có backdrop thì nền màu chính phẳng).
 * [visible] = false thì nút mờ dần, thu nhỏ và trượt xuống nhẹ rồi không nhận chạm (dùng khi danh sách cuộn chạm đáy); menu đang mở thì nút luôn hiện.
 */
@Composable
fun PageFab(
    fab: Fab,
    env: RenderEnv,
    onEntry: (FabEntry) -> Unit,
    modifier: Modifier = Modifier,
    state: PageMenuState,
    visible: Boolean = true,
    backdrop: Backdrop? = null,
) {
    val haptic = LocalHapticFeedback.current
    // Trạng thái mở menu và mục file / folder đang chọn nằm ở [state] (do nơi gọi giữ) vì menu kính vẽ ở Box gốc, xem [PageFabHost].
    val open = state.open
    val defaultLock = stringResource(R.string.lock_default_msg)
    val menuDescription = stringResource(R.string.fab_menu)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressedAlpha by animateFloatAsState(if (pressed) FabPressedAlpha else 1f, tween(90), label = "fabPress")
    // 1 = hiện hẳn, 0 = ẩn hẳn. Menu đang mở thì giữ nút hiện (menu neo theo nút).
    val showFraction by animateFloatAsState(if (visible || open) 1f else 0f, tween(FabHideMillis), label = "fabShow")
    val glass = LocalGlassEnabled.current
    val hideShiftPx = with(LocalDensity.current) { FabHideShift.toPx() }

    val shown = fab.entries.filter { isShown(it.cond, env) }
    if (!isShown(fab.cond, env) || shown.isEmpty()) return
    val single = shown.singleOrNull()
    val icon = fab.icon ?: single?.type?.defaultIcon() ?: AppIcons.FabMenu
    val description = single?.let { fabTitle(it, env) } ?: menuDescription
    // readonly thắng lock (giống item): nút mờ và không bấm được thì không cần hiện lý do.
    val runEntry: (FabEntry) -> Unit = { entry ->
        if (entry.type == FabType.File || entry.type == FabType.Folder) state.picking = entry else onEntry(entry)
    }
    val readonly = isReadonly(fab.cond, env) || (single != null && isReadonly(single.cond, env))
    val lockText = if (readonly) null else (lockMessage(fab.cond, env) ?: single?.let { lockMessage(it.cond, env) })?.ifBlank { defaultLock }

    // Bấm nút: có lock thì hiện lý do, một mục thì chạy luôn, nhiều mục thì mở / đóng menu. Nút đang ẩn hoặc chỉ đọc thì không nhận.
    val onFabClick: () -> Unit = {
        if (!readonly && showFraction > 0.5f) {
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
            when {
                lockText != null -> env.feedback.showSnackbar(lockText)
                single != null -> runEntry(single)
                else -> state.open = !state.open
            }
        }
    }

    Box(modifier) {
        if (glass) {
            // Kính: viên kính Miuix phủ màu chính (GlassFloatingActionButton, cùng màu xanh với nút thường) gắn điểm neo; nhiều mục thì menu kính ([PageFabHost]) phóng ra từ chính nút này rồi thu lại tại chỗ.
            GlassFloatingActionButton(
                onClick = onFabClick,
                modifier = Modifier
                    .glassPopupAnchor(state.anchor, FabSize / 2, floating = true)
                    .graphicsLayer {
                        alpha = (if (readonly) FabReadonlyAlpha else 1f) * showFraction
                        val scale = FabHiddenScale + (1f - FabHiddenScale) * showFraction
                        scaleX = scale
                        scaleY = scale
                        translationY = (1f - showFraction) * hideShiftPx
                    },
                backdrop = backdrop,
                size = FabSize,
            ) {
                AsyncImage(
                    model = Util.iconModel(icon),
                    contentDescription = description,
                    modifier = Modifier.size(24.dp).glassPopupAnchorContent(state.anchor),
                    colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onPrimary),
                )
            }
        } else {
            Box(
                modifier = Modifier
                    .size(FabSize)
                    .graphicsLayer {
                        alpha = pressedAlpha * (if (readonly) FabReadonlyAlpha else 1f) * showFraction
                        val scale = FabHiddenScale + (1f - FabHiddenScale) * showFraction
                        scaleX = scale
                        scaleY = scale
                        translationY = (1f - showFraction) * hideShiftPx
                    }
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.primary)
                    .clip(CircleShape)
                    .clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        enabled = !readonly && showFraction > 0.5f,
                        role = Role.Button,
                        onClick = onFabClick,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = Util.iconModel(icon),
                    contentDescription = description,
                    modifier = Modifier.size(24.dp),
                    colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onPrimary),
                )
            }
            // Thường: popup Miuix neo theo nút (kính dùng menu kính ở Box gốc, xem [PageFabHost]).
            if (single == null) {
                FabEntryPopup(show = state.open, onDismiss = { state.open = false }, shown = shown, env = env) { entry ->
                    state.open = false
                    runEntry(entry)
                }
            }
        }
    }
}

/** Trình chọn file / folder của mục [picking] (null = không mở); chọn xong chạy `script` của mục với `$id` là đường dẫn đã chọn. Dùng chung cho nút nổi và menu ba chấm. */
@Composable
internal fun FabPickerSlot(picking: FabEntry?, env: RenderEnv, onDismiss: () -> Unit) {
    val pickItem = picking?.item
    FilePickerSlot(
        show = pickItem != null,
        title = pickItem?.title.orEmpty(),
        folder = pickItem?.type == ItemType.Folder,
        multi = pickItem?.multi == true,
        ext = pickItem?.ext.orEmpty(),
        start = pickItem?.start ?: "/sdcard",
        separator = pickItem?.separator ?: "\n",
        current = pickItem?.id?.let { env.store[it] }.orEmpty(),
        onDismiss = onDismiss,
        onConfirm = { newValue ->
            val id = pickItem?.id
            onDismiss()
            if (pickItem != null && id != null) {
                env.run(pickItem, pickItem.script, mapOf(id to newValue)) { result ->
                    if (result.ok) env.store[id] = newValue
                }
            }
        },
    )
}

/**
 * Danh sách mục dạng menu Miuix (neo theo nơi gọi, căn mép phải). Dòng `readonly` mờ và không chọn được, dòng `lock` chọn thì hiện snackbar lý do,
 * còn lại gọi [onRun]. Dùng chung cho nút nổi (nhiều mục) và menu ba chấm.
 */
@Composable
internal fun FabEntryPopup(show: Boolean, onDismiss: () -> Unit, shown: List<FabEntry>, env: RenderEnv, onRun: (FabEntry) -> Unit) {
    val defaultLock = stringResource(R.string.lock_default_msg)
    OverlayListPopup(
        show = show,
        alignment = PopupPositionProvider.Align.End,
        onDismissRequest = onDismiss,
    ) {
        ListPopupColumn {
            shown.forEachIndexed { index, entry ->
                val rowReadonly = isReadonly(entry.cond, env)
                val rowLock = if (rowReadonly) null else lockMessage(entry.cond, env)?.ifBlank { defaultLock }
                // Không bọc thêm Box: bọc làm hàng chỉ rộng bằng chữ nên nền nhấn bị cắt ở mép phải menu. Dòng readonly dùng enabled = false (màu mờ của Miuix, không chọn được).
                DropdownImpl(
                    text = fabTitle(entry, env),
                    optionSize = shown.size,
                    isSelected = false,
                    index = index,
                    enabled = !rowReadonly,
                    onSelectedIndexChange = {
                        if (rowLock != null) {
                            onDismiss()
                            env.feedback.showSnackbar(rowLock)
                        } else {
                            onRun(entry)
                        }
                    },
                )
            }
        }
    }
}

/**
 * Phần của nút nổi nằm ở Box gốc (cùng chỗ với nút, ngoài vùng ghi backdrop): trình chọn file / folder, và ở giao diện kính với từ hai mục đang hiện trở lên
 * là menu kính phóng ra từ nút rồi thu lại tại chỗ ([GlassEntryMenu]). Gọi ngay sau [PageFab], cùng [state].
 */
@Composable
fun BoxScope.PageFabHost(fab: Fab, env: RenderEnv, state: PageMenuState, backdrop: Backdrop?, onEntry: (FabEntry) -> Unit) {
    FabPickerSlot(state.picking, env) { state.picking = null }
    if (!LocalGlassEnabled.current) return
    val shown = fab.entries.filter { isShown(it.cond, env) }
    if (!isShown(fab.cond, env) || shown.size < 2) return
    GlassEntryMenu(fab.icon ?: AppIcons.FabMenu, 24.dp, shown, env, state, backdrop, onEntry)
}
