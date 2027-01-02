package com.satechdev.rafeeqapp.data.duas

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same as iOS's DuaBookTests. */
class DuaBookTest {
    private val book = DuaBook.parse(File("src/main/assets/duas.json").readText())

    @Test fun everyDuaIsInAPartOnce() {
        assertEquals(121, book.count)
        assertEquals(121, book.parts.sumOf { it.duas.size })
        assertTrue(DuaBook.rooms.all { book.part(it) != null })
        for (hour in 0..23) assertNotNull(book.part(DuaBook.partAt(hour)))
    }

    @Test fun whatIsWrittenIsWhole() {
        for (dua in book.parts.flatMap { it.duas }) {
            assertTrue("${dua.id}", dua.arabic.isNotBlank() && dua.transliteration.isNotBlank() && dua.english.isNotBlank() && dua.times > 0)
            assertTrue("${dua.id}", listOf(true, false).all { dua.title(it).isNotBlank() && dua.reference(it).isNotBlank() })
            // An Urdu meaning always says who it is by.
            assertEquals("${dua.id}", dua.urdu != null, dua.source != null)
        }
    }

    @Test fun searchFindsThem() {
        assertEquals(13, book.search("ayat al kursi").first().id)
        assertEquals(13, book.search("آیت الکرسی").first().id)
        assertTrue(book.search("allahumma laka sumtu").any { it.id == 65 })
        assertTrue(book.search("travel").any { book.partOf(it.id).id == "travel" })
        assertTrue(book.search("zzqx").isEmpty())
    }
}
