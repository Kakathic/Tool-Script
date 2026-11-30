package com.tool.script.boot

import com.tool.script.R
import android.app.Application
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tool.script.config.ConfigParseException
import com.tool.script.config.ConfigRepository
import com.tool.script.config.Item
import com.tool.script.config.entryItems
import com.tool.script.config.ItemType
import com.tool.script.config.LoadedConfig
import com.tool.script.config.normalizeApps
import com.tool.script.config.normalizeMulti
import com.tool.script.executor.ExecutorManager
import com.tool.script.state.StateFiles
import com.tool.script.state.VariableStore
import com.tool.script.util.APP_LANGUAGE_ID
import com.tool.script.util.AssetInstaller
import com.tool.script.util.LanguagePrefs
import com.tool.script.util.EnvFile
import com.tool.script.util.ShellText
import com.tool.script.util.Util
import com.tool.script.util.formatNumber
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

// Khởi động (docs/schema.md mục 11):
//   1. Xin quyền bộ nhớ (từ chối -> thoát app)        - thanh tiến trình vô hạn   (làm ở UI, xem BootScreen)
//   2. Dò backend (su -> ROM -> adb -> thường), chép assets ra $HOME
//   3. Chạy script, đọc dòng "@progress N"            - thanh tiến trình hiện %
//   4. Nạp TOML từ assets                             - thanh tiến trình vô hạn trở lại
//   5. Vào màn hình chính (script lỗi vẫn vào, có banner cảnh báo)

/** Số dòng log hiện trên splash; BootScreen vẽ đúng số dòng này. */
const val BOOT_LOG_LINES = 5

enum class BootStage { Permission, Detect, Script, Config, Done }

/** Kết quả khởi động, đủ để vẽ màn hình chính. */
class BootResult(
    val config: LoadedConfig,
    val store: VariableStore,
    /** Khác null nếu script khởi động lỗi: app vẫn vào, có banner cảnh báo. */
    val scriptError: String?,
    val bootLog: List<String>,
)

data class BootState(
    val stage: BootStage = BootStage.Permission,
    /** 0..1, null = thanh tiến trình vô hạn. */
    val progress: Float? = null,
    /** Tối đa [BOOT_LOG_LINES] dòng log gần nhất. */
    val logs: List<String> = emptyList(),
    val result: BootResult? = null,
    /** Lỗi không vào được app (vd main.toml sai cú pháp): chuyển sang Trung tâm lỗi. */
    val fatal: String? = null,
)

class BootViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow(BootState())
    val state: StateFlow<BootState> = _state.asStateFlow()

    private var started = false
    private val allLogs = mutableListOf<String>()

    /** Gọi sau khi đã có quyền bộ nhớ. */
    fun start() {
        if (started) return
        started = true
        viewModelScope.launch { run() }
    }

    private fun log(line: String) {
        synchronized(allLogs) {
            allLogs += line
            val recent = allLogs.takeLast(BOOT_LOG_LINES)
            _state.update { it.copy(logs = recent) }
        }
    }

    private suspend fun run() {
        val app = getApplication<Application>()

        // 2. Dò backend
        _state.update { it.copy(stage = BootStage.Detect, progress = null) }
        log(app.getString(R.string.boot_detecting))
        val detect = ExecutorManager.detect()
        detect.notes.forEach(::log)
        val executor = detect.executor

        // 3. Chạy script khởi động (chép từ assets, chạy bằng `sh`)
        _state.update { it.copy(stage = BootStage.Script, progress = 0f) }
        var scriptError: String? = null
        try {
            // Chép các thư mục cần thiết của assets (xem AssetInstaller) ra $HOME (no_backup/home), trước khi chạy script.
            withContext(Dispatchers.IO) { runCatching { AssetInstaller.install(app) } }
                .onSuccess { r ->
                    if (r.copied > 0) log(app.getString(R.string.boot_assets_copied, r.copied.toString(), r.total.toString()))
                    r.failed.forEach { log(app.getString(R.string.boot_assets_error, it.toString())) }
                }
                .onFailure { log(app.getString(R.string.boot_assets_failed, (it.message ?: it).toString())) }
            val script = File(Util.scriptsDir(app), "init.sh")
            val envResult = withContext(Dispatchers.IO) { runCatching { EnvFile.prepare(app) } }
            envResult.getOrNull()?.let { prepared ->
                ExecutorManager.envFile = prepared.file.absolutePath
                prepared.unknownKeys.forEach { log(app.getString(R.string.boot_env_unknown_key, it.toString())) }
            }
            envResult.exceptionOrNull()?.let { log(app.getString(R.string.boot_env_failed, (it.message ?: it).toString())) }
            val result = ExecutorManager.current.exec("sh ${ShellText.quote(script.absolutePath)}", timeoutSec = SCRIPT_TIMEOUT_SEC) { line ->
                val p = ShellText.parseProgress(line)
                if (p != null) {
                    _state.update { it.copy(progress = p / 100f) }
                } else if (line.isNotBlank()) {
                    log(line.trim())
                }
            }
            if (!result.ok) {
                scriptError = buildString {
                    append("init.sh ")
                    append(if (result.timedOut) app.getString(R.string.boot_init_timed_out) else app.getString(R.string.boot_init_exit_code, result.code.toString()))
                    // Đầu ra gộp: chỉ lấy vài dòng cuối (thường là dòng lỗi) cho gọn.
                    val tail = result.output.lines().filter { it.isNotBlank() && ShellText.parseProgress(it) == null }.takeLast(ERROR_TAIL_LINES)
                    if (tail.isNotEmpty()) append("\n").append(tail.joinToString("\n"))
                }
                log(app.getString(R.string.boot_script_failed))
            }
        } catch (e: Exception) {
            scriptError = app.getString(R.string.boot_init_not_run, (e.message ?: e).toString())
            log(app.getString(R.string.boot_script_failed))
        }

        // 4. Nạp TOML
        _state.update { it.copy(stage = BootStage.Config, progress = null) }
        log(app.getString(R.string.boot_loading_ui))
        val config = try {
            withContext(Dispatchers.IO) { ConfigRepository.load(app) }
        } catch (e: ConfigParseException) {
            _state.update { it.copy(fatal = e.message ?: app.getString(R.string.boot_config_error)) }
            return
        } catch (e: Exception) {
            _state.update { it.copy(fatal = app.getString(R.string.boot_config_error_detail, (e.message ?: e).toString())) }
            return
        }

        // 5. Dựng kho biến rồi vào màn hình chính
        ExecutorManager.prelude = config.app.env
        val builtin = mapOf(
            "SDK" to Build.VERSION.SDK_INT.toString(),
            "ABI" to Util.abi(),
            "ARCH" to Util.arch(),
            "ROOT_MODE" to executor.rootMode,
        )
        val defaults = LinkedHashMap<String, String>()
        config.pages.forEach { collectDefaults(it.items + it.fab.entryItems(), defaults) }
        config.subPages.values.forEach { collectDefaults(it.items + it.fab.entryItems() + it.menu.entryItems(), defaults) }

        // Giá trị đã lưu: mỗi item có id một file trong files/state (tên file = id), chỉ được tạo khi giá trị đổi.
        // Có file hợp lệ thì lấy giá trị trong đó; chưa có file thì dùng mặc định (không ghi gì); file hỏng thì xóa. Item không id không lưu.
        val specs = LinkedHashMap<String, Item>()
        val duplicateIds = LinkedHashSet<String>()
        config.pages.forEach { collectPersisted(it.items + it.fab.entryItems(), specs, duplicateIds) }
        config.subPages.values.forEach { collectPersisted(it.items + it.fab.entryItems() + it.menu.entryItems(), specs, duplicateIds) }
        duplicateIds.forEach { log(app.getString(R.string.boot_duplicate_id, it)) }
        val files = StateFiles(File(app.filesDir, "state"))
        val values = LinkedHashMap(defaults)
        withContext(Dispatchers.IO) {
            val saved = files.existing()
            for ((id, item) in specs) {
                if (id !in saved) continue
                val restored = files.read(id)?.let { restoreValue(item, it) }
                if (restored != null) values[id] = restored else files.delete(id)
            }
        }
        // app_language không lưu file: giá trị luôn là ngôn ngữ app đang dùng.
        val appLanguage = mapOf(APP_LANGUAGE_ID to LanguagePrefs.load(app).key)
        val store = VariableStore(values + builtin + appLanguage, files, specs.keys)

        val bootLog = synchronized(allLogs) { allLogs.toList() }
        _state.update {
            it.copy(
                stage = BootStage.Done,
                progress = 1f,
                result = BootResult(config, store, scriptError, bootLog),
            )
        }
    }

    private fun collectDefaults(items: List<Item>, out: MutableMap<String, String>) {
        for (item in items) {
            val id = item.id
            when (item.type) {
                ItemType.Switch, ItemType.Checkbox -> if (id != null) out[id] = "0"
                ItemType.Input, ItemType.File, ItemType.Folder -> if (id != null) out[id] = item.default.orEmpty()
                ItemType.Radio, ItemType.Dropdown ->
                    if (id != null) out[id] = item.default ?: item.options.firstOrNull()?.value.orEmpty()
                ItemType.Select -> if (id != null) {
                    out[id] = if (item.multi) item.normalizeMulti(item.default.orEmpty()) else item.default ?: item.options.firstOrNull()?.value.orEmpty()
                }
                ItemType.AppList -> if (id != null) out[id] = item.normalizeApps(item.default.orEmpty())
                ItemType.Slider, ItemType.Progress ->
                    if (id != null) out[id] = formatNumber(item.default?.toFloatOrNull()?.takeIf { it.isFinite() } ?: item.min)
                ItemType.Group -> collectDefaults(item.children, out)
                else -> Unit
            }
        }
    }

    /** Các item có `id` và có giá trị để lưu (không gồm text / button / link). Trùng id giữa các trang thì item sau thắng, như [collectDefaults], và id được ghi vào [duplicates] để báo. */
    private fun collectPersisted(items: List<Item>, out: MutableMap<String, Item>, duplicates: MutableSet<String>) {
        for (item in items) {
            val id = item.id
            when (item.type) {
                ItemType.Switch, ItemType.Checkbox, ItemType.Input, ItemType.Radio, ItemType.Dropdown, ItemType.File, ItemType.Folder,
                ItemType.Select, ItemType.AppList, ItemType.Slider, ItemType.Progress -> if (id != null && id != APP_LANGUAGE_ID && StateFiles.isValidId(id)) {
                    if (out.put(id, item) != null) duplicates += id
                }
                ItemType.Group -> collectPersisted(item.children, out, duplicates)
                else -> Unit
            }
        }
    }

    /** Đọc giá trị đã lưu theo kiểu của [item]; không hợp lệ (vd option không còn trong TOML) thì null để dùng mặc định. */
    private fun restoreValue(item: Item, saved: String): String? = when (item.type) {
        ItemType.Switch, ItemType.Checkbox -> when (saved.trim().lowercase()) {
            "1", "true", "on" -> "1"
            "0", "false", "off" -> "0"
            else -> null
        }
        ItemType.Input, ItemType.File, ItemType.Folder -> saved
        ItemType.Radio, ItemType.Dropdown -> saved.takeIf { v -> item.options.any { it.value == v } }
        ItemType.Select ->
            if (item.multi) item.normalizeMulti(saved) else saved.takeIf { v -> item.options.any { it.value == v } }
        ItemType.AppList -> item.normalizeApps(saved)
        ItemType.Slider, ItemType.Progress ->
            saved.trim().toFloatOrNull()?.takeIf { it.isFinite() }?.let { formatNumber(it.coerceIn(item.min, item.max)) }
        else -> null
    }

    private companion object {
        /** Số dòng cuối của đầu ra script đưa vào thông báo lỗi khởi động. */
        const val ERROR_TAIL_LINES = 8
        const val SCRIPT_TIMEOUT_SEC = 60
    }
}
