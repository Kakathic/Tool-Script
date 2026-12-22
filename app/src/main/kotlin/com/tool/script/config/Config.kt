package com.tool.script.config

import com.tool.script.state.ConditionEvaluator
import com.tool.script.util.APP_LANGUAGE_ID
import com.tool.script.util.AppLanguage
import com.tool.script.util.AppText
import com.tool.script.R
import android.content.Context
import com.tool.script.executor.ExecutorManager
import com.tool.script.executor.ShellContext
import com.tool.script.state.StateFiles
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import com.tool.script.util.ShellText
import com.tool.script.util.Util
import dev.eav.tomlkt.Toml
import dev.eav.tomlkt.TomlArray
import dev.eav.tomlkt.TomlLiteral
import dev.eav.tomlkt.TomlTable
import java.io.File
import java.io.IOException

// Model + parser TOML theo docs/schema.md.

enum class ItemType(val key: String) {
    Text("text"), Group("group"), Button("button"), Switch("switch"),
    Input("input"), Slider("slider"), Link("link"),
    Checkbox("checkbox"), Radio("radio"), Progress("progress"), Dropdown("dropdown"),
    Select("select"), AppList("applist"), File("file"), Folder("folder"),
    /** Thẻ mở một app phụ có cấu hình TOML riêng (xem docs/schema.md, mục app phụ). Không lưu giá trị. */
    SubApp("subapp"),
    /** Thẻ mở một liên kết web ngay trong app (Custom Tabs) khi bấm. Không lưu giá trị (xem docs/schema.md, mục `url`). */
    Url("url"),
    /** Thẻ mở trang Terminal (gõ lệnh, chạy bằng trình thực thi của app) khi bấm; mỗi thẻ một phiên theo `id`. Không lưu giá trị (xem docs/schema.md, mục `terminal`). */
    Terminal("terminal"),
    /** Thẻ mở trang chat chạy một `script` (agent AI...) khi bấm; nhiều phiên chạy song song, mỗi phiên một `CHAT_ID`. Các mục con (switch / checkbox) là công tắc trong menu của trang. Không lưu giá trị (xem docs/schema.md, mục `chat`). */
    Chat("chat"),
    /** Thẻ mở trang HTML toàn màn hình (WebView, JS luôn bật, có cầu nối `ToolScript` chạy shell) khi bấm. Không lưu giá trị (xem docs/schema.md, mục `webpage`). */
    WebPage("webpage"),
    /** Thẻ HTML nhúng ngay trong trang (WebView, JS luôn bật, có cầu nối `ToolScript`). Không lưu giá trị (xem docs/schema.md, mục `html`). */
    Html("html"),
    /** Ô nhập bí mật (token, mật khẩu...): lưu mã hóa theo `id`, không vào kho biến, chỉ đưa vào `script` của thẻ khai báo `secrets` (xem docs/schema.md, mục `password`). */
    Password("password"),
    /** Thẻ tải tệp vào cache (tên ngẫu nhiên), chạy `script` với `$id` = đường dẫn rồi xóa tệp. Không lưu giá trị (xem docs/schema.md, mục `download`). */
    Download("download");

    companion object {
        fun from(key: String?): ItemType? = entries.firstOrNull { it.key == key }
    }
}

/** `style` của type `text`: normal = thẻ chữ thường, info / warning / error = có huy hiệu icon và màu nhấn (nền nhạt, tiêu đề và icon cùng màu). */
enum class TextLevel { Normal, Info, Warning, Error }

enum class ShellMode { Live, Full, Hidden, Banner, Notice, Snackbar }

/** [app] = true: mục là một ứng dụng đã cài (type `applist`), [value] là package name; màn hình chọn vẽ thêm icon và package.
 * [placeholder] = true: dòng giữ chỗ khi tên app chưa đọc xong, màn hình chọn vẽ khung xương và không cho bấm. */
data class SelectOption(val label: String, val value: String, val app: Boolean = false, val placeholder: Boolean = false)

/** Điều kiện ẩn / chỉ đọc / khóa (docs/schema.md mục 9) dùng chung cho [Item] và nút nổi ([FabCond]); Render.kt tính theo giao diện này. */
interface Conditions {
    val visible: String?
    val visibleSh: String?
    val readonly: String?
    val readonlySh: String?
    val lock: String?
    val lockMsg: String?
    val lockSh: String?
}

data class Item(
    val type: ItemType,
    val id: String?,
    val title: String,
    val desc: String?,
    // icon bên trái (mọi type trừ text): đường dẫn trong assets/configs hoặc file ngoài bắt đầu bằng /
    val icon: String?,
    // icon_size (dp, mặc định 24) và icon_tint (true = tô màu theme, false = giữ màu ảnh gốc)
    val iconSize: Float,
    val iconTint: Boolean,
    // visible / readonly / lock (docs/schema.md mục 9); bản -sh chạy lệnh shell, in 0 = sai, 1 hoặc 1|lý do = đúng
    override val visible: String?,
    override val visibleSh: String?,
    override val readonly: String?,
    override val readonlySh: String?,
    override val lock: String?,
    override val lockMsg: String?,
    override val lockSh: String?,
    // title-sh / desc-sh: lệnh shell in tiêu đề (dòng đầu) / mô tả (cả đầu ra); title / desc là giá trị tạm và dự phòng
    val titleSh: String?,
    val descSh: String?,
    // refresh: sau khi lệnh của item chạy xong thành công, làm mới cả trang (true) hoặc các id này trong cùng trang.
    // Đọc từ TOML vào refreshAll / refreshIds, rồi resolveRefresh gộp thành refreshIds (id trong trang) + refreshSh (lệnh -sh của các item đó).
    val refreshAll: Boolean,
    val refreshIds: List<String>,
    val refreshSh: List<String>,
    val shell: ShellMode,
    val confirm: String?,
    // null = không giới hạn thời gian chạy (không khai báo timeout); có giá trị thì quá số giây đó lệnh bị dừng
    val timeoutSec: Int?,
    // button / input / slider
    val script: String?,
    // switch / checkbox
    val get: String?,
    // applist: lệnh shell in danh sách app (mỗi dòng một package); chạy lại mỗi lần mở danh sách
    val optionsSh: String?,
    // input
    val hint: String?,
    val default: String?,
    val numberInput: Boolean,
    // radio / dropdown / select
    val options: List<SelectOption>,
    // select: số cột lựa chọn trong hộp thoại (1 hoặc 2)
    val columns: Int,
    // select (multi = true) và applist: dấu phân tách các giá trị đã chọn trong $id
    val separator: String,
    // slider / progress
    val min: Float,
    val max: Float,
    val step: Float,
    // link: tab = id của một [[tab]], page = đường dẫn file trang con
    val tab: String?,
    val page: String?,
    // link page: true = mở dạng dialog toàn màn hình (style = "dialog")
    val dialog: Boolean,
    // group
    val children: List<Item>,
    // item con của group: true = vẽ đường kẻ ngăn cách ngay dưới item này (không vẽ ở item cuối của group)
    val divider: Boolean = false,
    // applist: true (mặc định) = chọn nhiều app, false = chọn một app. Danh sách app do lệnh `get` in ra.
    val multi: Boolean = true,
    // file / folder: thư mục mở đầu của trình quản lý tệp, và (file) các đuôi tệp được hiện, rỗng = mọi tệp
    val start: String? = null,
    val ext: List<String> = emptyList(),
    // subapp: đường dẫn main.toml của app phụ (tương đối `assets/configs` hoặc tuyệt đối bắt đầu bằng /); `id` là mã app phụ (tên thư mục dữ liệu, mã lối tắt)
    val config: String? = null,
    // url: địa chỉ http / https mở bằng Custom Tabs khi bấm thẻ
    val url: String? = null,
    // download: lệnh shell in ra địa chỉ tải (dùng khi không khai báo `url`)
    val urlSh: String? = null,
    // terminal: thư mục mở đầu (đường dẫn tuyệt đối) và lệnh chạy sẵn khi mở phiên lần đầu
    val cwd: String? = null,
    val initCmd: String? = null,
    // webpage / html: file HTML (đã nối thư mục cấu hình) hoặc nội dung HTML trực tiếp; htmlBase là thư mục cấu hình lúc parse (gốc để nạp CSS / JS / ảnh đi kèm)
    val htmlFile: String? = null,
    val htmlText: String? = null,
    val htmlBase: String = "",
    // html: chiều cao thẻ (dp); null = tự co theo nội dung
    val heightDp: Float? = null,
    // webpage: true = mở trang ở chế độ toàn màn hình (ẩn thanh trên và thanh điều hướng; Back hai lần để thoát toàn màn hình)
    val fullscreen: Boolean = false,
    // webpage / html: chế độ hiển thị mặc định cho lệnh chạy bằng ToolScript.run / data-run (live, full, banner, notice, snackbar, hidden); null = không khai báo `shell`, lệnh chạy im lặng và kết quả hiện trong trang
    val htmlShell: ShellMode? = null,
    // chat: lời chào hiện đầu mỗi phiên; foldStderr = true (mặc định) thì khối tiến trình (stderr) tự thu gọn khi có câu trả lời, lỗi thì mở sẵn
    val greeting: String? = null,
    // chat: lệnh shell in lời chào (cả đầu ra, chạy mỗi lần mở trang; lỗi hoặc rỗng thì dùng greeting) và tên hiện trên bong bóng của chat (mặc định title)
    val greetingSh: String? = null,
    val botName: String? = null,
    // chat: lệnh shell chạy khi đóng một phiên (trước khi xóa thư mục phiên)
    val closeSh: String? = null,
    val foldStderr: Boolean = true,
    // text: mức nhấn mạnh của đoạn chữ (khóa `style`); type khác luôn là Normal
    val textLevel: TextLevel = TextLevel.Normal,
    // Id của các `password` mà `script` của thẻ này được đọc (khóa `secrets = "a,b"`); rỗng = không được đọc bí mật nào
    val secrets: List<String> = emptyList(),
) : Conditions

