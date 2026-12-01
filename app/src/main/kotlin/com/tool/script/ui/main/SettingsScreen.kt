package com.tool.script.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.tool.script.R
import com.tool.script.ui.feedback.LogEntry
import com.tool.script.ui.feedback.LogStatus
import com.tool.script.ui.theme.isDarkSurface
import com.tool.script.ui.theme.LocalGlassEnabled
import com.tool.script.ui.theme.GlassTopVeil
import com.tool.script.util.AppIcons
import com.tool.script.util.ChangelogEntry
import com.tool.script.util.UpdateController
import com.tool.script.util.UpdateState
import com.tool.script.util.Util
import com.tool.script.util.openUrl
import com.tool.script.util.pending
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.DropdownArrowEndAction
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.MiuixScrollBehavior
import top.yukonga.miuix.kmp.basic.PopupPositionProvider
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.glass.GlassPopupItem
import top.yukonga.miuix.kmp.glass.glassPopupAnchorRow
import top.yukonga.miuix.kmp.glass.glassPopupAnchorValue
import top.yukonga.miuix.kmp.glass.rememberGlassPopupAnchor
import top.yukonga.miuix.kmp.overlay.OverlayListPopup
import top.yukonga.miuix.kmp.utils.MiuixPopupUtils.Companion.PopupLayout
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Cài đặt là một trang (không phải dialog full màn hình): vào bằng cách trượt từ phải như trang con, thanh trên giống trang con ([LargeTitleTopBar]:
// nút quay lại, tiêu đề lớn thu nhỏ khi cuộn, kính / blur theo cài đặt), không có nền động. Chỉ còn MỘT trang, cuộn dọc, từ trên xuống:
// - Thẻ giới thiệu: logo, tên, tác giả | phiên bản, giới thiệu; bên phải là nút cập nhật (kiểm tra / tải / cài, đổi nhãn theo trạng thái).
// - Phần thân: các nhóm cài đặt (Tùy chọn, Liên kết) luôn hiện; khi có bản cập nhật thì nhóm Thay đổi (nhật ký của bản mới) hiện thêm NGAY TRÊN chúng, không ẩn chúng đi.
// Nhật ký chạy lệnh không còn ở trang này (nằm trong cửa sổ menu của màn hình chính).

private val ScreenEdge = 12.dp
private val UpdateButtonHeight = 34.dp

/** Chiều rộng CỐ ĐỊNH của nút cập nhật ở mọi trạng thái: nhãn đổi (Kiểm tra, Đang kiểm tra…, phần trăm khi tải) thì nút không co giãn làm thẻ giới thiệu xếp lại. */
private val UpdateButtonWidth = 112.dp
private const val SETTINGS_PAGE_MILLIS = 320
private const val SETTINGS_BODY_MILLIS = 200

/** Bo góc menu dropdown kính (thư viện mặc định 24dp, giữ 16dp như menu phẳng, cùng DropdownItem trong Render.kt). */
private val GlassDropdownCorner = 16.dp

/** Thời gian chờ hiệu ứng đóng của menu kính chạy xong trước khi gỡ popup. */
private const val GlassDropdownExitMillis = 450L

/**
 * Khung Cài đặt. [content] là các nhóm ([SettingsGroup]) hiện dưới thẻ giới thiệu, luôn hiện. Có bản cập nhật thì nhóm Thay đổi (nhật ký của bản mới)
 * hiện thêm giữa thẻ giới thiệu và [content]. Các nhóm cách nhau 12dp.
 * Back hoặc nút quay lại đóng Cài đặt.
 */
@Composable
internal fun SettingsScreen(
    show: Boolean,
    title: String,
    update: UpdateController,
    blur: Boolean,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    BackHandler(enabled = show) { onDismiss() }
    AnimatedVisibility(
        visible = show,
        enter = slideInHorizontally(tween(SETTINGS_PAGE_MILLIS, easing = FastOutSlowInEasing)) { it },
        exit = slideOutHorizontally(tween(SETTINGS_PAGE_MILLIS, easing = FastOutSlowInEasing)) { it },
    ) {
        // Nền trang là surface đặc: không lấy backdrop của trang phía sau cho các thành phần kính (null thì glass dùng nền đặc).
        CompositionLocalProvider(LocalGlassBackdrop provides null) {
            Box(
                Modifier
                    .fillMaxSize()
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                SettingsMainPage(title = title, update = update, blur = blur, onBack = onDismiss, content = content)
            }
        }
    }
}

@Composable
private fun SettingsMainPage(
    title: String,
    update: UpdateController,
    blur: Boolean,
    onBack: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Thanh trên giống trang con (SubPageScreen): tiêu đề lớn thu nhỏ khi cuộn (MiuixScrollBehavior), có blur thì thanh làm mờ nội dung cuộn phía dưới,
    // giao diện kính thì thanh kính cùng dải phủ nhẹ ([GlassTopVeil]) hiện khi đã cuộn khỏi đầu.
    val titleScroll = MiuixScrollBehavior()
    val backdrop = rememberBarBackdrop(blur)
    val glassBar = LocalGlassEnabled.current
    // Giao diện thường không blur: nội dung bắt đầu ngay dưới thanh (không cuộn xuyên qua); có blur hoặc kính thì cuộn xuyên qua phía sau thanh.
    val listBelowBar = !(backdrop != null || glassBar)
    val scroll = rememberScrollState()
    val activatePx = with(LocalDensity.current) { GlassBarBandOverhang.roundToPx() }
    val scrolled by remember(scroll, activatePx) { derivedStateOf { scroll.value > activatePx } }
    Scaffold(topBar = { LargeTitleTopBar(title = title, scrollBehavior = titleScroll, scrolled = scrolled, onBack = onBack, backdrop = backdrop) }) { inner ->
        Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .nestedScroll(titleScroll.nestedScrollConnection)
                .then(if (backdrop != null) Modifier.layerBackdrop(backdrop) else Modifier)
                .then(if (listBelowBar) Modifier.padding(top = inner.calculateTopPadding()) else Modifier)
                .verticalScroll(scroll)
                .padding(
                    top = (if (listBelowBar) 0.dp else inner.calculateTopPadding()) + 8.dp,
                    start = ScreenEdge,
                    end = ScreenEdge,
                    bottom = inner.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsAboutCard(update = update)
            // Khối thân tự quản khoảng cách (không dùng spacedBy chung): nhóm Thay đổi nằm trong AnimatedVisibility và tự kèm 12dp phía dưới,
            // nên lúc ẩn (không có bản mới) AnimatedVisibility cao 0 và không cộng thêm khoảng cách thừa cho Column ngoài.
            Column {
                AnimatedVisibility(
                    visible = update.state.pending != null,
                    enter = fadeIn(tween(SETTINGS_BODY_MILLIS)) + expandVertically(tween(SETTINGS_BODY_MILLIS)),
                    exit = fadeOut(tween(SETTINGS_BODY_MILLIS)) + shrinkVertically(tween(SETTINGS_BODY_MILLIS)),
                ) {
                    Column {
                        SettingsChangelogGroup(update.state.pending)
                        Spacer(Modifier.height(12.dp))
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { content() }
            }
        }
        // Giao diện kính: dải phủ nhẹ che phần nội dung bị thanh trên làm mờ, NGOÀI lớp backdrop để thanh kính không lấy mẫu chính dải này.
        if (glassBar) {
            GlassTopVeil(
                height = inner.calculateTopPadding() + GlassBarBandOverhang,
                visible = scrolled,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }
        }
    }
}

/**
 * Thẻ giới thiệu ở đầu trang: logo, tên app, tác giả | phiên bản, dòng giới thiệu. Bên phải là nút cập nhật ([SettingsUpdateButton]);
 * thẻ không bấm được (không còn trang Cập nhật riêng).
 */
@Composable
private fun SettingsAboutCard(update: UpdateController) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(settingsCardColor())
            .padding(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painter = painterResource(R.drawable.ic_logo), contentDescription = null, modifier = Modifier.size(48.dp))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.app_name),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = update.version.display,
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            SettingsUpdateButton(update)
        }
        Text(
            text = stringResource(R.string.about_intro),
            modifier = Modifier.padding(top = 10.dp),
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

/** Nhóm Thay đổi: nhật ký các bản mới nhất của bản cập nhật [pending] (null thì không vẽ gì, xảy ra trong lúc mờ dần). */
@Composable
private fun SettingsChangelogGroup(pending: UpdateState.Available?) {
    if (pending == null) return
    SettingsGroup("${stringResource(R.string.update_changes)} · ${stringResource(R.string.update_build, pending.code)}") {
        if (pending.notes.isEmpty()) {
            SettingsCenterRow(stringResource(R.string.update_no_notes), accent = false)
        } else {
            pending.notes.forEachIndexed { index, entry ->
                if (index > 0) SettingsRowDivider()
                SettingsChangelogItem(entry)
            }
        }
    }
}

/**
 * Nút cập nhật nhỏ (viên thuốc) bên phải thẻ giới thiệu, đổi nhãn và việc bấm theo [UpdateController.state]: kiểm tra, có bản mới thì tải
 * và cài ngay trong app (đang tải thì nền nút chạy thanh tiến độ), tải xong thì bấm Cài đặt để mở lại trình cài đặt nếu lỡ đóng.
 * Một kiểu duy nhất cho cả chế độ thường lẫn kính (viên thuốc tự vẽ): nền đặc primary khi có việc để bấm, nền nhạt khi chỉ kiểm tra hoặc đã mới nhất.
 * Chiều rộng cố định ([UpdateButtonWidth]) nên nhãn đổi (kể cả phần trăm khi tải) không làm thẻ giới thiệu xếp lại.
 */
@Composable
private fun SettingsUpdateButton(update: UpdateController, modifier: Modifier = Modifier) {
    val state = update.state
    val label = when (state) {
        UpdateState.Idle -> stringResource(R.string.update_btn_check)
        UpdateState.Checking -> stringResource(R.string.update_checking)
        UpdateState.UpToDate -> stringResource(R.string.update_btn_latest)
        UpdateState.Failed -> stringResource(R.string.update_btn_retry)
        is UpdateState.Available -> stringResource(R.string.update_btn_download)
        is UpdateState.Downloading -> stringResource(R.string.update_btn_downloading, (state.progress * 100).toInt())
        is UpdateState.Downloaded -> stringResource(R.string.update_install)
        is UpdateState.DownloadFailed -> stringResource(R.string.update_btn_retry)
    }
    val solid = state is UpdateState.Available || state is UpdateState.Downloaded || state is UpdateState.DownloadFailed || state == UpdateState.Failed
    val onClick = {
        when (state) {
            UpdateState.Checking, is UpdateState.Downloading -> Unit
            is UpdateState.Available, is UpdateState.DownloadFailed -> update.download()
            is UpdateState.Downloaded -> update.install()
            else -> update.check()
        }
    }
    val primary = MiuixTheme.colorScheme.primary
    val onPrimary = MiuixTheme.colorScheme.onPrimary
    val downloading = state as? UpdateState.Downloading
    val background = when {
        downloading != null -> primary.copy(alpha = 0.45f)
        solid -> primary
        else -> primary.copy(alpha = 0.15f)
    }
    val textColor = if (solid || downloading != null) onPrimary else primary
    Box(
        modifier = modifier
            .width(UpdateButtonWidth)
            .height(UpdateButtonHeight)
            .clip(RoundedCornerShape(UpdateButtonHeight / 2))
            .background(background)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (downloading != null) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(downloading.progress.coerceIn(0f, 1f))
                    .background(primary)
                    .align(Alignment.CenterStart),
            )
        }
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 6.dp),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Dòng chọn một dạng dropdown trong [SettingsCard]: nhãn bên trái, giá trị đang chọn + mũi tên bên phải; bấm để mở menu thả xuống.
 * Hai kiểu (quy tắc dự án): thường ([SettingsFlatDropdownRow], OverlayListPopup + DropdownImpl của Miuix, cùng cách dựng với DropdownItem trong Render.kt)
 * và kính ([SettingsGlassDropdownRow], khi [LocalGlassEnabled]). Mục đang chọn có nền chọn và dấu tích ở cả hai.
 */
@Composable
internal fun SettingsDropdownRow(label: String, options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    if (LocalGlassEnabled.current) SettingsGlassDropdownRow(label, options, selectedIndex, onSelect)
    else SettingsFlatDropdownRow(label, options, selectedIndex, onSelect)
}

@Composable
private fun SettingsFlatDropdownRow(label: String, options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    var holdDown by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current
    val actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions
    BasicComponent(
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        title = label,
        endActions = {
            Text(
                text = options.getOrNull(selectedIndex).orEmpty(),
                modifier = Modifier.padding(end = 8.dp).align(Alignment.CenterVertically).weight(1f, fill = false),
                fontSize = MiuixTheme.textStyles.body2.fontSize,
                color = actionColor,
                textAlign = TextAlign.End,
            )
            DropdownArrowEndAction(actionColor = actionColor)
            // Popup đặt trong endActions (sau cụm giá trị + mũi tên): lấy cụm đó làm điểm neo, mép phải menu thẳng với mũi tên.
            OverlayListPopup(
                show = expanded,
                alignment = PopupPositionProvider.Align.End,
                onDismissRequest = { expanded = false },
                onDismissFinished = { holdDown = false },
            ) {
                ListPopupColumn {
                    options.forEachIndexed { index, text ->
                        DropdownImpl(
                            text = text,
                            optionSize = options.size,
                            isSelected = index == selectedIndex,
                            index = index,
                            onSelectedIndexChange = {
                                haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                                expanded = false
                                onSelect(index)
                            },
                        )
                    }
                }
            }
        },
        onClick = {
            holdDown = true
            expanded = !expanded
            if (expanded) haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        },
        role = Role.DropdownList,
        holdDownState = holdDown,
    )
}

/**
 * Bản kính của [SettingsDropdownRow]: dựng bằng [GlassDropdownPopup] như GlassDropdownRow trong Render.kt, popup vẽ ở lớp popup của Scaffold gốc,
 * neo theo giá trị đang chọn. Trang Cài đặt không cấp backdrop ([LocalGlassBackdrop] = null) nên nền menu là kính phẳng.
 */
@Composable
private fun SettingsGlassDropdownRow(label: String, options: List<String>, selectedIndex: Int, onSelect: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val mounted = remember { mutableStateOf(false) }
    var rowBounds by remember { mutableStateOf(Rect.Zero) }
    // Chỉ giữ tọa độ của hàng; vị trí trong cửa sổ đọc LÚC BẤM. onGloballyPositioned không chạy lại khi hàng bị dịch bằng hiệu ứng vẽ (dialog full màn trượt lên, trang Cài đặt trượt vào) nên vị trí lưu sẵn sẽ lệch.
    var rowCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val anchor = rememberGlassPopupAnchor()
    val haptic = LocalHapticFeedback.current
    val actionColor = MiuixTheme.colorScheme.onSurfaceVariantActions

    BasicComponent(
        modifier = Modifier
            .glassPopupAnchorRow(anchor)
            .onGloballyPositioned { coords ->
                rowCoords = coords
                // Menu đang mở: theo vị trí hàng liên tục như Miuix (trackBounds) nên xoay màn hình / đổi kích thước vẫn đúng neo, không cần đóng menu.
                if (mounted.value && coords.isAttached) rowBounds = coords.boundsInWindow()
            },
        insideMargin = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        title = label,
        endActions = {
            Row(modifier = Modifier.glassPopupAnchorValue(anchor), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = options.getOrNull(selectedIndex).orEmpty(),
                    modifier = Modifier.padding(end = 8.dp).weight(1f, fill = false),
                    color = actionColor,
                    style = MiuixTheme.textStyles.body2,
                    textAlign = TextAlign.End,
                )
                DropdownArrowEndAction(actionColor = actionColor)
            }
        },
        onClick = {
            rowCoords?.takeIf { it.isAttached }?.let { rowBounds = it.boundsInWindow() }
            mounted.value = true
            expanded = true
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        },
        role = Role.DropdownList,
        holdDownState = mounted.value,
    )

    LaunchedEffect(expanded) {
        if (!expanded && mounted.value) {
            delay(GlassDropdownExitMillis)
            if (!expanded) mounted.value = false
        }
    }
    if (!mounted.value) return

    PopupLayout(
        visible = mounted,
        enableWindowDim = false,
        enableBackHandler = false,
        enterTransition = EnterTransition.None,
        exitTransition = ExitTransition.None,
    ) {
        Box(Modifier.fillMaxSize()) {
            GlassDropdownPopup(
                show = expanded,
                onDismissRequest = { expanded = false },
                anchorBounds = rowBounds,
                backdrop = LocalGlassBackdrop.current,
                anchor = anchor,
                cornerRadius = GlassDropdownCorner,
            ) {
                options.forEachIndexed { index, text ->
                    GlassPopupItem(
                        text = text,
                        selected = selectedIndex == index,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.Confirm)
                            expanded = false
                            onSelect(index)
                        },
                    )
                }
            }
        }
    }
}

