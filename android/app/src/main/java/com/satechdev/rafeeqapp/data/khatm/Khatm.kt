package com.satechdev.rafeeqapp.data.khatm

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.satechdev.rafeeqapp.data.quran.QuranStore
import com.satechdev.rafeeqapp.data.quran.QuranText
import com.satechdev.rafeeqapp.data.quran.SixteenLineQuran
import com.satechdev.rafeeqapp.data.quran.SixteenLineStore
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The khatm being read and those finished, kept on the device under the same keys as the iOS
 * app's. Everywhere the Quran is read marks the same one.
 */
object Khatm {
    private lateinit var app: Context
    private lateinit var prefs: SharedPreferences

    var log by mutableStateOf(KhatmLog()); private set
    var quran by mutableStateOf<SixteenLineQuran?>(null); private set
    var pages by mutableStateOf<KhatmPages?>(null); private set
    var text by mutableStateOf<QuranText?>(null); private set
    /** The marker's page and juz; known before the Quran is read in. */
    var marker by mutableIntStateOf(1); private set
    var juz by mutableIntStateOf(1); private set

    private var juzs by mutableStateOf(emptyList<IntRange>())

    fun init(context: Context) {
        app = context.applicationContext
        prefs = app.getSharedPreferences("khatm", Context.MODE_PRIVATE)
        fun list(key: String) = prefs.getString(key, null).orEmpty().split(',').filter { it.isNotEmpty() }
        log = KhatmLog.of(list("read").mapNotNull { it.toIntOrNull() }, list("finished"))
        marker = prefs.getInt("page", 1)
        juz = prefs.getInt("juz", 1)
    }

    suspend fun load() {
        if (pages != null) return
        val its = SixteenLineStore.get(app)
        val words = QuranStore.get(app)
        val (found, parts) = withContext(Dispatchers.Default) {
            val starts = words.juzStarts.map { it.number } + (KhatmLog.AYAHS + 1)
            KhatmPages(its) to starts.zipWithNext { from, to -> from until to }
        }
        juzs = parts
        quran = its
        text = words
        pages = found
        place()
    }

    val started get() = log.count > 0
    fun ayahsOfJuz(juz: Int): IntRange = juzs.getOrElse(juz - 1) { IntRange.EMPTY }
    fun ayahsOfSurah(surah: Int): IntRange = text?.surah(surah)?.ayahs?.let { it.first().number..it.last().number } ?: IntRange.EMPTY

    val juzRead get() = (1..30).count { log.has(ayahsOfJuz(it)) }

    /** [page] has been read. Gives the juz this finished, if it did. */
    fun read(page: Int): Int? {
        val its = pages?.ayahs(page) ?: return null
        val before = (1..30).filter { log.has(ayahsOfJuz(it)) }
        change(log.mark(its))
        return (1..30).firstOrNull { it !in before && log.has(ayahsOfJuz(it)) }
    }

    fun set(ayahs: IntRange, read: Boolean) { if (!ayahs.isEmpty()) change(if (read) log.mark(ayahs) else log.unmark(ayahs)) }

    /** The marker is laid on [page]: all before it has been read. */
    fun moveMarker(page: Int) {
        val its = pages ?: return
        val ayah = (page..its.count).firstNotNullOfOrNull { n -> its.ayahs(n).takeUnless { it.isEmpty() }?.first } ?: return
        change(log.moveMarker(ayah))
    }

    fun startOver() = change(log.startOver())

    /** Puts a finished khatm with the others; the next begins at the first page. */
    fun finish() = change(log.finish(LocalDate.now().toString()))

    private fun change(to: KhatmLog) {
        log = to
        place()
        prefs.edit().putString("read", to.spans.joinToString(",")).putString("finished", to.finished.joinToString(",")).putInt("page", marker).putInt("juz", juz).apply()
    }

    private fun place() {
        val its = pages ?: return
        val next = log.next
        marker = next?.let(its::page) ?: its.count
        juz = next?.let { n -> juzs.indexOfFirst { n in it } + 1 }?.coerceAtLeast(1) ?: 30
    }
}
