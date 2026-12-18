package com.tool.script.ui.feedback

import android.content.Context

/** Lưu hai tùy chọn trong menu của khung log (Ngắt dòng, Font mono) vào SharedPreferences để mọi log và lần mở app sau vẫn giữ. */
object LogPrefs {
    private const val FILE = "log_prefs"
    private const val KEY_WRAP = "wrap"
    private const val KEY_MONO = "mono"
    private const val KEY_LOG_GROUP = "menu_log_group_expanded"
    private const val KEY_PAGES_GROUP = "menu_pages_group_expanded"
    private const val KEY_TOOLS_GROUP = "menu_tools_group_expanded"

    /** Ngắt dòng dài trong khung log; mặc định tắt (giữ một dòng, cuộn ngang). */
    fun loadWrap(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_WRAP, false)

    fun saveWrap(context: Context, enabled: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_WRAP, enabled).apply()
    }

    /** Dùng font monospace cho nội dung log; mặc định bật. */
    fun loadMono(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_MONO, true)

    fun saveMono(context: Context, enabled: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_MONO, enabled).apply()
    }

    /** Nhóm "Nhật ký chạy script" trong ngăn menu đang mở rộng (true, mặc định) hay thu gọn; nhớ qua các lần mở app. */
    fun loadLogGroupExpanded(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_LOG_GROUP, true)

    fun saveLogGroupExpanded(context: Context, expanded: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_LOG_GROUP, expanded).apply()
    }

    /** Nhóm "Trang đã vào" trong ngăn menu đang mở rộng (true, mặc định) hay thu gọn. */
    fun loadPagesGroupExpanded(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_PAGES_GROUP, true)

    fun savePagesGroupExpanded(context: Context, expanded: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_PAGES_GROUP, expanded).apply()
    }

    /** Nhóm "Công cụ" (Quản lý file, Terminal) trong ngăn menu đang mở rộng (true, mặc định) hay thu gọn. */
    fun loadToolsGroupExpanded(context: Context): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean(KEY_TOOLS_GROUP, true)

    fun saveToolsGroupExpanded(context: Context, expanded: Boolean) {
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean(KEY_TOOLS_GROUP, expanded).apply()
    }
}
