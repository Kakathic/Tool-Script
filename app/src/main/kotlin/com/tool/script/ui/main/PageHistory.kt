package com.tool.script.ui.main

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Một trang con đã vào: [file] là khóa trang (cũng là phần tử cuối của [route]), [route] là chuỗi khóa trong ngăn xếp để mở lại đúng trang. */
data class PageVisit(val file: String, val title: String, val route: List<String>)

/**
 * Lịch sử các trang con đã vào (mới nhất đứng đầu), lưu trong SharedPreferences để còn sau khi khởi động lại app.
 * Chỉ giữ [MAX] mục gần nhất; mỗi trang chỉ một mục (vào lại thì đưa lên đầu, không thêm bản trùng). Mỗi app (chính / phụ) một danh sách theo [key].
 */
object PageHistory {
    private const val FILE = "page_history_prefs"
    const val MAX = 10

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun load(context: Context, key: String): List<PageVisit> {
        val raw = prefs(context).getString("pages_$key", null) ?: return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            List(array.length()) { i ->
                val o = array.getJSONObject(i)
                val route = o.getJSONArray("route").let { r -> List(r.length()) { r.getString(it) } }
                PageVisit(o.getString("file"), o.optString("title"), route)
            }
        }.getOrDefault(emptyList()).distinctBy { it.file }.take(MAX)
    }

    /** Đưa [visit] lên đầu (bỏ bản cũ cùng trang), cắt còn [MAX] mục; trả danh sách mới. */
    fun record(context: Context, key: String, visit: PageVisit): List<PageVisit> {
        val next = (listOf(visit) + load(context, key).filterNot { it.file == visit.file }).take(MAX)
        val array = JSONArray()
        next.forEach { v ->
            array.put(JSONObject().put("file", v.file).put("title", v.title).put("route", JSONArray(v.route)))
        }
        prefs(context).edit().putString("pages_$key", array.toString()).apply()
        return next
    }
}
