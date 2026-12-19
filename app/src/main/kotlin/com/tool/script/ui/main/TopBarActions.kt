package com.tool.script.ui.main

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.tool.script.R
import com.tool.script.config.Item
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import com.tool.script.ui.feedback.LogEntry
import com.tool.script.ui.feedback.LogPrefs
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.tool.script.util.AppAbout
import com.tool.script.ui.files.FileMenuButton
import com.tool.script.ui.files.MenuRow
import com.tool.script.util.AppIcons
import com.tool.script.util.AppVersion
import com.tool.script.util.UpdateController
import com.tool.script.util.UpdateChecker
import com.tool.script.util.UpdateState
import com.tool.script.util.openUrl
import android.content.Context
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Column
import android.widget.Toast
import com.tool.script.util.CopyResult
import com.tool.script.util.copyToClipboard
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.rotate
import com.tool.script.ui.theme.DialogButton
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import coil3.compose.AsyncImage
import com.tool.script.ui.theme.CompactRipple
import com.tool.script.ui.theme.ThemeMode
import com.tool.script.util.Util
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.staticCompositionLocalOf
import com.tool.script.ui.theme.LocalGlassEnabled
import top.yukonga.miuix.kmp.blur.LayerBackdrop
import top.yukonga.miuix.kmp.basic.Checkbox
import com.tool.script.ui.theme.appCheckboxColors
import top.yukonga.miuix.kmp.basic.TopAppBarDefaults
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.glass.GlassPopupDefaults
import top.yukonga.miuix.kmp.glass.glassSurface
import top.yukonga.miuix.kmp.glass.GlassTopAppBar
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Icon ở thanh trên cùng:
// Cài đặt (sát lề phải) -> màn hình toàn màn hình có X ở góc trái: giao diện, tùy chọn, liên kết;
// Nguồn -> màn hình toàn màn hình có X ở góc trái: nhóm ứng dụng (khởi động lại, đóng) và nhóm thiết bị (tắt / khởi động lại máy).
// Cả hai vẽ ở gốc Main ([ToolbarFullScreen]), nên nút chỉ mở / đóng cờ hiển thị còn nội dung đặt cạnh LogFullScreen.

/** true bên trong slot của GlassTopAppBar: [TopBarIcon] vẽ thành nút kính. */
val LocalInGlassBar = staticCompositionLocalOf { false }

/** Độ trong của icon khi đang nhấn (chế độ [TopBarIcon] pressAlpha). */
private const val PressedIconAlpha = 0.4f

/**
 * Icon bấm được ở thanh trên; [icon] tính từ assets/configs/ giống icon tab.
 * Vùng chạm 48dp, hiệu ứng nhấn là gợn sóng tròn nhỏ ([CompactRipple]) thay cho ô chữ nhật phủ kín mặc định;
 * [pressAlpha] = true thì bỏ gợn sóng, icon mờ đi trong lúc nhấn.
 */
