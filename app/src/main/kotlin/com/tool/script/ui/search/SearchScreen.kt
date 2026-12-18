package com.tool.script.ui.search

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.tool.script.R
import com.tool.script.ui.main.SettingsCard
import com.tool.script.ui.main.SettingsCenterRow
import com.tool.script.ui.main.SettingsGroup
import com.tool.script.ui.main.SettingsRowDivider
import com.tool.script.ui.main.ToolbarFullScreen
import com.tool.script.ui.theme.AppTextField
import com.tool.script.util.AppIcons
import com.tool.script.util.Util
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

/**
 * Trang Tìm kiếm toàn màn hình (mở từ nút kính lúp ở đầu ngăn menu 3 gạch). Ô tìm ở đầu; vừa gõ vừa hiện kết quả khớp (in đậm phần trùng, mục khớp đầu từ lên trước);
 * ô trống thì hiện lịch sử từ khóa ([SearchHistory]). Chạm kết quả: lưu từ khóa vào lịch sử, đóng trang và gọi [onPick].
 */
@Composable
fun SearchDialog(
    show: Boolean,
    index: List<SearchEntry>,
    historyKey: String,
    onDismiss: () -> Unit,
    onPick: (SearchEntry) -> Unit,
) {
    ToolbarFullScreen(show = show, title = stringResource(R.string.search_title), onDismiss = onDismiss, flatBar = true) {
        SearchContent(index, historyKey, onPick)
    }
}

@Composable
private fun ColumnScope.SearchContent(index: List<SearchEntry>, historyKey: String, onPick: (SearchEntry) -> Unit) {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    var query by remember { mutableStateOf("") }
    var history by remember { mutableStateOf(SearchHistory.load(context, historyKey)) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        delay(280)
        runCatching { focus.requestFocus() }
    }
    val hits = remember(index, query) { searchEntries(index, query) }
    val summary = MiuixTheme.colorScheme.onSurfaceVariantSummary

    val clearIcon: (@Composable () -> Unit)? = if (query.isNotEmpty()) {
        {
            Box(Modifier.size(40.dp).clickable { query = "" }, contentAlignment = Alignment.Center) {
                AsyncImage(
                    model = Util.iconModel(AppIcons.BarClose),
                    contentDescription = stringResource(R.string.action_cancel),
                    modifier = Modifier.size(18.dp),
                    colorFilter = ColorFilter.tint(summary),
                )
            }
        }
    } else null

    AppTextField(
        value = query,
        onValueChange = { query = it },
        modifier = Modifier.fillMaxWidth().focusRequester(focus),
        label = stringResource(R.string.search_hint),
        singleLine = true,
        insideMargin = DpSize(16.dp, 13.dp),
        keyboardOptions = KeyboardOptions.Default,
        trailingIcon = clearIcon,
    )

    when {
        query.isBlank() -> {
            if (history.isEmpty()) {
                SettingsCenterRow(stringResource(R.string.search_start), accent = false)
            } else {
                Column {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = stringResource(R.string.search_recent),
                            color = summary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = stringResource(R.string.search_clear_history),
                            color = MiuixTheme.colorScheme.primary,
                            fontSize = 13.sp,
                            modifier = Modifier.clickable {
                                SearchHistory.clear(context, historyKey)
                                history = emptyList()
                            },
                        )
                    }
                    SettingsCard {
                        history.forEachIndexed { i, word ->
                            if (i > 0) SettingsRowDivider()
                            HistoryRow(word, onClick = { query = word }, onRemove = { history = SearchHistory.remove(context, historyKey, word) })
                        }
                    }
                }
            }
        }
        hits.isEmpty() -> SettingsCenterRow(stringResource(R.string.search_none, query.trim()), accent = false)
        else -> SettingsGroup(stringResource(R.string.search_count, hits.size)) {
            hits.forEachIndexed { i, hit ->
                if (i > 0) SettingsRowDivider()
                HitRow(hit) {
                    if (query.isNotBlank()) history = SearchHistory.add(context, historyKey, query)
                    keyboard?.hide()
                    onPick(hit.entry)
                }
            }
        }
    }
}

@Composable
private fun HitRow(hit: SearchHit, onClick: () -> Unit) {
    val entry = hit.entry
    val summary = MiuixTheme.colorScheme.onSurfaceVariantSummary
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        entry.item.icon?.let { icon ->
            AsyncImage(
                model = Util.iconModel(icon),
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                colorFilter = if (entry.item.iconTint) ColorFilter.tint(MiuixTheme.colorScheme.onSurface) else null,
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            BasicText(
                text = highlightTitle(entry.title, hit.titleRanges, MiuixTheme.colorScheme.primary),
                style = TextStyle(fontSize = 16.sp, color = MiuixTheme.colorScheme.onSurface),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(text = entry.crumb, fontSize = 13.sp, color = summary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (entry.desc.isNotBlank()) {
                Text(text = entry.desc, fontSize = 13.sp, color = summary, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun HistoryRow(word: String, onClick: () -> Unit, onRemove: () -> Unit) {
    val summary = MiuixTheme.colorScheme.onSurfaceVariantSummary
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AsyncImage(
            model = Util.iconModel(AppIcons.BarSearch),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            colorFilter = ColorFilter.tint(summary),
        )
        Spacer(Modifier.width(12.dp))
        Text(text = word, fontSize = 16.sp, color = MiuixTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        Box(Modifier.size(48.dp).clickable(onClick = onRemove), contentAlignment = Alignment.Center) {
            AsyncImage(
                model = Util.iconModel(AppIcons.BarClose),
                contentDescription = stringResource(R.string.search_remove),
                modifier = Modifier.size(18.dp),
                colorFilter = ColorFilter.tint(summary),
            )
        }
    }
}
