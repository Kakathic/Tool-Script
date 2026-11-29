package com.tool.script.crash

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import androidx.annotation.RequiresApi
import com.tool.script.R
import com.topjohnwu.superuser.Shell
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Bắt các sự cố mà bộ bắt lỗi Java / Kotlin ([com.tool.script.App]) không thấy được: crash native (SIGSEGV...), ANR, bị hệ thống kill, hết tài nguyên.
 * Tiến trình đã chết thì không tự báo được, nên lần mở app kế tiếp mới kiểm tra rồi mở Trung tâm lỗi ([CrashActivity]).
 *
 * - Android 11+ (API 30+): đọc ApplicationExitInfo của hệ thống (lý do, mô tả, bộ nhớ, dấu vết do hệ thống ghi). Có root thì đính kèm thêm tệp log đầy đủ trong /data/system/dropbox.
 * - Android 10 trở xuống: không có ApplicationExitInfo; chỉ đánh dấu "đang mở" (onStart) / "đã vào nền" (onStop), còn dấu hiệu thì lần sau báo app đã đóng bất thường khi đang mở.
 * Lỗi Java / Kotlin do [com.tool.script.App] bắt thì đã tự mở trang lỗi, được đánh dấu ở [markJavaCrash] để không báo trùng.
 */
object PreviousExit {
    private const val PREFS = "crash_state"
    private const val KEY_LAST_TS = "last_exit_ts"
    private const val KEY_JAVA_TS = "java_crash_ts"
    private const val KEY_FOREGROUND = "foreground"

    /** Hai mốc thời gian cách nhau không quá khoảng này thì coi là cùng một sự cố. */
    private const val NEAR_MS = 15_000L

    /** Đọc tối đa từng nguồn log (ký tự) để không làm tràn Intent / trang lỗi. */
    private const val MAX_SECTION = 30_000

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Gọi trong bộ bắt lỗi Java: app sắp tự kill sau khi mở trang lỗi, không tính là sự cố chưa báo. */
    fun markJavaCrash(context: Context) {
        runCatching {
            prefs(context).edit().putLong(KEY_JAVA_TS, System.currentTimeMillis()).putBoolean(KEY_FOREGROUND, false).commit()
        }
    }

    /** Android 10 trở xuống: đánh dấu app đang hiện (true ở onStart) hoặc đã vào nền (false ở onStop). */
    fun markForeground(context: Context, on: Boolean) {
        if (Build.VERSION.SDK_INT >= 30) return
        runCatching { prefs(context).edit().putBoolean(KEY_FOREGROUND, on).commit() }
    }

    /** Kiểm tra lần chạy trước; có sự cố thì mở trang lỗi (không nghiêm trọng, thoát về app). Gọi trên luồng nền, một lần mỗi lần mở app. */
    fun check(activity: Activity) {
        val report = runCatching {
            if (Build.VERSION.SDK_INT >= 30) fromExitInfo(activity) else fromMarker(activity)
        }.getOrNull() ?: return
        activity.runOnUiThread {
            if (!activity.isFinishing) {
                CrashActivity.launch(activity, activity.getString(R.string.exit_prev_title), report, fatal = false)
            }
        }
    }

    private fun fromMarker(context: Context): String? {
        val prefs = prefs(context)
        val wasOpen = prefs.getBoolean(KEY_FOREGROUND, false)
        prefs.edit().putBoolean(KEY_FOREGROUND, false).commit()
        if (!wasOpen) return null
        return buildString {
            appendLine(context.getString(R.string.exit_marker_msg))
            appendLine(deviceLine(context))
        }
    }

    @RequiresApi(30)
    private fun fromExitInfo(context: Context): String? {
        val prefs = prefs(context)
        val am = context.getSystemService(ActivityManager::class.java) ?: return null
        val mine = am.getHistoricalProcessExitReasons(context.packageName, 0, 10).filter { it.processName == context.packageName }
        val newest = mine.maxOfOrNull { it.timestamp } ?: return null
        val last = prefs.getLong(KEY_LAST_TS, -1L)
        prefs.edit().putLong(KEY_LAST_TS, newest).apply()
        // Lần đầu có tính năng này: chỉ ghi mốc, không báo các sự cố cũ.
        if (last < 0) return null
        val javaTs = prefs.getLong(KEY_JAVA_TS, 0L)
        val hit = mine.filter { it.timestamp > last && reportable(it, javaTs) }.maxByOrNull { it.timestamp } ?: return null
        return buildReport(context, hit)
    }

    @RequiresApi(30)
    private fun reportable(info: android.app.ApplicationExitInfo, javaTs: Long): Boolean {
        val wasVisible = info.importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE
        return when (info.reason) {
            android.app.ApplicationExitInfo.REASON_CRASH_NATIVE,
            android.app.ApplicationExitInfo.REASON_CRASH,
            android.app.ApplicationExitInfo.REASON_ANR,
            android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE,
            android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> true
            // Bị kill khi người dùng đang dùng app. Bộ bắt lỗi Java tự kill tiến trình sau khi mở trang lỗi: bỏ qua nếu sát mốc đó.
            android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> wasVisible
            android.app.ApplicationExitInfo.REASON_SIGNALED -> wasVisible && abs(info.timestamp - javaTs) > NEAR_MS
            else -> false
        }
    }

