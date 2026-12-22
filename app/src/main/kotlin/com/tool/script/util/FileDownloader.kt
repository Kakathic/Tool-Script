package com.tool.script.util

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

/** Tải tệp cho type `download`: lưu vào cache/downloads với tên ngẫu nhiên, nơi gọi xóa sau khi dùng xong. */
object FileDownloader {
    private val EXTENSION = Regex("[A-Za-z0-9]{1,8}")

    private fun dir(context: Context): File = File(context.cacheDir, "downloads")

    /** Xóa mọi tệp còn sót. Chỉ gọi lúc tiến trình app khởi động. */
    fun clean(context: Context) {
        runCatching { dir(context).listFiles()?.forEach { it.delete() } }
    }

    /**
     * Tải [url] (https) về, báo tiến độ 0..1 qua [onProgress] (gọi từ luồng nền; máy chủ không báo dung lượng thì không gọi).
     * Trả null nếu lỗi; lỗi hoặc bị hủy thì tệp dở bị xóa.
     */
    suspend fun download(context: Context, url: String, onProgress: (Float) -> Unit): File? = withContext(Dispatchers.IO) {
        var target: File? = null
        var done = false
        try {
            val address = URL(url)
            // Giữ phần đuôi (.apk, .zip...) để script / trình cài đặt nhận ra loại tệp.
            val ext = address.path.substringAfterLast('/').substringAfterLast('.', "").takeIf { EXTENSION.matches(it) }
            val name = UUID.randomUUID().toString() + (ext?.let { ".$it" } ?: "")
            val file = File(dir(context).apply { mkdirs() }, name)
            target = file
            val conn = address.openConnection() as HttpURLConnection
            try {
                conn.connectTimeout = 15000
                conn.readTimeout = 15000
                if (conn.responseCode != 200) return@withContext null
                val total = conn.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                var received = 0L
                conn.inputStream.use { input ->
                    file.outputStream().use { out ->
                        val buf = ByteArray(64 * 1024)
                        var last = -1
                        while (true) {
                            ensureActive()
                            val n = input.read(buf)
                            if (n < 0) break
                            out.write(buf, 0, n)
                            received += n
                            if (total > 0) {
                                val pct = (received * 100 / total).toInt().coerceAtMost(100)
                                if (pct != last) {
                                    last = pct
                                    onProgress(pct / 100f)
                                }
                            }
                        }
                    }
                }
                done = total < 0 || received == total
            } finally {
                conn.disconnect()
            }
            file.takeIf { done }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } finally {
            if (!done) target?.delete()
        }
    }
}
