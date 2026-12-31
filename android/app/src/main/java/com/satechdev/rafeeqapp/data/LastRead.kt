package com.satechdev.rafeeqapp.data

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.quran.QuranText

/** Where the ayah by ayah reader was left: the [ayah] of its [surah], and the [juz] when that was open rather than the surah. */
data class ReadingPlace(val surah: Int, val ayah: Int, val juz: Int?) {
    /** Opens the reader there. In a juz it finds an ayah by its number in the whole Quran. */
    fun route(quran: QuranText): Route.QuranReader {
        val number = juz?.let { quran.surah(surah).ayahs.getOrNull(ayah - 1)?.number }
        return if (number != null) Route.QuranReader(ayah = number, juz = juz) else Route.QuranReader(surah = surah, ayah = ayah)
    }

    override fun toString() = listOfNotNull(surah, ayah, juz).joinToString(":")

    companion object {
        fun of(text: String?): ReadingPlace? {
            val parts = text?.split(':')?.map { it.toIntOrNull() ?: return null } ?: return null
            if (parts.size !in 2..3 || parts[0] !in 1..114 || parts[1] < 1 || (parts.getOrNull(2) ?: 1) !in 1..30) return null
            return ReadingPlace(parts[0], parts[1], parts.getOrNull(2))
        }
    }
}

/** The place kept for the Qur'an tab's Continue, as "2:255", or "2:255:3" in juz 3. */
object LastRead {
    private const val KEY = "quran_last_read"
    private var kept by mutableStateOf<ReadingPlace?>(null)
    private var read = false

    var place: ReadingPlace?
        get() {
            if (!read) { read = true; kept = ReadingPlace.of(Settings.string(KEY)) }
            return kept
        }
        set(value) {
            if (value == null || value == place) return
            kept = value
            Settings.setString(KEY, value.toString())
        }
}
