package com.tool.script.ui.search

import android.content.Context

/** Lịch sử từ khóa tìm (mới nhất đứng đầu), lưu trong SharedPreferences để còn sau khi khởi động lại app. Mỗi app (chính / phụ) một danh sách theo [key]. */
object SearchHistory {
    private const val FILE = "search_prefs"
    private const val MAX = 8

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(context: Context, key: String): List<String> =
        prefs(context).getString("history_$key", null)?.split('\n')?.filter { it.isNotBlank() }.orEmpty()

    private fun save(context: Context, key: String, list: List<String>) {
        prefs(context).edit().putString("history_$key", list.joinToString("\n")).apply()
    }

    /** Thêm [query] lên đầu (bỏ bản trùng, không phân biệt hoa thường); trả danh sách mới. */
    fun add(context: Context, key: String, query: String): List<String> {
        val q = query.trim().replace('\n', ' ')
        val old = load(context, key)
        if (q.length < 2) return old
        val next = (listOf(q) + old.filterNot { it.equals(q, ignoreCase = true) }).take(MAX)
        save(context, key, next)
        return next
    }

    fun remove(context: Context, key: String, query: String): List<String> {
        val next = load(context, key).filterNot { it == query }
        save(context, key, next)
        return next
    }

    fun clear(context: Context, key: String) {
        prefs(context).edit().remove("history_$key").apply()
    }
}