    @RequiresApi(30)
    private fun buildReport(context: Context, info: android.app.ApplicationExitInfo): String = buildString {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date(info.timestamp))
        appendLine(context.getString(R.string.exit_line_reason, reasonName(context, info.reason)))
        if (info.description?.isNotBlank() == true) appendLine(context.getString(R.string.exit_line_desc, info.description))
        appendLine(context.getString(R.string.exit_line_time, time))
        appendLine(context.getString(R.string.exit_line_process, info.processName, info.pid.toString()))
        appendLine(context.getString(R.string.exit_line_state, info.status.toString(), importanceName(info.importance)))
        appendLine(context.getString(R.string.exit_line_memory, (info.pss / 1024).toString(), (info.rss / 1024).toString()))
        appendLine(deviceLine(context))

        val root = readDropbox(info)
        if (root != null) {
            appendLine()
            appendLine(context.getString(R.string.exit_section_dropbox))
            appendLine(root)
        }
        val trace = readTrace(info)
        if (trace != null) {
            appendLine()
            appendLine(context.getString(R.string.exit_section_trace))
            appendLine(trace)
        }
    }

    private fun deviceLine(context: Context): String =
        context.getString(R.string.crash_report_device, Build.MANUFACTURER, Build.MODEL, Build.VERSION.RELEASE, Build.VERSION.SDK_INT.toString())

    @RequiresApi(30)
    private fun reasonName(context: Context, reason: Int): String {
        return context.getString(
            when (reason) {
                android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> R.string.exit_r_native
                android.app.ApplicationExitInfo.REASON_CRASH -> R.string.exit_r_crash
                android.app.ApplicationExitInfo.REASON_ANR -> R.string.exit_r_anr
                android.app.ApplicationExitInfo.REASON_LOW_MEMORY -> R.string.exit_r_lowmem
                android.app.ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> R.string.exit_r_resource
                android.app.ApplicationExitInfo.REASON_INITIALIZATION_FAILURE -> R.string.exit_r_init
                android.app.ApplicationExitInfo.REASON_SIGNALED -> R.string.exit_r_signaled
                else -> R.string.exit_r_unknown
            },
        )
    }

    private fun importanceName(importance: Int): String = when {
        importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND -> "foreground"
        importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_VISIBLE -> "visible"
        importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_SERVICE -> "service"
        importance <= ActivityManager.RunningAppProcessInfo.IMPORTANCE_CACHED -> "background"
        else -> "cached ($importance)"
    }

    /**
     * Dấu vết do hệ thống ghi. ANR là văn bản (stack các luồng); crash native là tombstone dạng protobuf nên chỉ lấy các chuỗi in được
     * (tên hàm, đường dẫn thư viện) làm gợi ý.
     */
    @RequiresApi(30)
    private fun readTrace(info: android.app.ApplicationExitInfo): String? {
        return runCatching {
            val bytes = info.traceInputStream?.use { it.readNBytesCompat(300_000) } ?: return null
            val text = if (info.reason == android.app.ApplicationExitInfo.REASON_ANR) {
                String(bytes, Charsets.UTF_8)
            } else {
                Regex("[\\x20-\\x7E]{6,}").findAll(String(bytes, Charsets.ISO_8859_1)).joinToString("\n") { it.value }
            }
            text.take(MAX_SECTION).takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    private fun java.io.InputStream.readNBytesCompat(max: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (out.size() < max) {
            val n = read(buf)
            if (n < 0) break
            out.write(buf, 0, n)
        }
        return out.toByteArray()
    }

    /** Có root: đọc tệp log đầy đủ gần mốc sự cố nhất trong /data/system/dropbox (cùng nguồn với log hệ thống gửi cho nhà phát triển). */
    @RequiresApi(30)
    private fun readDropbox(info: android.app.ApplicationExitInfo): String? {
        val prefix = when (info.reason) {
            android.app.ApplicationExitInfo.REASON_CRASH_NATIVE -> "data_app_native_crash@"
            android.app.ApplicationExitInfo.REASON_ANR -> "data_app_anr@"
            android.app.ApplicationExitInfo.REASON_CRASH -> "data_app_crash@"
            else -> return null
        }
        return runCatching {
            if (!Shell.getShell().isRoot) return null
            val names = Shell.cmd("ls /data/system/dropbox 2>/dev/null").exec().out
            val safe = Regex("[A-Za-z0-9@._-]+")
            val best = names
                .filter { it.startsWith(prefix) && safe.matches(it) }
                .mapNotNull { name -> name.removePrefix(prefix).substringBefore('.').toLongOrNull()?.let { name to abs(it - info.timestamp) } }
                .minByOrNull { it.second }
                ?.takeIf { it.second <= 60_000L } ?: return null
            val path = "/data/system/dropbox/${best.first}"
            val out = Shell.cmd("case '$path' in *.gz) zcat '$path';; *) cat '$path';; esac 2>/dev/null | head -c 60000").exec().out
            out.joinToString("\n").take(MAX_SECTION * 2).takeIf { it.isNotBlank() }
        }.getOrNull()
    }
}
