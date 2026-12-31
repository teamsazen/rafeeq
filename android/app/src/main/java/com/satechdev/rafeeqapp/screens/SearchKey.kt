package com.satechdev.rafeeqapp.screens

/**
 * Reduces text to what spellings of a name share, so "Yaseen" finds
 * "Ya-Sin", "baqarah" finds "Al-Baqara" and "يس" finds "یس".
 */
internal fun searchKey(text: String): String {
    val digits = buildString {
        for (c in text.lowercase()) {
            val eastern = "٠١٢٣٤٥٦٧٨٩".indexOf(c)
            val urdu = "۰۱۲۳۴۵۶۷۸۹".indexOf(c)
            append(if (eastern >= 0) eastern.toString() else if (urdu >= 0) urdu.toString() else c.toString())
        }
    }
    var key = digits
        // Vowel marks and Quranic signs.
        .replace(Regex("[\\u064B-\\u0670\\u065F\\u06D6-\\u06ED]"), "")
        // Arabic letter forms to their Urdu ones.
        .replace(Regex("[يى]"), "ی")
        .replace("ك", "ک")
        .replace(Regex("[ةه]"), "ہ")
        .replace(Regex("[أإآٱ]"), "ا")
        // Spaces, hyphens and apostrophes.
        .replace(Regex("[^a-z0-9\\u0600-\\u06FF]"), "")
        // Long vowels, written either way.
        .replace("ee", "i")
        .replace("oo", "u")
        .replace(Regex("([a-z])\\1+"), "$1")
    if (key.length > 2 && key.endsWith("h") && key.toIntOrNull() == null) key = key.dropLast(1)
    return key
}
