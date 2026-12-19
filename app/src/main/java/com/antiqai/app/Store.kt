package com.antiqai.app

import android.content.Context
import org.json.JSONArray
import java.io.File

class Store(private val ctx: Context) {
    private val prefs = ctx.getSharedPreferences("antiqai", Context.MODE_PRIVATE)

    var apiKey: String
        get() = prefs.getString("apiKey", "") ?: ""
        set(v) = prefs.edit().putString("apiKey", v.trim()).apply()

    var model: String
        get() = prefs.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL
        set(v) = prefs.edit().putString("model", v.trim().ifBlank { DEFAULT_MODEL }).apply()

    var currency: String
        get() = prefs.getString("currency", "EUR") ?: "EUR"
        set(v) = prefs.edit().putString("currency", v.trim().uppercase().ifBlank { "EUR" }).apply()

    private val historyFile get() = File(ctx.filesDir, "history.json")

    fun loadHistory(): List<HistoryEntry> = try {
        val arr = JSONArray(historyFile.readText())
        List(arr.length()) { HistoryEntry.fromJson(arr.getJSONObject(it)) }
    } catch (e: Exception) {
        emptyList()
    }

    fun saveHistory(list: List<HistoryEntry>) {
        val arr = JSONArray()
        list.forEach { arr.put(it.toJson()) }
        historyFile.writeText(arr.toString())
    }

    fun itemDir(id: String): File = File(ctx.filesDir, "items/$id").apply { mkdirs() }

    fun deleteItemDir(id: String) {
        File(ctx.filesDir, "items/$id").deleteRecursively()
    }

    companion object {
        const val DEFAULT_MODEL = "claude-sonnet-5-5"
    }
}
