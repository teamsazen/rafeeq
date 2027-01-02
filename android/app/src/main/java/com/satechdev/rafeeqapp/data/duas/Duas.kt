package com.satechdev.rafeeqapp.data.duas

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The duas, those saved and how large they are read, kept on the device under the same keys as the iOS app's. */
object Duas {
    /** In percent. */
    private val SIZES = 80..200
    private lateinit var app: Context
    private lateinit var prefs: SharedPreferences

    var book by mutableStateOf<DuaBook?>(null); private set
    /** The one saved last comes first. */
    var saved by mutableStateOf(emptyList<Int>()); private set
    var size by mutableIntStateOf(100); private set

    fun init(context: Context) {
        app = context.applicationContext
        prefs = app.getSharedPreferences("duas", Context.MODE_PRIVATE)
        saved = prefs.getString("saved", null).orEmpty().split(',').mapNotNull { it.toIntOrNull() }
        size = prefs.getInt("size", 100).coerceIn(SIZES)
    }

    suspend fun load(): DuaBook = book ?: withContext(Dispatchers.Default) {
        DuaBook.parse(app.assets.open("duas.json").bufferedReader().use { it.readText() })
    }.also { book = it }

    fun save(id: Int, on: Boolean) {
        saved = (if (on) listOf(id) else emptyList()) + (saved - id)
        prefs.edit().putString("saved", saved.joinToString(",")).apply()
    }

    /** How much smaller and bigger two fingers can make them. */
    fun limits() = SIZES.first / size.toFloat() to SIZES.last / size.toFloat()

    fun zoom(factor: Float) {
        size = (size * factor).roundToInt().coerceIn(SIZES)
        prefs.edit().putInt("size", size).apply()
    }
}