@Composable
fun TopBarIcon(icon: String, description: String, onClick: () -> Unit, circle: Boolean = false, pressAlpha: Boolean = false, badge: Boolean = false) {
    // Trong GlassTopAppBar (giao diện kính): nút là viên kính GlassIconButton của Miuix thay cho icon trần.
    if (LocalInGlassBar.current) {
        Box {
            GlassIconButton(onClick = onClick) {
                AsyncImage(
                    model = Util.iconModel(icon),
                    contentDescription = description,
                    modifier = Modifier.size(22.dp),
                    colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
                )
            }
            // Nút kính 44dp, icon 22dp ở giữa (cách mép 11dp): chấm đặt sát góc trên phải của icon (cách mép 8dp, cùng tỉ lệ với nhánh không kính: 12dp -> 9dp), không còn nằm ở vòng ngoài.
            if (badge) BadgeDot(Modifier.align(Alignment.TopEnd).padding(top = 8.dp, end = 8.dp))
        }
        return
    }
    val interactionSource = remember { MutableInteractionSource() }
    val rippleColor = MiuixTheme.colorScheme.onBackground
    val ripple = remember(rippleColor) { CompactRipple(color = rippleColor) }
    // pressAlpha: không gợn sóng, icon mờ đi khi đang nhấn (dùng cho icon cài đặt / nguồn).
    val pressed by interactionSource.collectIsPressedAsState()
    val pressedAlpha by animateFloatAsState(if (pressAlpha && pressed) PressedIconAlpha else 1f, tween(90), label = "iconPress")
    Box(
        modifier = Modifier
            .size(48.dp)
            .graphicsLayer { alpha = pressedAlpha }
            .clickable(
                interactionSource = interactionSource,
                indication = if (pressAlpha) null else ripple,
                role = Role.Button,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (circle) {
            // Nền tròn bo quanh icon để nút nổi rõ trên thanh (dùng cho X / tích của dialog).
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = Util.iconModel(icon),
                    contentDescription = description,
                    modifier = Modifier.size(20.dp),
                    colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
                )
            }
        } else {
            AsyncImage(
                model = Util.iconModel(icon),
                contentDescription = description,
                modifier = Modifier.size(24.dp),
                colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurfaceVariantActions),
            )
        }
        if (badge) BadgeDot(Modifier.align(Alignment.TopEnd).padding(top = 9.dp, end = 9.dp))
    }
}

/** Chấm đỏ báo có thông tin mới (đặt ở góc trên phải icon). */
@Composable
private fun BadgeDot(modifier: Modifier = Modifier) {
    Box(modifier.size(9.dp).clip(CircleShape).background(Color(0xFFE5484D)))
}

/** Độ đậm nền ô đang chọn / đang bật trong hộp thoại cài đặt (0.16, bằng ô chọn nhiều mục). */
private const val ThemeSelectedAlpha = 0.16f

/**
 * Backdrop của chính màn hình toàn màn hình (Cài đặt / Nguồn) khi bật kính; null nếu không có (tắt blur). Chỉ dành cho thanh trên (GlassTopAppBar, nằm ngoài lớp được ghi).
 * KHÔNG dùng cho thành phần nằm trong nội dung cuộn: nội dung chính là lớp được ghi, thành phần kính lấy mờ từ lớp chứa nó sẽ tự vẽ vào chính mình
 * và làm tiến trình render chết ngay (lỗi native ở RenderThread, không qua được bộ bắt lỗi Java nên không hiện màn hình lỗi).
 */
val LocalGlassScreenBackdrop = staticCompositionLocalOf<LayerBackdrop?> { null }

/** Một dòng bật / tắt trong [SettingsToggleCard]. */
internal class SettingToggle(val label: String, val checked: Boolean, val onChange: (Boolean) -> Unit)

/**
 * Một dòng bật / tắt trong thẻ riêng: chữ bên trái, ô tích tròn của Miuix bên phải.
 * Bấm cả thẻ để đổi trạng thái, hộp thoại giữ nguyên.
 */
@Composable
internal fun SettingsToggleCard(toggle: SettingToggle) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f)),
    ) {
        SettingsToggleRow(toggle)
    }
}

@Composable
internal fun SettingsToggleRow(toggle: SettingToggle) {
    val on = toggle.checked
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { toggle.onChange(!on) }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = toggle.label,
            color = MiuixTheme.colorScheme.onSurface,
            fontSize = 16.sp,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(12.dp))
        Checkbox(
            state = if (on) ToggleableState.On else ToggleableState.Off,
            colors = appCheckboxColors(),
            onClick = { toggle.onChange(!on) },
        )
    }
}

/** Nút Cài đặt ở thanh trên (icon bánh răng, đặt sát lề phải): bấm để mở [SettingsDialog]. [badge] = true thì có chấm đỏ (đang có bản cập nhật). */
@Composable
fun SettingsButton(onClick: () -> Unit, badge: Boolean = false) {
    TopBarIcon(
        icon = AppIcons.BarSettings,
        description = stringResource(R.string.settings_title),
        onClick = onClick,
        pressAlpha = true,
        badge = badge,
    )
}