/** [env]: đoạn shell chạy đầu tiên trước mọi lệnh (`[app] env`), null nếu không khai báo. */
data class AppInfo(val name: String, val env: String? = null, val initSh: String? = null)

data class PageRef(val id: String, val title: String, val icon: String, val file: String)

/**
 * Loại mục của nút nổi `fab`: refresh = làm mới trang hiện tại, top = kéo lên đầu trang,
 * button = chạy `script`, file / folder = mở trình chọn tệp / thư mục rồi chạy `script` (đọc như item cùng tên).
 */
enum class FabType(val key: String) {
    Refresh("refresh"), Top("top"), Button("button"), File("file"), Folder("folder");

    companion object {
        fun from(key: String?): FabType? = entries.firstOrNull { it.key == key }
    }
}

/** Điều kiện ẩn / chỉ đọc / khóa của nút nổi (`[fab]`) hoặc của một mục refresh / top (`[[fab.item]]`). */
data class FabCond(
    override val visible: String? = null,
    override val visibleSh: String? = null,
    override val readonly: String? = null,
    override val readonlySh: String? = null,
    override val lock: String? = null,
    override val lockMsg: String? = null,
    override val lockSh: String? = null,
) : Conditions

/** Các lệnh `-sh` của điều kiện (để `refresh` chạy lại). */
fun Conditions.shellCommands(): List<String> = listOfNotNull(visibleSh, readonlySh, lockSh)

/**
 * Một mục của nút nổi. [item] chỉ có ở button / file / folder: mục được đọc như item cùng tên (script, shell, confirm, timeout, id, multi, ext, start...),
 * khi đó [cond] chính là [item]. Với refresh / top, [cond] là [FabCond] đọc từ `[[fab.item]]`.
 */
data class FabEntry(val type: FabType, val title: String, val cond: Conditions = FabCond(), val item: Item? = null)

/**
 * Nút nổi của một trang (tab hoặc trang con). Các mục đang hiện: chỉ một thì bấm nút là chạy luôn, từ hai mục thì hiện danh sách.
 * [icon] là icon của nút (null = mặc định theo loại của mục duy nhất, hoặc icon menu khi có nhiều mục).
 * [cond] là điều kiện của cả nút: ẩn thì mất nút, chỉ đọc thì nút mờ và không bấm được, khóa thì bấm hiện lý do.
 */
data class Fab(val entries: List<FabEntry>, val icon: String? = null, val cond: FabCond = FabCond())

/** Các item thật (button / file / folder) của nút nổi, để nạp giá trị mặc định và giá trị đã lưu như item của trang. */
fun Fab?.entryItems(): List<Item> = this?.entries?.mapNotNull { it.item }.orEmpty()

/** Kết quả đọc một file trang: danh sách item và nút nổi (null = không khai báo hoặc không hợp lệ). */
/** [menu]: menu ba chấm ở thanh trên (chỉ dùng ở trang con), cùng dạng với [fab]. */
data class ParsedPage(val items: List<Item>, val fab: Fab? = null, val menu: Fab? = null)

/**
 * Một trang đã nạp. [error] khác null nghĩa là file trang bị lỗi parse (trang hiện thông báo lỗi).
 * [warnings] là cảnh báo cấu hình của riêng file này (không gồm lỗi parse, vì [error] đã hiện thành thẻ lỗi).
 */
data class LoadedPage(
    val ref: PageRef,
    val items: List<Item>,
    val error: String? = null,
    val warnings: List<String> = emptyList(),
    val fab: Fab? = null,
)

/** Trang con mở từ item `link` có `page`. [file] là khóa; [title] lấy từ item link đầu tiên trỏ tới nó. */
data class SubPage(
    val file: String,
    val title: String,
    val items: List<Item>,
    val error: String? = null,
    val dialog: Boolean = false,
    /** Item link mở trang này; với dialog, `script` / `shell` / `timeout` / `confirm` của nó chạy khi bấm Xác nhận. */
    val action: Item? = null,
    /** Cảnh báo cấu hình của riêng file này (không gồm lỗi parse). */
    val warnings: List<String> = emptyList(),
    val fab: Fab? = null,
    /** Menu ba chấm ở góc thanh trên (khai báo `[menu]`, cùng dạng với `[fab]`, chỉ trang con thường). */
    val menu: Fab? = null,
)

/**
 * Khóa trang con của link `page` (null nếu không có `page`). Trang thường: khóa là đường dẫn file.
 * Dialog: thêm dấu vân tay của `script` / `shell` / `timeout` / `confirm`, để hai link cùng trỏ một file dialog nhưng khác lệnh
 * không đè nhau. Không dùng `title` vì `title-sh` có thể đổi tiêu đề lúc vẽ. Chỉ gồm chuỗi và ổn định giữa các lần chạy (không dùng hashCode của enum) nên lưu được trong `rememberSaveable`.
 */
fun Item.pageKey(): String? {
    val file = page ?: return null
    if (!dialog) return file
    return file + "\u0001" + listOf(script, shell.name, timeoutSec, confirm).hashCode().toString(16)
}

data class LoadedConfig(
    val app: AppInfo,
    val pages: List<LoadedPage>,
    val subPages: Map<String, SubPage>,
    /** Trang con theo khóa của link mở nó ([pageKey]): dialog có khóa riêng cho từng link nên mỗi link chạy đúng `script` / `shell` của mình. */
    val entries: Map<String, SubPage>,
    /** Cảnh báo của `main.toml` (không thuộc trang nào). Cảnh báo của từng trang nằm trong [LoadedPage.warnings] / [SubPage.warnings]. */
    val appWarnings: List<String>,
    /** Mục cố định của nhóm "Công cụ" trong menu 3 gạch: đọc từ thư mục `tools/` (xem [ConfigRepository.loadTools]), hiện tại chỉ nhận `type = "chat"`. */
    val tools: List<Item> = emptyList(),
)

/** Lỗi parse TOML: có tên file, số dòng (nếu parser cung cấp) và mô tả. */
class ConfigParseException(val file: String, val line: Int?, val detail: String) :
    Exception(buildString {
        append(file)
        if (line != null) append(", ").append(AppText.get(R.string.cfg_line, line))
        append(": ").append(detail)
    })

object TomlParser {

    private val LINE_REGEX = Regex("""\(L(\d+)\)""")

    fun parseTable(file: String, text: String): TomlTable = try {
        Toml.parseToTomlTable(text)
    } catch (e: Exception) {
        val msg = e.message ?: e.toString()
        throw ConfigParseException(file, LINE_REGEX.find(msg)?.groupValues?.get(1)?.toIntOrNull(), msg)
    }

    /** Bảng chuỗi `@khóa` đang áp dụng; [ConfigRepository.load] đặt trước khi parse và trả về rỗng sau khi parse xong. */
    @Volatile
    internal var strings: LangTable = LangTable.EMPTY

    /**
     * Thư mục gốc của cấu hình đang nạp (rỗng = `assets/configs` của app chính): đường dẫn tương đối của trang, icon, lang... tính từ đây.
     * [ConfigRepository.load] đặt trước khi parse và trả về rỗng sau khi parse xong (cùng chỗ với [strings]).
     */
    @Volatile
    internal var pathBase: String = ""

    /** false khi đang nạp cấu hình của một app phụ: app phụ không được chứa app phụ khác (type `subapp` bị bỏ và báo cảnh báo). */
    @Volatile
    internal var allowSubApp: Boolean = true

    /** Đường dẫn tương đối thì nối vào [pathBase]; đường dẫn tuyệt đối (bắt đầu bằng /) giữ nguyên. */
    internal fun resolvePath(path: String): String =
        if (pathBase.isEmpty() || path.startsWith("/")) path else "$pathBase/$path"

