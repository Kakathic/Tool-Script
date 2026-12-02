package com.tool.script.subapp

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.tool.script.R
import com.tool.script.SubAppActivity
import com.tool.script.config.ConfigSource
import com.tool.script.executor.ShellContext
import com.tool.script.state.StateFiles
import com.tool.script.util.Util
import java.io.File

/**
 * Phiên chạy của một app: app chính ([MAIN], `id` = null) hoặc một app phụ mở từ item `type = "subapp"`.
 * Mỗi phiên có cấu hình TOML riêng ([config]), phần `[app] env` riêng ([shell]; env.sh và init.sh dùng chung với app chính) và thư mục lưu giá trị riêng ([stateDir]).
 *
 * @param fromShortcut app phụ mở từ lối tắt (không từ thẻ): nhấn Back 2 lần thì thoát hẳn thay vì quay về trang thẻ.
 */
class AppSession(
    val id: String?,
    val title: String?,
    val config: ConfigSource,
    val fromShortcut: Boolean = false,
) {
    val isSub: Boolean get() = id != null

    val shell: ShellContext get() = config.shell

    /** Nơi lưu giá trị item (`$STATE_DIR` trong script): app chính `files/state`, app phụ `files/subapps/<id>/state`. */
    fun stateDir(context: Context): File = if (id == null) File(context.filesDir, "state") else Util.subAppStateDir(context, id)

    companion object {
        val MAIN = AppSession(null, null, ConfigSource.MAIN)
    }
}

/**
 * App phụ: thẻ `type = "subapp"` mở [SubAppActivity] (cùng giao diện app chính, cấu hình TOML riêng).
 * Mở từ thẻ thì chạy trên cùng tác vụ với app chính (Back 2 lần quay về trang thẻ); mở từ lối tắt thì là một tác vụ riêng trong Recents
 * (Back 2 lần thoát hẳn). App phụ không mở được app phụ khác: parser bỏ item `subapp` trong cấu hình của app phụ (xem [com.tool.script.config.TomlParser]).
 */
object SubApp {
    const val EXTRA_ID = "tool_script.subapp_id"
    const val EXTRA_CONFIG = "tool_script.subapp_config"
    const val EXTRA_TITLE = "tool_script.subapp_title"
    const val EXTRA_SHORTCUT = "tool_script.subapp_from_shortcut"

    private const val URI_SCHEME = "toolscript"

    /**
     * Intent mở app phụ [id]. Có action + data riêng theo `id` (lối tắt cần action; data khiến hai lần mở cùng một app phụ từ lối tắt
     * dùng chung một tác vụ). [fromShortcut] thêm cờ tác vụ tài liệu để lối tắt có mục riêng trong Recents.
     */
    fun intent(context: Context, id: String, config: String, title: String, fromShortcut: Boolean): Intent =
        Intent(context, SubAppActivity::class.java)
            .setAction(Intent.ACTION_VIEW)
            .setData(Uri.parse("$URI_SCHEME://subapp/${Uri.encode(id)}"))
            .putExtra(EXTRA_ID, id)
            .putExtra(EXTRA_CONFIG, config)
            .putExtra(EXTRA_TITLE, title)
            .putExtra(EXTRA_SHORTCUT, fromShortcut)
            .apply { if (fromShortcut) addFlags(Intent.FLAG_ACTIVITY_NEW_DOCUMENT) }

    /** Đọc phiên từ Intent; null nếu thiếu hoặc sai mã / đường dẫn (Activity tự đóng). */
    fun sessionFrom(source: Intent?): AppSession? {
        val intent = source ?: return null
        val id = intent.getStringExtra(EXTRA_ID)?.takeIf { StateFiles.isValidId(it) } ?: return null
        val config = intent.getStringExtra(EXTRA_CONFIG)?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val title = intent.getStringExtra(EXTRA_TITLE)?.takeIf { it.isNotBlank() } ?: id
        val fromShortcut = intent.getBooleanExtra(EXTRA_SHORTCUT, false)
        return AppSession(id, title, ConfigSource(config, ShellContext()), fromShortcut)
    }

    /** Mở app phụ từ thẻ. */
    fun open(context: Context, id: String, config: String, title: String) {
        val launch = intent(context, id, config, title, fromShortcut = false)
        // Context bọc ngôn ngữ (Android 12 trở xuống) không phải Activity: lần ngược ra Activity thật để cùng tác vụ với app chính.
        val activity = context.findActivity()
        if (activity != null) {
            activity.startActivity(launch)
        } else {
            context.startActivity(launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }

    /** Khởi động lại app phụ (mục Nguồn): đóng bản hiện tại rồi mở lại từ đầu, nạp lại TOML. */
    fun restart(activity: Activity, session: AppSession) {
        val id = session.id ?: return
        val launch = intent(activity, id, session.config.configPath.orEmpty(), session.title ?: id, session.fromShortcut)
        if (session.fromShortcut) {
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            activity.finishAndRemoveTask()
        } else {
            activity.finish()
        }
        activity.startActivity(launch)
    }

    /** Đóng app phụ (không thoát tiến trình, app chính vẫn chạy). Mở từ lối tắt thì gỡ luôn tác vụ khỏi Recents. */
    fun close(activity: Activity, session: AppSession) {
        if (session.fromShortcut) activity.finishAndRemoveTask() else activity.finish()
    }

    fun Context.findActivity(): Activity? =
        generateSequence(this) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<Activity>().firstOrNull()
}

/** Tạo lối tắt ra màn hình chính cho app phụ. */
object AppShortcut {
    enum class Result { Requested, Unsupported, Failed }

    /**
     * Gửi yêu cầu ghim lối tắt tới launcher (người dùng xác nhận ở hộp thoại của hệ thống). Chỉ từ Android 8: máy thấp hơn tạo lối tắt qua
     * broadcast cũ, launcher phải mở thẳng Activity từ bên ngoài, mà [SubAppActivity] không xuất ra ngoài (tránh app khác tự mở app phụ).
     * Icon lối tắt là icon của app; mã lối tắt `subapp_<id>` nên tạo lại cùng app phụ thì cập nhật lối tắt cũ.
     */
    fun pin(context: Context, id: String, config: String, title: String): Result {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return Result.Unsupported
        if (!ShortcutManagerCompat.isRequestPinShortcutSupported(context)) return Result.Unsupported
        val label = title.ifBlank { id }
        val info = ShortcutInfoCompat.Builder(context, "subapp_$id")
            .setShortLabel(label)
            .setLongLabel(label)
            .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
            .setIntent(SubApp.intent(context, id, config, label, fromShortcut = true))
            .build()
        return if (ShortcutManagerCompat.requestPinShortcut(context, info, null)) Result.Requested else Result.Failed
    }
}