/** Nhãn nhóm trong hộp thoại cài đặt (lề trái 4dp, khớp mép các ô bên dưới). */
@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        fontSize = 13.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 4.dp),
    )
}

/** Một nhóm trong hộp thoại cài đặt: nhãn nhỏ phía trên, các điều khiển bên dưới cách nhau 8dp. */
@Composable
private fun SettingsSection(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsSectionLabel(title)
        content()
    }
}

/** Lề vạch kẻ của dòng trong thẻ: 16dp hai bên, khớp padding ngang của dòng. */
private val RowDividerStart = 16.dp
private val RowDividerEnd = 16.dp

/** Vạch kẻ mảnh trong thẻ; [startInset] / [endInset] chừa lề hai bên (thẻ giới thiệu đã có padding riêng nên để 0). */
@Composable
private fun SettingsCardDivider(startInset: Dp = 0.dp, endInset: Dp = 0.dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .padding(start = startInset, end = endInset)
            .height(1.dp)
            .background(MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.2f)),
    )
}

/**
 * Màn hình toàn màn hình của Cài đặt / Nguồn: thanh trên có X ở góc trái (đóng) và tiêu đề ở giữa, nội dung cuộn bên dưới.
 * Bật Giao diện kính ([LocalGlassEnabled]) thì thanh trên là GlassTopAppBar của Miuix (nút X dạng kính, nền mờ dần khi cuộn).
 * Vẽ thẳng trong cây giao diện, đặt ở gốc Main (trên DialogBlurScrim): có blur thì trang phía sau mờ và tối nhẹ, nền màn hình trong suốt một phần;
 * không có blur thì nền đặc. Back và X đều đóng.
 */
@Composable
fun ToolbarFullScreen(
    show: Boolean,
    title: String,
    onDismiss: () -> Unit,
    // true = luôn dùng thanh trên phẳng (nền mờ đặc nhẹ) kể cả khi bật giao diện kính, không dùng GlassTopAppBar blur (trang Tìm kiếm).
    flatBar: Boolean = false,
    // Phần cố định dưới thanh trên (không cuộn theo nội dung), ví dụ ô tìm kiếm; khác null thì luôn dùng thanh phẳng.
    header: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val requests = LocalBlurRequests.current
    if (requests != null) {
        DisposableEffect(show, requests) {
            if (show) requests.dialogs++
            onDispose { if (show) requests.dialogs-- }
        }
    }
    BackHandler(enabled = show, onBack = onDismiss)
    AnimatedVisibility(
        visible = show,
        enter = slideInVertically(tween(260, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(160)),
        exit = slideOutVertically(tween(220)) { it } + fadeOut(tween(180)),
    ) {
        val base = MiuixTheme.colorScheme.background
        val glass = LocalGlassEnabled.current
        val scrollState = rememberScrollState()
        if (glass && !flatBar && header == null) {
            // Giao diện kính: thanh trên là GlassTopAppBar của Miuix (nút X dạng viên kính, nền mờ dần khi nội dung cuộn qua phía dưới),
            // nội dung cuộn tràn lên dưới thanh để có gì đó cho kính làm mờ.
            // Tắt "Làm mờ nền" (requests = null) thì vẫn là thanh kính nhưng không blur.
            val contentBackdrop = rememberBarBackdrop(requests != null)
            val scrolled by remember(scrollState) { derivedStateOf { scrollState.value > 0 } }
            val topInset = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (requests != null) base.copy(alpha = 0.6f) else base)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                CompositionLocalProvider(LocalGlassScreenBackdrop provides contentBackdrop) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (contentBackdrop != null) Modifier.layerBackdrop(contentBackdrop) else Modifier)
                            .verticalScroll(scrollState)
                            .navigationBarsPadding()
                            .padding(start = 16.dp, end = 16.dp, top = topInset + TopAppBarDefaults.CollapsedHeight + 8.dp, bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(18.dp),
                        content = content,
                    )
                }
                TopBlurFrame(backdrop = contentBackdrop, visible = scrolled, modifier = Modifier.align(Alignment.TopCenter)) {
                GlassTopAppBar(
                    title = title,
                    isContentScrolled = scrolled,
                    expandable = false,
                    backdrop = contentBackdrop,
                    progressiveBlur = false,
                    backgroundAlpha = { 0f },
                    bandOverhang = 0.dp,
                    navigationIcon = {
                        GlassIconButton(onClick = onDismiss) {
                            AsyncImage(
                                model = Util.iconModel(AppIcons.BarClose),
                                contentDescription = stringResource(R.string.action_cancel),
                                modifier = Modifier.size(20.dp),
                                colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
                            )
                        }
                    },
                )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (requests != null) base.copy(alpha = 0.6f) else base)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .statusBarsPadding()
                    .navigationBarsPadding(),
            ) {
                Box(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 10.dp)) {
                    Text(
                        text = title,
                        modifier = Modifier.align(Alignment.Center).padding(horizontal = 52.dp),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Box(Modifier.align(Alignment.CenterStart)) {
                        TopBarIcon(icon = AppIcons.BarClose, description = stringResource(R.string.action_cancel), onClick = onDismiss, circle = true)
                    }
                }
                header?.let { fixed ->
                    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)) { fixed() }
                    // Đường kẻ dưới phần cố định (như màn hình chọn): nội dung cuộn bên dưới bị cắt gọn ở đường này.
                    HorizontalDivider(Modifier.padding(horizontal = 16.dp))
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState)
                        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                    content = content,
                )
            }
        }
    }
}

