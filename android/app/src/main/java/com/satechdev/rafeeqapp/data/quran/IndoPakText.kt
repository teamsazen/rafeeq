package com.satechdev.rafeeqapp.data.quran

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** An ayah in the IndoPak script: its [words], and the pause signs that go with its end mark. */
class AyahWords(val words: List<String>, val signs: String) {
    val text: String = words.joinToString(" ")
}

/**
 * Every ayah in the IndoPak script that South Asia reads from print, for the
 * ayah by ayah views: QUL's text for the DigitalKhatt IndoPak font
 * (scripts/build_indopak_text.py). The 16 line Quran has its own text and font.
 */
object IndoPakText {
    private const val AYAH_END = '\u06DD'
    private val lock = Mutex()
    @Volatile private var loaded: Map<Int, AyahWords>? = null

    val cached get() = loaded

    /** By surah * 1000 + ayah. */
    suspend fun get(context: Context): Map<Int, AyahWords> = loaded ?: lock.withLock {
        loaded ?: withContext(Dispatchers.Default) {
            parse(context.assets.open("quran_indopak.json").bufferedReader().use { it.readText() })
        }.also { loaded = it }
    }

    fun parse(json: String): Map<Int, AyahWords> {
        val surahs = JSONArray(json)
        val ayahs = HashMap<Int, AyahWords>(9000)
        for (s in 0 until surahs.length()) {
            val surah = surahs.getJSONArray(s)
            for (a in 0 until surah.length()) {
                val ayah = surah.getString(a)
                ayahs[(s + 1) * 1000 + a + 1] = AyahWords(ayah.substringBefore(AYAH_END).split(' '), ayah.substringAfter(AYAH_END))
            }
        }
        return ayahs
    }
}
