package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.quran.QuranText
import com.satechdev.rafeeqapp.data.quran.Surah
import com.satechdev.rafeeqapp.data.quran.SurahNames
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable

// The top of the Qur'an tab: where reading was left, and the surahs opened most; the same on iOS.

/** A surah's name in the app's language. */
internal fun surahTitle(surah: Surah) = if (Settings.language.rtl) SurahNames.urdu[surah.number] else surah.englishName

/** "سورة يوسف" in calligraphy: QUL's surah name font turns "surah012" into it. The name is always beside it in words, so it is not read out. */
@Composable
internal fun SurahCalligraphy(surah: Int, size: Dp, color: Color, modifier: Modifier = Modifier) = BasicText(
    "surah" + surah.toString().padStart(3, '0'),
    modifier.clearAndSetSemantics { },
    TextStyle(
        color = color, fontFamily = AppFonts.surahNames, fontSize = with(LocalDensity.current) { size.toSp() },
        lineHeight = 1.em, textDirection = TextDirection.Ltr, textAlign = TextAlign.Center,
    ),
    maxLines = 1,
    softWrap = false,
)

/** Very large text would leave the calligraphy no room. */
@Composable
internal fun CalmText(largest: Float = 1.15f, content: @Composable () -> Unit) {
    val screen = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(screen.density, screen.fontScale.coerceAtMost(largest)), content)
}

/**
 * Where the 16 line Quran was left, as the opening of an old Quran: the surah in calligraphy inside
 * the braid of the names' pages, the page and juz, and how far through the book that is.
 */
@Composable
internal fun QuranContinueCard(modifier: Modifier = Modifier) {
    val nav = LocalNavigator.current
    val tone = nameTone
    val urdu = Settings.language.rtl
    val at = rememberReadingPlace()
    val label = tr(if (at?.started != true) R.string.homeStartReading else R.string.homeContinueReading)
    val name = at?.let { tr(R.string.homeSurahName, if (urdu) SurahNames.urdu[it.surah] else it.english) }.orEmpty()
    CalmText {
        Column(
            modifier
                .fillMaxWidth()
                .pressable({ nav.push(Route.SixteenLine) }, scale = .98f)
                .clip(RoundedCornerShape(28.dp))
                .background(tone.paper)
                .drawWithCache {
                    val braid = Braid(size, density, edge = 19f, band = 12f)
                    onDrawBehind { braid.draw(this, tone) }
                }
                .semantics(mergeDescendants = true) { contentDescription = name }
                .padding(start = 36.dp, top = if (urdu) 31.dp else 35.dp, end = 36.dp, bottom = 38.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Txt(label, nameText(14, 17, tone.label, FontWeight.SemiBold), maxLines = 1)
            Box(Modifier.height(if (urdu) 68.dp else 70.dp), contentAlignment = Alignment.Center) {
                if (at != null) SurahCalligraphy(at.surah, 62.dp, tone.ink)
            }
            Txt(
                at?.let { "${tr(R.string.quranPageOf, localNumber(it.page), localNumber(it.pages))} · ${tr(R.string.juz)} ${localNumber(it.juz)}" } ?: " ",
                nameText(14, 16, tone.text.copy(alpha = .66f)).merge(tabularFigures), maxLines = 1,
            )
            Spacer(Modifier.height(if (urdu) 3.dp else 7.dp))
            Box(Modifier.width(190.dp)) {
                HomeProgressBar(
                    at?.let { it.page.toFloat() / it.pages } ?: 0f, 5.dp,
                    color = if (palette.dark) NameTone.Gold else tone.band,
                    track = if (palette.dark) Color.White.copy(alpha = .1f) else Color(0xFFF0E3C4),
                )
            }
        }
    }
}

/** A quick surah's colours: its card's foot and its calligraphy by day, and its foot by night. */
private class QuickSurah(val number: Int, val light: Color, val ink: Color, val deep: Color)

private val quickSurahs = listOf(
    QuickSurah(36, Color(0xFFD3F1E3), Color(0xFF0B4A38), Color(0xFF123F31)),
    QuickSurah(18, Color(0xFFD6E7FC), Color(0xFF123A66), Color(0xFF17324F)),
    QuickSurah(67, Color(0xFFFFE6CD), Color(0xFF6A2A0C), Color(0xFF4B2A14)),
    QuickSurah(55, Color(0xFFE4DFFC), Color(0xFF33277A), Color(0xFF2D2760)),
)

/** Yaseen, Al-Kahf, Al-Mulk and Ar-Rahmaan, a tap away: white cards fading into a soft colour, in a row that scrolls, or fills a wide screen. */
@Composable
internal fun QuickSurahs(quran: QuranText) {
    val nav = LocalNavigator.current
    val dark = palette.dark
    val urdu = Settings.language.rtl
    val card = homeCardColor
    val scale = LocalDensity.current.fontScale.coerceIn(1f, 1.35f)
    CalmText(1.35f) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val width = maxOf(108.dp * scale, (maxWidth - HomeSide * 2 - HomeGap * (quickSurahs.size - 1)) / quickSurahs.size)
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = HomeSide), Arrangement.spacedBy(HomeGap)) {
                for (quick in quickSurahs) {
                    val surah = quran.surahs[quick.number - 1]
                    val foot = if (dark) quick.deep else quick.light
                    Column(
                        Modifier
                            .width(width)
                            .heightIn(min = 114.dp)
                            .pressable({ nav.push(Route.QuranReader(surah = quick.number)) }, scale = .95f)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.verticalGradient(.2f to card, 1f to foot))
                            .padding(start = 13.dp, top = 8.dp, end = 8.dp, bottom = if (urdu) 7.dp else 12.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().padding(end = 5.dp).height(56.dp), contentAlignment = Alignment.Center) {
                            SurahCalligraphy(quick.number, 38.dp, if (dark) Color(0xFFF0E2BC) else quick.ink)
                        }
                        Txt(surahTitle(surah), homeStyle(15, 19, homeInk, FontWeight.SemiBold), maxLines = 1)
                        Txt(tr(R.string.ayahsCount, localNumber(surah.ayahs.size)), homeStyle(12, 15, homeSoft).merge(tabularFigures), maxLines = 1)
                    }
                }
            }
        }
    }
}
