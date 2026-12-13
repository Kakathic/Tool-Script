package com.tool.script

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import android.os.Environment
import androidx.activity.compose.setContent
import com.tool.script.ui.terminal.TerminalHost
import com.tool.script.ui.terminal.TerminalService
import com.tool.script.ui.terminal.TerminalSessions

/**
 * Terminal kiểu Termux: shell thật trong PTY (root nếu có su, không thì sh thường), nhiều phiên. Mở từ menu 3 gạch (nhóm phiên "menu") hoặc từ thẻ `type = "terminal"` (mỗi thẻ một nhóm phiên theo id).
 * Màn hình riêng (Activity riêng, không qua luồng khởi động), dùng cùng chủ đề / ngôn ngữ đã lưu; các phiên nằm ở bộ nhớ app nên đóng rồi mở lại vẫn còn.
 */
class TerminalActivity : BaseAppActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initBase()
        val key = intent.getStringExtra(EXTRA_KEY) ?: KEY_MENU
        val cwd = intent.getStringExtra(EXTRA_CWD)?.takeIf { it.startsWith("/") } ?: Environment.getExternalStorageDirectory().absolutePath
        val group = TerminalSessions.get(applicationContext, key, cwd, intent.getStringExtra(EXTRA_INIT))
        val title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.terminal_title)
        // Giữ nền: thông báo foreground cho tới khi hết phiên (chạm thông báo mở lại Terminal này).
        TerminalService.start(applicationContext, key, intent.getStringExtra(EXTRA_TITLE))
        setContent {
            TerminalHost(
                activity = this,
                backdropEpoch = backdropEpoch,
                prefsEpoch = prefsEpoch,
                group = group,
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

        /** Intent mở Terminal (dùng chung cho [open] và thông báo giữ nền). */
        fun intent(context: Context, key: String = KEY_MENU, title: String? = null, cwd: String? = null, init: String? = null): Intent =
            Intent(context, TerminalActivity::class.java)
                .putExtra(EXTRA_KEY, key)
                .putExtra(EXTRA_TITLE, title)
                .putExtra(EXTRA_CWD, cwd)
                .putExtra(EXTRA_INIT, init)

        /** Mở Terminal. [key] chọn nhóm phiên; [cwd] là thư mục mở đầu và [init] là lệnh chạy sẵn, cả hai chỉ dùng khi nhóm chưa có. Context bọc ngôn ngữ không phải Activity: lần ngược ra Activity thật. */
        fun open(context: Context, key: String = KEY_MENU, title: String? = null, cwd: String? = null, init: String? = null) {
            val launch = intent(context, key, title, cwd, init)
            val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
            if (activity != null) activity.startActivity(launch) else context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
