package com.tool.script.ui.chat

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.tool.script.ChatActivity
import com.tool.script.R
import com.tool.script.config.Item
import com.tool.script.ui.render.RenderEnv
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Menu của thẻ chat: kho biến (chế độ chỉ đổi biến) và các item trong trang `page` của thẻ. */
class ChatMenu(val env: RenderEnv, val items: List<Item>) {
    /** Mọi id (kể cả trong group) của các item menu; script chat nhận giá trị của chúng qua biến môi trường. */
    val ids: List<String> = buildList { collect(items) }

    private fun MutableList<String>.collect(list: List<Item>) {
        for (item in list) {
            item.id?.let { add(it) }
            collect(item.children)
        }
    }
}

/** Giữ các nhóm phiên chat trong bộ nhớ app: đóng trang chat rồi mở lại, script đang chạy vẫn tiếp tục và lịch sử vẫn còn. */
object ChatManager {
    /** Phạm vi chạy script của mọi phiên; không gắn với Activity nên thoát trang không dừng script. */
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val groups = LinkedHashMap<String, ChatGroup>()

    private val menus = HashMap<String, ChatMenu>()

    /** Menu (dialog item) của thẻ chat; chỉ có khi mở từ thẻ trong trang chính (mở lại từ thông báo sau khi app bị tắt thì không có). */
    @Synchronized
    fun setMenu(key: String, menu: ChatMenu?) {
        if (menu == null) menus.remove(key) else menus[key] = menu
    }

    @Synchronized
    fun menu(key: String): ChatMenu? = menus[key]

    @Volatile
    var lastKey: String? = null
        private set

    @Synchronized
    fun get(context: Context, def: ChatDef): ChatGroup {
        lastKey = def.key
        val group = groups[def.key]
        if (group != null) {
            group.def = def
            return group
        }
        return ChatGroup(context.applicationContext, def).also { groups[def.key] = it }
    }

    @Synchronized
    fun lastGroup(): ChatGroup? = lastKey?.let { groups[it] }

    @Synchronized
    fun running(): Int = groups.values.sumOf { g -> g.sessions.count { it.busy } }

    @Synchronized
    fun stopAll() {
        groups.values.forEach { it.stopAll() }
    }

    /** Báo phiên đã trả lời xong khi người dùng không đang xem phiên đó (cần quyền thông báo, không có thì bỏ qua). */
    fun notifyDone(context: Context, group: ChatGroup, session: ChatSession) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(NotificationChannel(DONE_CHANNEL, context.getString(R.string.chat_title), NotificationManager.IMPORTANCE_DEFAULT))
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val open = PendingIntent.getActivity(
            context,
            session.chatId.hashCode(),
            ChatActivity.intent(context, group.def).putExtra(ChatActivity.EXTRA_SESSION, session.chatId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            flags,
        )
        val text = session.messages.lastOrNull { !it.user }?.answer?.plainText()?.trim().orEmpty().take(120)
        val notification = NotificationCompat.Builder(context, DONE_CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.chat_done_title, session.name))
            .setContentText(text)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(DONE_ID_BASE + (session.chatId.hashCode() and 0xFFFF), notification) }
    }

    private const val DONE_CHANNEL = "chat_done"
    private const val DONE_ID_BASE = 7400
}