/** Một mục nhật ký thay đổi: tiêu đề (phiên bản · ngày) đậm, các thay đổi bên dưới mỗi dòng một dấu chấm đầu dòng. */
@Composable
internal fun SettingsChangelogItem(entry: ChangelogEntry) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(text = entry.title, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MiuixTheme.colorScheme.onSurface)
        entry.items.forEach { item ->
            Text(text = "\u2022  $item", fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceVariantActions)
        }
    }
}

/** Một nhóm: nhãn nhỏ phía trên, thẻ bên dưới ([SettingsCard]). */
@Composable
internal fun SettingsGroup(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(
            text = title,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.padding(start = 16.dp, bottom = 6.dp),
        )
        SettingsCard(content)
    }
}

/** Màu nền thẻ Cài đặt: trong suốt nhẹ (onSurface mờ) ở cả chế độ thường lẫn kính, thấy nhẹ nền phía sau; tối đậm hơn sáng một chút để vẫn nhìn rõ thẻ. */
@Composable
internal fun settingsCardColor(): Color =
    MiuixTheme.colorScheme.onSurface.copy(alpha = if (isDarkSurface()) 0.10f else 0.06f)

/** Thẻ bo tròn chứa các dòng. Cả chế độ thường và kính đều dùng nền trong suốt nhẹ ([settingsCardColor]). */
@Composable
internal fun SettingsCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(settingsCardColor()),
        content = content,
    )
}