    /**
     * Khóa TOML mà giá trị không bao giờ bị thay `@khóa`: định danh, kiểu, đường dẫn, biểu thức, số, chế độ...
     * Mọi khóa còn lại (title, desc, hint, confirm, nhãn trong options, lệnh script/get, name, env...) đều được thay.
     */
    private val RAW_KEYS = setOf(
        "id", "type", "icon", "icon_size", "icon_tint", "divider", "shell", "columns", "input_type", "style",
        "tab", "page", "file", "visible", "readonly", "lock", "refresh", "timeout", "min", "max", "step", "default", "separator",
        "lang", "lang-sh", "load-string", "load-string-sh", "multi", "start", "ext", "config", "url", "cwd",
        "html", "height", "fullscreen", "fold-stderr", "secrets",
    )

    private val APP_KEYS = setOf("name", "env", "init-sh", "lang", "lang-sh", "load-string", "load-string-sh")
    private val MAIN_KEYS = setOf("app", "tab", "page", "fab")
    private val TAB_KEYS = setOf("id", "title", "icon", "file")
    private val PAGE_KEYS = setOf("item", "group", "fab", "menu")

    /** Khóa điều kiện dùng được ở `[fab]` (cả nút) và `[[fab.item]]` (từng mục). */
    private val FAB_COND_KEYS = setOf("visible", "visible-sh", "readonly", "readonly-sh", "lock", "lock-sh")
    private val FAB_KEYS = setOf("icon", "item") + FAB_COND_KEYS

    /** `[menu]` (menu ba chấm của trang con) như `[fab]` nhưng không có `icon`: nút luôn là ba chấm. */
    private val MENU_KEYS = setOf("item") + FAB_COND_KEYS
    private val FAB_ITEM_KEYS = setOf("type", "title") + FAB_COND_KEYS
    private val ITEM_KEYS = setOf(
        "type", "id", "title", "desc", "icon", "icon_size", "icon_tint", "visible", "visible-sh", "readonly", "readonly-sh", "lock", "lock-sh", "refresh", "title-sh", "desc-sh", "confirm", "timeout",
        "script", "get", "hint", "default", "input_type", "min", "max", "step", "options", "options-sh", "separator",
        "columns", "tab", "page", "style", "shell", "divider", "multi", "start", "ext", "config", "url", "url-sh", "cwd", "init",
        "file", "html", "height", "fullscreen", "greeting", "greeting-sh", "close-sh", "name", "fold-stderr", "secrets",
    )

    /** `url` hợp lệ: scheme http / https và có host. Chỉ nhận hai scheme này để TOML không mở được intent: / file: / javascript:. */
    private fun isWebUrl(raw: String): Boolean = runCatching {
        val uri = java.net.URI(raw)
        (uri.scheme.equals("http", ignoreCase = true) || uri.scheme.equals("https", ignoreCase = true)) && !uri.host.isNullOrBlank()
    }.getOrDefault(false)

    /** Khóa không có trong code (thường là gõ sai) đều báo cáo. Bảng vẫn được đọc, chỉ riêng khóa lạ bị bỏ qua. */
    private fun warnUnknownKeys(table: TomlTable, known: Set<String>, label: String, warnings: MutableList<String>) {
        table.keys.filter { it !in known }.forEach { warnings += AppText.get(R.string.cfg_unknown_key, label, it) }
    }

    private fun TomlTable.str(key: String): String? =
        (this[key] as? TomlLiteral)?.content?.let { if (key in RAW_KEYS) it else strings.resolve(it) }

    /** Option `"Nhãn|giá trị"`: chỉ thay phần nhãn, giá trị giữ nguyên (nó được lưu và truyền cho lệnh). Không có `|` thì nhãn = giá trị. */
    private fun resolveOption(raw: String): String {
        val idx = raw.indexOf('|')
        val label = if (idx >= 0) raw.substring(0, idx) else raw
        // Bản dịch chứa `|` sẽ làm lệch cách tách nhãn / giá trị, nên giữ nguyên nhãn gốc trong trường hợp đó.
        val shown = strings.resolve(label).takeIf { '|' !in it } ?: label
        return if (idx >= 0) shown + raw.substring(idx) else "$shown|$raw"
    }

    private fun TomlTable.float(key: String): Float? = str(key)?.toFloatOrNull()?.takeIf { it.isFinite() }

    /** "Hiệu năng|performance" -> SelectOption; chỉ tách ở dấu | đầu tiên. Giá trị rỗng thì không hợp lệ. */
    internal fun parseOption(raw: String): SelectOption? {
        val idx = raw.indexOf('|')
        val label = (if (idx >= 0) raw.substring(0, idx) else raw).trim()
        val value = (if (idx >= 0) raw.substring(idx + 1) else raw).trim()
        if (value.isEmpty()) return null
        return SelectOption(label.ifEmpty { value }, value)
    }

    fun parseMain(file: String, text: String, warnings: MutableList<String>): Pair<AppInfo, List<PageRef>> {
        val root = parseTable(file, text)
        val app = root["app"] as? TomlTable
        warnUnknownKeys(root, MAIN_KEYS, file, warnings)
        if (app != null) warnUnknownKeys(app, APP_KEYS, "$file: [app]", warnings)
        val info = AppInfo(
            name = app?.str("name") ?: "Tool Script",
            env = app?.str("env")?.takeIf { it.isNotBlank() },
            initSh = app?.str("init-sh")?.takeIf { it.isNotBlank() },
        )
        val pages = mutableListOf<PageRef>()
        val seen = HashSet<String>()
        if (root["page"] != null) warnings += AppText.get(R.string.cfg_page_renamed, file)
        if (root["fab"] != null) warnings += AppText.get(R.string.cfg_fab_main, file)
        val array = root["tab"] as? TomlArray
        array?.forEachIndexed { index, element ->
            val t = element as? TomlTable
            val label = "$file: [[tab]] #${index + 1}"
            if (t != null) warnUnknownKeys(t, TAB_KEYS, label, warnings)
            val id = t?.str("id")
            val title = t?.str("title")
            val icon = t?.str("icon")?.let(::resolvePath)
            val pageFile = t?.str("file")
            when {
                t == null || id.isNullOrBlank() -> warnings += AppText.get(R.string.cfg_tab_missing_id, label)
                title.isNullOrBlank() -> warnings += AppText.get(R.string.cfg_tab_missing_title, label, id)
                icon.isNullOrBlank() -> warnings += AppText.get(R.string.cfg_tab_missing_icon, label, id)
                pageFile.isNullOrBlank() -> warnings += AppText.get(R.string.cfg_tab_missing_file, label, id)
                !seen.add(id) -> warnings += AppText.get(R.string.cfg_tab_duplicate_id, label, id)
                else -> pages += PageRef(id!!, title!!, icon!!, pageFile!!)
            }
        }
        return info to pages
    }

    /** Tên biến môi trường của app (env.sh, biến dựng sẵn) và shell: item đặt id trùng sẽ đè môi trường của mọi lệnh. */
    private val RESERVED_IDS = setOf(
        "PACKAGE", "APP_DIR", "FILES_DIR", "CACHE_DIR", "SCRIPTS_DIR", "STATE_DIR", "HOME", "BIN_DIR", "LIB_DIR",
        "ABI", "ARCH", "EXT_ROOT", "EXT_DIR", "SDK", "ROOT_MODE", "DARK_MODE", "LANGUAGE", "LANGAPP", "COUNTRY",
        "PATH", "LD_LIBRARY_PATH", "IFS", "PWD", "shell_progres", "SUBAPP_ID", "SUBAPP_DIR",
    )

    /** Dòng mở bảng `[[item]]` / `[[group]]` ở cấp trang (không khớp `[[group.item]]`). */
    private val BLOCK_HEADER = Regex("""^[ \t]*\[\[[ \t]*(item|group)[ \t]*\]\]""", RegexOption.MULTILINE)

