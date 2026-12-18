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
import com.tool.script.executor.ExecutorManager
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

    /** Kiểm tra lúc mở Cài đặt: là kiểm tra tự động, dùng cache [UpdateCache] như [autoCheck]. */
    fun checkOnOpen() = autoCheck()

    /**
     * Kiểm tra tự động (lúc vào app, lúc mở Cài đặt): hai lần gọi cách nhau chưa tới [AUTO_CHECK_GAP_MS] thì không gọi mạng nữa,
     * dùng lại kết quả lần trước. Không đụng vào khi đang kiểm tra / tải / cài / đã tải xong (giữ nút Cài đặt cho APK đã có).
     */
    fun autoCheck() {
        if (busy || state is UpdateState.Downloaded || state is UpdateState.Installing) return
        val cached = UpdateCache.fresh()
        if (cached != null) {
            state = cached
            return
        }
        runCheck()
    }

    /** Kiểm tra thủ công (bấm nút): luôn kiểm tra ngay, bỏ qua cache. */
    fun check() {
        if (busy || state is UpdateState.Installing) return
        runCheck()
    }

    private fun runCheck() {
        state = UpdateState.Checking
        scope.launch {
            val result = UpdateChecker.check(version)
            // Lỗi mạng không lưu cache, để lần tự động sau thử lại luôn.
            if (result !is UpdateState.Failed) UpdateCache.put(result)
            state = result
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
        if (ExecutorManager.hasRoot) {
            // Chế độ root: cài thẳng bằng `pm install`. Nhãn "Đang cài…" chỉ hiện đúng lúc lệnh đang chạy; lỗi thì quay về trình cài đặt thường.
            state = UpdateState.Installing(done.update, done.file)
            scope.launch {
                val ok = UpdateInstaller.installRoot(done.file)
                state = done
                if (!ok) openSystemInstaller(done)
            }
            return
        }
        openSystemInstaller(done)
    }

    private fun openSystemInstaller(done: UpdateState.Downloaded) {
        when (UpdateInstaller.install(context, done.file)) {
            InstallResult.NeedPermission -> Toast.makeText(context, R.string.update_install_permission, Toast.LENGTH_LONG).show()
            InstallResult.Failed -> Toast.makeText(context, R.string.update_install_failed, Toast.LENGTH_SHORT).show()
            InstallResult.Started -> Unit
        }
    }
}

/** Khoảng tối thiểu giữa hai lần kiểm tra TỰ ĐỘNG liền nhau (bấm nút thủ công thì không bị giới hạn). */
private const val AUTO_CHECK_GAP_MS = 3 * 60 * 1000L

/** Cache kết quả kiểm tra cập nhật cho cả tiến trình (sống qua việc dựng lại Activity), chỉ lưu kết quả kiểm tra thành công. */
private object UpdateCache {
    private var at = 0L
    private var result: UpdateState? = null

    @Synchronized
    fun put(value: UpdateState) {
        result = value
        at = SystemClock.elapsedRealtime()
    }

    /** Kết quả lần kiểm tra gần nhất nếu chưa quá [AUTO_CHECK_GAP_MS], ngược lại null. */
    @Synchronized
    fun fresh(): UpdateState? =
        if (at != 0L && SystemClock.elapsedRealtime() - at < AUTO_CHECK_GAP_MS) result else null
}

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
