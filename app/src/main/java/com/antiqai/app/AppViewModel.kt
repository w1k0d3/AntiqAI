package com.antiqai.app

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

enum class Screen { HOME, NEW, RESULT, SETTINGS }

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val store = Store(app)

    var screen by mutableStateOf(Screen.HOME)

    val history = mutableStateListOf<HistoryEntry>()
    val photos = mutableStateListOf<String>()
    var height by mutableStateOf("")
    var width by mutableStateOf("")
    var depth by mutableStateOf("")
    var weight by mutableStateOf("")
    var material by mutableStateOf("")
    var markings by mutableStateOf("")
    var notes by mutableStateOf("")

    var loading by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var current by mutableStateOf<HistoryEntry?>(null)

    var apiKey by mutableStateOf(store.apiKey)
    var model by mutableStateOf(store.model)
    var currency by mutableStateOf(store.currency)

    private var draftId = UUID.randomUUID().toString()

    init {
        history.addAll(store.loadHistory())
    }

    fun saveSettings(key: String, modelName: String, cur: String) {
        store.apiKey = key
        store.model = modelName
        store.currency = cur
        apiKey = store.apiKey
        model = store.model
        currency = store.currency
    }

    private fun clearDraftFields() {
        photos.clear()
        height = ""; width = ""; depth = ""; weight = ""
        material = ""; markings = ""; notes = ""
        error = null
    }

    fun startNew() {
        store.deleteItemDir(draftId)
        draftId = UUID.randomUUID().toString()
        clearDraftFields()
        screen = Screen.NEW
    }

    fun addPhotos(uris: List<Uri>) {
        val room = MAX_PHOTOS - photos.size
        if (room <= 0 || uris.isEmpty()) return
        val dir = store.itemDir(draftId)
        val id = draftId
        viewModelScope.launch {
            val saved = withContext(Dispatchers.IO) {
                uris.take(room).mapIndexedNotNull { i, uri ->
                    val dest = File(dir, "${System.nanoTime()}_$i.jpg")
                    if (ImageUtils.saveResized(getApplication<Application>(), uri, dest)) dest.absolutePath else null
                }
            }
            if (id == draftId) {
                saved.forEach { if (photos.size < MAX_PHOTOS) photos.add(it) }
            }
            if (saved.size < uris.take(room).size) error = "Some photos could not be read."
        }
    }

    fun removePhoto(path: String) {
        photos.remove(path)
        File(path).delete()
    }

    fun analyze() {
        if (loading) return
        if (photos.isEmpty()) {
            error = "Add at least one photo."
            return
        }
        if (apiKey.isBlank()) {
            error = "Add your Anthropic API key in Settings first."
            return
        }
        error = null
        loading = true
        val input = ItemInput(
            photos = photos.toList(),
            heightCm = height.trim(), widthCm = width.trim(), depthCm = depth.trim(),
            weightG = weight.trim(), material = material.trim(),
            markings = markings.trim(), notes = notes.trim()
        )
        val id = draftId
        viewModelScope.launch {
            try {
                val result = ClaudeClient.appraise(apiKey, model, currency, input)
                val entry = HistoryEntry(id, System.currentTimeMillis(), input, result)
                history.add(0, entry)
                withContext(Dispatchers.IO) { store.saveHistory(history.toList()) }
                current = entry
                draftId = UUID.randomUUID().toString()
                clearDraftFields()
                screen = Screen.RESULT
            } catch (e: Exception) {
                error = friendly(e)
            } finally {
                loading = false
            }
        }
    }

    fun open(entry: HistoryEntry) {
        current = entry
        screen = Screen.RESULT
    }

    fun delete(entry: HistoryEntry) {
        history.remove(entry)
        if (current?.id == entry.id) current = null
        viewModelScope.launch(Dispatchers.IO) {
            store.saveHistory(history.toList())
            store.deleteItemDir(entry.id)
        }
    }

    private fun friendly(e: Exception): String = when {
        e is ApiException && e.status == 401 -> "The API key was rejected. Check it in Settings."
        e is ApiException && e.status == 404 -> "Model not found. Check the model name in Settings."
        e is ApiException && e.status == 429 -> "Rate limit reached. Wait a minute and try again."
        e is ApiException && e.status == 529 -> "The API is overloaded. Try again shortly."
        e is ApiException -> "API error ${e.status}: ${e.message}"
        e is IOException -> "Network problem: ${e.message ?: "no connection"}"
        else -> e.message ?: "Something went wrong."
    }

    companion object {
        const val MAX_PHOTOS = 6
    }
}
