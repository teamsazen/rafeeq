package com.satechdev.rafeeqapp.screens.duas

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.BarsOver
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Haptics
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.duas.Dua
import com.satechdev.rafeeqapp.data.duas.DuaSource
import com.satechdev.rafeeqapp.data.duas.Duas
import com.satechdev.rafeeqapp.screens.HomeSide
import com.satechdev.rafeeqapp.screens.HeldWords
import com.satechdev.rafeeqapp.screens.LineIcon
import com.satechdev.rafeeqapp.screens.TasbihFeel
import com.satechdev.rafeeqapp.screens.homeStyle
import com.satechdev.rafeeqapp.screens.readerZoom
import com.satechdev.rafeeqapp.screens.rememberReaderZoom
import com.satechdev.rafeeqapp.screens.shareDua
import com.satechdev.rafeeqapp.screens.tabularFigures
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
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val Teal = Color(0xFF125E5C)
private val Cream = Color(0xFFEFE8D9)
private val Ink = Color(0xFF0A3F3B)
private val Words = Color(0xFF2B3431)
private val Faint = Color(0xFF6F6145)

/** The paper's pictures: its upper roll, the sheet between them, and the lower roll. All as wide as the screen. */
private class Paper(val top: ImageBitmap, val sheet: ImageBitmap, val foot: ImageBitmap, val wood: ImageBitmap)

/**
 * A dua on a paper that unrolls from its upper roll. The next one comes when this has been rolled
 * up; a swipe turns to it too. A long one is moved up and down between the hands, and two fingers
 * make the words bigger or smaller.
 */
