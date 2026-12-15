package com.tool.script

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.os.Bundle
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import com.tool.script.ui.html.HtmlContext
import com.tool.script.ui.html.HtmlContexts
import com.tool.script.ui.html.HtmlHost
import com.tool.script.ui.html.HtmlWebHolder

/**
 * Trang HTML toàn màn hình (type `webpage`): WebView có cầu nối `ToolScript` chạy shell, dùng chung bộ chạy lệnh và kho biến với trang đã mở nó.
 * Nút Back: JS `ToolScript.onBack(fn)` xử lý trước (fn trả true là đã xử lý), rồi lùi lịch sử trang, hết lịch sử thì đóng.
 */
class HtmlActivity : BaseAppActivity() {
    private var holder: HtmlWebHolder? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initBase()
        // Ngữ cảnh nằm trong bộ nhớ app: tiến trình bị hệ thống giết rồi khôi phục thì không còn, đóng trang.
        val ctx: HtmlContext? = HtmlContexts.get(intent.getStringExtra(EXTRA_KEY))
        if (ctx == null) {
            finish()
            return
        }
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    val h = holder
                    if (h == null) finish() else h.handleBack { closePage() }
                }
            },
        )
        setContent {
            HtmlHost(
                activity = this,
                backdropEpoch = backdropEpoch,
                prefsEpoch = prefsEpoch,
                ctx = ctx,
                onHolder = { holder = it },
                onClose = { closePage() },
            )
        }
    }

    /** Bỏ focus của WebView trước khi đóng, để không còn view đang giữ focus lúc Compose gỡ cây giao diện. */
    private fun closePage() {
        holder?.webView?.clearFocus()
        finish()
    }

    companion object {
        private const val EXTRA_KEY = "key"

        /** Mở trang [ctx]. Context bọc ngôn ngữ không phải Activity: lần ngược ra Activity thật. */
        fun open(context: Context, ctx: HtmlContext) {
            val launch = Intent(context, HtmlActivity::class.java).putExtra(EXTRA_KEY, HtmlContexts.put(ctx))
            val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
            if (activity != null) activity.startActivity(launch) else context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
