package com.nessunafiore.meisplayer.data.search

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray

/** Historial local de búsquedas recientes (máx. 12 entradas, persistido en SharedPreferences). */
class SearchHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("search_history", Context.MODE_PRIVATE)
    private val _items = MutableStateFlow(load())
    val items: StateFlow<List<String>> = _items.asStateFlow()

    fun add(raw: String) {
        val q = raw.trim()
        if (q.length < 2) return
        val next = listOf(q) + _items.value.filterNot { it.equals(q, ignoreCase = true) }
        save(next.take(MAX))
    }

    fun remove(query: String) {
        save(_items.value.filterNot { it.equals(query, ignoreCase = true) })
    }

    fun clear() {
        save(emptyList())
    }

    private fun load(): List<String> = runCatching {
        val arr = JSONArray(prefs.getString(KEY, "[]") ?: "[]")
        List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
    }.getOrDefault(emptyList())

    private fun save(list: List<String>) {
        _items.value = list
        prefs.edit().putString(KEY, JSONArray(list).toString()).apply()
    }

    companion object {
        private const val KEY = "recent"
        private const val MAX = 12
    }
}
