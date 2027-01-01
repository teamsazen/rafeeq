package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.tasbih.Tasbih
import com.satechdev.rafeeqapp.data.tasbih.TasbihPhrase
import com.satechdev.rafeeqapp.data.tasbih.TasbihPlace
import com.satechdev.rafeeqapp.data.tasbih.TasbihSignal
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.quranArabicStyle
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.ui.style

/**
 * The tasbih: what is read, how many, and the beads. A tap anywhere counts one, and so does
 * pulling a bead past the thumb; pulled the other way it is taken back.
 */
@Composable
fun TasbihScreen() {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val still = reducedMotion()
    val dark = palette.dark
    val feel = remember { TasbihFeel(context) }
    DisposableEffect(Unit) { onDispose { feel.close() } }
    LaunchedEffect(Unit) { BeadBox.openAll(context) }
    val motion = rememberCordMotion(Tasbih.total, still)
    // What was there before a reset, while it can be brought back.
    var before by remember { mutableStateOf<Int?>(null) }
    var beats by remember { mutableIntStateOf(0) }
    val vertical = Tasbih.vertical
    val seen = remember { arrayOf<Any>(Tasbih.dhikr, vertical) }
    LaunchedEffect(Tasbih.dhikr, vertical) {
        if (seen[0] != Tasbih.dhikr) before = null
        if (seen[0] != Tasbih.dhikr || seen[1] != vertical) motion.jump(Tasbih.total)
        seen[0] = Tasbih.dhikr
        seen[1] = vertical
    }

    fun count() {
        before = null
        val signal = Tasbih.count()
        beats++
        motion.follow(Tasbih.total)
        motion.nudge(if (beats % 2 == 0) .55f else -.55f)
        when (signal) {
            TasbihSignal.Tick -> feel.bead()
            TasbihSignal.Set -> { feel.ended(round = false); motion.nudge(1.2f) }
            TasbihSignal.Round -> { feel.ended(round = true); motion.nudge(1.9f); motion.shine() }
        }
    }
    fun takeBack() {
        val left = before
        if (left != null && Tasbih.total == 0) {
            Tasbih.set(left)
            before = null
            motion.follow(left)
            feel.takenBack()
        } else if (Tasbih.takeBack()) {
            motion.follow(Tasbih.total)
            motion.nudge(-.5f)
            feel.takenBack()
        } else {
            feel.stop()
        }
    }
    fun reset() {
        if (Tasbih.total == 0) return feel.stop()
        before = Tasbih.total
        Tasbih.set(0)
        motion.follow(0)
        motion.nudge(-1.4f)
        feel.takenBack()
    }

    val place = Tasbih.place
    val phrase = Tasbih.dhikr.sets(Tasbih.goal).getOrNull(place.set)?.phrase
    val title = tr(phrase?.title ?: R.string.dhikr_free)
    val tint by animateColorAsState(Color(Tasbih.stone.tint), tween(400), label = "tint")
    // Paper by day and night by night, warmed by the stone.
    val base = if (dark) Color(0xFF0E1214) else Color(0xFFFBF9F4)
    val top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val foot = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val rtl = Settings.language.rtl
    val thumbY = if (vertical) .56f else .72f
    val takeBackName = tr(R.string.tasbihTakeBack)
    BoxWithConstraints(Modifier.fillMaxSize().drawBehind { drawRect(Brush.verticalGradient(listOf(base, lerp(base, tint, .2f)))) }) {
        val wide = maxWidth
        TasbihCord(
            Tasbih.dhikr, Tasbih.goal, Tasbih.stone, vertical, if (!vertical) .5f else if (rtl) .24f else .76f, thumbY, top + 34.dp, foot + 68.dp, motion,
            Modifier.fillMaxSize()
                .semantics {
                    contentDescription = title
                    stateDescription = localNumber(place.count)
                    onClick { count(); true }
                    customActions = listOf(CustomAccessibilityAction(takeBackName) { takeBack(); true })
                }
                .cordTouch(vertical, thumbY, motion, ::count, ::takeBack),
        )
        Column {
            AppBar(tr(R.string.tasbih), onBack = nav::pop, ground = Color.Transparent) { HomeButton(Glyph.Tune, tr(R.string.tasbihOptions)) { showTasbihOptions() } }
            if (vertical) Spacer(Modifier.height(44.dp))
            Column(Modifier.width(if (vertical) wide * .58f else wide), horizontalAlignment = Alignment.CenterHorizontally) {
                Words(phrase, title, vertical, still)
                Figure(place, vertical, still)
            }
        }
        Foot(before != null && Tasbih.total == 0, ::takeBack, { nav.push(Route.TasbihInsights) }, ::reset, Modifier.align(Alignment.BottomCenter))
    }
}

internal val TasbihPhrase.title get() = when (this) {
    TasbihPhrase.SubhanAllah -> R.string.dhikr_subhanallah
    TasbihPhrase.Alhamdulillah -> R.string.dhikr_alhamdulillah
    TasbihPhrase.AllahuAkbar -> R.string.dhikr_allahuakbar
    TasbihPhrase.LaHawla -> R.string.dhikr_lahawla
    TasbihPhrase.Kalima -> R.string.dhikr_kalima
}

private val TasbihPhrase?.meaning get() = when (this) {
    TasbihPhrase.SubhanAllah -> R.string.dhikrMeaning_subhanallah
    TasbihPhrase.Alhamdulillah -> R.string.dhikrMeaning_alhamdulillah
    TasbihPhrase.AllahuAkbar -> R.string.dhikrMeaning_allahuakbar
    TasbihPhrase.LaHawla -> R.string.dhikrMeaning_lahawla
    TasbihPhrase.Kalima -> R.string.dhikrMeaning_kalima
    null -> R.string.dhikrMeaning_free
}