/**
 * Trang Cài đặt ([SettingsScreen]): thẻ giới thiệu ở đầu (bên phải có nút cập nhật: kiểm tra / tải / cài), rồi các nhóm thẻ, từ trên xuống:
 * - Tùy chọn: một thẻ chung. Dòng đầu là Giao diện dạng dropdown (Hệ thống / Sáng / Tối), tiếp theo mỗi tùy chọn một dòng có ô tích:
 *   Màu động (áp lên mục đang chọn), Làm mờ nền và Giao diện kính (chỉ hiện khi máy hỗ trợ), Rung khi chạm.
 * - Liên kết: GitHub và liên kết khác.
 *   Dòng GitHub ghi kèm tên tác giả ("GitHub • Kakathic").
 *   Khi có bản cập nhật, nhóm Thay đổi (nhật ký của bản mới) hiện ngay trên nhóm Tùy chọn; các nhóm cài đặt vẫn hiện bình thường.
 * Nhật ký chạy lệnh không còn ở đây: nằm trong cửa sổ menu của màn hình chính ([MenuDialog]).
 * Ngôn ngữ không còn ở đây: đổi bằng item `app_language` trong TOML.
 */
@Composable
fun SettingsDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    current: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    haptic: Boolean,
    onHapticChange: (Boolean) -> Unit,
    blur: Boolean,
    onBlurChange: (Boolean) -> Unit,
    glass: Boolean,
    onGlassChange: (Boolean) -> Unit,
    update: UpdateController,
) {
    // Mỗi lần mở Cài đặt đều kiểm tra lại phiên bản mới.
    LaunchedEffect(show) { if (show) update.checkOnOpen() }
    SettingsScreen(
        show = show,
        title = stringResource(R.string.settings_title),
        update = update,
        blur = blur,
        onDismiss = onDismiss,
    ) {
        SettingsGroup(stringResource(R.string.menu_section_options)) {
            SettingsDropdownRow(
                label = stringResource(R.string.menu_section_appearance),
                options = BASE_THEME_MODES.map { stringResource(it.labelRes) },
                selectedIndex = BASE_THEME_MODES.indexOf(current.base),
                onSelect = { index -> onSelect(BASE_THEME_MODES[index].withMonet(current.monet)) },
            )
            SettingsRowDivider()
            SettingsToggleRow(SettingToggle(stringResource(R.string.option_dynamic_color), current.monet) { onSelect(current.withMonet(it)) })
            if (isBlurSupported()) {
                SettingsRowDivider()
                SettingsToggleRow(SettingToggle(stringResource(R.string.option_blur), blur, onBlurChange))
                SettingsRowDivider()
                SettingsToggleRow(SettingToggle(stringResource(R.string.option_glass), glass, onGlassChange))
            }
            SettingsRowDivider()
            SettingsToggleRow(SettingToggle(stringResource(R.string.option_haptic), haptic, onHapticChange))
        }
        SettingsGroup(stringResource(R.string.menu_section_links)) {
            SettingsLinkItem(AppIcons.BarGithub, "${stringResource(R.string.link_github)} \u2022 ${AppAbout.Author}", AppAbout.GithubUrl)
            if (AppAbout.OtherUrl.isNotBlank()) {
                SettingsRowDivider()
                SettingsLinkItem(AppIcons.BarLink, stringResource(R.string.link_other), AppAbout.OtherUrl)
            }
        }
    }
}

