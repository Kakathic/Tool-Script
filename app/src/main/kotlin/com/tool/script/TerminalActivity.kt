package com.tool.script

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import android.os.Environment
import androidx.activity.compose.setContent
import com.tool.script.ui.terminal.TerminalHost
import com.tool.script.ui.terminal.TerminalSessions

/**
 * Terminal: gõ từng lệnh, chạy bằng trình thực thi của app (su, ROM, adb, thường). Mở từ menu 3 gạch (phiên "menu") hoặc từ thẻ `type = "terminal"` (mỗi thẻ một phiên theo id).
 * Màn hình riêng (Activity riêng, không qua luồng khởi động), dùng cùng chủ đề / ngôn ngữ đã lưu; phiên nằm ở bộ nhớ app nên đóng rồi mở lại vẫn còn.
 */
class TerminalActivity : BaseAppActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initBase()
        val key = intent.getStringExtra(EXTRA_KEY) ?: KEY_MENU
        val cwd = intent.getStringExtra(EXTRA_CWD)?.takeIf { it.startsWith("/") } ?: Environment.getExternalStorageDirectory().absolutePath
        val session = TerminalSessions.get(key, cwd, intent.getStringExtra(EXTRA_INIT))
        val title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.terminal_title)
        setContent {
            TerminalHost(
                activity = this,
                backdropEpoch = backdropEpoch,
                prefsEpoch = prefsEpoch,
                session = session,
                title = title,
                onClose = { finish() },
            )
        }
    }

    companion object {
        private const val EXTRA_KEY = "key"
        private const val EXTRA_TITLE = "title"
        private const val EXTRA_CWD = "cwd"
        private const val EXTRA_INIT = "init"
        const val KEY_MENU = "menu"

        /** Mở Terminal. [key] chọn phiên; [cwd] là thư mục mở đầu và [init] là lệnh chạy sẵn, cả hai chỉ dùng khi phiên chưa có. Context bọc ngôn ngữ không phải Activity: lần ngược ra Activity thật. */
        fun open(context: Context, key: String = KEY_MENU, title: String? = null, cwd: String? = null, init: String? = null) {
            val intent = Intent(context, TerminalActivity::class.java)
                .putExtra(EXTRA_KEY, key)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_CWD, cwd)
                .putExtra(EXTRA_INIT, init)
            val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
            if (activity != null) activity.startActivity(intent) else context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
