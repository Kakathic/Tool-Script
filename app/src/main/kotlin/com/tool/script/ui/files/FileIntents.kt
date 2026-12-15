package com.tool.script.ui.files

import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File

/** Mở / sửa / chia sẻ một tệp bằng ứng dụng thứ ba qua FileProvider (cần `root-path` trong log_file_paths.xml để tệp ở bộ nhớ ngoài có URI). */
object FileIntents {
    private fun mimeOf(file: File): String =
        MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase()) ?: "*/*"

    private fun uriOf(context: Context, file: File) =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    /** Mở nhanh: ACTION_VIEW theo MIME của tệp, người dùng chọn ứng dụng trong chooser. Trả false nếu không có ứng dụng nào mở được. */
    fun open(context: Context, file: File, title: String): Boolean {
        val uri = uriOf(context, file)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeOf(file))
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return start(context, Intent.createChooser(view, title))
    }

    /** Cài APK: mở thẳng trình cài đặt của hệ thống (không qua chooser). */
    fun install(context: Context, file: File): Boolean {
        val uri = uriOf(context, file)
        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return start(context, view)
    }

    /** Chỉnh sửa: ACTION_EDIT (cấp cả quyền ghi) cho ứng dụng thứ ba. */
    fun edit(context: Context, file: File, title: String): Boolean {
        val uri = uriOf(context, file)
        val edit = Intent(Intent.ACTION_EDIT).apply {
            setDataAndType(uri, mimeOf(file))
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
        }
        return start(context, Intent.createChooser(edit, title))
    }

    /** Chia sẻ tệp qua chooser của hệ thống. */
    fun share(context: Context, file: File, title: String): Boolean {
        val uri = uriOf(context, file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = mimeOf(file)
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(file.name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return start(context, Intent.createChooser(send, title))
    }

    /** Chia sẻ đường dẫn của thư mục dưới dạng văn bản (Android không gửi thẳng được một thư mục). */
    fun sharePath(context: Context, dir: File, title: String): Boolean {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, dir.absolutePath)
        }
        return start(context, Intent.createChooser(send, title))
    }

    // Context không phải Activity thì bắt buộc cờ NEW_TASK. Lỗi (không có ứng dụng, URI không cấp được, tệp ngoài vùng FileProvider) trả false.
    private fun start(context: Context, intent: Intent): Boolean {
        val hasActivity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.any { it is Activity }
        if (!hasActivity) intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
