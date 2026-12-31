package com.satechdev.rafeeqapp

import com.satechdev.rafeeqapp.data.quran.AyahLine
import com.satechdev.rafeeqapp.data.quran.BismillahLine
import com.satechdev.rafeeqapp.data.quran.IndoPakText
import com.satechdev.rafeeqapp.data.quran.SixteenLineQuran
import com.satechdev.rafeeqapp.data.quran.SurahNameLine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The 16 line mushaf, over the whole Quran: every word of the IndoPak text in its place. */
class SixteenLineIndexTest {
    private val text = IndoPakText.parse(File("src/main/assets/quran_indopak.json").readText())
    private val quran = SixteenLineQuran.parse(File("src/main/assets/quran_16_line.json").readText(), text)
    private val words = quran.pages.flatten().filterIsInstance<AyahLine>().flatMap { it.words }

    @Test
    fun thePagesHoldTheWholeTextInOrder() {
        val byAyah = words.groupBy { it.ayah }
        assertEquals(6236, byAyah.size)
        for ((key, its) in byAyah) {
            assertEquals("$key", text.getValue(key).words, its.dropLast(1).map { it.text })
            assertTrue("$key has one end mark, its last word", its.last().end && its.count { it.end } == 1)
            assertTrue("$key keeps its signs", its.last().text.endsWith(text.getValue(key).signs))
        }
        assertEquals(byAyah.keys.sorted(), byAyah.keys.toList())
    }

    @Test
    fun everySurahOpensUnderItsBanner() {
        var surah = 0
        for (line in quran.pages.flatten()) when (line) {
            is SurahNameLine -> assertEquals(++surah, line.surahNumber)
            is AyahLine -> line.words.forEach { assertEquals(surah, it.ayah / 1000) }
            BismillahLine -> Unit
        }
        assertEquals(114, surah)
    }

    @Test
    fun everySurahButTwoHasItsBismillahOnce() {
        quran.pages.forEachIndexed { p, lines ->
            lines.forEachIndexed { i, line ->
                if (line is SurahNameLine) {
                    val own = lines.getOrNull(i + 1) == BismillahLine
                    val inBanner = quran.bismillahInBanner(p + 1, i)
                    assertEquals("surah ${line.surahNumber}", if (line.surahNumber == 1 || line.surahNumber == 9) 0 else 1, listOf(own, inBanner).count { it })
                }
            }
        }
    }

    @Test
    fun ayahsAreFoundOnTheirPages() {
        assertEquals(1, quran.ayahPages[1001])
        assertEquals(quran.pageCount, quran.ayahPages[114006])
        assertEquals(548, quran.pageCount)
        // A surah starts at its banner, which can close the page before its first ayah.
        for (surah in 1..114) assertTrue("surah $surah", quran.ayahPages.getValue(surah * 1000 + 1) - quran.surahStartPages[surah - 1] in 0..1)
    }
}

/** The reader's IndoPak text (assets/quran_indopak.json). */
class IndoPakTextTest {
    private val text = IndoPakText.parse(File("src/main/assets/quran_indopak.json").readText())

    @Test
    fun everyAyahHasItsWordsAndNoNumber() {
        assertEquals(6236, text.size)
        text.forEach { (key, ayah) ->
            assertTrue("$key has an empty word", ayah.words.all { word -> word.any { it.code in 0x0600..0x06FF } })
            assertTrue("$key keeps its number", (ayah.text + ayah.signs).none { it == '\u06DD' || it.isDigit() })
        }
    }

    @Test
    fun ayahsAreCountedAsInTheRestOfTheApp() {
        assertTrue(text.getValue(1001).text.startsWith("بِسْمِ"))
        assertTrue(text.getValue(1002).text.startsWith("اَلْحَمْدُ"))
        assertTrue(text.getValue(1007).text.startsWith("صِرَاطَ"))
        assertTrue(text.getValue(2001).text.isNotEmpty())
        assertTrue(text.getValue(114006).text.isNotEmpty())
    }

    @Test
    fun signsAfterTheNumberAreKept() {
        // Al-Baqarah's second ayah ends on لا, and Al-Fatiha on a ruku.
        assertEquals("\u06D9", text.getValue(2002).signs)
        assertEquals("\u08D6", text.getValue(1007).signs)
    }
}
