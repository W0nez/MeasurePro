package com.measurepro.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class HistoryRepository(context: Context) {
    private val prefs = context.getSharedPreferences("history", Context.MODE_PRIVATE)
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<HistoryEntry>> = _items.asStateFlow()

    fun add(e: HistoryEntry) = set(listOf(e) + _items.value)
    fun update(e: HistoryEntry) = set(_items.value.map { if (it.id == e.id) e else it })
    fun delete(id: Long) = set(_items.value.filterNot { it.id == id })
    fun clear() = set(emptyList())

    private fun set(list: List<HistoryEntry>) {
        _items.value = list
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id).put("name", e.name).put("tool", e.tool)
                    .put("method", e.method).put("kind", e.kind.name)
                    .put("value", e.value).put("details", e.details).put("ts", e.timestamp)
            )
        }
        prefs.edit().putString("items", arr.toString()).apply()
    }

    private fun load(): List<HistoryEntry> {
        val s = prefs.getString("items", null) ?: return emptyList()
        return try {
            val arr = JSONArray(s)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                HistoryEntry(
                    id = o.getLong("id"),
                    name = o.getString("name"),
                    tool = o.getString("tool"),
                    method = o.getString("method"),
                    kind = MeasureKind.valueOf(o.getString("kind")),
                    value = o.getDouble("value"),
                    details = o.optString("details", ""),
                    timestamp = o.getLong("ts")
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }
}