/**
 * Cửa sổ menu mở từ icon 3 gạch cạnh tên app (màn hình chính): ngăn kéo trượt từ mép trái sang phải, rộng 80% màn hình, cao hết màn hình ([SideDrawer]).
 * Chạm vào vùng bên phải ngoài ngăn, vuốt ngược sang trái, hoặc Back để đóng.
 * Hàng tiêu đề có nút Tìm kiếm tròn ([onOpenSearch]). Đầu tiên là nhóm "Công cụ" gồm "Quản lý file" ([onOpenFiles]), "Terminal" ([onOpenTerminal]) và các mục thêm từ thư mục `tools/` ([tools], [onOpenTool]); tiếp theo là nhóm "Trang đã vào", cuối cùng là nhóm "Nhật ký chạy script" ([ScriptLogGroup]): bấm tiêu đề để thu gọn / mở rộng, [SETTINGS_LOG_SHOWN] log mới nhất của phiên này,
 * bấm vào log để mở lại (dạng dialog nhỏ) và đóng menu, nhấn giữ một log để hiện menu thả xuống (Mở, Sao chép log, và Xóa với log đã xong; Xóa còn hỏi xác nhận, [onDeleteLog]). Danh sách log không có khung bao quanh.
 */
@Composable
fun MenuDialog(
    show: Boolean,
    onDismiss: () -> Unit,
    // Tiêu đề ngăn menu: tên app (app chính hoặc app phụ đang mở).
    title: String,
    logs: List<LogEntry>,
    onOpenLog: (LogEntry) -> Unit,
    onDeleteLog: (LogEntry) -> Unit,
    // Các trang con đã vào gần đây (mới nhất trước, đã lọc trùng, tối đa [PageHistory.MAX]) và hành động mở lại một trang.
    pages: List<PageVisit>,
    onOpenPage: (PageVisit) -> Unit,
    onOpenFiles: () -> Unit,
    onOpenTerminal: () -> Unit,
    // Mục cố định đọc từ thư mục `tools/` (thẻ chat) và hành động mở một mục.
    tools: List<Item> = emptyList(),
    onOpenTool: (Item) -> Unit = {},
    onOpenSearch: () -> Unit,
    edge: DrawerEdgeState? = null,
) {
    // Log đang chờ xác nhận xóa; giữ bản cuối để chữ trong popup không đổi trong lúc nó mờ dần.
    var pendingDelete by remember { mutableStateOf<LogEntry?>(null) }
    var lastDelete by remember { mutableStateOf<LogEntry?>(null) }
    pendingDelete?.let { lastDelete = it }
    SideDrawer(show = show, onDismissRequest = onDismiss, title = title, widthFraction = MENU_WINDOW_FRACTION, edge = edge, titleAction = {
        // Nút Tìm kiếm cùng hàng với tiêu đề Menu: một viên thuốc chứa cả chữ và icon; bấm đóng ngăn rồi mở trang Tìm kiếm.
        Row(
            modifier = Modifier
                .padding(end = 12.dp)
                .height(36.dp)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.onSurfaceVariantActions.copy(alpha = 0.14f))
                .clickable {
                    onDismiss()
                    onOpenSearch()
                }
                .padding(start = 12.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = Util.iconModel(AppIcons.BarSearch),
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurface),
            )
            Spacer(Modifier.width(6.dp))
            Text(text = stringResource(R.string.search_title), fontSize = 15.sp, color = MiuixTheme.colorScheme.onSurface)
        }
    }) {
        val scroll = rememberScrollState()
        Column(Modifier.fillMaxWidth().weight(1f).fadingEdges(scroll).verticalScroll(scroll)) {
            // Nhóm "Công cụ": Quản lý file và Terminal (mỗi mục mở một Activity riêng, đóng menu trước).
            ToolsGroup(
                tools = tools,
                onOpenTool = { tool ->
                    onDismiss()
                    onOpenTool(tool)
                },
                onOpenFiles = {
                    onDismiss()
                    onOpenFiles()
                },
                onOpenTerminal = {
                    onDismiss()
                    onOpenTerminal()
                },
            )
            VisitedPagesGroup(
                pages = pages,
                onOpenPage = { visit ->
                    onDismiss()
                    onOpenPage(visit)
                },
            )
            ScriptLogGroup(
                logs = logs,
                onOpenLog = { entry ->
                    onDismiss()
                    onOpenLog(entry)
                },
                onRequestDelete = { pendingDelete = it },
            )
        }
    }
    // Popup xác nhận xóa: vẽ ở lớp popup của Scaffold gốc (fullScreen = true) nên nằm trên ngăn menu.
    BlurDialog(
        show = show && pendingDelete != null,
        onDismissRequest = { pendingDelete = null },
        title = stringResource(R.string.action_confirm),
        summary = lastDelete?.let { stringResource(R.string.confirm_delete_log, it.title) },
        centered = true,
        fullScreen = true,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DialogButton(text = stringResource(R.string.action_cancel), onClick = { pendingDelete = null }, modifier = Modifier.weight(1f))
            DialogButton(
                text = stringResource(R.string.action_delete),
                onClick = {
                    pendingDelete?.let(onDeleteLog)
                    pendingDelete = null
                },
                modifier = Modifier.weight(1f),
                primary = true,
            )
        }
    }
}

