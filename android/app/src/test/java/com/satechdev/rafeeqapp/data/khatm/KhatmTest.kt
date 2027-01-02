package com.satechdev.rafeeqapp.data.khatm

import com.satechdev.rafeeqapp.data.quran.IndoPakText
import com.satechdev.rafeeqapp.data.quran.SixteenLineQuran
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The same as iOS's KhatmTests. */
class KhatmTest {
    private val pages = KhatmPages(SixteenLineQuran.parse(File("src/main/assets/quran_16_line.json").readText(), IndoPakText.parse(File("src/main/assets/quran_indopak.json").readText())))

    @Test fun everyAyahEndsOnOnePage() {
        assertEquals(548, pages.count)
        assertEquals(1..7, pages.ayahs(1))
        var next = 1
        for (page in 1..548) {
            assertEquals(next, pages.ayahs(page).first)
            next = pages.ayahs(page).last + 1
        }
        assertEquals(KhatmLog.AYAHS + 1, next)
        for (page in 1..548) for (ayah in pages.ayahs(page)) assertEquals(page, pages.page(ayah))
    }

    @Test fun readingPageByPageFinishesIt() {
        var log = KhatmLog()
        for (page in 1..548) {
            assertEquals(page, pages.page(log.next!!))
            log = log.mark(pages.ayahs(page))
        }
        assertTrue(log.isComplete)
        assertNull(log.next)
        log = log.finish("2027-03-08")
        assertEquals(KhatmLog(listOf("2027-03-08")), log)
        assertEquals(1, log.next)
    }

    @Test fun aMarkedSurahIsNotReadTwice() {
        var log = KhatmLog().mark(8..293) // Al-Baqara
        assertEquals(1, log.next)
        log = log.mark(1..7)
        assertEquals(294, log.next)
        assertTrue(log.finish("2027-01-01").finished.isEmpty())
    }

    @Test fun movingTheMarker() {
        var log = KhatmLog().mark(1..499).mark(6222..6236).moveMarker(300)
        assertEquals(300, log.next)
        assertTrue(log.has(6222..6236))
        assertFalse(log.has(299..300))
        log = log.moveMarker(900)
        assertEquals(900, log.next)
        assertEquals(899 + 15, log.count)
    }

    @Test fun itIsKeptAsSpans() {
        val log = KhatmLog(listOf("2026-04-01")).mark(1..7).mark(300..309)
        assertEquals(listOf(1, 7, 300, 309), log.spans)
        assertEquals(log, KhatmLog.of(log.spans, log.finished))
        assertEquals(0, KhatmLog.of(listOf(5, 2, 9), emptyList()).count)
        assertEquals(0, log.startOver().count)
    }
}
