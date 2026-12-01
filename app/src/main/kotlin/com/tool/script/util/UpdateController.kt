package com.tool.script.util

import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.tool.script.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Giữ trạng thái cập nhật cho trang Cài đặt: kiểm tra, tải và cài. Trạng thái nằm ở đây (không nằm trong nút) để cả nút cập nhật
 * trên thẻ giới thiệu lẫn phần thân trang (ẩn nhóm cài đặt, hiện nhật ký khi có bản mới) cùng đọc được.
 * Được tạo ở MainScreen và truyền vào SettingsDialog, để lúc vào app tự kiểm tra và tự mở Cài đặt khi có bản mới dùng chung một trạng thái.
 */
@Stable
class UpdateController(
    private val context: Context,
    private val scope: CoroutineScope,
    val version: AppVersion,
) {
    var state by mutableStateOf<UpdateState>(UpdateState.Idle)
        private set

    private val busy: Boolean get() = state is UpdateState.Checking || state is UpdateState.Downloading

    /** Mốc (elapsedRealtime) lần kiểm tra gần nhất vừa xong; 0 nếu chưa kiểm tra lần nào. */
    private var checkedAt = 0L

    /**
     * Kiểm tra lại mỗi lần mở Cài đặt. Không kiểm tra khi đang tải / đã tải xong (giữ nút Cài đặt cho APK đã có),
     * và bỏ qua nếu lần kiểm tra vừa xong chưa tới [RECHECK_GAP_MS] (ví dụ app vừa tự kiểm tra lúc vào rồi mới tự mở Cài đặt).
     */
    fun checkOnOpen() {
        if (state is UpdateState.Downloading || state is UpdateState.Downloaded) return
        if (checkedAt != 0L && SystemClock.elapsedRealtime() - checkedAt < RECHECK_GAP_MS) return
        check()
    }

    fun check() {
        if (busy) return
        state = UpdateState.Checking
        scope.launch {
            state = UpdateChecker.check(version)
            checkedAt = SystemClock.elapsedRealtime()
        }
    }

    /** Tải APK rồi mở trình cài đặt. Release không có APK thì mở trang release. */
    fun download() {
        val available = state.pending ?: return
        if (busy) return
        val apk = available.apkUrl
        if (apk == null) {
            openUrl(context, available.url)
            return
        }
        state = UpdateState.Downloading(available, 0f)
        scope.launch {
            val file = UpdateInstaller.download(context, apk) { state = UpdateState.Downloading(available, it) }
            if (file == null) {
                state = UpdateState.DownloadFailed(available)
            } else {
                state = UpdateState.Downloaded(available, file)
                install()
            }
        }
    }

    /** Mở trình cài đặt cho APK đã tải. Tệp bị xóa mất (xóa cache) thì quay về trạng thái có bản mới để tải lại. */
    fun install() {
        val done = state as? UpdateState.Downloaded ?: return
        if (!done.file.exists()) {
            state = done.update
            return
        }
        when (UpdateInstaller.install(context, done.file)) {
            InstallResult.NeedPermission -> Toast.makeText(context, R.string.update_install_permission, Toast.LENGTH_LONG).show()
            InstallResult.Failed -> Toast.makeText(context, R.string.update_install_failed, Toast.LENGTH_SHORT).show()
            InstallResult.Started -> Unit
        }
    }
}

/** Khoảng tối thiểu giữa hai lần kiểm tra liền nhau khi mở Cài đặt. */
private const val RECHECK_GAP_MS = 3000L

/**
 * Nhớ bản mới nhất đã tự mở Cài đặt lúc vào app (versionCode), để mỗi bản mới chỉ tự mở một lần;
 * lần vào sau vẫn là bản đó thì không tự mở nữa (người dùng vẫn mở tay được).
 */
object UpdatePrefs {
    private const val FILE = "update_prefs"
    private const val KEY_AUTO_OPENED = "auto_opened_code"

    fun autoOpened(context: Context, code: Long): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getLong(KEY_AUTO_OPENED, 0L) >= code

    fun markAutoOpened(context: Context, code: Long) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putLong(KEY_AUTO_OPENED, code).apply()
    }
}

@Composable
fun rememberUpdateController(): UpdateController {
    val appContext = LocalContext.current.applicationContext
    val scope = rememberCoroutineScope()
    return remember { UpdateController(appContext, scope, AppVersion.of(appContext)) }
}