/**
 * Nhóm "Nhật ký chạy script": hàng tiêu đề (nhãn nhỏ + mũi tên) bấm để thu gọn / mở rộng, thu gọn thì không hiện gì bên dưới.
 * Mặc định mở rộng; trạng thái thu gọn / mở rộng được lưu ([LogPrefs]) nên còn nguyên sau khi đóng menu hay khởi động lại app. Chưa có log thì hiện dòng trống.
 */
@Composable
private fun ScriptLogGroup(logs: List<LogEntry>, onOpenLog: (LogEntry) -> Unit, onRequestDelete: (LogEntry) -> Unit) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(LogPrefs.loadLogGroupExpanded(context)) }
    val arrow by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "logArrow")
    val summaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    expanded = !expanded
                    LogPrefs.saveLogGroupExpanded(context, expanded)
                }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.menu_section_log),
                color = summaryColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            AsyncImage(
                model = Util.iconModel(AppIcons.BarChevron),
                contentDescription = null,
                modifier = Modifier.size(20.dp).rotate(arrow),
                colorFilter = ColorFilter.tint(summaryColor),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
        ) {
            // Không có khung bao quanh: các dòng log nằm thẳng trên nền ngăn menu, giữ vạch kẻ mảnh giữa các dòng.
            Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                if (logs.isEmpty()) {
                    SettingsCenterRow(stringResource(R.string.log_history_empty), accent = false, vertical = 10.dp)
                } else {
                    logs.asReversed().take(SETTINGS_LOG_SHOWN).forEachIndexed { index, entry ->
                        // Nhấn giữ: menu thả xuống Mở / Sao chép log / Xóa. Log đang chạy không xóa được nên không có mục Xóa.
                        val menu = buildList {
                            add(LogMenuItem(stringResource(R.string.action_open)) { onOpenLog(entry) })
                            add(
                                LogMenuItem(stringResource(R.string.log_copy)) {
                                    val message = when (copyToClipboard(context, entry.title, entry.output)) {
                                        CopyResult.Full -> R.string.log_copied
                                        CopyResult.Truncated -> R.string.log_copied_truncated
                                        CopyResult.Failed -> R.string.log_copy_failed
                                    }
                                    Toast.makeText(context, context.getString(message), Toast.LENGTH_SHORT).show()
                                },
                            )
                            if (!entry.running) add(LogMenuItem(stringResource(R.string.action_delete)) { onRequestDelete(entry) })
                        }
                        SettingsLogItem(entry, menu) { onOpenLog(entry) }
                    }
                }
            }
        }
    }
}