    fun parsePage(file: String, text: String, warnings: MutableList<String>): ParsedPage {
        val root = parseTable(file, text)
        warnUnknownKeys(root, PAGE_KEYS, file, warnings)
        val ids = HashSet<String>()
        val items = (root["item"] as? TomlArray)?.toList().orEmpty()
        val groups = (root["group"] as? TomlArray)?.toList().orEmpty()

        // TOML không giữ thứ tự giữa hai mảng khác khóa (item / group), nên đọc thứ tự từ các dòng tiêu đề.
        // Đếm không khớp (vd. chuỗi nhiều dòng có chứa "[[item]]") thì xếp item trước, group sau.
        val headers = BLOCK_HEADER.findAll(text).map { it.groupValues[1] }.toList()
        val order = if (headers.count { it == "item" } == items.size && headers.count { it == "group" } == groups.size) {
            headers
        } else {
            List(items.size) { "item" } + List(groups.size) { "group" }
        }

        val out = mutableListOf<Item>()
        var itemCount = 0
        var groupCount = 0
        for (kind in order) {
            val isGroup = kind == "group"
            val number = if (isGroup) ++groupCount else ++itemCount
            val element = if (isGroup) groups[number - 1] else items[number - 1]
            parseEntry(element, isGroup, "$file: $kind #$number", warnings, ids)?.let { out += it }
        }
        val fab = parseFab(file, root, warnings, ids)?.let { resolveFabRefresh(file, it, out, warnings) }
        val menu = parseFab(file, root, warnings, ids, key = "menu")?.let { resolveFabRefresh(file, it, out, warnings) }
        return ParsedPage(resolveRefresh(file, out, warnings), fab, menu)
    }

    /**
     * `[fab]` (nút nổi) chỉ để đổi `icon` của nút và bọc các mục `[[fab.item]]`; `type` / `title` đặt ở `[fab]` bị bỏ qua (báo khóa lạ).
     * `visible` / `readonly` / `lock` đặt ở `[fab]` áp cho cả nút, đặt ở `[[fab.item]]` áp cho từng mục.
     * Không có mục hợp lệ nào thì không hiện nút và báo cảnh báo.
     */
    /** Mục button / file / folder của nút nổi có thể có `refresh`: gộp theo các item của trang ([pageItems]) như item thường. */
    private fun resolveFabRefresh(file: String, fab: Fab, pageItems: List<Item>, warnings: MutableList<String>): Fab = fab.copy(
        entries = fab.entries.map { entry ->
            val item = entry.item ?: return@map entry
            val resolved = resolveRefresh(file, listOf(item), warnings, scope = pageItems).single()
            entry.copy(cond = resolved, item = resolved)
        },
    )

    /** Đọc `[fab]` (nút nổi) hoặc, với [key] = "menu", `[menu]` (menu ba chấm): cùng cú pháp `[[key.item]]` và cùng các type. */
    private fun parseFab(file: String, root: TomlTable, warnings: MutableList<String>, ids: MutableSet<String>, key: String = "fab"): Fab? {
        val node = root[key] ?: return null
        val label = "$file: [$key]"
        val table = node as? TomlTable ?: run {
            warnings += AppText.get(R.string.cfg_fab_empty, label)
            return null
        }
        warnUnknownKeys(table, if (key == "menu") MENU_KEYS else FAB_KEYS, label, warnings)
        val entries = mutableListOf<FabEntry>()
        fun add(t: TomlTable, where: String) {
            val typeKey = t.str("type")?.trim()
            if (typeKey.isNullOrEmpty()) {
                warnings += AppText.get(R.string.cfg_fab_type_missing, where)
                return
            }
            val type = FabType.from(typeKey) ?: run {
                warnings += AppText.get(R.string.cfg_fab_type_unknown, where, typeKey)
                return
            }
            when (type) {
                FabType.Refresh, FabType.Top -> {
                    warnUnknownKeys(t, FAB_ITEM_KEYS, where, warnings)
                    val fallback = AppText.get(if (type == FabType.Refresh) R.string.fab_refresh else R.string.fab_top)
                    entries += FabEntry(type, t.str("title")?.takeIf { it.isNotBlank() } ?: fallback, parseFabCond(t))
                }
                // button / file / folder: đọc như item cùng tên (cùng khóa, cùng kiểm tra id, title...); điều kiện lấy từ chính item.
                FabType.Button, FabType.File, FabType.Folder -> {
                    val item = parseItem(t, warnings, ids, where, false) ?: return
                    entries += FabEntry(type, item.title, item, item)
                }
            }
        }
        (table["item"] as? TomlArray)?.forEachIndexed { index, element ->
            val where = "$file: [[$key.item]] #${index + 1}"
            val t = element as? TomlTable
            if (t == null) {
                warnings += AppText.get(R.string.cfg_fab_empty, where)
                return@forEachIndexed
            }
            add(t, where)
        }
        if (entries.isEmpty()) {
            warnings += AppText.get(R.string.cfg_fab_empty, label)
            return null
        }
        return Fab(entries, table.str("icon")?.takeIf { it.isNotBlank() }?.let(::resolvePath), parseFabCond(table))
    }

    /** Đọc `visible` / `readonly` / `lock` (và bản `-sh`) giống item thường; `lock = "điều kiện|lý do"`. */
    private fun parseFabCond(t: TomlTable): FabCond {
        val (lockCondition, lockRawMsg) = ConditionEvaluator.splitMessage(t.str("lock").orEmpty())
        return FabCond(
            visible = t.str("visible")?.takeIf { it.isNotBlank() },
            visibleSh = t.str("visible-sh")?.takeIf { it.isNotBlank() },
            readonly = t.str("readonly")?.takeIf { it.isNotBlank() },
            readonlySh = t.str("readonly-sh")?.takeIf { it.isNotBlank() },
            lock = lockCondition.takeIf { it.isNotBlank() },
            lockMsg = lockRawMsg?.let { strings.resolve(it) },
            lockSh = t.str("lock-sh")?.takeIf { it.isNotBlank() },
        )
    }

    /**
     * Khóa `refresh` chỉ có tác dụng trong cùng trang: `true` thành mọi item của trang, `"id1,id2"` chỉ giữ các id có trong trang
     * (id lạ báo cảnh báo và bỏ qua). Kết quả là `refreshIds` (id để đọc lại `get`) và `refreshSh` (lệnh `-sh` của các item đó).
     */
    private fun resolveRefresh(file: String, items: List<Item>, warnings: MutableList<String>, scope: List<Item> = items): List<Item> {
        fun flatten(list: List<Item>): List<Item> = list.flatMap { listOf(it) + flatten(it.children) }
        val all = flatten(scope)
        val byId = all.mapNotNull { item -> item.id?.let { it to item } }.toMap()
        fun resolve(item: Item): Item {
            val children = item.children.map(::resolve)
            val targets = when {
                item.refreshAll -> all
                item.refreshIds.isNotEmpty() -> item.refreshIds.mapNotNull { id ->
                    byId[id] ?: run {
                        warnings += AppText.get(R.string.cfg_refresh_unknown_id, file, id)
                        null
                    }
                }
                else -> return item.copy(children = children)
            }
            return item.copy(
                children = children,
                refreshIds = targets.mapNotNull { it.id }.distinct(),
                refreshSh = targets.flatMap { listOfNotNull(it.visibleSh, it.readonlySh, it.lockSh, it.titleSh, it.descSh) }.distinct(),
            )
        }
        return items.map(::resolve)
    }

    private fun parseEntry(
        element: Any?,
        isGroup: Boolean,
        label: String,
        warnings: MutableList<String>,
        ids: MutableSet<String>,
    ): Item? {
        val t = element as? TomlTable
        if (t == null) {
            warnings += AppText.get(R.string.cfg_not_table, label)
            return null
        }
        return parseItem(t, warnings, ids, label, isGroup)
    }

    /** Item con của một `[[group]]`, khai báo bằng `[[group.item]]`. */
    private fun parseChildren(
        group: TomlTable,
        warnings: MutableList<String>,
        ids: MutableSet<String>,
        path: String,
    ): List<Item> {
        if (group["group"] != null) warnings += AppText.get(R.string.cfg_nested_group, path)
        val array = group["item"] as? TomlArray ?: return emptyList()
        val out = mutableListOf<Item>()
        array.forEachIndexed { index, element ->
            parseEntry(element, false, "$path: item #${index + 1}", warnings, ids)?.let { out += it }
        }
        return out
    }

