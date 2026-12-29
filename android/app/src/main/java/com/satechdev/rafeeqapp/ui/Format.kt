package com.satechdev.rafeeqapp.ui

import com.satechdev.rafeeqapp.data.AppLanguage
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.hijri.HijriDate
import com.satechdev.rafeeqapp.data.hijri.HijriNames

/** A number as the app shows it: in the same digits in Urdu as in English, easier to read. */
fun localNumber(n: Int): String = n.toString()

/** "DD MonthName", as HijriDateFormatter.formatShort. */
fun hijriShort(date: HijriDate, language: AppLanguage = Settings.language): String =
    "${localNumber(date.day)} ${hijriMonth(date.month, language)}"

/** "DD MonthName, YYYY", as HijriDateFormatter.formatLong. */
fun hijriLong(date: HijriDate, language: AppLanguage = Settings.language): String =
    "${hijriShort(date, language)}, ${localNumber(date.year)}"

fun hijriMonth(month: Int, language: AppLanguage = Settings.language): String =
    (if (language == AppLanguage.Urdu) HijriNames.urdu else HijriNames.english)[month - 1]
