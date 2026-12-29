package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.audio.QuranAudio
import com.satechdev.rafeeqapp.data.prayer.PrayerDay
import com.satechdev.rafeeqapp.data.quran.DailyAyah
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.hijriMonth
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The Rafeeq tab: the name and the day at the top with search and Insights, then a single column
 * of cards: the day's prayers with the countdown to Ramadan or another Islamic day at their foot, where the Quran was
 * left, Explore, the name and the ayah of the day and sharing.
 */
@Composable
fun HomeScreen() {
    // The clock ticks every second, just after the second turns: waking a hair early
    // would show one second twice and then skip the next.
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            delay(1015 - System.currentTimeMillis() % 1000)
        }
    }
    val date by remember { derivedStateOf { now.toLocalDate() } }
    val location = Settings.location
    val day = remember(location, date, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude) {
        location?.let { PrayerDay.of(it, date, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude) }
    }

    // The ayah of the day's notification (or search) asks for it: the list glides down to it and the card glows for a moment.
    val list = rememberLazyListState()
    val glow = remember { Animatable(0f) }
    var handled by rememberSaveable { mutableIntStateOf(0) }
    val gap = with(LocalDensity.current) { 120.dp.roundToPx() }
    LaunchedEffect(DailyAyah.requests) {
        if (DailyAyah.requests == handled) return@LaunchedEffect
        handled = DailyAyah.requests
        delay(350)
        list.animateScrollToItem(AYAH_ITEM, -gap)
        glow.animateTo(1f, tween(250, easing = AppMotion.easeOut))
        glow.animateTo(0f, tween(700, delayMillis = 700))
    }

    // Search asks for the name of the day the same way.
    var named by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(NameOfDay.requests) {
        if (NameOfDay.requests == named) return@LaunchedEffect
        named = NameOfDay.requests
        delay(350)
        list.animateScrollToItem(NAME_ITEM, -gap)
    }

    val nav = LocalNavigator.current
    val names = rememberAllNames()
    val page = homePage
    Column(Modifier.fillMaxSize().background(page).statusBarsPadding()) {
        val scrolled by remember { derivedStateOf { list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 4 } }
        HomeHeader(date, scrolled)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 760.dp).fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(start = HomeSide, end = HomeSide, bottom = TabBottomPadding + if (QuranAudio.state.isVisible) MiniPlayerHeight else 0.dp),
            ) {
                item(key = "prayers") { HomeTopCard(day, { now }, Modifier.homeRise(0)) }
                item(key = "reading") { ContinueReadingCard(Modifier.padding(top = HomeGap).homeRise(1)) }
                item(key = "explore") {
                    Column(Modifier.homeRise(2)) {
                        HomeSectionTitle(tr(R.string.homeExplore))
                        ExploreGrid(date, list)
                    }
                }
                item(key = "name") {
                    val name = names?.getOrNull(NameOfDay.of(date) - 1)
                    Column {
                        HomeSectionTitle(tr(R.string.nameOfTheDay)) { nav.push(Route.AsmaList) }
                        if (name != null) NameOfDayCard(name, date, onOpen = {
                            AsmaFocus.ref = name.ref
                            nav.push(Route.AsmaDetail(names.map { it.ref }, NameOfDay.of(date) - 1, "home"))
                        }) else Spacer(Modifier.height(236.dp))
                    }
                }
                item(key = "ayah") {
                    Column {
                        HomeSectionTitle(tr(R.string.dailyAyah))
                        DailyAyahCard(date, { glow.value })
                    }
                }
                item(key = "share") { HomeShareCard(Modifier.padding(top = 10.dp)) }
            }
        }
    }
}

/** Where the name and the ayah of the day are in Home's list. */
private const val NAME_ITEM = 3
private const val AYAH_ITEM = 4

/**
 * The top of Home: the app's name, the day under it in both calendars with the place, and two
 * round buttons, search and Insights. A tap on the Hijri date offers its correction, on the place
 * another location. It stays as the cards go under it, a line showing once they do.
 */
