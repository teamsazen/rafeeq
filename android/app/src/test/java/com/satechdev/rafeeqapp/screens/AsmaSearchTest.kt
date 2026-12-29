package com.satechdev.rafeeqapp.screens

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.time.LocalDate

class AsmaSearchTest {
    private val allah = AsmaName.list(File("src/main/res/raw/asma_ul_husna.json").readText())

    private fun first(list: List<AsmaName>, query: String) = AsmaSearch.search(list, query).firstOrNull()?.number

    @Test
    fun spellingsOfTheName() {
        assertEquals(30, first(allah, "Latif"))
        assertEquals(30, first(allah, "lateef"))
        assertEquals(30, first(allah, "Al-Lateef"))
        assertEquals(30, first(allah, "lateif"))
        assertEquals(1, first(allah, "rahman"))
        assertEquals(2, first(allah, "rahim"))
        assertEquals(14, first(allah, "ghaffar"))
        assertEquals(85, first(allah, "dhul jalali"))
    }

    @Test
    fun arabicAndUrduLetters() {
        assertEquals(30, first(allah, "لطیف"))
        assertEquals(30, first(allah, "اللطيف"))
    }

    @Test
    fun numbers() {
        assertEquals(listOf(56), AsmaSearch.search(allah, "56").map { it.number })
        assertEquals(listOf(56), AsmaSearch.search(allah, "۵۶").map { it.number })
    }

    @Test
    fun meanings() {
        assertEquals(1, first(allah, "merciful"))
        assertEquals(1, first(allah, "mercifull"))
        assertEquals(2, first(allah, "مہربان"))
        assertEquals(3, first(allah, "dominion"))
    }

    @Test
    fun nothingForNonsense() {
        assertEquals(emptyList<Int>(), AsmaSearch.search(allah, "zzqx").map { it.number })
    }

    /** Every name is there with all its words, and each day's in turn. */
    @Test
    fun allOfThem() {
        assertEquals((1..99).toList(), allah.map { it.number })
        assertEquals(emptyList<AsmaName>(), allah.filter { it.name.isBlank() || it.transliteration.isBlank() || it.meaning.isBlank() || it.urduMeaning.isBlank() || it.about.isBlank() })
        assertEquals(99, (0L until 99).map { NameOfDay.of(LocalDate.of(2026, 12, 30).plusDays(it)) }.distinct().size)
        assertEquals(15, NameOfDay.of(LocalDate.of(2026, 12, 30)))
    }
}
