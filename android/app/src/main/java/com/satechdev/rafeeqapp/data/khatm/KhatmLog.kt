package com.satechdev.rafeeqapp.data.khatm

import com.satechdev.rafeeqapp.data.quran.AyahLine
import com.satechdev.rafeeqapp.data.quran.SixteenLineQuran
import java.util.BitSet

/**
 * A khatm: which ayahs have been read, whether page by page in the Mushaf or marked as a surah or
 * a juz, and the khatms finished before it. Ayahs are numbered through the whole Quran. The same as
 * iOS's KhatmLog.
 */
class KhatmLog private constructor(private val read: BitSet, /** The day each finished khatm was finished on, "yyyy-MM-dd". */ val finished: List<String>) {
    constructor(finished: List<String> = emptyList()) : this(BitSet(), finished)

    val count get() = read.cardinality()
    val isComplete get() = count >= AYAHS
    val share get() = count / AYAHS.toFloat()
    /** The first ayah not read: where the marker lies. Null once all are. */
    val next: Int? get() = read.nextClearBit(1).takeIf { it <= AYAHS }

    fun has(ayahs: IntRange) = !ayahs.isEmpty() && read.nextClearBit(ayahs.first) > ayahs.last

    private fun change(its: BitSet.() -> Unit) = KhatmLog((read.clone() as BitSet).apply(its), finished)
    fun mark(ayahs: IntRange) = change { if (!ayahs.isEmpty()) set(ayahs.first, ayahs.last + 1) }
    fun unmark(ayahs: IntRange) = change { if (!ayahs.isEmpty()) clear(ayahs.first, ayahs.last + 1) }

    /**
     * Moves the marker to [ayah]: all before it is read, and what was read on from it is not. A
     * surah or juz marked further on, past a gap, stays.
     */
    fun moveMarker(ayah: Int) = change {
        clear(ayah, nextClearBit(ayah))
        set(1, ayah)
    }

    /** Keeps the finished khatm and begins another. */
    fun finish(day: String) = if (isComplete) KhatmLog(finished + day) else this
    fun startOver() = KhatmLog(finished)

    /** The read ayahs as first, last, first, last…, to be kept. */
    val spans: List<Int> get() = buildList {
        var from = read.nextSetBit(0)
        while (from >= 0) {
            val to = read.nextClearBit(from)
            add(from)
            add(to - 1)
            from = read.nextSetBit(to)
        }
    }

    override fun equals(other: Any?) = other is KhatmLog && read == other.read && finished == other.finished
    override fun hashCode() = read.hashCode() * 31 + finished.hashCode()

    companion object {
        const val AYAHS = 6236

        fun of(spans: List<Int>, finished: List<String>) = KhatmLog(
            BitSet().apply { spans.chunked(2).forEach { if (it.size == 2 && it[0] in 1..it[1] && it[1] <= AYAHS) set(it[0], it[1] + 1) } },
            finished,
        )
    }
}

/**
 * The 16 line mushaf's pages in ayahs, numbered through the whole Quran: an ayah belongs to the
 * page it ends on, so a page that has been read to its foot has no ayah left over.
 */
class KhatmPages(quran: SixteenLineQuran) {
    /** The last ayah to end on each page; page n is at n - 1. */
    private val lasts: IntArray

    init {
        var ended = 0
        lasts = IntArray(quran.pageCount) { page ->
            for (line in quran.pages[page]) if (line is AyahLine) ended += line.words.count { it.end }
            ended
        }
    }

    val count get() = lasts.size

    /** The ayahs that end on [page]; empty when one ayah runs over the whole of it. */
    fun ayahs(page: Int): IntRange = (if (page > 1) lasts[page - 2] + 1 else 1)..lasts[page - 1]

    /** The page [ayah] ends on. */
    fun page(ayah: Int) = lasts.indexOfFirst { it >= ayah }.let { if (it < 0) lasts.size else it + 1 }
}