    /** [isGroup] = true khi bảng đến từ `[[group]]`: type luôn là group, không đọc khóa `type`. */
    private fun parseItem(
        t: TomlTable,
        warnings: MutableList<String>,
        ids: MutableSet<String>,
        label: String,
        isGroup: Boolean,
    ): Item? {
        warnUnknownKeys(t, if (isGroup) ITEM_KEYS + setOf("item", "group") else ITEM_KEYS, label, warnings)
        val typeKey = t.str("type")
        if (!isGroup && typeKey == ItemType.Group.key) {
            warnings += AppText.get(R.string.cfg_type_group_renamed, label)
            return null
        }
        val type = if (isGroup) ItemType.Group else ItemType.from(typeKey)
        if (type == null) {
            warnings += AppText.get(R.string.cfg_unknown_type, label, typeKey ?: "")
            return null
        }
        val rawTitle = t.str("title")
        val titleSh = t.str("title-sh")?.takeIf { it.isNotBlank() }
        val descSh = t.str("desc-sh")?.takeIf { it.isNotBlank() }
        // `[[group]]` và `text` không bắt buộc title: group không có title thì thẻ không kèm tiêu đề; text không có title thì chỉ hiện đoạn chữ (desc).
        // Có `title-sh` thì không cần title. Item khác vẫn bắt buộc title (hoặc title-sh).
        if (rawTitle.isNullOrBlank() && titleSh == null && !isGroup) {
            if (type != ItemType.Text && type != ItemType.Html) {
                warnings += AppText.get(R.string.cfg_item_missing_title, label, type.key)
                return null
            }
            if (type == ItemType.Text && t.str("desc").isNullOrBlank() && descSh == null) {
                warnings += AppText.get(R.string.cfg_text_empty, label)
                return null
            }
        }
        val title = rawTitle.orEmpty()
        val id = t.str("id")?.takeIf { it.isNotBlank() }
        // multi: true chọn nhiều, false chọn một; dùng cho `select`, `applist` (mặc định true) và `file`, `folder` (mặc định false).
        val multi = when (val raw = t.str("multi")?.lowercase()) {
            null -> type != ItemType.File && type != ItemType.Folder
            "true" -> true
            "false" -> false
            else -> {
                warnings += AppText.get(R.string.cfg_invalid_multi, label, title, raw)
                true
            }
        }
        val needsId = type == ItemType.Switch || type == ItemType.Input ||
            type == ItemType.Slider ||
            type == ItemType.Checkbox || type == ItemType.Radio || type == ItemType.Progress ||
            type == ItemType.Dropdown || type == ItemType.Select ||
            type == ItemType.AppList || type == ItemType.File || type == ItemType.Folder || type == ItemType.Password || type == ItemType.Download
        if (needsId) {
            if (id == null) {
                warnings += AppText.get(R.string.cfg_item_missing_id, label, title, type.key)
                return null
            }
            if (!ShellText.isValidVarName(id)) {
                warnings += AppText.get(R.string.cfg_invalid_id, label, title, id)
                return null
            }
            val selectType = type == ItemType.Radio || type == ItemType.Dropdown || (type == ItemType.Select && !multi)
            if (id in RESERVED_IDS || (id == APP_LANGUAGE_ID && !selectType)) {
                warnings += AppText.get(R.string.cfg_reserved_id, label, title, id)
                return null
            }
            if (!ids.add(id)) {
                warnings += AppText.get(R.string.cfg_duplicate_id, label, title, id)
                return null
            }
        }
        if (type == ItemType.SubApp) {
            // App phụ không được chứa app phụ khác: cấu hình đang nạp là của một app phụ thì bỏ mục này.
            if (!allowSubApp) {
                warnings += AppText.get(R.string.cfg_subapp_nested, label, title)
                return null
            }
            if (id == null || !StateFiles.isValidId(id)) {
                warnings += AppText.get(R.string.cfg_subapp_invalid_id, label, title, id.orEmpty())
                return null
            }
            if (t.str("config").isNullOrBlank()) {
                warnings += AppText.get(R.string.cfg_subapp_missing_config, label, title)
                return null
            }
            // Mã app phụ là tên thư mục dữ liệu và mã lối tắt nên không được trùng; khóa riêng để không lẫn với id biến của item khác.
            if (!ids.add("subapp:$id")) {
                warnings += AppText.get(R.string.cfg_duplicate_id, label, title, id)
                return null
            }
        }

        if (type == ItemType.Link) {
            val hasTab = !t.str("tab").isNullOrBlank()
            val hasPage = !t.str("page").isNullOrBlank()
            if (!hasTab && !hasPage) {
                warnings += AppText.get(R.string.cfg_link_missing_target, label, title)
                return null
            }
            if (hasTab && hasPage) warnings += AppText.get(R.string.cfg_link_both, label, title)
        }

        if (type == ItemType.Url) {
            // url bắt buộc và phải là http / https; thiếu hoặc sai thì bỏ item và báo cảnh báo.
            val raw = t.str("url")?.trim().orEmpty()
            if (raw.isEmpty()) {
                warnings += AppText.get(R.string.cfg_url_missing, label, title)
                return null
            }
            if (!isWebUrl(raw)) {
                warnings += AppText.get(R.string.cfg_url_invalid, label, title, raw)
                return null
            }
        }

        if (type == ItemType.Download) {
            // Cần `script` (tệp bị xóa ngay sau khi chạy) và `url` (chỉ https) hoặc `url-sh`; có cả hai thì dùng `url`.
            if (t.str("script").isNullOrBlank()) {
                warnings += AppText.get(R.string.cfg_download_missing_script, label, title)
                return null
            }
            val raw = t.str("url")?.trim().orEmpty()
            if (raw.isEmpty() && t.str("url-sh").isNullOrBlank()) {
                warnings += AppText.get(R.string.cfg_download_missing_url, label, title)
                return null
            }
            if (raw.isNotEmpty() && !(isWebUrl(raw) && raw.startsWith("https://", ignoreCase = true))) {
                warnings += AppText.get(R.string.cfg_download_url_invalid, label, title, raw)
                return null
            }
        }

        if (type == ItemType.WebPage || type == ItemType.Html) {
            // Cần `file` hoặc `html`; có cả hai thì dùng `file` và báo cảnh báo.
            val hasFile = !t.str("file").isNullOrBlank()
            val hasHtml = !t.str("html").isNullOrBlank()
            if (!hasFile && !hasHtml) {
                warnings += AppText.get(R.string.cfg_html_missing, label, title)
                return null
            }
            if (hasFile && hasHtml) warnings += AppText.get(R.string.cfg_html_both, label, title)
            val rawHeight = t.str("height")?.trim().orEmpty()
            if (type == ItemType.Html && rawHeight.isNotEmpty() && rawHeight.toFloatOrNull()?.takeIf { it.isFinite() && it > 0f } == null) {
                warnings += AppText.get(R.string.cfg_html_height_invalid, label, title, rawHeight)
            }
        }

        if (type == ItemType.Terminal) {
            // cwd phải là đường dẫn tuyệt đối; sai thì bỏ qua cwd (dùng thư mục mặc định) và báo cảnh báo.
            val rawCwd = t.str("cwd")?.trim().orEmpty()
            if (rawCwd.isNotEmpty() && !rawCwd.startsWith("/")) warnings += AppText.get(R.string.cfg_terminal_cwd_invalid, label, title, rawCwd)
        }

        if (type == ItemType.Chat && t.str("script").isNullOrBlank()) {
            // Chat chạy `script` cho mỗi câu hỏi nên bắt buộc; thiếu thì bỏ thẻ và báo cảnh báo.
            warnings += AppText.get(R.string.cfg_chat_missing_script, label, title)
            return null
        }

        if (type == ItemType.AppList) {
            // `get` của applist đã đổi tên thành `options-sh`: báo khóa cũ, và thiếu `options-sh` thì bỏ item.
            if (!t.str("get").isNullOrBlank()) warnings += AppText.get(R.string.cfg_applist_get_renamed, label, title)
            if (t.str("options-sh").isNullOrBlank()) {
                warnings += AppText.get(R.string.cfg_applist_missing_options_sh, label, title)
                return null
            }
        }

        val dialog = when (val style = t.str("style")?.lowercase()?.takeIf { type != ItemType.Text }) {
            null, "page" -> false
            "dialog" -> true
            else -> {
                warnings += AppText.get(R.string.cfg_invalid_style, label, title, style.orEmpty())
                false
            }
        }

        val shell = when (t.str("shell")?.lowercase()) {
            null, "live" -> ShellMode.Live
            "log" -> {
                warnings += AppText.get(R.string.cfg_shell_log_removed, label, title)
                ShellMode.Live
            }
            "full" -> ShellMode.Full
            "hidden" -> ShellMode.Hidden
            "banner" -> ShellMode.Banner
            "notice" -> ShellMode.Notice
            "snackbar" -> ShellMode.Snackbar
            else -> {
                warnings += AppText.get(R.string.cfg_invalid_shell, label, title, t.str("shell").orEmpty())
                ShellMode.Live
            }
        }
        val columns = when (t.str("columns")) {
            null, "1" -> 1
            "2" -> 2
            else -> {
                warnings += AppText.get(R.string.cfg_invalid_columns, label, title, t.str("columns").orEmpty())
                1
            }
        }
        val iconSize = when (val raw = t.str("icon_size")) {
            null -> 24f
            else -> raw.toFloatOrNull()?.takeIf { it > 0f } ?: run {
                warnings += AppText.get(R.string.cfg_invalid_icon_size, label, title, raw)
                24f
            }
        }
        val iconTint = when (t.str("icon_tint")?.lowercase()) {
            null, "true" -> true
            "false" -> false
            else -> {
                warnings += AppText.get(R.string.cfg_invalid_icon_tint, label, title, t.str("icon_tint").orEmpty())
                true
            }
        }
        val divider = when (t.str("divider")?.lowercase()) {
            null, "false" -> false
            "true" -> true
            else -> {
                warnings += AppText.get(R.string.cfg_invalid_divider, label, title, t.str("divider").orEmpty())
                false
            }
        }
        val separator = t.str("separator")?.takeIf { it.isNotEmpty() } ?: "\n"
        // refresh = true (cả trang) hoặc "id1,id2" (các item có id này); false / rỗng = không làm mới.
        val refreshRaw = t.str("refresh")?.trim().orEmpty()
        val refreshAll = refreshRaw.equals("true", ignoreCase = true)
        val refreshIds = if (refreshAll || refreshRaw.equals("false", ignoreCase = true)) {
            emptyList()
        } else {
            refreshRaw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        }

        // lock = "điều kiện|lý do": phần lý do (tùy chọn) được thay @khóa; điều kiện giữ nguyên.
        val (lockCondition, lockRawMsg) = ConditionEvaluator.splitMessage(t.str("lock").orEmpty())

        // options = ["Nhãn|giá trị", ...]; không có dấu | thì nhãn = giá trị.
        val options = mutableListOf<SelectOption>()
        (t["options"] as? TomlArray)?.forEachIndexed { i, o ->
            val raw = (o as? TomlLiteral)?.content?.let(::resolveOption)
            val option = raw?.let(::parseOption)
            if (option == null) {
                warnings += AppText.get(R.string.cfg_invalid_option, label, title, (i + 1).toString())
            } else {
                options += option
            }
        }
        if (id == APP_LANGUAGE_ID) {
            options.removeAll { option ->
                (AppLanguage.fromKey(option.value) == null).also { bad ->
                    if (bad) warnings += AppText.get(R.string.cfg_app_language_option, label, title, option.value)
                }
            }
        }
        if ((type == ItemType.Radio || type == ItemType.Dropdown || type == ItemType.Select) && options.isEmpty()) {
            warnings += AppText.get(R.string.cfg_no_valid_options, label, title, type.key)
        }
        if (type == ItemType.Select && multi && options.any { separator in it.value }) {
            warnings += AppText.get(R.string.cfg_separator_in_value, label, title, separator)
        }

        var min = t.float("min") ?: 0f
        var max = t.float("max") ?: 100f
        if (max < min) {
            warnings += AppText.get(R.string.cfg_max_lt_min, label, title)
            min = max.also { max = min }
        }
        val step = (t.float("step") ?: 1f).takeIf { it > 0f } ?: 1f
        if (type == ItemType.Slider) {
            if (max == min) {
                warnings += AppText.get(R.string.cfg_min_eq_max, label, title)
                max = min + step
            } else {
                val steps = (max - min) / step
                if (kotlin.math.abs(steps - kotlin.math.round(steps)) > 1e-3f) {
                    warnings += AppText.get(R.string.cfg_step_not_divide, label, title, step.toString())
                }
            }
        }

        val isHtml = type == ItemType.WebPage || type == ItemType.Html
        val fullscreen = when (val raw = t.str("fullscreen")?.lowercase()) {
            null, "false" -> false
            "true" -> type == ItemType.WebPage
            else -> {
                warnings += AppText.get(R.string.cfg_html_fullscreen_invalid, label, title, raw)
                false
            }
        }
        val foldStderr = when (val raw = t.str("fold-stderr")?.lowercase()) {
            null, "true" -> true
            "false" -> false
            else -> {
                warnings += AppText.get(R.string.cfg_chat_fold_invalid, label, title, raw)
                true
            }
        }
        // text: `style` chọn mức nhấn mạnh (normal / info / warning / error); giá trị lạ thì cảnh báo và dùng normal. Với type khác, `style` là của link (page / dialog).
        val textLevel = if (type != ItemType.Text) TextLevel.Normal else when (val raw = t.str("style")?.lowercase()) {
            null, "normal" -> TextLevel.Normal
            "info" -> TextLevel.Info
            "warning" -> TextLevel.Warning
            "error" -> TextLevel.Error
            else -> {
                warnings += AppText.get(R.string.cfg_text_style_invalid, label, title, raw)
                TextLevel.Normal
            }
        }
        // `secrets = "a,b,c"`: id các `password` mà `script` của thẻ này được đọc (thành biến shell không export). Tên không hợp lệ làm tên biến thì bỏ và cảnh báo.
        val declaredSecrets = t.str("secrets").orEmpty().split(',').map { it.trim() }.filter { it.isNotEmpty() }.distinct().filter { name ->
            ShellText.isValidVarName(name).also { ok -> if (!ok) warnings += AppText.get(R.string.cfg_secrets_invalid, label, title, name) }
        }
        // Thẻ `password` luôn đọc được bí mật của chính nó, không cần khai báo trong `secrets`.
        val ownSecret = id?.takeIf { type == ItemType.Password && ShellText.isValidVarName(it) }
        val secrets = (listOfNotNull(ownSecret) + declaredSecrets).distinct()
        val children = if (isGroup) parseChildren(t, warnings, ids, "$label \"$title\"") else emptyList()

        return Item(
            type = type,
            id = id,
            title = title,
            desc = t.str("desc"),
            icon = t.str("icon")?.takeIf { it.isNotBlank() && type != ItemType.Text }?.let(::resolvePath),
            iconSize = iconSize,
            iconTint = iconTint,
            visible = t.str("visible")?.takeIf { it.isNotBlank() },
            visibleSh = t.str("visible-sh")?.takeIf { it.isNotBlank() },
            readonly = t.str("readonly")?.takeIf { it.isNotBlank() },
            readonlySh = t.str("readonly-sh")?.takeIf { it.isNotBlank() },
            lock = lockCondition.takeIf { it.isNotBlank() },
            lockMsg = lockRawMsg?.let { strings.resolve(it) },
            lockSh = t.str("lock-sh")?.takeIf { it.isNotBlank() },
            titleSh = titleSh,
            descSh = descSh,
            refreshAll = refreshAll,
            refreshIds = refreshIds,
            refreshSh = emptyList(),
            shell = shell,
            confirm = t.str("confirm")?.takeIf { it.isNotBlank() },
            timeoutSec = t.str("timeout")?.toIntOrNull()?.takeIf { it > 0 },
            script = if (id == APP_LANGUAGE_ID) null else t.str("script"),
            get = if (type == ItemType.AppList) null else t.str("get"),
            optionsSh = t.str("options-sh")?.takeIf { it.isNotBlank() },
            hint = t.str("hint"),
            default = t.str("default"),
            numberInput = t.str("input_type")?.lowercase() == "number",
            options = options,
            columns = columns,
            separator = separator,
            min = min,
            max = max,
            step = step,
            tab = t.str("tab")?.takeIf { it.isNotBlank() },
            page = t.str("page")?.takeIf { it.isNotBlank() },
            // Chat: `page` là trang menu của nút trái thanh nhập, luôn mở dạng dialog (không cần style).
            dialog = (dialog || type == ItemType.Chat) && t.str("page").isNullOrBlank().not(),
            children = children,
            divider = divider,
            multi = multi,
            start = t.str("start")?.trim()?.takeIf { it.startsWith("/") },
            ext = t.str("ext")?.split(",", ";", " ")?.map { it.trim().removePrefix(".").lowercase() }?.filter { it.isNotEmpty() }.orEmpty(),
            config = if (type == ItemType.SubApp) t.str("config")?.trim() else null,
            url = if (type == ItemType.Url || type == ItemType.Download) t.str("url")?.trim()?.takeIf { it.isNotEmpty() } else null,
            urlSh = if (type == ItemType.Download) t.str("url-sh")?.takeIf { it.isNotBlank() } else null,
            cwd = if (type == ItemType.Terminal) t.str("cwd")?.trim()?.takeIf { it.startsWith("/") } else null,
            initCmd = if (type == ItemType.Terminal) t.str("init")?.trim()?.takeIf { it.isNotEmpty() } else null,
            htmlFile = if (isHtml) t.str("file")?.trim()?.takeIf { it.isNotEmpty() }?.let(::resolvePath) else null,
            htmlText = if (isHtml && t.str("file").isNullOrBlank()) t.str("html")?.takeIf { it.isNotBlank() } else null,
            htmlBase = if (isHtml) pathBase else "",
            heightDp = if (type == ItemType.Html) t.float("height")?.takeIf { it > 0f } else null,
            fullscreen = fullscreen,
            htmlShell = if (isHtml && t.str("shell") != null) shell else null,
            greeting = if (type == ItemType.Chat) t.str("greeting")?.takeIf { it.isNotBlank() } else null,
            greetingSh = if (type == ItemType.Chat) t.str("greeting-sh")?.takeIf { it.isNotBlank() } else null,
            closeSh = if (type == ItemType.Chat) t.str("close-sh")?.takeIf { it.isNotBlank() } else null,
            botName = if (type == ItemType.Chat) t.str("name")?.takeIf { it.isNotBlank() } else null,
            foldStderr = foldStderr,
            textLevel = textLevel,
            secrets = secrets,
        )
    }
}

