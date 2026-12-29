package com.satechdev.rafeeqapp.screens

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * One of Allah's 99 names, word for word as UmmahAPI (ummahapi.com) has it (but for a shadda it leaves
 * out of number 80), its Urdu meaning from
 * the hadith that lists them, Jami' at-Tirmidhi 3507. Nothing in it is ours, so a name's text is
 * never to be edited here.
 */
data class AsmaName(
    val number: Int,
    val name: String,
    val transliteration: String,
    val meaning: String,
    val urduMeaning: String,
    /** What the name means, in a sentence or two; there is none in Urdu. */
    val about: String,
) {
    /** Favourites and routes refer to a name by this: "a12". */
    val ref get() = "a$number"

    fun meaning(urdu: Boolean) = if (urdu) urduMeaning else meaning

    companion object {
        fun list(json: String): List<AsmaName> = JSONArray(json).let { all -> List(all.length()) { of(all.getJSONObject(it)) } }

        private fun of(o: JSONObject) = AsmaName(
            o.getInt("number"), o.getString("name"), o.getString("transliteration"), o.getString("meaning"), o.getString("urduMeaning"), o.getString("about"),
        )
    }
}

/** res/raw/asma_ul_husna.json, read once. */
object AsmaStore {
    @Volatile private var allah: List<AsmaName>? = null

    fun cached() = allah

    suspend fun get(context: Context): List<AsmaName> = allah ?: withContext(Dispatchers.IO) {
        AsmaName.list(context.resources.openRawResource(R.raw.asma_ul_husna).bufferedReader().use { it.readText() })
    }.also { allah = it }

    /** The name a ref ("a12") points to, once the list is read. */
    fun find(ref: String): AsmaName? {
        val list = cached()?.takeIf { ref.startsWith("a") } ?: return null
        return ref.drop(1).toIntOrNull()?.let { list.getOrNull(it - 1) }
    }
}

/** The name last open, so the list can show its row when coming back. */
object AsmaFocus {
    var ref by mutableStateOf<String?>(null)
}

/** The name of the day, on Home: the same one all day, and the same on Android and iOS. */
object NameOfDay {
    private const val SEEN = "name_of_day_seen"

    /** Its number, 1 to 99: each day steps 37 along the names, so every one comes round before any comes again. */
    fun of(date: LocalDate): Int = Math.floorMod(date.toEpochDay() * 37 + 5, 99L).toInt() + 1

    /** Whether [date]'s name has been revealed; the dust gathers into it only once a day. */
    fun revealed(date: LocalDate) = Settings.string(SEEN) == date.toString()

    fun setRevealed(date: LocalDate) = Settings.setString(SEEN, date.toString())

    /** Goes up as search asks Home for its card. */
    var requests by mutableIntStateOf(0); private set

    fun request() { requests++ }
}
