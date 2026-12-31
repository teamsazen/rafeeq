package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyHorizontalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.quran.Edition
import com.satechdev.rafeeqapp.data.quran.Editions
import com.satechdev.rafeeqapp.data.quran.QuranStore
import com.satechdev.rafeeqapp.data.quran.SurahNames
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.AppSlider
import com.satechdev.rafeeqapp.ui.AppSwitch
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Palette
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.style
import com.satechdev.rafeeqapp.tr
import kotlin.math.roundToInt

/** Choices made in the picture's pickers, read back when it shows again (Flutter pops a result). */
object PicturePick {
    var surah by mutableStateOf<Int?>(null)
    var ayah by mutableStateOf<Int?>(null)
    var edition by mutableStateOf<String?>(null)

    /** The ones the pickers mark as chosen. */
    var current by mutableStateOf(Triple(1, 1, ""))
}

/** A quiet button's ground. */
internal val Palette.fill get() = title.copy(alpha = if (dark) .1f else .065f)

private enum class PictureTab(val title: Int) { Design(R.string.shareTabDesign), Show(R.string.shareTabShow), Text(R.string.shareTabText), Size(R.string.shareTabSize) }

/** The most ayahs one picture takes. */
private const val MOST = 10

/**
 * An ayah's picture with everything about it that can be changed: the picture stays in sight above,
 * and under it are its design, what it shows, its words and its shape. It opens from the share
 * sheet, or from Explore, where the ayah is chosen here.
 */
@Composable
fun AyahPictureScreen(route: Route.AyahPicture) {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val p = palette
    val sender = rememberPictureSender()
    var surah by rememberSaveable { mutableStateOf(route.surah ?: 1) }
    var first by rememberSaveable { mutableStateOf(route.ayah ?: 1) }
    var last by rememberSaveable { mutableStateOf(route.ayah ?: 1) }
    var editionId by rememberSaveable { mutableStateOf(Settings.quranView.translationEditionId) }
    var lookText by rememberSaveable { mutableStateOf(route.look ?: ShareLook.kept?.encode()) }
    var keep by rememberSaveable { mutableStateOf(ShareLook.kept != null) }
    var tab by rememberSaveable { mutableStateOf(PictureTab.Design) }
    val look = remember(lookText) { ShareLook.decode(lookText) ?: ShareLook() }
    fun change(next: ShareLook) {
        lookText = next.encode()
        if (keep) ShareLook.kept = next
    }

    // Picks made while away.
    LaunchedEffect(PicturePick.surah, PicturePick.ayah, PicturePick.edition) {
        PicturePick.surah?.let { surah = it; first = 1; last = 1 }
        PicturePick.ayah?.let { first = it; last = it }
        PicturePick.edition?.let { editionId = it }
        PicturePick.surah = null; PicturePick.ayah = null; PicturePick.edition = null
    }
    SideEffect { PicturePick.current = Triple(surah, first, editionId) }

    var words by remember { mutableStateOf<ShareWords?>(null) }
    LaunchedEffect(surah, first, last, editionId, Settings.language) {
        val loaded = ShareWords.load(context, surah, first, last, editionId)
        // A look nobody chose yet takes the shape the ayah reads well in.
        if (lookText == null) lookText = look.copy(shape = ShareCard.shapeFor(look, loaded)).encode()
        words = loaded
    }

    Column(Modifier.fillMaxSize().background(homePage)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = HomeSide, vertical = 6.dp).heightIn(min = 44.dp),
            Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
        ) {
            HomeButton(Glyph.ArrowBack, tr(R.string.back), mirrored = true, onClick = nav::pop)
            Txt(tr(R.string.shareCustomize), homeStyle(18, 22, homeInk, FontWeight.SemiBold), Modifier.weight(1f), maxLines = 1)
            PillButton(LineIcon.Share, tr(R.string.share), filled = true, height = 44.dp, busy = sender.busy) { words?.let { sender.share(look, it) } }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val panel = minOf(364.dp, maxHeight * .52f)
            val beside = maxWidth > maxHeight && maxWidth > 600.dp
            @Composable
            fun Picture(modifier: Modifier) = BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
                val (w, h) = look.shape.fit(minOf(maxWidth - 40.dp, 560.dp), maxHeight - 32.dp)
                val width by animateDpAsState(w, tween(AppMotion.PAGE, easing = AppMotion.easeOut), label = "width")
                val height by animateDpAsState(h, tween(AppMotion.PAGE, easing = AppMotion.easeOut), label = "height")
                SharePicture(look, words, Modifier.size(width, height).shadow(9.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)))
            }
            @Composable
            fun Panel(modifier: Modifier, shape: RoundedCornerShape) = Column(
                modifier.shadow(16.dp, shape).clip(shape).background(homeCardColor),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PictureTabs(tab) { tab = it }
                AnimatedContent(tab, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(90)) }, label = "tab") { shown ->
                    when (shown) {
                        PictureTab.Design -> DesignTab(look, words, ::change)
                        PictureTab.Show -> ShowTab(look, words, surah, ::change)
                        PictureTab.Text -> TextTab(look, surah, first, last, editionId, ::change) { a, b -> first = a; last = b }
                        PictureTab.Size -> SizeTab(look, keep, ::change) {
                            keep = it
                            ShareLook.kept = if (it) look else null
                        }
                    }
                }
            }
            if (beside) Row(Modifier.fillMaxSize()) {
                Picture(Modifier.weight(1f).fillMaxHeight().padding(bottom = 12.dp))
                Panel(Modifier.width(400.dp).fillMaxHeight(), RoundedCornerShape(topStart = 30.dp))
            } else Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                Picture(Modifier.fillMaxWidth().weight(1f))
                Panel(Modifier.widthIn(max = 640.dp).fillMaxWidth().height(panel), RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
            }
        }
    }
}