/**
 * select (multi = true): giữ lại các giá trị hợp lệ trong [raw] (tách bằng `separator`), theo thứ tự khai báo trong options.
 * Tách `raw` chỉ theo [Item.separator] (mặc định xuống dòng), nên option có giá trị chứa dấu phẩy vẫn giữ nguyên.
 */
fun Item.normalizeMulti(raw: String): String {
    val parts = raw.split(separator)
    val chosen = parts.map { it.trim() }.toSet()
    return options.filter { it.value in chosen }.joinToString(separator) { it.value }
}

/**
 * applist: tách [raw] theo [Item.separator], bỏ dòng trống và trùng; `multi = false` thì chỉ giữ package đầu tiên.
 * Không đối chiếu với app đã cài (danh sách app chỉ nạp khi mở màn hình chọn, bằng lệnh `get`), nên package đã gỡ vẫn được giữ cho tới lần xác nhận kế tiếp.
 */
fun Item.normalizeApps(raw: String): String {
    val parts = raw.split(separator).map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    return (if (multi) parts else parts.take(1)).joinToString(separator)
}

/**
 * Nơi đọc cấu hình: app chính ([MAIN], `assets/configs/main.toml`) hoặc một app phụ (type `subapp`).
 * [configPath] là đường dẫn `main.toml` của app phụ (tương đối `assets/configs` hoặc tuyệt đối bắt đầu bằng /); mọi đường dẫn tương đối
 * trong cấu hình đó (trang, icon, lang...) tính từ thư mục chứa nó. [shell] là môi trường shell của app (env.sh, `[app] env`) dùng khi nạp chuỗi `lang-sh`.
 */
