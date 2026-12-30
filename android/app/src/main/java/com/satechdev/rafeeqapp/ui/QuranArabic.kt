package com.satechdev.rafeeqapp.ui

import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.quran.Ayah
import com.satechdev.rafeeqapp.data.quran.AyahEnd
import com.satechdev.rafeeqapp.data.quran.AyahWords
import com.satechdev.rafeeqapp.data.quran.IndoPakText
import com.satechdev.rafeeqapp.data.quran.withoutBismillah

/** The ayah in IndoPak, the script South Asia reads from print; null until the text has loaded (a moment, once). */
@Composable
private fun ayahWords(ayah: Ayah): AyahWords? {
    val context = LocalContext.current
    var text by remember { mutableStateOf(IndoPakText.cached) }
    LaunchedEffect(Unit) { if (text == null) text = runCatching { IndoPakText.get(context) }.getOrNull() }
    return text?.get(ayah.surahNumber * 1000 + ayah.numberInSurah)
}

/** The ayah's IndoPak text; until it has loaded, the Uthmani stands in. */
@Composable
fun quranText(ayah: Ayah): String = ayahWords(ayah)?.text ?: ayah.withoutBismillah()

/** The style for Quran Arabic at [size]: DigitalKhatt IndoPak. */
fun quranArabicStyle(size: TextUnit, color: Color, align: TextAlign): TextStyle = TextStyle(
    fontFamily = AppFonts.khatt,
    fontSize = size,
    lineHeight = 1.9.em,
    letterSpacing = 0.em,
    color = color,
    textAlign = align,
    textDirection = TextDirection.Rtl,
)

/** An ayah in the IndoPak script, with the end mark chosen in the view settings. */
@Composable
fun QuranArabic(ayah: Ayah, size: TextUnit, color: Color, modifier: Modifier = Modifier, centered: Boolean = false) {
    val words = ayahWords(ayah)
    if (words == null) {
        BasicText(ayah.withoutBismillah(), modifier, quranArabicStyle(size, color, if (centered) TextAlign.Center else TextAlign.Right))
        return
    }
    TextFlow(words.words, size, color, ayahFlow(centered), modifier, FlowEnd(ayah.numberInSurah, words.signs, Settings.quranView.ayahEnd))
}

/** An ayah end mark on its own, for choosing one. */
@Composable
fun AyahEndMark(number: Int, signs: String, end: AyahEnd, size: TextUnit, color: Color) = TextFlow(emptyList(), size, color, ayahFlow(), end = FlowEnd(number, signs, end))

@Composable
private fun ayahFlow(centered: Boolean = false) = remember(centered) { FlowStyle(AppFonts.khattFace, rtl = true, line = 1.9f, baseline = 1.24f, space = .26f, centered = centered) }
