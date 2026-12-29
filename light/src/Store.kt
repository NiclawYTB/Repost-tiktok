package com.niclaw.reposttiktok

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/** Settings and history, kept on the phone only. */
class Store(c: Context) {
    private val prefs = c.getSharedPreferences("light", Context.MODE_PRIVATE)
    var caption: String
        get() = prefs.getString("caption", "").orEmpty()
        set(v) = prefs.edit().putString("caption", v).apply()
    var hashtags: String
        get() = prefs.getString("hashtags", null) ?: "#fyp #tiktok"
        set(v) = prefs.edit().putString("hashtags", v).apply()
    var dark: Boolean
        get() = prefs.getBoolean("dark", true)
        set(v) = prefs.edit().putBoolean("dark", v).apply()
    var bubble: Boolean
        get() = prefs.getBoolean("bubble", false)
        set(v) = prefs.edit().putBoolean("bubble", v).apply()

    class Entry(val time: Long, val file: String, val text: String, val ok: Boolean)

    fun history(): List<Entry> = runCatching {
        val list = JSONArray(prefs.getString("history", "[]"))
        (0 until list.length()).map { i ->
            val o = list.getJSONObject(i)
            Entry(o.getLong("time"), o.getString("file"), o.getString("text"), o.getBoolean("ok"))
        }
    }.getOrDefault(emptyList())

    fun add(entry: Entry) = save((listOf(entry) + history()).take(200))
    fun remove(entry: Entry) = save(history().filterNot { it.time == entry.time && it.file == entry.file })
    fun clear() = save(emptyList())

    private fun save(entries: List<Entry>) {
        val list = JSONArray()
        entries.forEach { list.put(JSONObject().put("time", it.time).put("file", it.file).put("text", it.text).put("ok", it.ok)) }
        prefs.edit().putString("history", list.toString()).apply()
    }
}