@Composable
private fun PictureTabs(selected: PictureTab, onPick: (PictureTab) -> Unit) {
    val p = palette
    val haptics = LocalHapticFeedback.current
    Row(Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp)) {
        PictureTab.entries.forEach { option ->
            val on = option == selected
            val fill by animateColorAsState(if (on) p.accent.copy(alpha = .13f) else Color.Transparent, tween(AppMotion.FAST), label = "tab")
            Box(
                Modifier.weight(1f).height(40.dp).clip(CircleShape).background(fill)
                    .pressable({ if (!on) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onPick(option) }, scale = .95f)
                    .semantics { this.selected = on; role = Role.Tab },
                contentAlignment = Alignment.Center,
            ) { Txt(tr(option.title), style(15.sp, if (on) p.accent else p.subtitle, if (on) FontWeight.Bold else FontWeight.Medium), maxLines = 1, autoSize = true) }
        }
    }
}

/** A tab's rows, scrolling when the panel is too low for them. */
@Composable
private fun TabRows(content: @Composable ColumnScope.() -> Unit) =
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 16.dp).navigationBarsPadding(), content = content)

/** The ring round what is chosen. */
@Composable
private fun Modifier.ring(on: Boolean, corner: Dp, gap: Dp = 0.dp): Modifier {
    val color by animateColorAsState(if (on) palette.accent else Color.Transparent, tween(AppMotion.FAST), label = "ring")
    return border(2.5.dp, color, RoundedCornerShape(corner)).padding(gap)
}

