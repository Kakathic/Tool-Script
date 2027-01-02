package com.tool.script

import com.tool.script.util.AppText
import com.tool.script.R
import android.app.Activity
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.view.WindowManager
import com.tool.script.crash.CrashActivity
import com.tool.script.ui.feedback.LogCenter
import com.tool.script.util.LanguagePrefs
import kotlin.system.exitProcess

class App : Application() {
    // Android 12 trở xuống: chuỗi dùng Context của ứng dụng (thông báo...) theo ngôn ngữ app đã chọn ngay từ lúc mở.
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(LanguagePrefs.localize(base))
    }

    override fun onCreate() {
        super.onCreate()
        drawIntoCutout()
        // Tiến trình ":crash" không gắn bộ bắt lỗi, tránh vòng lặp mở CrashActivity.
        if (currentProcessName()?.endsWith(":crash") == true) return

        // Mỗi lần khởi động xóa APK cập nhật cũ trong cache, không giữ lại.
        Thread { com.tool.script.util.UpdateInstaller.clean(this) }.start()
        // Tệp của type `download` còn sót (app bị tắt giữa chừng): xóa. Gọi trên luồng chính để không xóa nhầm lượt tải mới.
        com.tool.script.util.FileDownloader.clean(this)

        // Log đã ẩn cần Context của ứng dụng để gửi thông báo.
        AppText.attach(this)
        LogCenter.init(this)

        // Không ghi log ra file: gửi stack trace qua Intent sang CrashActivity rồi kill tiến trình.
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            // Đánh dấu để lần mở sau PreviousExit không báo trùng sự cố này.
            com.tool.script.crash.PreviousExit.markJavaCrash(this)
            try {
                CrashActivity.launch(
                    context = this,
                    title = getString(R.string.crash_app_failed),
                    text = CrashActivity.report(this, thread, throwable),
                    fatal = true,
                )
            } catch (_: Throwable) {
                previous?.uncaughtException(thread, throwable)
            }
            Process.killProcess(Process.myPid())
            exitProcess(10)
        }
    }

    /**
     * Cho mọi cửa sổ Activity vẽ vào vùng cutout, để xoay ngang không bị dải đen; phần nội dung tự chừa lề (ProvideCorrectWindowSize).
     * Đặt lúc Activity được tạo và gán lại `attributes`: đổi sau khi cửa sổ đã hiện mà không gán lại thì hệ thống không nhận.
     */
    private fun drawIntoCutout() {
        if (Build.VERSION.SDK_INT < 28) return
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                activity.window.attributes = activity.window.attributes.apply {
                    layoutInDisplayCutoutMode = if (Build.VERSION.SDK_INT >= 30) {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
                    } else {
                        WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
                    }
                }
            }

            override fun onActivityStarted(activity: Activity) {}
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivityStopped(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })
    }

    // Application.getProcessName() chỉ có từ API 28 (minSdk = 24): máy thấp hơn đọc tên tiến trình từ /proc/self/cmdline.
    private fun currentProcessName(): String? =
        if (Build.VERSION.SDK_INT >= 28) {
            Application.getProcessName()
        } else {
            runCatching {
                java.io.File("/proc/self/cmdline").readText().substringBefore('\u0000').trim()
            }.getOrNull()
        }
}
