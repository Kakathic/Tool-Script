package com.tool.script.ui.feedback

import android.content.Context
import com.tool.script.executor.ExecResult
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lưu lịch sử "Nhật ký chạy script" để còn sau khi khởi động lại ứng dụng.
 * Mỗi log đã chốt là một tệp JSON trong `files/log_history/` (tên = [LogEntry.storeKey]): tên, lệnh, mô tả, kết quả (mã thoát, các mã lỗi, hết giờ, đã hủy)
 * và phần chữ thuần của log (tối đa [MAX_OUTPUT_CHARS] ký tự cuối, mất màu ANSI). Đặt ở `files` chứ không ở `cache` vì [LogFiles] xóa cache log mỗi lần mở app.
 * Log đang chạy không lưu; chỉ lưu khi log chốt (xem [LogEntry.onSettled]).
 */
object LogHistoryStore {
    /** Mỗi log lưu tối đa chừng này ký tự cuối, để thư mục không phình và nạp lúc mở app vẫn nhanh. */
    private const val MAX_OUTPUT_CHARS = 100_000

    private const val DIR = "log_history"
    private const val EXT = ".json"

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private fun dir(context: Context): File = File(context.filesDir, DIR)

    /** Lưu log đã chốt; dựng JSON ngay (đọc trạng thái trên luồng gọi), ghi tệp ở luồng nền. */
    fun save(context: Context, entry: LogEntry) {
        val result = entry.result ?: return
        val json = runCatching {
            JSONObject()
                .put("title", entry.title)
                .put("command", entry.command)
                .put("desc", entry.desc ?: JSONObject.NULL)
                .put("time", entry.time)
                .put("code", result.code)
                .put("timedOut", result.timedOut)
                .put("cancelled", entry.cancelled)
                .put("codes", JSONArray(result.codes))
                .put("output", entry.output.takeLast(MAX_OUTPUT_CHARS))
                .toString()
        }.getOrNull() ?: return
        val dir = dir(context)
        val key = entry.storeKey
        ioScope.launch {
            runCatching {
                dir.mkdirs()
                // Ghi tệp tạm rồi đổi tên để tắt app giữa chừng không để lại tệp dở.
                val tmp = File(dir, "$key.tmp")
                tmp.writeText(json, Charsets.UTF_8)
                if (!tmp.renameTo(File(dir, key + EXT))) tmp.delete()
            }
        }
    }

    /** Xóa tệp đã lưu của [entry] (khi người dùng xóa log hoặc log bị đẩy khỏi danh sách vì quá số lượng). */
    fun delete(context: Context, entry: LogEntry) {
        val file = File(dir(context), entry.storeKey + EXT)
        ioScope.launch { runCatching { file.delete() } }
    }

    /** Nạp các log đã lưu, cũ → mới. Gọi ở luồng nền. Tệp hỏng thì bỏ qua và xóa. */
    fun load(context: Context): List<LogEntry> {
        val files = dir(context).listFiles { f -> f.isFile && f.name.endsWith(EXT) } ?: return emptyList()
        val wrap = LogPrefs.loadWrap(context)
        val mono = LogPrefs.loadMono(context)
        return files.mapNotNull { file ->
            runCatching {
                val o = JSONObject(file.readText(Charsets.UTF_8))
                val codes = o.optJSONArray("codes")?.let { a -> List(a.length()) { a.getInt(it) } }.orEmpty()
                LogEntry(
                    title = o.getString("title"),
                    command = o.optString("command"),
                    initialResult = ExecResult(
                        code = o.getInt("code"),
                        output = o.optString("output"),
                        timedOut = o.optBoolean("timedOut"),
                        codes = codes,
                    ),
                    desc = if (o.isNull("desc")) null else o.optString("desc"),
                    initialWrap = wrap,
                    initialMono = mono,
                    initialCancelled = o.optBoolean("cancelled"),
                    time = o.optLong("time", file.lastModified()),
                    storeKey = file.name.removeSuffix(EXT),
                )
            }.onFailure { file.delete() }.getOrNull()
        }.sortedBy { it.time }
    }
}