/** The ten designs with the ayah itself on them, and their light and dark faces. */
@Composable
private fun DesignTab(look: ShareLook, words: ShareWords?, onChange: (ShareLook) -> Unit) {
    val p = palette
    val grid = rememberLazyGridState((look.design.ordinal / 2 * 2 - 2).coerceAtLeast(0))
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        LazyHorizontalGrid(
            GridCells.Fixed(2), Modifier.fillMaxWidth().height(204.dp), grid,
            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(ShareDesign.entries.size) { i ->
                val design = ShareDesign.entries[i]
                val name = tr(design.title)
                Box(
                    Modifier.size(96.dp).pressable({ onChange(look.copy(design = design)) }, scale = .94f)
                        .ring(design == look.design, 18.dp, 5.dp)
                        .semantics { contentDescription = name; selected = design == look.design; role = Role.RadioButton },
                ) {
                    // Small as they are, they show only the ayah and the name.
                    SharePicture(
                        look.copy(design = design, translation = false, number = false, app = false, arabicSize = 105, shape = ShareShape.Square), words,
                        Modifier.fillMaxSize().clip(RoundedCornerShape(13.dp)).border(.5.dp, p.title.copy(alpha = .12f), RoundedCornerShape(13.dp)),
                    )
                }
            }
        }
        Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ShareTone.entries.forEach { tone ->
                val on = tone == look.tone
                val fill by animateColorAsState(if (on) p.accent else p.fill, tween(AppMotion.FAST), label = "tone")
                Box(
                    Modifier.height(38.dp).clip(CircleShape).background(fill).pressable({ onChange(look.copy(tone = tone)) }, scale = .95f)
                        .semantics { selected = on; role = Role.RadioButton }.padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt(tr(tone.title), style(15.sp, if (on) p.checkForeground else p.title, FontWeight.SemiBold), maxLines = 1) }
            }
        }
    }
}

/** The surah's name in calligraphy, in plain letters or not at all, and what else the picture says. */
@Composable
private fun ShowTab(look: ShareLook, words: ShareWords?, surah: Int, onChange: (ShareLook) -> Unit) {
    val p = palette
    TabRows {
        Txt(tr(R.string.shareSurahName), style(14.sp, p.subtitle, FontWeight.SemiBold))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 6.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            val name = words?.name.orEmpty()
            ShareName.entries.forEach { option ->
                val on = option == look.name
                val said = if (option == ShareName.Calligraphy) name else ""
                Box(
                    Modifier.weight(1f).height(62.dp).pressable({ onChange(look.copy(name = option)) }, scale = .96f)
                        .background(if (on) p.accent.copy(alpha = .1f) else p.fill, RoundedCornerShape(17.dp)).ring(on, 17.dp)
                        .semantics { selected = on; role = Role.RadioButton; if (said.isNotEmpty()) contentDescription = said },
                    contentAlignment = Alignment.Center,
                ) {
                    when (option) {
                        ShareName.Calligraphy -> SurahCalligraphy(surah, 38.dp, p.title)
                        ShareName.Plain -> Txt(name, style(17.sp, p.title, FontWeight.SemiBold), Modifier.padding(horizontal = 6.dp), maxLines = 1, autoSize = true)
                        ShareName.None -> Txt(tr(R.string.shareNameNone), style(15.sp, p.subtitle, FontWeight.Medium), maxLines = 1)
                    }
                }
            }
        }
        ToggleRow(tr(R.string.shareTranslation), look.translation, line = false) { onChange(look.copy(translation = it)) }
        ToggleRow(tr(R.string.shareAyahNumber), look.number) { onChange(look.copy(number = it)) }
        ToggleRow(tr(R.string.shareAppName, tr(R.string.appTitle)), look.app) { onChange(look.copy(app = it)) }
    }
}

