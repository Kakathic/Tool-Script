package com.tool.script

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.tool.script.subapp.AppSession
import com.tool.script.ui.feedback.LogCenter
import com.tool.script.ui.main.AppHost
import kotlin.concurrent.thread

class MainActivity : BaseAppActivity() {
    /** Mã log đã ẩn cần mở lại (do chạm vào thông báo); MainScreen mở xong thì xóa. */
    private var openLogId by mutableStateOf<Int?>(null)

    private fun readLogId(intent: Intent?): Int? =
        intent?.getIntExtra(LogCenter.EXTRA_LOG_ID, -1)?.takeIf { it >= 0 }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readLogId(intent)?.let { openLogId = it }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        initBase()
        // Chỉ lần mở mới: Activity dựng lại (xoay màn hình) thì Intent cũ còn nguyên, không mở lại log lần nữa.
        if (savedInstanceState == null) openLogId = readLogId(intent)
        // Sự cố lần chạy trước mà bộ bắt lỗi Java không thấy (crash native, ANR, bị kill): báo ở trang lỗi. Chạy nền vì có thể đọc log bằng root.
        if (savedInstanceState == null) thread(name = "previous-exit") { com.tool.script.crash.PreviousExit.check(this) }
        setContent {
            AppHost(
                activity = this,
                session = AppSession.MAIN,
                backdropEpoch = backdropEpoch,
                resumeEpoch = resumeEpoch,
                prefsEpoch = prefsEpoch,
                openLogId = openLogId,
                onLogOpened = { openLogId = null },
                // Back hai lần ở trang chính thì đóng Activity.
                onRootBack = { finish() },
                rootBackHint = R.string.exit_press_again,
            )
        }
    }
}