class ConfigSource(val configPath: String?, val shell: ShellContext) {
    val isSub: Boolean get() = configPath != null

    /** Thư mục chứa main.toml, rỗng với app chính. */
    val dir: String get() = configPath?.substringBeforeLast('/', "") ?: ""

    val mainFile: String get() = configPath?.substringAfterLast('/') ?: "main.toml"

    companion object {
        /** App chính. */
        val MAIN = ConfigSource(null, ExecutorManager.mainContext)
    }
}

/** Đọc `assets/configs`; đường dẫn bắt đầu bằng `/` thì đọc thẳng file ngoài APK. Reload nóng để lại sau (schema mục 12). */
object ConfigRepository {

    private const val ROOT = "configs"

    /** Nạp từng cấu hình một: [TomlParser.strings], [TomlParser.pathBase] và [TomlParser.allowSubApp] là biến dùng chung trong lúc parse. */
    private val loadLock = Mutex()

    /** Đường dẫn tương đối tính từ thư mục của cấu hình đang nạp ([TomlParser.pathBase]). */
    private fun readAsset(context: Context, rawPath: String): String {
        val path = TomlParser.resolvePath(rawPath)
        return if (path.startsWith("/")) {
            File(path).bufferedReader(Charsets.UTF_8).use { it.readText() }
        } else {
            context.assets.open("$ROOT/$path").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }
    }

    /** Thời gian tối đa cho một lệnh shell nạp chuỗi ngôn ngữ (`lang-sh`, `load-string-sh`). */
    private const val LANG_SHELL_TIMEOUT_SEC = 5

    /**
     * Ném [ConfigParseException] nếu `main.toml` lỗi cú pháp; file trang lỗi chỉ làm trang đó hiện lỗi.
     * Nạp bảng chuỗi `@khóa` (`[app]`: lang < lang-sh < load-string < load-string-sh, nguồn sau đè nguồn trước) trước khi parse
     * main.toml và các trang, để mọi chuỗi hiển thị trong TOML đã được thay khi dựng Item. Suspend vì có thể chạy shell.
     */
    suspend fun load(context: Context, source: ConfigSource = ConfigSource.MAIN): LoadedConfig = loadLock.withLock {
        TomlParser.pathBase = source.dir
        TomlParser.allowSubApp = !source.isSub
        try {
            val appWarnings = mutableListOf<String>()
            val mainText = try {
                readAsset(context, source.mainFile)
            } catch (e: java.io.IOException) {
                throw ConfigParseException(source.mainFile, null, AppText.get(R.string.cfg_read_failed, e.message.orEmpty()))
            }
            val rawApp = TomlParser.parseTable(source.mainFile, mainText)["app"] as? TomlTable
            // Lệnh shell nạp chuỗi dùng cùng môi trường với mọi lệnh khác (env.sh rồi [app] env).
            (rawApp?.get("env") as? TomlLiteral)?.content?.takeIf { it.isNotBlank() }?.let { source.shell.prelude = it }
            TomlParser.strings = loadStrings(context, rawApp, appWarnings, source.shell)
            try {
                parseAll(context, source.mainFile, mainText, appWarnings, loadTools(context, source, appWarnings))
            } finally {
                TomlParser.strings = LangTable.EMPTY
            }
        } finally {
            TomlParser.pathBase = ""
            TomlParser.allowSubApp = true
        }
    }

    private fun TomlTable.raw(key: String): String? = (this[key] as? TomlLiteral)?.content?.takeIf { it.isNotBlank() }

    private suspend fun loadStrings(context: Context, app: TomlTable?, warnings: MutableList<String>, shell: ShellContext): LangTable {
        if (app == null) return LangTable.EMPTY
        val merged = LinkedHashMap<String, String>()
        // 1. lang: tệp văn bản dạng bash (khóa=giá trị)
        app.raw("lang")?.let { path ->
            readLangAsset(context, "lang", path, warnings)?.let { merged += LangTable.parse(it, path, warnings) }
        }
        // 2. lang-sh: tệp shell, những gì nó in ra là bảng chuỗi (đè lên lang)
        app.raw("lang-sh")?.let { path ->
            readLangAsset(context, "lang-sh", path, warnings)?.let { script -> runLangShell("lang-sh", path, script, warnings, shell)?.let { merged += it } }
        }
        // 3. load-string: văn bản nhập thẳng, dùng để bổ sung vài khóa nhỏ (đè lên lang và lang-sh)
        app.raw("load-string")?.let { merged += LangTable.parse(it, "load-string", warnings) }
        // 4. load-string-sh: lệnh shell nhập thẳng (ví dụ echo), đè lên load-string
        app.raw("load-string-sh")?.let { cmd -> runLangShell("load-string-sh", "load-string-sh", cmd, warnings, shell)?.let { merged += it } }
        return LangTable(merged)
    }

    private fun readLangAsset(context: Context, source: String, path: String, warnings: MutableList<String>): String? = try {
        readAsset(context, path)
    } catch (e: IOException) {
        warnings += AppText.get(R.string.cfg_lang_file_failed, source, path, e.message.orEmpty())
        null
    }

    /** Chạy [command], parse đầu ra thành bảng chuỗi. Lỗi, hết giờ hoặc thoát khác 0 thì cảnh báo và bỏ nguồn này. */
    private suspend fun runLangShell(source: String, name: String, command: String, warnings: MutableList<String>, shell: ShellContext): Map<String, String>? {
        val result = try {
            ExecutorManager.forContext(shell).exec(ShellText.silenceStderr(command), LANG_SHELL_TIMEOUT_SEC)
        } catch (e: Exception) {
            warnings += AppText.get(R.string.cfg_lang_sh_error, source, (e.message ?: e).toString())
            return null
        }
        if (!result.ok) {
            warnings += if (result.timedOut) {
                AppText.get(R.string.cfg_lang_sh_timeout, source, LANG_SHELL_TIMEOUT_SEC)
            } else {
                AppText.get(R.string.cfg_lang_sh_failed, source, result.code)
            }
            return null
        }
        return LangTable.parse(result.output, name, warnings)
    }

