package com.tool.script

import android.app.ActivityManager
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.tool.script.subapp.SubApp
import com.tool.script.ui.main.AppHost

/**
 * App phụ (item `type = "subapp"`): cùng giao diện với app chính nhưng nạp `main.toml` riêng, có env, giá trị lưu và `$STATE_DIR` riêng.
 * Không xuất ra ngoài (xem AndroidManifest): chỉ mở được từ thẻ trong app hoặc lối tắt do chính app tạo ([com.tool.script.subapp.AppShortcut]).
 * Mở từ thẻ: chạy trên tác vụ của app chính, Back hai lần ở trang chính quay về trang thẻ. Mở từ lối tắt: tác vụ riêng, Back hai lần thoát hẳn.
 */
class SubAppActivity : BaseAppActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        val session = SubApp.sessionFrom(intent)
        if (session == null) {
            finish()
            return
        }
        initBase()
        // Recents hiện tên app phụ thay vì tên app.
        runCatching { setTaskDescription(ActivityManager.TaskDescription(session.title)) }
        setContent {
            AppHost(
                activity = this,
                session = session,
                backdropEpoch = backdropEpoch,
                resumeEpoch = resumeEpoch,
                prefsEpoch = prefsEpoch,
                openLogId = null,
                onLogOpened = {},
                onRootBack = { SubApp.close(this, session) },
                rootBackHint = if (session.fromShortcut) R.string.exit_press_again else R.string.subapp_press_again_back,
            )
        }
    }
}