@Composable
internal fun DuaPaper(duas: List<Dua>, first: Int, onShow: (Dua) -> Unit, onClose: () -> Unit) {
    // Dark wood under it, whatever the theme.
    BarsOver(true)
    val context = LocalContext.current
    val dark = palette.dark
    val urdu = Settings.language.rtl
    val still = reducedMotion()
    val scope = rememberCoroutineScope()
    val feel = remember { TasbihFeel(context) { Haptics.onFirstRun } }
    DisposableEffect(Unit) { onDispose { feel.close() } }
    val paper by produceState<Paper?>(null) { value = Paper(housePicture(context, "paper_top"), housePicture(context, "paper_sheet"), housePicture(context, "paper_foot"), housePicture(context, "wood")) }

    var index by remember { mutableIntStateOf(first) }
    val dua = duas[index]
    val laid = remember { Animatable(0f) }
    val open = remember { Animatable(0f) }
    val scroll = rememberScrollState()
    val held = remember(scroll) { HeldWords(scroll) }
    val zoom = rememberReaderZoom(limits = Duas::limits, save = Duas::zoom, words = held)
    var busy = remember { false }

    suspend fun unroll() {
        open.animateTo(1f, tween(if (still) 0 else 900, easing = CubicBezierEasing(.3f, .1f, .12f, 1f)))
    }
    LaunchedEffect(paper != null) {
        if (paper == null) return@LaunchedEffect
        laid.animateTo(1f, tween(if (still) 0 else 240))
        unroll()
    }
    fun turn(by: Int) {
        val to = index + by
        if (busy || to !in duas.indices) return
        busy = true
        scope.launch {
            open.animateTo(0f, tween(if (still) 0 else 340, easing = FastOutLinearInEasing))
            scroll.scrollTo(0)
            index = to
            onShow(duas[to])
            busy = false
            unroll()
        }
    }
    fun close() {
        if (busy) return
        busy = true
        scope.launch {
            if (!still) open.animateTo(0f, tween(300, easing = FastOutLinearInEasing))
            laid.animateTo(0f, tween(if (still) 0 else 180))
            onClose()
        }
    }
    BackHandler { close() }
    val swiped by rememberUpdatedState { by: Int -> turn(by) }

    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = laid.value }
            // Nothing under it is to be touched.
            .clickable(remember { MutableInteractionSource() }, indication = null) {},
    ) {
        paper?.let { Image(it.wood, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal = HomeSide, vertical = 6.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
                Round(tr(R.string.duasRollUp), ::close) { AppIcon(Glyph.Close, Teal, 21.dp) }
                AnimatedContent(dua, Modifier.weight(1f).padding(horizontal = 8.dp), transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) }, label = "title") {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Txt(it.title(urdu), homeStyle(18, 21, Color.White, FontWeight.SemiBold).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth(), maxLines = 1, autoSize = true)
                        if (duas.size > 1) Txt(tr(R.string.duasPlace, localNumber(duas.indexOf(it) + 1), localNumber(duas.size)), homeStyle(13, 14, Color.White.copy(alpha = .7f)).merge(tabularFigures), maxLines = 1)
                    }
                }
                // As wide as the button across from it, so that the title is in the middle.
                Spacer(Modifier.width(44.dp))
            }
            BoxWithConstraints(
                Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth().clipToBounds().readerZoom(zoom).pointerInput(urdu) {
                    var by = 0f
                    detectHorizontalDragGestures(onDragStart = { by = 0f }, onDragEnd = { if (abs(by) > 56.dp.toPx()) swiped(if ((by < 0) != urdu) 1 else -1) }) { change, x -> change.consume(); by += x }
                },
            ) {
                val room = maxHeight
                val seen = constraints.maxHeight.toFloat()
                // As much of the picture as the rolls take at its top and foot.
                val k = maxWidth / 1170
                with(LocalDensity.current) { held.above = (k * 236).toPx(); held.below = (k * 240).toPx() }
                Column(
                    Modifier.fillMaxSize().layout { words, room ->
                        val its = words.measure(room)
                        if (zoom.holding) Snapshot.withoutReadObservation { held.keep() }
                        layout(its.width, its.height) { its.place(0, 0) }
                    }.verticalScroll(scroll),
                ) {
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = room).drawWithContent {
                            val its = paper ?: return@drawWithContent
                            val dim = if (dark) ColorFilter.tint(Color(0xFFD9D4CB), BlendMode.Modulate) else null
                            val scale = size.width / its.top.width
                            val foot = its.foot.height * scale
                            val least = its.top.height * scale
                            // A long one unrolls as far as is seen, and is open to its end.
                            val whole = if (open.value < 1f) min(size.height, seen + foot) else size.height
                            val end = least + (whole - least) * open.value
                            clipRect(bottom = (end - foot * .5f).coerceAtLeast(least * .5f)) {
                                sheet(its, scale, size.height, dim)
                                this@drawWithContent.drawContent()
                            }
                            picture(its.top, scale, 0f, dim)
                            picture(its.foot, scale, end - foot, dim)
                        },
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(start = k * 146, end = k * 146, top = k * 236, bottom = k * 240),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) { PaperWords(dua, urdu, (Duas.size * zoom.factor).roundToInt() / 100f, feel) }
                    }
                }
            }
            Row(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(start = 14.dp, top = 12.dp, end = 14.dp, bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                val kept = dua.id in Duas.saved
                Round(tr(if (kept) R.string.duasUnsave else R.string.duasSave), { feel.touch(); Duas.save(dua.id, !kept) }, 50) {
                    val fill by animateColorAsState(if (kept) Color(0xFFB5391F) else Color.Transparent, tween(200), label = "heart")
                    AppIcon(Glyph.Favorite, fill, 23.dp)
                    if (!kept) LineIcon(LineIcon.Heart, Teal, 22.dp)
                }
                Round(tr(R.string.share), { shareDua(dua) }, 50) { LineIcon(LineIcon.Share, Teal, 22.dp) }
                val last = index == duas.lastIndex
                Box(Modifier.weight(1f).height(50.dp).pressable({ if (last) close() else turn(1) }, scale = .97f).background(Teal, CircleShape), contentAlignment = Alignment.Center) {
                    Txt(tr(if (last) R.string.duasDone else R.string.duasNext), homeStyle(16, 19, Color.White, FontWeight.SemiBold), maxLines = 1)
                }
            }
        }
    }
}

private fun DrawScope.picture(its: ImageBitmap, scale: Float, y: Float, dim: ColorFilter?) =
    withTransform({ translate(0f, y); scale(scale, scale, Offset.Zero) }) { drawImage(its, colorFilter = dim, filterQuality = FilterQuality.Medium) }

/** The sheet under the upper roll, as long as it is needed: every other piece upside down, so that they meet. */
private fun DrawScope.sheet(its: Paper, scale: Float, tall: Float, dim: ColorFilter?) {
    val piece = its.sheet.height * scale
    var y = its.top.height * scale * .5f
    var flip = false
    while (y < tall - its.foot.height * scale * .3f) {
        withTransform({
            translate(0f, if (flip) y + piece else y)
            scale(scale, if (flip) -scale else scale, Offset.Zero)
        }) { drawImage(its.sheet, colorFilter = dim, filterQuality = FilterQuality.Medium) }
        y += piece - 1
        flip = !flip
    }
}