/** The words' sizes, which ayahs, and whose translation. */
@Composable
private fun TextTab(
    look: ShareLook, surah: Int, first: Int, last: Int, edition: String,
    onChange: (ShareLook) -> Unit, onAyahs: (Int, Int) -> Unit,
) {
    val nav = LocalNavigator.current
    val p = palette
    val urdu = Settings.language.rtl
    val quran = QuranStore.cached?.surah(surah)
    val count = quran?.ayahs?.size ?: last
    var editions by remember { mutableStateOf<List<Edition>?>(null) }
    LaunchedEffect(Unit) { editions = runCatching { Editions.list() }.getOrNull() }
    TabRows {
        SizeSlider(tr(R.string.shareArabicSize), "ع", AppFonts.khatt, look.arabicSize) { onChange(look.copy(arabicSize = it)) }
        if (look.translation) SizeSlider(tr(R.string.shareTranslationSize), if (urdu) "ا" else "A", if (urdu) AppFonts.urdu else AppFonts.sans, look.translationSize) { onChange(look.copy(translationSize = it)) }
        TabRow {
            Txt(tr(R.string.ayahs), style(16.sp, p.title, FontWeight.Medium), Modifier.weight(1f), maxLines = 1)
            Stepper(first, 1..count, { nav.push(Route.PictureAyahPicker) }) { onAyahs(it, last.coerceIn(it, minOf(it + MOST - 1, count))) }
            Txt(tr(R.string.shareTo), style(15.sp, p.subtitle), Modifier.padding(horizontal = 8.dp))
            Stepper(last, first..minOf(first + MOST - 1, count), null) { onAyahs(first, it) }
        }
        LinkRow(tr(R.string.surah), quran?.let { if (urdu) SurahNames.urdu[surah] else it.englishName }.orEmpty()) { nav.push(Route.PictureSurahPicker) }
        if (look.translation) {
            val name = editions?.firstOrNull { it.identifier == edition }?.let { if (urdu) it.name else it.englishName } ?: edition
            LinkRow(tr(R.string.shareTranslation), name) { nav.push(Route.TranslationPicker(forPicture = true)) }
        }
    }
}

/** The shapes, by where they are for, and whether this look is for every time. */
@Composable
private fun SizeTab(look: ShareLook, keep: Boolean, onChange: (ShareLook) -> Unit, onKeep: (Boolean) -> Unit) {
    val p = palette
    TabRows {
        Row(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            ShareShape.entries.forEach { shape ->
                val on = shape == look.shape
                Column(
                    Modifier.weight(1f).heightIn(min = 134.dp).pressable({ onChange(look.copy(shape = shape)) }, scale = .96f)
                        .background(if (on) p.accent.copy(alpha = .1f) else p.fill, RoundedCornerShape(20.dp)).ring(on, 20.dp)
                        .semantics(mergeDescendants = true) { selected = on; role = Role.RadioButton }.padding(bottom = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Box(Modifier.height(82.dp), contentAlignment = Alignment.Center) {
                        val (w, h) = shape.fit(58.dp, 58.dp)
                        Box(Modifier.size(w, h).border(2.2.dp, if (on) p.accent else p.subtitle.copy(alpha = .7f), RoundedCornerShape(7.dp)))
                    }
                    Txt(tr(shape.title), style(15.sp, p.title, FontWeight.SemiBold), maxLines = 1)
                    Txt(tr(shape.place), style(12.sp, p.subtitle), maxLines = 1)
                }
            }
        }
        Line()
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).padding(end = 12.dp)) {
                Txt(tr(R.string.shareKeepLook), style(16.sp, p.title, FontWeight.Medium))
                Txt(tr(R.string.shareKeepLookSubtitle), style(13.sp, p.subtitle))
            }
            AppSwitch(keep, onKeep)
        }
    }
}

// ---------- Rows ----------

@Composable
private fun Line() = Box(Modifier.fillMaxWidth().height(1.dp).background(palette.divider))

@Composable
private fun TabRow(line: Boolean = true, onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) {
    if (line) Line()
    val row = Modifier.fillMaxWidth().heightIn(min = 50.dp)
    Row(if (onClick != null) row.pressable(onClick) else row, verticalAlignment = Alignment.CenterVertically, content = content)
}

@Composable
private fun ToggleRow(title: String, on: Boolean, line: Boolean = true, onChange: (Boolean) -> Unit) = TabRow(line, { onChange(!on) }) {
    Txt(title, style(17.sp, palette.title), Modifier.weight(1f), maxLines = 1)
    AppSwitch(on, onChange)
}

