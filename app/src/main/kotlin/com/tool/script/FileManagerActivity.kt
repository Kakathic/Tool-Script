package com.tool.script

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import com.tool.script.ui.files.FileManagerHost

/**
 * Quản lý file: mở từ menu 3 gạch của màn hình chính. Màn hình riêng (Activity riêng, không qua luồng khởi động), dùng cùng chủ đề / ngôn ngữ đã lưu;
 * app đã có quyền bộ nhớ từ lúc khởi động. Back lùi lên thư mục cha tới thư mục mở đầu (hoặc "/") rồi đóng.
 */
class FileManagerActivity : BaseAppActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initBase()
        setContent {
            FileManagerHost(
                activity = this,
                backdropEpoch = backdropEpoch,
                prefsEpoch = prefsEpoch,
                onClose = { finish() },
            )
        }
    }

    companion object {
        /** Mở Quản lý file. Context bọc ngôn ngữ (Android 12 trở xuống) không phải Activity: lần ngược ra Activity thật để cùng tác vụ với app chính. */
        fun open(context: Context) {
            val intent = Intent(context, FileManagerActivity::class.java)
            val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
            if (activity != null) activity.startActivity(intent) else context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
