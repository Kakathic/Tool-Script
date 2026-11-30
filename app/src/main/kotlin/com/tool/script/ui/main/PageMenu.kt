package com.tool.script.ui.main

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import com.tool.script.R
import com.tool.script.config.Fab
import com.tool.script.config.FabEntry
import com.tool.script.config.FabType
import com.tool.script.ui.render.RenderEnv
import com.tool.script.ui.render.isReadonly
import com.tool.script.ui.render.isShown
import com.tool.script.ui.render.lockMessage
import com.tool.script.util.AppIcons

/** Độ mờ của icon menu khi `[menu]` ở trạng thái chỉ đọc. */
private const val MenuReadonlyAlpha = 0.4f

/**
 * Menu ba chấm ở góc phải thanh trên của trang con (khai báo `[menu]` trong file trang, cùng dạng và cùng các type với `[fab]`).
 * Chỉ tính các mục đang hiện; không còn mục nào hoặc `[menu]` bị ẩn thì không vẽ icon. Bấm icon mở danh sách Miuix neo theo icon.
 * Điều kiện của `[menu]` áp cho cả icon (`readonly`: mờ và không bấm được, `lock`: bấm hiện lý do), của từng `[[menu.item]]` áp cho dòng đó.
 * Mục file / folder mở trình chọn, button chạy `script`; refresh / top qua [onEntry] (xem runFabEntry). Đặt trong `actions` của thanh trên
 * (kính: nút là viên kính nhờ LocalInGlassBar của thanh).
 */
@Composable
fun PageMenuButton(menu: Fab, env: RenderEnv, onEntry: (FabEntry) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf<FabEntry?>(null) }
    val defaultLock = stringResource(R.string.lock_default_msg)
    val description = stringResource(R.string.menu_more)
    val shown = menu.entries.filter { isShown(it.cond, env) }
    if (!isShown(menu.cond, env) || shown.isEmpty()) return
    val readonly = isReadonly(menu.cond, env)
    val lockText = if (readonly) null else lockMessage(menu.cond, env)?.ifBlank { defaultLock }
    val runEntry: (FabEntry) -> Unit = { entry ->
        if (entry.type == FabType.File || entry.type == FabType.Folder) picking = entry else onEntry(entry)
    }
    Box(Modifier.graphicsLayer { alpha = if (readonly) MenuReadonlyAlpha else 1f }) {
        TopBarIcon(icon = AppIcons.FabMenu, description = description, onClick = {
            when {
                readonly -> Unit
                lockText != null -> env.feedback.showSnackbar(lockText)
                else -> open = !open
            }
        })
        FabPickerSlot(picking, env) { picking = null }
        FabEntryPopup(show = open, onDismiss = { open = false }, shown = shown, env = env) { entry ->
            open = false
            runEntry(entry)
        }
    }
}
