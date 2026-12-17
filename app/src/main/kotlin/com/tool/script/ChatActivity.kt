package com.tool.script

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.tool.script.config.Item
import com.tool.script.ui.chat.ChatDef
import com.tool.script.ui.chat.ChatHost
import com.tool.script.ui.chat.ChatManager
import com.tool.script.ui.chat.ChatMenu

/**
 * Trang chat của thẻ `type = "chat"`: mỗi thẻ một nhóm phiên, mỗi phiên chạy script riêng với CHAT_ID riêng.
 * Màn hình riêng giống [TerminalActivity]; phiên nằm ở bộ nhớ app nên đóng trang script vẫn chạy tiếp.
 */
class ChatActivity : BaseAppActivity() {
    private val notifyPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initBase()
        val def = intent.getStringExtra(EXTRA_DEF)?.let { ChatDef.fromJson(it) }
        if (def == null) {
            finish()
            return
        }
        val group = ChatManager.get(applicationContext, def)
        intent.getStringExtra(EXTRA_SESSION)?.let { id -> group.sessions.firstOrNull { it.chatId == id }?.let { group.select(it) } }
        askNotifyOnce()
        setContent {
            ChatHost(
                activity = this,
                backdropEpoch = backdropEpoch,
                prefsEpoch = prefsEpoch,
                group = group,
                onClose = { finish() },
            )
        }
    }

    /** Xin quyền thông báo một lần để báo khi phiên chạy nền xong; bị từ chối thì không hỏi lại. */
    private fun askNotifyOnce() {
        if (Build.VERSION.SDK_INT < 33) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) return
        val prefs = getSharedPreferences("chat", Context.MODE_PRIVATE)
        if (prefs.getBoolean("asked_notify", false)) return
        prefs.edit().putBoolean("asked_notify", true).apply()
        runCatching { notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }
    }

    companion object {
        private const val EXTRA_DEF = "def"
        const val EXTRA_SESSION = "session"

        fun intent(context: Context, def: ChatDef): Intent = Intent(context, ChatActivity::class.java).putExtra(EXTRA_DEF, def.toJson())

        fun open(context: Context, item: Item, menu: ChatMenu? = null) {
            ChatManager.setMenu(ChatDef.from(item).key, menu)
            val launch = intent(context, ChatDef.from(item))
            val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
            if (activity != null) activity.startActivity(launch) else context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
