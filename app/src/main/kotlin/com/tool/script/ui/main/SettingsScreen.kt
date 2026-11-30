package com.tool.script.ui.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.tool.script.R
import com.tool.script.ui.feedback.LogEntry
import com.tool.script.ui.feedback.LogStatus
import com.tool.script.ui.theme.isDarkSurface
import com.tool.script.util.AppAbout
import com.tool.script.util.AppIcons
import com.tool.script.util.ChangelogEntry
import com.tool.script.util.UpdateController
import com.tool.script.util.UpdateState
import com.tool.script.util.Util
import com.tool.script.util.openUrl
import com.tool.script.util.pending
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

// Cài đặt là một trang (không phải dialog full màn hình): vào bằng cách trượt từ phải như trang con, thanh trên có nút quay lại và tiêu đề sát trái,
// không có nền động. Hai trang bên trong, chuyển bằng trượt ngang:
// - Trang chính: thẻ giới thiệu (logo, tên, tác giả | phiên bản, giới thiệu, huy hiệu "Mới" khi có bản cập nhật; bấm để mở trang Cập nhật), rồi các nhóm cài đặt.
// - Trang Cập nhật: phiên bản hiện tại và mới nhất, nhật ký thay đổi, nút kiểm tra / tải / cài ở đáy.

private val ScreenEdge = 12.dp
private val UpdateButtonHeight = 52.dp
private const val SETTINGS_PAGE_MILLIS = 320
private const val SETTINGS_PAGE_PARALLAX = 4

private enum class SettingsPage { Main, Update }

/**
 * Khung Cài đặt. [content] là các nhóm ([SettingsGroup]) xếp dọc dưới thẻ giới thiệu, cách nhau 12dp.
 * Back hoặc nút quay lại: ở trang Cập nhật thì về trang chính, ở trang chính thì đóng Cài đặt.
 */
@Composable
internal fun SettingsScreen(
    show: Boolean,
    title: String,
    update: UpdateController,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Cài đặt chỉ đóng được từ trang chính (Back ở trang Cập nhật về trang chính trước) nên khi mở lại luôn là trang chính.
    var page by remember { mutableStateOf(SettingsPage.Main) }
    BackHandler(enabled = show) {
        if (page == SettingsPage.Update) page = SettingsPage.Main else onDismiss()
    }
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
                AnimatedContent(
                    targetState = page,
                    transitionSpec = {
                        val spec = tween<androidx.compose.ui.unit.IntOffset>(SETTINGS_PAGE_MILLIS, easing = FastOutSlowInEasing)
                        if (targetState == SettingsPage.Update) {
                            slideInHorizontally(spec) { it } togetherWith slideOutHorizontally(spec) { -it / SETTINGS_PAGE_PARALLAX }
                        } else {
                            slideInHorizontally(spec) { -it / SETTINGS_PAGE_PARALLAX } togetherWith slideOutHorizontally(spec) { it }
                        }
                    },
                    label = "settingsPage",
                ) { current ->
                    when (current) {
                        SettingsPage.Main -> SettingsMainPage(
                            title = title,
                            update = update,
                            onBack = onDismiss,
                            onOpenUpdate = { page = SettingsPage.Update },
                            content = content,
                        )
                        SettingsPage.Update -> SettingsUpdatePage(update = update, onBack = { page = SettingsPage.Main })
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsMainPage(
    title: String,
    update: UpdateController,
    onBack: () -> Unit,
    onOpenUpdate: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(topBar = { AppTopBar(title = title, onBack = onBack) }) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    top = inner.calculateTopPadding() + 8.dp,
                    start = ScreenEdge,
                    end = ScreenEdge,
                    bottom = inner.calculateBottomPadding() + 16.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsAboutCard(update = update, onClick = onOpenUpdate)
            content()
        }
    }
}

/**
 * Thẻ giới thiệu ở đầu trang chính: logo, tên app, tác giả | phiên bản, dòng giới thiệu. Bên phải là huy hiệu "Mới" khi có bản cập nhật
 * (hoặc "Đang kiểm tra…" lúc đang kiểm tra) và mũi tên; bấm cả thẻ để mở trang Cập nhật.
 */
@Composable
private fun SettingsAboutCard(update: UpdateController, onClick: () -> Unit) {
    val state = update.state
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(settingsCardColor())
            .clickable(onClick = onClick)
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
                    text = "${AppAbout.Author} | ${update.version.display}",
                    fontSize = 13.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.width(8.dp))
            when {
                state.pending != null -> Text(
                    text = stringResource(R.string.update_badge),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(MiuixTheme.colorScheme.primary.copy(alpha = 0.15f))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.primary,
                )
                state == UpdateState.Checking -> Text(
                    text = stringResource(R.string.update_checking),
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
                )
            }
            Spacer(Modifier.width(4.dp))
            // Mũi tên chỉ sang phải: dùng icon quay lại xoay 180 độ.
            AsyncImage(
                model = Util.iconModel(AppIcons.BarBack),
                contentDescription = null,
                modifier = Modifier.size(18.dp).graphicsLayer { rotationZ = 180f },
                colorFilter = ColorFilter.tint(MiuixTheme.colorScheme.onSurfaceVariantSummary),
            )
        }
        Text(
            text = stringResource(R.string.about_intro),
            modifier = Modifier.padding(top = 10.dp),
            fontSize = 13.sp,
            color = MiuixTheme.colorScheme.onSurfaceVariantSummary,
        )
    }
}