/** Nhóm "Công cụ": Quản lý file, Terminal và các mục thêm từ thư mục `tools/` ([tools]); bấm tiêu đề để thu gọn / mở rộng, trạng thái được lưu ([LogPrefs]). */
@Composable
private fun ToolsGroup(tools: List<Item>, onOpenTool: (Item) -> Unit, onOpenFiles: () -> Unit, onOpenTerminal: () -> Unit) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(LogPrefs.loadToolsGroupExpanded(context)) }
    val arrow by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "toolsArrow")
    val summaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    expanded = !expanded
                    LogPrefs.saveToolsGroupExpanded(context, expanded)
                }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.menu_section_tools),
                color = summaryColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            AsyncImage(
                model = Util.iconModel(AppIcons.BarChevron),
                contentDescription = null,
                modifier = Modifier.size(20.dp).rotate(arrow),
                colorFilter = ColorFilter.tint(summaryColor),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
        ) {
            Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                PowerRow(AppIcons.BarFolder, stringResource(R.string.files_title), onOpenFiles)
                PowerRow(AppIcons.BarTerminal, stringResource(R.string.terminal_title), onOpenTerminal)
                tools.forEach { tool -> PowerRow(tool.icon ?: AppIcons.BarSend, tool.title) { onOpenTool(tool) } }
            }
        }
    }
}

/**
 * Nhóm "Trang đã vào": tối đa [PageHistory.MAX] trang con gần nhất, mỗi trang một dòng (không trùng). Bấm dòng để mở lại trang.
 * Trạng thái thu gọn / mở rộng được lưu ([LogPrefs]).
 */