@Composable
private fun HomeHeader(date: LocalDate, scrolled: Boolean) {
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val language = Settings.language
    val location = Settings.location
    val hijri = remember(date, Settings.hijriCorrection) { Settings.hijriCorrection.hijri(date) }
    val line by animateFloatAsState(if (scrolled) 1f else 0f, tween(AppMotion.FAST), label = "line")
    val lineColor = homeLine
    Box(
        Modifier.fillMaxWidth().drawBehind {
            drawLine(lineColor.copy(alpha = lineColor.alpha * line), Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
        },
        contentAlignment = Alignment.TopCenter,
    ) {
        Row(
            Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(start = HomeSide + 8.dp, top = 4.dp, end = HomeSide + 8.dp, bottom = 6.dp).heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Txt(tr(R.string.appTitle), homeStyle(30, 27, homeInk, FontWeight.Bold), maxLines = 1)
                val locale = Locale.forLanguageTag(language.code)
                fun part(pattern: String) = date.format(DateTimeFormatter.ofPattern(pattern, locale))
                val soft = homeStyle(14, 14, homeSoft)
                Row {
                    Txt("${part("EEE")} ${localNumber(date.dayOfMonth)} ${part("LLL")} · ", soft, maxLines = 1)
                    Txt("${localNumber(hijri.day)} ${hijriMonth(hijri.month)} ${localNumber(hijri.year)}", soft, Modifier.pressable({ showHijriCorrectionSheet(scope) }, scale = .96f), maxLines = 1)
                    Txt(" · ", soft, maxLines = 1)
                    val place = location?.city?.takeIf { it.isNotBlank() } ?: location?.country ?: tr(R.string.locationNotSet)
                    Txt(place, soft, Modifier.weight(1f, fill = false).pressable({ showLocationSheet(nav) }, scale = .96f), maxLines = 1)
                }
            }
            Spacer(Modifier.width(8.dp))
            // Search grows from its button.
            HomeButton(Glyph.Search, if (language.rtl) "تلاش" else "Search", Modifier.onGloballyPositioned { SearchUi.origin = it.boundsInRoot() }, onClick = ::openAppSearch)
            Spacer(Modifier.width(8.dp))
            HomeButton(Glyph.BarChart, tr(R.string.insights)) { nav.push(Route.Insights) }
        }
    }
}

/** A round button at the top of a screen, white (or a shade over the night) with a soft shadow; [mirrored] turns its icon around in Urdu. */
@Composable
internal fun HomeButton(icon: Glyph, label: String, modifier: Modifier = Modifier, mirrored: Boolean = false, onClick: () -> Unit) {
    val shade = if (palette.dark) Color.Transparent else Color.Black.copy(alpha = .35f)
    val flip = mirrored && Settings.language.rtl
    Box(
        modifier
            .size(44.dp)
            .pressable(onClick, scale = .88f)
            .shadow(3.dp, CircleShape, ambientColor = shade, spotColor = shade)
            .background(homeCardColor, CircleShape)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { AppIcon(icon, homeInk, 21.dp, Modifier.graphicsLayer { scaleX = if (flip) -1f else 1f }) }
}

/** The location in the prayer times app bar: a clear pill with a light outline. */
@Composable
internal fun LocationPill(label: String, onClick: () -> Unit) {
    val ink = palette.title
    Row(
        Modifier
            .heightIn(min = 44.dp)
            .pressable(onClick, scale = .95f)
            .wrapContentHeight()
            .clip(RoundedCornerShape(32.dp))
            .border(1.dp, ink.copy(alpha = .28f), RoundedCornerShape(32.dp))
            .padding(start = 10.dp, top = 6.dp, end = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AppIcon(Glyph.Location, ink, 16.dp)
        Spacer(Modifier.width(4.dp))
        Txt(label, style(13.sp, ink, FontWeight.Medium, family = AppFonts.sans), Modifier.widthIn(max = 145.dp), maxLines = 1)
    }
}
