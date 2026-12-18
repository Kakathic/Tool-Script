package com.tool.script.ui.search

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import com.tool.script.config.Item
import com.tool.script.config.ItemType
import com.tool.script.config.LoadedConfig
import com.tool.script.config.pageKey
import com.tool.script.ui.render.RenderEnv
import com.tool.script.ui.render.isShown
import com.tool.script.ui.render.withShellText
import java.text.Normalizer

/**
 * Một mục có thể tìm. [top] là item cấp cao nhất của trang chứa nó (chính nó, hoặc group cha) để cuộn tới;
 * [file] là khóa trang (file tab hoặc file trang con) dùng cho trạng thái cuộn; [route] là ngăn xếp trang con cần mở
 * (rỗng = mục nằm ở tab [tabIndex]); [crumb] là đường dẫn hiển thị ("Tab › Group").
 */
class SearchEntry(
    val item: Item,
    val title: String,
    val desc: String,
    val crumb: String,
    val file: String,
    val top: Item,
    val route: List<String>,
    val tabIndex: Int,
) {
    internal val foldTitle = fold(title)
    internal val foldDesc = fold(desc)
    internal val foldCrumb = fold(crumb)
    internal val foldId = fold(item.id.orEmpty())
}

/** Kết quả một lần tìm: mục và các đoạn trong tiêu đề cần in đậm. */
class SearchHit(val entry: SearchEntry, val titleRanges: List<IntRange>)

private const val CRUMB_SEP = " \u203A "

/** Số kết quả tối đa hiện ra. */
const val SEARCH_MAX_HITS = 40

/**
 * Quét mọi tab, trang con (link `page`, không phải dialog) và item trong group thành danh sách phẳng.
 * Bỏ mục ẩn (`visible` / `visible-sh`), item `text` / `html` và item không có tên. Mỗi trang con chỉ quét một lần (đường đi đầu tiên tìm thấy).
 */
fun buildSearchIndex(config: LoadedConfig, env: RenderEnv): List<SearchEntry> {
    val out = ArrayList<SearchEntry>()
    val visited = HashSet<String>()

    fun visit(items: List<Item>, file: String, route: List<String>, tabIndex: Int, crumb: String) {
        for (top in items) {
            if (!isShown(top, env)) continue
            fun walk(item: Item, path: String) {
                val shown = withShellText(item, env)
                if (item.type == ItemType.Group) {
                    val next = if (shown.title.isBlank()) path else path + CRUMB_SEP + shown.title
                    item.children.forEach { child -> if (isShown(child, env)) walk(child, next) }
                    return
                }
                val searchable = item.type != ItemType.Text && item.type != ItemType.Html && shown.title.isNotBlank()
                if (searchable) {
                    out += SearchEntry(item, shown.title.trim(), shown.desc.orEmpty().trim(), path, file, top, route, tabIndex)
                }
                val key = item.pageKey()
                if (item.type == ItemType.Link && key != null && !item.dialog && visited.add(key)) {
                    val sub = config.entries[key] ?: return
                    visit(sub.items, sub.file, route + key, tabIndex, path + CRUMB_SEP + shown.title.ifBlank { sub.title })
                }
            }
            walk(top, crumb)
        }
    }

    config.pages.forEachIndexed { index, page ->
        visit(page.items, page.ref.file, emptyList(), index, page.ref.title)
    }
    return out
}

/**
 * Lọc và xếp hạng theo [query] (không phân biệt hoa thường và dấu). Mọi từ trong truy vấn phải khớp ở đâu đó trong tên, mô tả, id hoặc đường dẫn.
 * Điểm: tên bắt đầu bằng truy vấn > từ trong tên bắt đầu bằng từ khóa > tên chứa > id > đường dẫn > mô tả; điểm bằng nhau giữ thứ tự trong app.
 */
fun searchEntries(index: List<SearchEntry>, query: String): List<SearchHit> {
    val q = fold(query.trim())
    if (q.isEmpty()) return emptyList()
    val tokens = q.split(' ').filter { it.isNotEmpty() }
    val scored = ArrayList<Pair<Int, SearchHit>>()
    for (entry in index) {
        var score = 0
        var ok = true
        if (entry.foldTitle.startsWith(q)) score += 100
        for (t in tokens) {
            val s = when {
                entry.foldTitle.split(' ', '_', '-').any { it.startsWith(t) } -> 80
                entry.foldTitle.contains(t) -> 60
                entry.foldId.contains(t) -> 40
                entry.foldCrumb.contains(t) -> 30
                entry.foldDesc.contains(t) -> 20
                else -> 0
            }
            if (s == 0) { ok = false; break }
            score += s
        }
        if (ok) scored += score to SearchHit(entry, titleRanges(entry, tokens))
    }
    return scored.sortedByDescending { it.first }.take(SEARCH_MAX_HITS).map { it.second }
}

/** Chuẩn hóa từng ký tự (thường, bỏ dấu, đ -> d) và nhớ vị trí gốc của từng ký tự sau chuẩn hóa. */
private val MARKS = Regex("\\p{M}+")

private fun foldMapped(text: String): Pair<String, IntArray> {
    val sb = StringBuilder(text.length)
    val map = ArrayList<Int>(text.length)
    text.forEachIndexed { i, c ->
        val f = Normalizer.normalize(c.toString().lowercase(), Normalizer.Form.NFD)
            .replace(MARKS, "")
            .replace('đ', 'd')
        for (ch in f) {
            sb.append(ch)
            map += i
        }
    }
    return sb.toString() to map.toIntArray()
}

private fun fold(text: String): String = foldMapped(text).first

private fun titleRanges(entry: SearchEntry, tokens: List<String>): List<IntRange> {
    val (folded, map) = foldMapped(entry.title)
    val ranges = ArrayList<IntRange>()
    for (t in tokens) {
        var from = 0
        while (true) {
            val at = folded.indexOf(t, from)
            if (at < 0) break
            ranges += map[at]..map[at + t.length - 1]
            from = at + t.length
        }
    }
    if (ranges.isEmpty()) return emptyList()
    val sorted = ranges.sortedBy { it.first }
    val merged = ArrayList<IntRange>()
    for (r in sorted) {
        val last = merged.lastOrNull()
        if (last != null && r.first <= last.last + 1) merged[merged.size - 1] = last.first..maxOf(last.last, r.last) else merged += r
    }
    return merged
}

/** Tên với các đoạn [ranges] in đậm và tô [color]. */
fun highlightTitle(text: String, ranges: List<IntRange>, color: Color): AnnotatedString = buildAnnotatedString {
    append(text)
    for (r in ranges) addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = color), r.first, (r.last + 1).coerceAtMost(text.length))
}