    private fun parseAll(context: Context, mainFile: String, mainText: String, appWarnings: MutableList<String>, tools: List<Item>): LoadedConfig {
        // Cảnh báo gom theo file để mỗi trang chỉ hiện cảnh báo của chính nó.
        val byFile = LinkedHashMap<String, MutableList<String>>()
        val (app, refs) = TomlParser.parseMain(mainFile, mainText, appWarnings)
        if (refs.isEmpty()) {
            throw ConfigParseException(mainFile, null, AppText.get(R.string.cfg_no_tabs))
        }
        val pages = refs.map { ref ->
            try {
                val parsed = TomlParser.parsePage(ref.file, readAsset(context, ref.file), byFile.warningsOf(ref.file))
                // Menu ba chấm nằm ở thanh trên của trang con; trang là tab thì không có chỗ hiện.
                if (parsed.menu != null) byFile.warningsOf(ref.file).add(AppText.get(R.string.cfg_menu_tab, ref.file))
                LoadedPage(ref, parsed.items, fab = parsed.fab)
            } catch (e: ConfigParseException) {
                LoadedPage(ref, emptyList(), error = e.message ?: AppText.get(R.string.cfg_parse_error, ref.file))
            } catch (e: java.io.IOException) {
                LoadedPage(ref, emptyList(), error = AppText.get(R.string.cfg_file_read_failed, ref.file, e.message.orEmpty()))
            }
        }
        val entries = LinkedHashMap<String, SubPage>()
        // Mục công cụ không phải tab: chỉ đưa vào như một trang giả để nạp trang menu (`page`) của thẻ chat.
        val toolsPage = LoadedPage(PageRef(TOOLS_DIR, TOOLS_DIR, "", TOOLS_DIR), tools)
        val subPages = loadSubPages(context, pages + toolsPage, byFile, entries)
        return LoadedConfig(
            app = app,
            pages = pages.map { it.copy(warnings = byFile[it.ref.file].orEmpty().toList()) },
            subPages = subPages.mapValues { (file, sub) -> sub.copy(warnings = byFile[file].orEmpty().toList()) },
            entries = entries.mapValues { (_, sub) -> sub.copy(warnings = byFile[sub.file].orEmpty().toList()) },
            appWarnings = appWarnings,
            tools = tools,
        )
    }

    /** Thư mục công cụ: `tools/` cạnh `main.toml` (assets hoặc đường dẫn ngoài) và `$HOME/tools` (chỉ app chính). */
    private const val TOOLS_DIR = "tools"

    /**
     * Đọc mục cố định của nhóm "Công cụ": mỗi file `*.toml` trong `tools/` là một trang TOML thường (cùng cú pháp `[[item]]`), chỉ giữ `type = "chat"`.
     * Nguồn theo thứ tự: `tools/` cạnh `main.toml` rồi `$HOME/tools` (app chính); trùng `id` thì bản sau (`$HOME`) đè bản trước. Trong mỗi nguồn xếp theo tên file.
     * Không có thư mục hoặc file lỗi thì bỏ qua (file lỗi có cảnh báo), nên nhóm Công cụ chỉ còn các mục dựng sẵn.
     */
    private fun loadTools(context: Context, source: ConfigSource, warnings: MutableList<String>): List<Item> {
        val files = mutableListOf<Pair<String, String>>()
        val dir = source.dir
        if (dir.startsWith("/")) {
            File(dir, TOOLS_DIR).listFiles { f -> f.isFile && f.name.endsWith(".toml") }?.sortedBy { it.name }?.forEach { f ->
                runCatching { f.readText(Charsets.UTF_8) }.onSuccess { files += "$TOOLS_DIR/${f.name}" to it }
                    .onFailure { warnings += AppText.get(R.string.cfg_file_read_failed, "$TOOLS_DIR/${f.name}", it.message.orEmpty()) }
            }
        } else {
            val base = if (dir.isEmpty()) "$ROOT/$TOOLS_DIR" else "$ROOT/$dir/$TOOLS_DIR"
            context.assets.list(base)?.filter { it.endsWith(".toml") }?.sorted()?.forEach { name ->
                runCatching { context.assets.open("$base/$name").bufferedReader(Charsets.UTF_8).use { it.readText() } }
                    .onSuccess { files += "$TOOLS_DIR/$name" to it }
                    .onFailure { warnings += AppText.get(R.string.cfg_file_read_failed, "$TOOLS_DIR/$name", it.message.orEmpty()) }
            }
        }
        if (!source.isSub) {
            File(Util.homeDir(context), TOOLS_DIR).listFiles { f -> f.isFile && f.name.endsWith(".toml") }?.sortedBy { it.name }?.forEach { f ->
                runCatching { f.readText(Charsets.UTF_8) }.onSuccess { files += "\$HOME/$TOOLS_DIR/${f.name}" to it }
                    .onFailure { warnings += AppText.get(R.string.cfg_file_read_failed, "\$HOME/$TOOLS_DIR/${f.name}", it.message.orEmpty()) }
            }
        }
        val result = LinkedHashMap<String, Item>()
        for ((label, text) in files) {
            try {
                TomlParser.parsePage(label, text, warnings).items.forEach { item ->
                    if (item.type == ItemType.Chat) {
                        result[item.id ?: item.title] = item
                    } else {
                        warnings += AppText.get(R.string.cfg_tools_type, label, item.title)
                    }
                }
            } catch (e: ConfigParseException) {
                warnings += e.message ?: AppText.get(R.string.cfg_parse_error, label)
            }
        }
        return result.values.toList()
    }

    private fun MutableMap<String, MutableList<String>>.warningsOf(file: String): MutableList<String> =
        getOrPut(file) { mutableListOf() }

    /** Nạp mọi trang con được link `page` trỏ tới (kể cả link nằm trong trang con), mỗi file một lần. */
    private fun loadSubPages(
        context: Context,
        tabs: List<LoadedPage>,
        byFile: MutableMap<String, MutableList<String>>,
        entries: MutableMap<String, SubPage>,
    ): Map<String, SubPage> {
        val tabIds = tabs.map { it.ref.id }.toSet()
        val result = LinkedHashMap<String, SubPage>()
        val queue = ArrayDeque<Pair<String, List<Item>>>()
        tabs.forEach { queue += it.ref.file to it.items }
        while (queue.isNotEmpty()) {
            val (owner, items) = queue.removeFirst()
            for (link in links(items)) {
                val tab = link.tab
                val page = link.page
                if (tab != null) {
                    if (tab !in tabIds) byFile.warningsOf(owner).add(AppText.get(R.string.cfg_link_tab_missing, owner, link.title, tab))
                } else if (page != null) {
                    val key = link.pageKey() ?: continue
                    if (key in entries) continue
                    val existing = result[page]
                    if (existing != null) {
                        // File đã nạp: link này dùng chung nội dung nhưng giữ link riêng làm `action` (và tiêu đề nếu cùng style).
                        if (existing.dialog != link.dialog) {
                            byFile.warningsOf(owner).add(AppText.get(R.string.cfg_link_style_mismatch, owner, link.title, page))
                            entries[key] = existing.copy(action = link)
                        } else {
                            entries[key] = existing.copy(title = link.title, action = link)
                        }
                        continue
                    }
                    val pageWarnings = byFile.warningsOf(page)
                    val sub = try {
                        val parsed = TomlParser.parsePage(page, readAsset(context, page), pageWarnings)
                        // Dialog chỉ để truyền biến, không có nút nổi: khai báo fab trong trang dialog bị bỏ qua.
                        if (link.dialog && parsed.fab != null) pageWarnings.add(AppText.get(R.string.cfg_fab_dialog, page))
                        if (link.dialog && parsed.menu != null) pageWarnings.add(AppText.get(R.string.cfg_menu_dialog, page))
                        SubPage(
                            page, link.title, dialogItems(page, link, parsed.items, pageWarnings), dialog = link.dialog, action = link,
                            fab = parsed.fab.takeUnless { link.dialog }, menu = parsed.menu.takeUnless { link.dialog },
                        )
                    } catch (e: ConfigParseException) {
                        SubPage(page, link.title, emptyList(), error = e.message ?: AppText.get(R.string.cfg_parse_error, page), dialog = link.dialog, action = link)
                    } catch (e: java.io.IOException) {
                        SubPage(page, link.title, emptyList(), error = AppText.get(R.string.cfg_file_read_failed, page, e.message.orEmpty()), dialog = link.dialog, action = link)
                    }
                    result[page] = sub
                    entries[key] = sub
                    queue += page to sub.items
                }
            }
        }
        return result
    }

    /** Dialog chỉ để truyền biến: bỏ button và link (đã có Hủy / Xác nhận), cảnh báo từng mục bị bỏ. */
    private fun dialogItems(file: String, link: Item, items: List<Item>, warnings: MutableList<String>): List<Item> {
        if (!link.dialog) return items
        fun filter(list: List<Item>): List<Item> = list.mapNotNull { item ->
            when (item.type) {
                ItemType.Button, ItemType.Link, ItemType.SubApp, ItemType.Url, ItemType.Terminal, ItemType.Chat, ItemType.WebPage, ItemType.Html, ItemType.Download -> {
                    warnings += AppText.get(R.string.cfg_dialog_item_unsupported, file, item.type.key, item.title)
                    null
                }
                ItemType.Group -> item.copy(children = filter(item.children))
                else -> item
            }
        }
        return filter(items)
    }

    private fun links(items: List<Item>): List<Item> = items.flatMap {
        if (it.type == ItemType.Group) links(it.children) else if (it.type == ItemType.Link || (it.type == ItemType.Chat && it.page != null)) listOf(it) else emptyList()
    }
}