@Composable
private fun PaperWords(dua: Dua, urdu: Boolean, z: Float, feel: TasbihFeel) {
    val long = dua.arabic.length
    val arabic = (if (long < 90) 33 else if (long < 260) 29 else 26) * z
    val centre = TextAlign.Center
    // Each surah of several is on its own.
    dua.arabic.split('\n').forEachIndexed { i, it ->
        if (i > 0) Spacer(Modifier.height(14.dp))
        Txt(it, quranArabicStyle(arabic.sp, Ink, centre), Modifier.fillMaxWidth())
    }
    if (dua.times > 1) { Spacer(Modifier.height(12.dp)); Times(dua, feel) }
    if (!urdu) {
        Spacer(Modifier.height(14.dp))
        Txt(dua.transliteration, style((15 * z).sp, Faint, family = AppFonts.sans, lineHeight = 1.5f, align = centre).copy(fontStyle = FontStyle.Italic, textDirection = TextDirection.Ltr), Modifier.fillMaxWidth())
    }
    Spacer(Modifier.height(if (urdu) 12.dp else 14.dp))
    val meaning = dua.meaning(urdu)
    if (urdu) Txt(meaning ?: tr(R.string.duasNoUrdu), style(((if (meaning == null) 17 else 22) * z).sp, if (meaning == null) Faint else Words, family = AppFonts.urdu, lineHeight = 1.85f, align = centre), Modifier.fillMaxWidth())
    else Txt(meaning.orEmpty(), style((17 * z).sp, Words, family = AppFonts.sans, lineHeight = 1.5f, align = centre), Modifier.fillMaxWidth())
    val small = homeStyle(13, 16, Faint).copy(textAlign = centre)
    if (!urdu) dua.hint?.let { Spacer(Modifier.height(12.dp)); Txt(it, small.copy(fontSize = 14.sp), Modifier.fillMaxWidth()) }
    Spacer(Modifier.height(14.dp))
    Txt(dua.reference(urdu), small.copy(fontWeight = FontWeight.SemiBold), Modifier.fillMaxWidth())
    dua.note(urdu)?.let { Spacer(Modifier.height(4.dp)); Txt(it, small, Modifier.fillMaxWidth()) }
    if (urdu) dua.source?.let {
        Spacer(Modifier.height(4.dp))
        Txt(tr(when (it) { DuaSource.IslamHouse -> R.string.duasByIslamHouse; DuaSource.Jalandhari -> R.string.duasByJalandhari; DuaSource.HadeethEnc -> R.string.duasByHadeethEnc }), homeStyle(12, 14, Faint.copy(alpha = .85f)).copy(textAlign = centre), Modifier.fillMaxWidth())
    }
}

/** How many times it is said; each tap counts one. */
@Composable
private fun Times(dua: Dua, feel: TasbihFeel) {
    var said by remember(dua.id) { mutableIntStateOf(0) }
    val done = said >= dua.times
    val label = tr(R.string.duasCount)
    val state = tr(R.string.duasPlace, localNumber(said), localNumber(dua.times))
    val fill by animateColorAsState(if (done) Teal else Teal.copy(alpha = .1f), tween(220), label = "said")
    val ink = if (done) Color.White else Teal
    Row(
        Modifier.height(44.dp).pressable({
            if (done) { said = 0; feel.takenBack() } else { said++; if (said == dua.times) feel.ended(round = false) else feel.bead() }
        }, scale = .94f).background(fill, CircleShape).padding(horizontal = 18.dp).semantics { contentDescription = label; stateDescription = state },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (done) AppIcon(Glyph.Check, ink, 18.dp)
        Txt(if (said == 0) tr(R.string.duasTimes, localNumber(dua.times)) else "${localNumber(said)} / ${localNumber(dua.times)}", homeStyle(15, if (said == 0) 18 else 16, ink, FontWeight.SemiBold).merge(tabularFigures), maxLines = 1)
    }
}

@Composable
private fun Round(label: String, onClick: () -> Unit, size: Int = 44, icon: @Composable () -> Unit) = Box(
    Modifier.size(size.dp).pressable(onClick, scale = .9f).background(Cream, CircleShape).semantics { contentDescription = label }, contentAlignment = Alignment.Center,
) { icon() }
