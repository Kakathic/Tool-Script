package com.tool.script.ui.chat

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.tool.script.ChatActivity
import com.tool.script.R
import androidx.core.app.NotificationManagerCompat

/**
 * Giữ nền cho Chat: dịch vụ foreground chạy khi còn phiên chat đang chạy script, để rời app hệ thống không giết tiến trình.
 * Chạm thông báo mở lại chat gần nhất, nút "Dừng tất cả" dừng mọi script. Tự tắt khi không còn phiên nào chạy.
 */
class ChatService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var shown = -1
    private var allowed = false

    private val tick = object : Runnable {
        override fun run() {
            val count = ChatManager.running()
            if (count == 0) {
                shutdown()
                return
            }
            // Vừa được cấp quyền thông báo: bản gửi lúc chưa có quyền đã bị bỏ, phải gửi lại.
            val now = NotificationManagerCompat.from(this@ChatService).areNotificationsEnabled()
            val granted = now && !allowed
            allowed = now
            if (count != shown || granted) {
                shown = count
                getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, build(count))
            }
            handler.postDelayed(this, POLL_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP_ALL) {
            ChatManager.stopAll()
        }
        val count = ChatManager.running().coerceAtLeast(1)
        shown = count
        allowed = NotificationManagerCompat.from(this).areNotificationsEnabled()
        startForeground(NOTIFICATION_ID, build(count))
        handler.removeCallbacks(tick)
        handler.postDelayed(tick, POLL_MS)
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tick)
        super.onDestroy()
    }

    private fun shutdown() {
        handler.removeCallbacks(tick)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun build(count: Int): Notification {
        val ctx = applicationContext
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, ctx.getString(R.string.notice_channel_chat), NotificationManager.IMPORTANCE_LOW))
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val group = ChatManager.lastGroup()
        val openIntent = if (group != null) ChatActivity.intent(ctx, group.def) else Intent(ctx, ChatActivity::class.java)
        val open = PendingIntent.getActivity(ctx, 0, openIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), flags)
        val stop = PendingIntent.getService(ctx, 1, Intent(ctx, ChatService::class.java).setAction(ACTION_STOP_ALL), flags)
        return NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(ctx.getString(R.string.chat_title))
            .setContentText(ctx.resources.getQuantityString(R.plurals.chat_notice_running, count, count))
            .setContentIntent(open)
            .addAction(0, ctx.getString(R.string.chat_notice_stop_all), stop)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "chat_keep_alive"
        private const val NOTIFICATION_ID = 7302
        private const val ACTION_STOP_ALL = "com.tool.script.action.CHAT_STOP_ALL"
        private const val POLL_MS = 1000L

        fun start(context: Context) {
            runCatching { ContextCompat.startForegroundService(context, Intent(context, ChatService::class.java)) }
        }
    }
}