/** Vạch kẻ mảnh giữa các dòng trong [SettingsCard], chừa lề 16dp hai bên. */
@Composable
internal fun SettingsRowDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
            .height(1.dp)
            .background(MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.2f)),
    )
}

/** Dòng chỉ xem: nhãn bên trái, giá trị bên phải (ví dụ Tác giả). */
@Composable
internal fun SettingsInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(text = label, fontSize = 16.sp, color = MiuixTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        Text(text = value, fontSize = 15.sp, color = MiuixTheme.colorScheme.onSurfaceVariantActions)
    }
}

/** Dòng liên kết: icon bên trái, nhãn, icon mở ra ngoài bên phải. Bấm để mở [url]. */
@Composable
internal fun SettingsLinkItem(icon: String, label: String, url: String) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { openUrl(context, url) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = Util.iconModel(icon),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
        )
        Spacer(Modifier.width(12.dp))
        Text(text = label, fontSize = 16.sp, color = MiuixTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
        AsyncImage(
            model = Util.iconModel(AppIcons.BarExternal),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurfaceVariantSummary),
        )
    }
}

/** Một mục của menu thả xuống khi nhấn giữ dòng log ([SettingsLogItem]). */
internal class LogMenuItem(val label: String, val onClick: () -> Unit)

