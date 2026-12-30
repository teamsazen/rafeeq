package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.AppLanguage
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.quran.DailyAyah
import com.satechdev.rafeeqapp.data.quran.Editions
import com.satechdev.rafeeqapp.data.quran.QuranStore
import com.satechdev.rafeeqapp.data.quran.SixteenLineStore
import com.satechdev.rafeeqapp.data.quran.SurahNames
import com.satechdev.rafeeqapp.data.quran.withoutBismillah
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import java.time.LocalDate

// ---------- Continue reading ----------

/**
 * Where the 16 line Quran was left: the surah and juz of its last page and how far through the
 * book that is. A tap opens it there.
 */
@Composable
internal fun ContinueReadingCard(modifier: Modifier = Modifier) {
    val nav = LocalNavigator.current
    val urdu = Settings.language == AppLanguage.Urdu
    val at = rememberReadingPlace()
    Row(
        modifier.pressable({ nav.push(Route.SixteenLine) }, scale = .98f).homeCard(22.dp).heightIn(min = 60.dp).padding(start = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PageDrawing()
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f).padding(vertical = if (urdu) 3.dp else 7.dp)) {
            Row(verticalAlignment = Alignment.Bottom) {
                Txt(
                    at?.let { tr(R.string.homeSurahName, if (urdu) SurahNames.urdu[it.surah] else it.english) } ?: " ",
                    homeStyle(17, 18, homeInk, FontWeight.SemiBold), Modifier.weight(1f), maxLines = 1,
                )
                Spacer(Modifier.width(8.dp))
                Txt(at?.let { tr(R.string.homePageOf, localNumber(it.page), localNumber(it.pages)) }.orEmpty(), homeStyle(13, 14, homeSoft).merge(tabularFigures), maxLines = 1)
            }
            Txt(
                listOfNotNull(tr(if (at?.started != true) R.string.homeStartReading else R.string.homeContinueReading), at?.let { "${tr(R.string.juz)} ${localNumber(it.juz)}" })
                    .joinToString(" · "),
                homeStyle(13, 14, homeSoft), maxLines = 1,
            )
            Spacer(Modifier.height(6.dp))
            HomeProgressBar(at?.let { it.page.toFloat() / it.pages } ?: 0f, 5.dp)
        }
        Spacer(Modifier.width(10.dp))
        AppIcon(Glyph.CupertinoChevronForward, homeSoft.copy(alpha = .45f), 15.dp, Modifier.graphicsLayer { scaleX = if (urdu) -1f else 1f })
    }
}

/** Where the 16 line Quran was left, or its first page when it has not been [started]. */
internal class ReadingPlace(val page: Int, val pages: Int, val surah: Int, val juz: Int, val english: String, val started: Boolean)

/** Read again on coming back from the reader; null until the book is read. */
@Composable
internal fun rememberReadingPlace(): ReadingPlace? {
    val context = LocalContext.current
    val stored = Settings.int(SIXTEEN_LINE_LAST_PAGE)
    var place by remember { mutableStateOf<ReadingPlace?>(null) }
    LaunchedEffect(stored) {
        val book = runCatching { SixteenLineStore.get(context) }.getOrNull() ?: return@LaunchedEffect
        val page = (stored ?: 1).coerceIn(1, book.pageCount)
        val surah = book.surahForPage(page)
        val english = runCatching { QuranStore.get(context).surah(surah).englishName }.getOrDefault("")
        place = ReadingPlace(page, book.pageCount, surah, book.juzForPage(page), english, stored != null)
    }
    return place
}

/** A page of the mushaf, small: a sheet of paper with its lines. */
@Composable
private fun PageDrawing() {
    val shape = RoundedCornerShape(7.dp)
    Canvas(Modifier.size(42.dp).shadow(1.5.dp, shape).background(Color.White, shape).border(.5.dp, Color(0x293C3C43), shape)) {
        val ink = Color(0xFF8A8A8E)
        fun line(width: Float, y: Float) =
            drawRoundRect(ink, Offset(center.x - width.dp.toPx() / 2, y.dp.toPx()), Size(width.dp.toPx(), 1.1.dp.toPx()), CornerRadius(1.dp.toPx()))
        line(12f, 3.4f)
        for (i in 1..10) line(28f, 3.4f + i * 3.45f)
    }
}

// ---------- The ayah of the day ----------

private class ShownAyah(val arabic: String, val meaning: String, val script: HomeScript, val surah: String)

/**
 * The ayah of the day: where it is in the Quran and its surah, the Arabic, and its meaning in the
 * translation picked for the reader. A tap reads it in its place;
 * [glow] lights the card for a moment when the notification led here.
 */
@Composable
internal fun DailyAyahCard(date: LocalDate, glow: () -> Float, modifier: Modifier = Modifier) {
    val p = palette
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val language = Settings.language
    val edition = Settings.quranView.translationEditionId
    val pick = remember(date) { DailyAyah.of(date) }
    var shown by remember(pick) { mutableStateOf<ShownAyah?>(null) }
    LaunchedEffect(pick, language, edition) {
        val quran = runCatching { QuranStore.get(context) }.getOrNull() ?: return@LaunchedEffect
        fun show(meaning: String, from: String) {
            val code = from.substringBefore('.').lowercase()
            val script = if (code == "ur") HomeScript.Urdu else if (code in rtlLanguages) HomeScript.RightToLeft else HomeScript.Latin
            val name = if (language == AppLanguage.Urdu) SurahNames.urdu[pick.surah] else quran.surah(pick.surah).englishName
            shown = ShownAyah(quran.ayahs[pick.index].withoutBismillah(), meaning, script, name)
        }
        // The app's own translation until the picked one is here (it may have to be downloaded).
        val own = DailyAyah.edition(language)
        if (edition !in Editions.BUNDLED) DailyAyah.text(context, pick, language)?.let { show(it, own) }
        val picked = DailyAyah.text(context, pick, edition)
        if (picked != null) show(picked, edition) else if (shown == null) DailyAyah.text(context, pick, language)?.let { show(it, own) }
    }
    val accent = p.accent
    Column(
        modifier
            .pressable({ nav.push(Route.QuranReader(surah = pick.surah, ayah = pick.ayah)) })
            .homeCard(light = { accent.copy(alpha = .14f * glow()) })
            .padding(start = 18.dp, top = 15.dp, end = 18.dp, bottom = 17.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Txt("${tr(R.string.quran)} ${localNumber(pick.surah)}:${localNumber(pick.ayah)}", homeStyle(15, 16, accent, FontWeight.SemiBold), Modifier.weight(1f), maxLines = 1)
            Txt(shown?.surah.orEmpty(), homeStyle(15, 16, homeSoft), maxLines = 1)
        }
        Spacer(Modifier.height(12.dp))
        AnimatedContent(shown, transitionSpec = { fadeIn(tween(AppMotion.PAGE)) togetherWith fadeOut(tween(AppMotion.FAST)) }, label = "ayah") { ayah ->
            if (ayah == null) Box(Modifier.fillMaxWidth().height(130.dp)) else Column {
                HomeParagraph(ayah.arabic, HomeScript.Arabic, homeInk)
                HomeParagraph(ayah.meaning, ayah.script, homeSoft)
            }
        }
    }
}