@Composable
private fun LinkRow(title: String, value: String, onClick: () -> Unit) = TabRow(onClick = onClick) {
    val p = palette
    Txt(title, style(16.sp, p.title, FontWeight.Medium), maxLines = 1)
    Spacer(Modifier.width(16.dp))
    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { Txt(value, style(16.sp, p.subtitle), maxLines = 1) }
    val mirror = if (Settings.language.rtl) -1f else 1f
    AppIcon(Glyph.ChevronRight, p.subtitle, 20.dp, Modifier.graphicsLayer { scaleX = mirror })
}

/** A text size from 70 to 150 percent, between a small letter and a large one. */
@Composable
private fun SizeSlider(title: String, letter: String, family: FontFamily, value: Int, onChange: (Int) -> Unit) {
    val p = palette
    Txt(title, style(15.sp, p.title, FontWeight.Medium))
    Row(Modifier.fillMaxWidth().padding(bottom = 10.dp).height(36.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(letter, style(14.sp, p.title, family = family), Modifier.wrapContentHeight(unbounded = true))
        AppSlider((value - 70) / 5f, 0f, 16f, { onChange(70 + it.roundToInt() * 5) }, Modifier.weight(1f).padding(horizontal = 12.dp))
        Txt(letter, style(23.sp, p.title, family = family), Modifier.wrapContentHeight(unbounded = true))
    }
}

/** A number between two buttons; a tap on the number itself [onOpen]s a list. */
@Composable
private fun Stepper(value: Int, range: IntRange, onOpen: (() -> Unit)?, onChange: (Int) -> Unit) {
    val p = palette
    val haptics = LocalHapticFeedback.current
    @Composable
    fun Step(icon: LineIcon, by: Int, label: String) {
        val can = value + by in range
        Box(
            Modifier.size(38.dp).pressable(if (can) ({ haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onChange(value + by) }) else null, scale = .85f).semantics { contentDescription = label },
            contentAlignment = Alignment.Center,
        ) { LineIcon(icon, if (can) p.accent else p.subtitle.copy(alpha = .4f), 18.dp, 2.4f) }
    }
    Row(Modifier.height(38.dp).background(p.fill, CircleShape), verticalAlignment = Alignment.CenterVertically) {
        Step(LineIcon.Minus, -1, tr(R.string.shareFewer))
        Box(Modifier.widthIn(min = 26.dp).fillMaxHeight().then(if (onOpen != null) Modifier.pressable(onOpen, scale = .92f) else Modifier), contentAlignment = Alignment.Center) {
            Txt(localNumber(value), style(16.sp, p.title, FontWeight.SemiBold, family = AppFonts.sans), maxLines = 1)
        }
        Step(LineIcon.Plus, 1, tr(R.string.shareMore))
    }
}

/** The surah for the picture. */
@Composable
fun PictureSurahPickerScreen() {
    val nav = LocalNavigator.current
    val quran = QuranStore.cached
    val urdu = Settings.language.rtl
    PushedScreen(tr(R.string.chooseSurah)) {
        val surahs = quran?.surahs.orEmpty()
        items(surahs.size) { i ->
            val s = surahs[i]
            ListRow(i == 0, i == surahs.lastIndex, NumberInset) {
                PickerTile(surahTitle(s), selected = s.number == PicturePick.current.first, lead = { RowNumber(s.number) }) {
                    PicturePick.surah = s.number
                    nav.pop()
                }
            }
        }
    }
}

/** The ayah of the chosen surah for the picture. */
@Composable
fun PictureAyahPickerScreen() {
    val nav = LocalNavigator.current
    val ayahs = QuranStore.cached?.surah(PicturePick.current.first)?.ayahs.orEmpty()
    PushedScreen(tr(R.string.jumpToAyah)) {
        items(ayahs.size) { i ->
            val a = ayahs[i]
            ListRow(i == 0, i == ayahs.lastIndex) {
                PickerTile(tr(R.string.ayahNumber, localNumber(a.numberInSurah)), selected = a.numberInSurah == PicturePick.current.second) {
                    PicturePick.ayah = a.numberInSurah
                    nav.pop()
                }
            }
        }
    }
}