/**
 * Dòng log trong nhóm Nhật ký chạy script: chấm màu theo trạng thái, tên tính năng, trạng thái bên phải (không có khung nền riêng).
 * Bấm để mở lại log; nhấn giữ thì hiện menu thả xuống gồm các mục [menu] (rỗng thì không nhấn giữ được).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun SettingsLogItem(entry: LogEntry, menu: List<LogMenuItem> = emptyList(), onClick: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    var menuOpen by remember { mutableStateOf(false) }
    val status = entry.status
    val dot = when (status) {
        LogStatus.Running -> MiuixTheme.colorScheme.primary
        LogStatus.Done -> Color(0xFF34C759)
        LogStatus.Failed -> Color(0xFFFF3B30)
        LogStatus.TimedOut, LogStatus.Cancelled -> MiuixTheme.colorScheme.onSurfaceVariantSummary
    }
    val state = when (status) {
        LogStatus.Running -> stringResource(R.string.log_state_running)
        LogStatus.Done -> stringResource(R.string.log_state_done)
        LogStatus.Failed -> stringResource(R.string.log_state_failed, entry.exitCode?.toString().orEmpty())
        LogStatus.TimedOut -> stringResource(R.string.log_state_timeout)
        LogStatus.Cancelled -> stringResource(R.string.log_state_cancelled)
    }
    Box(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = if (menu.isEmpty()) null else {
                        {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            menuOpen = true
                        }
                    },
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
            Spacer(Modifier.width(12.dp))
            Text(text = entry.title, fontSize = 16.sp, color = MiuixTheme.colorScheme.onSurface, maxLines = 1, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text(text = state, fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceVariantActions, maxLines = 1)
        }
        // Menu thả xuống (OverlayListPopup + DropdownImpl của Miuix, như menu ba chấm của log): neo theo dòng, căn mép phải.
        OverlayListPopup(
            show = menuOpen,
            alignment = PopupPositionProvider.Align.End,
            onDismissRequest = { menuOpen = false },
        ) {
            ListPopupColumn {
                menu.forEachIndexed { index, item ->
                    DropdownImpl(
                        text = item.label,
                        optionSize = menu.size,
                        isSelected = false,
                        index = index,
                        onSelectedIndexChange = {
                            menuOpen = false
                            item.onClick()
                        },
                    )
                }
            }
        }
    }
}

/** Dòng chữ giữa thẻ (trạng thái rỗng hoặc hành động nhẹ như Xóa log); [onClick] = null thì không bấm được. */
@Composable
internal fun SettingsCenterRow(text: String, accent: Boolean, onClick: (() -> Unit)? = null) {
    Text(
        text = text,
        fontSize = 15.sp,
        textAlign = TextAlign.Center,
        color = if (accent) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurfaceVariantSummary,
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    )
}
