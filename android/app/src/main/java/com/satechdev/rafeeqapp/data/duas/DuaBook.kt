package com.satechdev.rafeeqapp.data.duas

import com.satechdev.rafeeqapp.data.search.Fuzzy
import com.satechdev.rafeeqapp.data.search.SearchText
import org.json.JSONObject

/** Who a dua's Urdu meaning is by. */
enum class DuaSource(val id: String) { IslamHouse("islamhouse"), Jalandhari("jalandhari"), HadeethEnc("hadeethenc") }

class Dua(
    val id: Int,
    private val title: String,
    private val urduTitle: String,
    val arabic: String,
    val transliteration: String,
    val english: String,
    /** Null where no Urdu translation could be found: it is never made up. */
    val urdu: String?,
    val source: DuaSource?,
    private val reference: String,
    private val urduReference: String,
    /** How many times it is said. */
    val times: Int,
    private val note: String?,
    private val urduNote: String?,
    /** What goes with it, in English only. */
    val hint: String?,
) {
    fun title(urdu: Boolean) = if (urdu) urduTitle else title
    fun reference(urdu: Boolean) = if (urdu) urduReference else reference
    /** What is to be known about it, when it is not a sound hadith. */
    fun note(urdu: Boolean) = if (urdu) urduNote else note
    fun meaning(inUrdu: Boolean) = if (inUrdu) urdu else english
}

/** A part of the day or of life. [scene] is where in the house it is shown. */
class DuaPart(val id: String, private val name: String, private val urduName: String, val scene: String, val duas: List<Dua>) {
    fun name(urdu: Boolean) = if (urdu) urduName else name
}

/** The duas by their parts, the same file as the iOS app's (assets/duas.json). */
class DuaBook(val parts: List<DuaPart>) {
    private val byId = parts.flatMap { it.duas }.associateBy { it.id }
    val count get() = byId.size

    operator fun get(id: Int) = byId[id]
    fun part(id: String) = parts.firstOrNull { it.id == id }
    fun partOf(dua: Int) = parts.first { part -> part.duas.any { it.id == dua } }

    /** The duas [query] finds by their names, where they belong, how they sound or what they mean, the best first. */
    fun search(query: String): List<Dua> {
        val q = query.trim()
        if (q.length < 2) return emptyList()
        val folded = SearchText.fold(q)
        val sound = SearchText.translitKey(q)
        return parts.flatMap { part ->
            part.duas.map { dua ->
                val name = Fuzzy.score(q, dua.title(false), dua.title(true), "dua ${part.name(false)} دعا ${part.name(true)}")
                val words = folded.length >= 3 && listOfNotNull(dua.arabic, dua.urdu, dua.english).any { folded in SearchText.fold(it) }
                val sounds = sound.length >= 4 && sound in SearchText.translitKey(dua.transliteration)
                dua to if (name >= 64) name else if (words || sounds) 60 else 0
            }
        }.filter { it.second > 0 }.sortedByDescending { it.second }.map { it.first }
    }

    companion object {
        /** The parts that are rooms of the house, or stand about it. The others are for the heart. */
        val rooms = listOf("sleep", "prayer", "wudu", "knowledge", "home", "food", "travel", "rain")

        /** What is said at [hour] of the day. */
        fun partAt(hour: Int) = when (hour) {
            in 4..10 -> "morning"
            in 11..15 -> "food"
            in 16..19 -> "evening"
            else -> "sleep"
        }

        fun parse(json: String): DuaBook {
            val all = JSONObject(json)
            val duas = all.getJSONArray("duas").let { list ->
                List(list.length()) { i ->
                    val d = list.getJSONObject(i)
                    fun maybe(key: String) = if (d.has(key)) d.getString(key) else null
                    Dua(
                        d.getInt("id"), d.getString("en"), d.getString("ur"), d.getString("ar"), d.getString("tr"), d.getString("men"), maybe("mur"),
                        DuaSource.entries.firstOrNull { it.id == maybe("src") }, d.getString("ref"), d.getString("refUr"), d.getInt("times"), maybe("note"), maybe("noteUr"), maybe("hint"),
                    )
                }
            }.associateBy { it.id }
            val parts = all.getJSONArray("parts")
            return DuaBook(List(parts.length()) { i ->
                val p = parts.getJSONObject(i)
                val ids = p.getJSONArray("duas")
                DuaPart(p.getString("id"), p.getString("en"), p.getString("ur"), p.getString("scene"), List(ids.length()) { duas.getValue(ids.getInt(it)) })
            })
        }
    }
}
