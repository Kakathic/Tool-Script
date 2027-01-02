package com.tool.script.ui.terminal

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
import com.tool.script.R
import com.tool.script.TerminalActivity
import androidx.core.app.NotificationManagerCompat

/**
 * Giữ nền cho Terminal: dịch vụ foreground chạy khi còn phiên Terminal, để rời app (hoặc tắt màn hình) hệ thống không giết tiến trình và các shell vẫn sống.
 * Thông báo đi kèm: chạm vào thì mở lại Terminal đang dùng gần nhất, có nút "Đóng tất cả" (đóng mọi phiên rồi tự tắt), và cho biết số phiên đang chạy.
 * Dịch vụ tự tắt khi không còn phiên nào (đóng bằng menu, shell thoát...); số phiên được cập nhật theo nhịp [POLL_MS].
 */
class TerminalService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var shownCount = -1
    private var shownKey: String? = null
    private var allowed = false

    private val tick = object : Runnable {
        override fun run() {
            if (TerminalSessions.total() == 0) {
                shutdown()
                return
            }
            val count = TerminalSessions.running()
            val key = currentKey()
            // Vừa được cấp quyền thông báo: bản gửi lúc chưa có quyền đã bị bỏ, phải gửi lại.
            val now = NotificationManagerCompat.from(this@TerminalService).areNotificationsEnabled()
            val granted = now && !allowed
            allowed = now
            if (count != shownCount || key != shownKey || granted) notifyNow(count, key)
            handler.postDelayed(this, POLL_MS)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_CLOSE_ALL) {
            // Nút "Đóng tất cả" trên thông báo: đóng mọi phiên của mọi nhóm; màn hình Terminal đang mở tự thoát vì hết phiên.
            TerminalSessions.closeAll()
            shutdown()
            return START_NOT_STICKY
        }
        // Gọi startForeground ngay (bắt buộc trong vài giây sau startForegroundService), rồi để nhịp cập nhật lo phần còn lại.
        val count = TerminalSessions.running()
        val key = currentKey()
        shownCount = count
        shownKey = key
        allowed = NotificationManagerCompat.from(this).areNotificationsEnabled()
        startForeground(NOTIFICATION_ID, build(count, key))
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

    private fun notifyNow(count: Int, key: String) {
        shownCount = count
        shownKey = key
        getSystemService(NotificationManager::class.java)?.notify(NOTIFICATION_ID, build(count, key))
    }

    /** Nhóm Terminal "hiện tại": nhóm mở gần nhất nếu còn, không thì nhóm còn lại đầu tiên. */
    private fun currentKey(): String {
        val keys = TerminalSessions.keys()
        return if (current in keys || keys.isEmpty()) current else keys.first()
    }

    private fun build(count: Int, key: String): Notification {
        val ctx = applicationContext
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26 && nm != null) {
            // Mức thấp: không kêu, không rung, không hiện nổi.
            nm.createNotificationChannel(NotificationChannel(CHANNEL_ID, ctx.getString(R.string.notice_channel_terminal), NotificationManager.IMPORTANCE_LOW))
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0)
        // Chạm: mở Terminal của nhóm hiện tại (UPDATE_CURRENT cập nhật nhóm mỗi lần dựng lại thông báo).
        val open = PendingIntent.getActivity(
            ctx,
            0,
            TerminalActivity.intent(ctx, key, titles[key]).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            flags,
        )
        val closeAll = PendingIntent.getService(ctx, 1, Intent(ctx, TerminalService::class.java).setAction(ACTION_CLOSE_ALL), flags)
        return NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(ctx.getString(R.string.terminal_title))
            .setContentText(ctx.resources.getQuantityString(R.plurals.terminal_notice_running, count, count))
            .setContentIntent(open)
            .addAction(0, ctx.getString(R.string.terminal_notice_close_all), closeAll)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(Notification.CATEGORY_SERVICE)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "terminal_keep_alive"
        private const val NOTIFICATION_ID = 7301
        private const val ACTION_CLOSE_ALL = "com.tool.script.action.TERMINAL_CLOSE_ALL"
        private const val POLL_MS = 1000L

        @Volatile
        private var current = TerminalActivity.KEY_MENU
        private val titles = HashMap<String, String>()

        /** Gọi mỗi lần mở màn hình Terminal: ghi nhớ nhóm này là "hiện tại" rồi bật (hoặc làm mới) thông báo giữ nền. */
        @Synchronized
        fun start(context: Context, key: String, title: String?) {
            current = key
            if (title != null) titles[key] = title
            runCatching { ContextCompat.startForegroundService(context, Intent(context, TerminalService::class.java)) }
        }
    }
}