/** The phrase in Arabic, its name and its meaning; a tap chooses another. */
@Composable
private fun Words(phrase: TasbihPhrase?, title: String, vertical: Boolean, still: Boolean) {
    AnimatedContent(
        phrase,
        Modifier.fillMaxWidth().pressable({ showTasbihDhikr() }, scale = .97f).height(if (vertical) 206.dp else 156.dp).padding(horizontal = 16.dp),
        transitionSpec = {
            val rise = if (still) 0 else 24
            (fadeIn(tween(300)) + slideInVertically(tween(300)) { rise }) togetherWith (fadeOut(tween(160)) + slideOutVertically(tween(160)) { -rise })
        },
        contentAlignment = Alignment.Center,
        label = "phrase",
    ) { shown ->
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            if (shown != null) Txt(shown.arabic, quranArabicStyle(if (vertical) 31.sp else 38.sp, homeInk, TextAlign.Center).copy(lineHeight = 1.6.em), maxLines = if (vertical) 3 else 2, autoSize = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(if (shown == phrase) title else tr(shown?.title ?: R.string.dhikr_free), homeStyle(19, 21, homeInk, FontWeight.SemiBold), Modifier.weight(1f, fill = false), maxLines = 1, autoSize = true)
                Spacer(Modifier.width(3.dp))
                AppIcon(Glyph.ArrowDown, homeSoft, 20.dp)
            }
            Txt(tr(shown.meaning), homeStyle(15, 16, homeSoft).copy(textAlign = TextAlign.Center), maxLines = 2)
        }
    }
}

/** The count, how many it takes, and how far the round or Tasbih Fatimah's three phrases have come. */
@Composable
private fun Figure(place: TasbihPlace, vertical: Boolean, still: Boolean) {
    val figures = style((if (vertical) 80 else 88).sp, homeInk, FontWeight.Bold, family = AppFonts.sans, lineHeight = 1.1f).merge(tabularFigures)
    AnimatedContent(
        place.count,
        transitionSpec = {
            val up = if (targetState > initialState) 1 else -1
            if (still) fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            else (slideInVertically(spring(.8f, 700f)) { it / 4 * up } + fadeIn(tween(110))) togetherWith (slideOutVertically(tween(120)) { -it / 4 * up } + fadeOut(tween(90)))
        },
        contentAlignment = Alignment.Center,
        label = "count",
    ) { Txt(localNumber(it), figures, maxLines = 1) }
    place.goal?.let { Txt(tr(R.string.tasbihOf, localNumber(it)), homeStyle(17, 18, homeSoft, FontWeight.Medium), maxLines = 1) }
    val sets = Tasbih.dhikr.sets(Tasbih.goal)
    if (sets.size > 1) {
        val color = lerp(Color(Tasbih.stone.tint), if (palette.dark) Color.White else Color.Black, if (palette.dark) .3f else .12f)
        Row(Modifier.padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            sets.forEachIndexed { i, set ->
                val done by animateFloatAsState(if (i < place.set) 1f else if (i > place.set) 0f else place.count.toFloat() / set.count, tween(if (still) 0 else 250), label = "done")
                Box(Modifier.size(46.dp, 5.dp).clip(CircleShape).background(homeInk.copy(alpha = .1f))) { Box(Modifier.fillMaxHeight().width(46.dp * done).background(color)) }
            }
        }
    }
    if (place.round > 1) Txt(tr(R.string.tasbihRound, localNumber(place.round)), homeStyle(14, 15, homeSoft, FontWeight.Medium), Modifier.padding(top = 10.dp), maxLines = 1)
}

/** One bead back (or the count from before a reset), today's and all the counts, and the reset. */
@Composable
private fun Foot(resets: Boolean, takeBack: () -> Unit, insights: () -> Unit, reset: () -> Unit, modifier: Modifier) {
    val shade = if (palette.dark) Color.Transparent else Color.Black.copy(alpha = .35f)
    Row(modifier.navigationBarsPadding().padding(start = HomeSide, end = HomeSide, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        // The arrow points back; the other way when it brings a count again.
        val turned = resets != Settings.language.rtl
        HomeButton(tr(if (resets) R.string.tasbihBring else R.string.tasbihTakeBack), Modifier.size(50.dp), takeBack) {
            Image(painterResource(R.drawable.ic_undo), null, Modifier.size(22.dp).graphicsLayer { scaleX = if (turned) -1f else 1f }, colorFilter = ColorFilter.tint(homeInk))
        }
        Row(
            Modifier.weight(1f, fill = false).widthIn(max = 260.dp).height(50.dp).pressable(insights, scale = .97f).shadow(3.dp, CircleShape, ambientColor = shade, spotColor = shade)
                .background(homeCardColor, CircleShape).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Total(tr(R.string.homeToday), Tasbih.on(0), Modifier.weight(1f))
            Box(Modifier.padding(horizontal = 14.dp).size(1.dp, 22.dp).background(homeLine))
            Total(tr(R.string.insightsTotal), Tasbih.log.total, Modifier.weight(1f))
        }
        HomeButton(Glyph.RestartAlt, tr(R.string.reset), Modifier.size(50.dp), onClick = reset)
    }
}

@Composable
private fun Total(name: String, count: Int, modifier: Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
    Txt(localNumber(count), style(17.sp, homeInk, FontWeight.Bold, family = AppFonts.sans, lineHeight = 1.15f).merge(tabularFigures), maxLines = 1, autoSize = true)
    Txt(name, homeStyle(12, 13, homeSoft), maxLines = 1)
}
