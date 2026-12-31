package com.satechdev.rafeeqapp.data.quran

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/*
 * The IndoPak 16 line (Taj Company) mushaf. Its layout is from the Quranic Universal Library
 * (scripts/sixteen_line_layout.py): how many words each line holds. The words are the ayah by
 * ayah reader's own, from [IndoPakText].
 */

sealed interface SixteenLine

/** The decorated banner that opens a surah. */
data class SurahNameLine(val surahNumber: Int) : SixteenLine

data object BismillahLine : SixteenLine

/** A word of the [ayah] (surah * 1000 + ayah), or its [end] mark: the ring with its number, and the signs that go with it. */
class PageWord(val text: String, val ayah: Int, val end: Boolean)

/** Words in reading order. Short lines sit in the middle. */
class AyahLine(val words: List<PageWord>, val centered: Boolean) : SixteenLine

/** A page and, when known, the line on it to point out. */
data class SixteenLinePosition(val page: Int, val line: Int? = null)

/** Where a juz is read in four: its start, rub', nisf and thalatha. */
enum class JuzQuarter { Start, Rub, Nisf, Thalatha }

class SixteenLineQuran(
    /** Page n is pages[n - 1]. */
    val pages: List<List<SixteenLine>>,
    val surahStartPages: List<Int>,
    val juzStartPages: List<Int>,
    val juzQuarters: List<SixteenLinePosition>,
) {
    val pageCount get() = pages.size

    /** Whether the banner at [line] of [page] holds the bismillah too: most surahs have no line for it, and At-Tawba has none at all. */
    fun bismillahInBanner(page: Int, line: Int): Boolean {
        val its = pages[page - 1]
        val surah = (its[line] as? SurahNameLine)?.surahNumber ?: return false
        return surah != 1 && surah != 9 && its.getOrNull(line + 1) != BismillahLine
    }

    /** The page each ayah (surah * 1000 + ayah) starts on. */
    val ayahPages: Map<Int, Int> = HashMap<Int, Int>(9000).also { starts ->
        pages.forEachIndexed { p, page ->
            for (line in page) if (line is AyahLine) for (word in line.words) if (word.ayah !in starts) starts[word.ayah] = p + 1
        }
    }

    fun juzQuarter(juz: Int, quarter: JuzQuarter) = juzQuarters[(juz - 1) * 4 + quarter.ordinal]

    /** The banner that opens [surah]. */
    fun surahStart(surah: Int): SixteenLinePosition {
        val page = surahStartPages[surah - 1]
        val line = pages[page - 1].indexOfFirst { it is SurahNameLine && it.surahNumber == surah }
        return SixteenLinePosition(page, line.takeIf { it >= 0 })
    }

    fun juzForPage(page: Int) = lastStartAtOrBefore(juzStartPages, page)

    /** The surah being read at the top of [page]. */
    fun surahForPage(page: Int): Int {
        val lines = pages[page - 1]
        (lines.firstOrNull() as? SurahNameLine)?.let { return it.surahNumber }
        // A surah can start lower on the page, so look for the previous start.
        var surah = 1
        surahStartPages.forEachIndexed { i, start -> if (start < page) surah = i + 1 }
        return surah
    }

    private fun lastStartAtOrBefore(starts: List<Int>, page: Int): Int {
        var number = 1
        starts.forEachIndexed { i, start -> if (start <= page) number = i + 1 }
        return number
    }

    companion object {
        /** The layout in quran_16_line.json, filled with the [text] of quran_indopak.json. */
        fun parse(layout: String, text: Map<Int, AyahWords>): SixteenLineQuran {
            val json = JSONObject(layout)
            // Every word of the Quran in order, each ayah closed by its end mark.
            val words = ArrayList<PageWord>(84_000)
            for (surah in 1..114) {
                var ayah = 1
                while (true) {
                    val key = surah * 1000 + ayah
                    val its = text[key] ?: break
                    its.words.forEach { words += PageWord(it, key, end = false) }
                    words += PageWord(AYAH_END + arabicDigits(ayah) + its.signs, key, end = true)
                    ayah++
                }
            }
            var next = 0
            val pages = json.getJSONArray("pages").let { list ->
                List(list.length()) { p ->
                    val page = list.getJSONArray(p)
                    List(page.length()) { l ->
                        val line = page.getJSONArray(l)
                        when (line.getString(0)) {
                            "s" -> SurahNameLine(line.getInt(1))
                            "b" -> BismillahLine
                            else -> AyahLine(words.subList(next, next + line.getInt(2)).toList(), centered = line.getInt(1) == 1).also { next += it.words.size }
                        }
                    }
                }
            }
            check(next == words.size) { "The layout holds $next of ${words.size} words" }
            return SixteenLineQuran(
                pages = pages,
                surahStartPages = ints(json.getJSONArray("surahStart")),
                juzStartPages = ints(json.getJSONArray("juzStart")),
                juzQuarters = json.getJSONArray("quarters").let { q -> List(q.length()) { q.getJSONArray(it).let { r -> SixteenLinePosition(r.getInt(0), r.getInt(1)) } } },
            )
        }

        private const val AYAH_END = "\u06DD"
        private fun arabicDigits(n: Int) = n.toString().map { '\u0660' + (it - '0') }.joinToString("")
        private fun ints(a: JSONArray) = List(a.length()) { a.getInt(it) }
    }
}

/** Loads assets/quran_16_line.json once, off the main thread. */
object SixteenLineStore {
    private val lock = Mutex()
    @Volatile private var loaded: SixteenLineQuran? = null

    val cached get() = loaded

    suspend fun get(context: Context): SixteenLineQuran = loaded ?: lock.withLock {
        loaded ?: IndoPakText.get(context).let { text ->
            withContext(Dispatchers.Default) { SixteenLineQuran.parse(context.assets.open("quran_16_line.json").bufferedReader().use { it.readText() }, text) }
        }.also { loaded = it }
    }
}
