package com.tool.script

import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.tool.script.crash.PreviousExit

/**
 * Phần chung của [MainActivity] (app chính) và [SubAppActivity] (app phụ): xử lý xoay màn hình, vòng đời vào / ra nền.
 * Giao diện dựng bằng [com.tool.script.ui.main.AppHost].
 */
abstract class BaseAppActivity : ComponentActivity() {
    /** Tăng mỗi lần app quay lại từ nền để các lớp backdrop được dựng lại (xem LocalBackdropEpoch). */
    protected var backdropEpoch by mutableIntStateOf(0)

    /**
     * Tăng mỗi lần app quay lại từ nền: màn hình đọc lại chủ đề / ngôn ngữ đã lưu (SharedPreferences dùng chung), để đổi chúng ở app chính
     * hoặc app phụ thì màn hình kia cập nhật theo khi quay lại.
     */
    protected var prefsEpoch by mutableIntStateOf(0)

    /** Khóa bố cục của cấu hình hiện tại: đổi khi xoay màn hình, đổi kích thước cửa sổ (đa cửa sổ, gập mở) hoặc đổi mật độ điểm ảnh. */
    private fun layoutKey(c: Configuration): String = "${c.orientation}-${c.screenWidthDp}x${c.screenHeightDp}-${c.densityDpi}"

    private var lastLayoutKey = ""

    /**
     * Activity không dựng lại khi xoay màn hình (xem configChanges trong AndroidManifest, để lệnh shell đang chạy không bị hủy), nên mọi thứ
     * Compose nhớ lại vẫn còn nguyên: các lớp backdrop vẫn giữ nội dung ghi ở kích thước cũ (chế độ dọc), làm thanh tab, thanh mờ... lệch khi
     * sang chế độ ngang. Đổi khóa bố cục thì tăng backdropEpoch để dựng lại toàn bộ lớp backdrop theo kích thước mới (xem LocalBackdropEpoch).
     */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        val key = layoutKey(newConfig)
        if (key != lastLayoutKey) {
            lastLayoutKey = key
            backdropEpoch++
        }
    }

    /** Gọi trong onCreate (sau super.onCreate) của lớp con. */
    protected fun initBase() {
        lastLayoutKey = layoutKey(resources.configuration)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            private var stopped = false

            override fun onStop(owner: LifecycleOwner) {
                stopped = true
                // Chỉ khi không còn Activity nào của app hiện (mở app phụ thì Activity chính dừng sau khi app phụ đã hiện).
                startedCount--
                if (startedCount <= 0) {
                    startedCount = 0
                    PreviousExit.markForeground(this@BaseAppActivity, false)
                }
            }

            override fun onStart(owner: LifecycleOwner) {
                startedCount++
                PreviousExit.markForeground(this@BaseAppActivity, true)
                if (stopped) {
                    stopped = false
                    backdropEpoch++
                    prefsEpoch++
                }
            }
        })
    }

    private companion object {
        /** Số Activity của app đang ở trạng thái started (luồng chính). */
        var startedCount = 0
    }
}
