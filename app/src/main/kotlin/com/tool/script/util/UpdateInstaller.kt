package com.tool.script.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Kết quả mở trình cài đặt. */
enum class InstallResult { Started, NeedPermission, Failed }

/**
 * Tải APK bản mới vào cache/updates rồi mở trình cài đặt của hệ thống. Cài đè được vì mọi bản dựng cùng chữ ký (xem README).
 * Cần quyền REQUEST_INSTALL_PACKAGES; Android 8+ còn bắt người dùng cho phép "cài ứng dụng không rõ nguồn" cho chính app này.
 */
object UpdateInstaller {
    private const val FileName = "ToolScript-update.apk"

    private fun dir(context: Context): File = File(context.cacheDir, "updates")

    /** Xóa mọi APK cập nhật cũ (và tệp tải dở). Gọi mỗi lần tiến trình app khởi động, không giữ lại bản đã tải. */
    fun clean(context: Context) {
        runCatching { dir(context).listFiles()?.forEach { it.delete() } }
    }

    /** Tải [url] về, báo tiến độ 0..1 qua [onProgress] (gọi từ luồng nền). Trả null nếu lỗi, hoặc APK tải về không phải của ứng dụng này. */
    suspend fun download(context: Context, url: String, onProgress: (Float) -> Unit): File? = withContext(Dispatchers.IO) {
        val dir = dir(context).apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val part = File(dir, "$FileName.part")
        val target = File(dir, FileName)
        val ok = runCatching {
            val conn = URL(url).openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15000
                conn.readTimeout = 15000
                if (conn.responseCode != 200) return@runCatching false
                val total = conn.contentLengthLong
                conn.inputStream.use { input ->
                    part.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var done = 0L
                        var last = -1
                        while (true) {
                            ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            done += n
                            if (total > 0) {
                                val pct = (done * 100 / total).toInt()
                                if (pct != last) {
                                    last = pct
                                    onProgress(pct / 100f)
                                }
                            }
                        }
                    }
                }
                (total <= 0 || part.length() == total) && part.renameTo(target)
            } finally {
                conn.disconnect()
            }
        }.getOrDefault(false)
        if (!ok || !isOurApk(context, target)) {
            part.delete()
            target.delete()
            return@withContext null
        }
        target
    }

    /** APK phải đọc được và cùng tên gói với ứng dụng đang chạy, tránh mở trình cài đặt cho tệp hỏng hoặc sai. */
    private fun isOurApk(context: Context, file: File): Boolean {
        if (!file.exists()) return false
        val info = context.packageManager.getPackageArchiveInfo(file.absolutePath, 0) ?: return false
        return info.packageName == context.packageName
    }

    /**
     * Cài [file] bằng root: `su -c pm install -r`, không qua trình cài đặt của hệ thống. Trả true khi `pm` báo Success.
     * Cài đè gói đang chạy thì hệ thống tắt app ngay sau đó, nên có thể không bao giờ trả về.
     */
    suspend fun installRoot(file: File): Boolean = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext false
        runCatching {
            val process = ProcessBuilder("su", "-c", "pm install -r \"${file.absolutePath}\"")
                .redirectErrorStream(true)
                .start()
            val output = process.inputStream.bufferedReader().use { it.readText() }
            process.waitFor() == 0 && output.contains("Success", ignoreCase = true)
        }.getOrDefault(false)
    }

    /** Mở trình cài đặt cho [file]; quyền "cài ứng dụng không rõ nguồn" do hệ thống tự hỏi khi cần. */
    fun install(context: Context, file: File): InstallResult {
        if (!file.exists()) return InstallResult.Failed
        return runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            InstallResult.Started
        }.getOrDefault(InstallResult.Failed)
    }
}
