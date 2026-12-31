package com.satechdev.rafeeqapp.screens

import com.satechdev.rafeeqapp.data.AppLanguage
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.util.Locale

/** Gregorian dates and times in words, in [language] and always with the digits 0 to 9. */
internal class DateWords(private val language: AppLanguage) {
    private val locale = Locale.forLanguageTag(language.code)
    private val clock = DateTimeFormatter.ofPattern("hh:mm", Locale.ENGLISH)

    fun time(time: LocalTime): String = clock.format(time)
    fun half(time: LocalTime) = if (time.hour < 12) "AM" else "PM"
    fun weekday(date: LocalDate) = date.words("EEEE d MMMM")
    fun short(date: LocalDate) = date.words(if (language.rtl) "EEEE d MMM" else "EEE d MMM")
    fun span(from: LocalDate, to: LocalDate) = "${from.words("d MMMM")} – ${to.words("d MMMM yyyy")}"

    // Urdu's own digits are not used in the app.
    private fun LocalDate.words(pattern: String) =
        format(DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.STANDARD))
}