/**
 * Trang con Cập nhật: thẻ phiên bản (hiện tại; có bản mới thì thêm bản mới nhất ở bên phải), nhóm Thay đổi (nhật ký của bản mới),
 * nút kiểm tra / tải / cài cố định ở đáy ([SettingsUpdateButton]).
 */
@Composable
private fun SettingsUpdatePage(update: UpdateController, onBack: () -> Unit) {
    val state = update.state
    val pending = state.pending
    Scaffold(
        topBar = { AppTopBar(title = stringResource(R.string.update_title), onBack = onBack) },
        bottomBar = {
            SettingsUpdateButton(
                update = update,
                modifier = Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp),
            )
        },
    ) { inner ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    top = inner.calculateTopPadding() + 8.dp,
                    start = ScreenEdge,
                    end = ScreenEdge,
                    bottom = inner.calculateBottomPadding() + 8.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SettingsCard {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(text = stringResource(R.string.update_current), fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                        Text(text = update.version.display, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = MiuixTheme.colorScheme.onSurface)
                    }
                    if (pending != null) {
                        Column(horizontalAlignment = Alignment.End) {
                            Text(text = stringResource(R.string.update_newest), fontSize = 13.sp, color = MiuixTheme.colorScheme.onSurfaceVariantSummary)
                            Text(
                                text = stringResource(R.string.update_build, pending.code),
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium,
                                color = MiuixTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                if (pending == null) {
                    val status = when (state) {
                        UpdateState.Checking -> R.string.update_checking
                        UpdateState.UpToDate -> R.string.update_latest
                        UpdateState.Failed -> R.string.update_failed
                        else -> null
                    }
                    if (status != null) {
                        SettingsRowDivider()
                        SettingsCenterRow(stringResource(status), accent = false)
                    }
                }
            }
            if (pending != null) {
                SettingsGroup(stringResource(R.string.update_changes)) {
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
        }
    }
}

/**
 * Nút cập nhật ở đáy trang Cập nhật, đổi nhãn và việc bấm theo [UpdateController.state]: kiểm tra, có bản mới thì tải và cài ngay trong app
 * (đang tải thì nền nút chạy thanh tiến độ), tải xong thì bấm Cài đặt để mở lại trình cài đặt nếu lỡ đóng.
 */
@Composable
private fun SettingsUpdateButton(update: UpdateController, modifier: Modifier = Modifier) {
    val state = update.state
    val label = when (state) {
        UpdateState.Idle -> stringResource(R.string.update_check)
        UpdateState.Checking -> stringResource(R.string.update_checking)
        UpdateState.UpToDate -> stringResource(R.string.update_latest)
        UpdateState.Failed -> stringResource(R.string.update_failed)
        is UpdateState.Available -> stringResource(R.string.update_available, state.code)
        is UpdateState.Downloading -> stringResource(R.string.update_downloading, (state.progress * 100).toInt())
        is UpdateState.Downloaded -> stringResource(R.string.update_install)
        is UpdateState.DownloadFailed -> stringResource(R.string.update_download_failed)
    }
    val primary = MiuixTheme.colorScheme.primary
    val onPrimary = MiuixTheme.colorScheme.onPrimary
    val downloading = state as? UpdateState.Downloading
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(UpdateButtonHeight)
            .clip(RoundedCornerShape(UpdateButtonHeight / 2))
            .background(if (downloading != null) primary.copy(alpha = 0.45f) else primary)
            .clickable {
                when (state) {
                    UpdateState.Checking, is UpdateState.Downloading -> Unit
                    is UpdateState.Available, is UpdateState.DownloadFailed -> update.download()
                    is UpdateState.Downloaded -> update.install()
                    else -> update.check()
                }
            },
    ) {
        if (downloading != null) {
            Box(
                Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(downloading.progress.coerceIn(0f, 1f))
                    .background(primary),
            )
        }
        Row(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = Util.iconModel(AppIcons.BarRestart),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                colorFilter = ColorFilter.tint(onPrimary),
            )
            Spacer(Modifier.width(8.dp))
            Text(text = label, fontSize = 16.sp, fontWeight = FontWeight.Medium, color = onPrimary, maxLines = 1)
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

/** Dòng log trong nhóm Nhật ký: chấm màu theo trạng thái, tên tính năng, trạng thái bên phải. Bấm để mở log toàn màn hình. */
@Composable
internal fun SettingsLogItem(entry: LogEntry, onClick: () -> Unit) {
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(dot))
        Spacer(Modifier.width(12.dp))
        Text(text = entry.title, fontSize = 16.sp, color = MiuixTheme.colorScheme.onSurface, maxLines = 1, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(text = state, fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurfaceVariantActions, maxLines = 1)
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