@Composable
private fun VisitedPagesGroup(pages: List<PageVisit>, onOpenPage: (PageVisit) -> Unit) {
    val context = LocalContext.current
    var expanded by remember { mutableStateOf(LogPrefs.loadPagesGroupExpanded(context)) }
    val arrow by animateFloatAsState(if (expanded) 180f else 0f, tween(200), label = "pagesArrow")
    val summaryColor = MiuixTheme.colorScheme.onSurfaceVariantSummary
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable {
                    expanded = !expanded
                    LogPrefs.savePagesGroupExpanded(context, expanded)
                }
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.menu_section_pages),
                color = summaryColor,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
            )
            AsyncImage(
                model = Util.iconModel(AppIcons.BarChevron),
                contentDescription = null,
                modifier = Modifier.size(20.dp).rotate(arrow),
                colorFilter = ColorFilter.tint(summaryColor),
            )
        }
        AnimatedVisibility(
            visible = expanded,
            enter = fadeIn(tween(180)) + expandVertically(tween(200)),
            exit = fadeOut(tween(150)) + shrinkVertically(tween(200)),
        ) {
            Column(Modifier.fillMaxWidth().padding(top = 2.dp)) {
                if (pages.isEmpty()) {
                    SettingsCenterRow(stringResource(R.string.pages_history_empty), accent = false, vertical = 10.dp)
                } else {
                    pages.take(PageHistory.MAX).forEach { visit ->
                        Text(
                            text = visit.title,
                            fontSize = 16.sp,
                            color = MiuixTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPage(visit) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

/** Chiều rộng ngăn menu so với chiều rộng màn hình (80%). */
internal const val MENU_WINDOW_FRACTION = 0.8f

private val BASE_THEME_MODES = listOf(ThemeMode.System, ThemeMode.Light, ThemeMode.Dark)

/** Số log mới nhất hiện trong nhóm Nhật ký của cửa sổ menu. */
private const val SETTINGS_LOG_SHOWN = 10

/**
 * Các kiểu tắt / khởi động lại máy trong dropdown Nguồn (chế độ root). Chạy bằng root: [command] thử `svc power` trước,
 * không được thì dùng `reboot` (cùng cách Magisk gọi). [confirmRes] là câu hỏi xác nhận trước khi chạy.
 */
enum class PowerAction(@StringRes val labelRes: Int, @StringRes val confirmRes: Int, val command: String, val icon: String) {
    PowerOff(R.string.power_off, R.string.power_off_confirm, "/system/bin/svc power shutdown || /system/bin/reboot -p", AppIcons.BarPower),
    Reboot(R.string.power_reboot, R.string.power_reboot_confirm, rebootCommand(""), AppIcons.BarRestart),
    Recovery(R.string.power_recovery, R.string.power_recovery_confirm, rebootCommand("recovery"), AppIcons.BarSettings),
    Bootloader(R.string.power_bootloader, R.string.power_bootloader_confirm, rebootCommand("bootloader"), AppIcons.BarTerminal),
}

private fun rebootCommand(reason: String): String {
    val arg = if (reason.isEmpty()) "" else " $reason"
    return "/system/bin/svc power reboot$arg || /system/bin/reboot$arg"
}

/** Một dòng hành động trong ngăn menu: icon bên trái, nhãn bên phải (dùng cho mục Quản lý file và Terminal). */
@Composable
private fun PowerRow(icon: String, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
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
    }
}

/**
 * Các dòng của dropdown Nguồn:
 * - Có root: 4 dòng của máy (Tắt máy, Khởi động lại | Khởi động vào recovery, Khởi động vào bootloader; có dải ngăn cách giữa hai nhóm), chọn thì gọi [onDeviceAction].
 * - Chưa root: 3 dòng (Khởi động lại ứng dụng, Đóng ứng dụng, và dòng mờ "Cần root để hiển thị" không bấm được).
 * Việc xác nhận và thực thi do nơi gọi xử lý. Menu tự đóng khi chọn một dòng.
 */
@Composable
internal fun buildPowerRows(
    hasRoot: Boolean,
    onRestartApp: () -> Unit,
    onCloseApp: () -> Unit,
    onDeviceAction: (PowerAction) -> Unit,
): List<MenuRow> =
    if (hasRoot) {
        // Dải ngăn cách dưới "Khởi động lại": tách nhóm Tắt máy / Khởi động lại khỏi nhóm khởi động vào recovery / bootloader.
        PowerAction.entries.map { action ->
            MenuRow(stringResource(action.labelRes), dividerBefore = action == PowerAction.Recovery, icon = action.icon) { onDeviceAction(action) }
        }
    } else {
        listOf(
            MenuRow(stringResource(R.string.power_restart_app), icon = AppIcons.BarRestart, onClick = onRestartApp),
            MenuRow(stringResource(R.string.power_close_app), icon = AppIcons.BarClose, onClick = onCloseApp),
            MenuRow(stringResource(R.string.power_need_root), dividerBefore = true, enabled = false, icon = AppIcons.BarLock) {},
        )
    }

/**
 * Nút nguồn trên thanh trên: bấm mở dropdown [rows]. Giao diện kính: nút là viên kính gắn điểm neo, menu kính phóng ra từ nút
 * (vẽ ở gốc Main bằng FileGlassMenuHost); giao diện thường: icon trần, mở popup Miuix thả xuống neo theo nút.
 */
@Composable
internal fun PowerMenu(rows: List<MenuRow>, state: PageMenuState) {
    FileMenuButton(rows, state, stringResource(R.string.power_menu_description), AppIcons.BarPower, pressAlpha = true)
}
