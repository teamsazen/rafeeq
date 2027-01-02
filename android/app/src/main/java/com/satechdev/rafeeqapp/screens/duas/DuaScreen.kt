package com.satechdev.rafeeqapp.screens.duas

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.staggeredgrid.LazyHorizontalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.duas.Dua
import com.satechdev.rafeeqapp.data.duas.DuaBook
import com.satechdev.rafeeqapp.data.duas.DuaPart
import com.satechdev.rafeeqapp.data.duas.Duas
import com.satechdev.rafeeqapp.screens.HomeButton
import com.satechdev.rafeeqapp.screens.HomeSide
import com.satechdev.rafeeqapp.screens.ListRow
import com.satechdev.rafeeqapp.screens.NumberInset
import com.satechdev.rafeeqapp.screens.RowChevron
import com.satechdev.rafeeqapp.screens.RowNumber
import com.satechdev.rafeeqapp.screens.SearchUi
import com.satechdev.rafeeqapp.screens.homeCardColor
import com.satechdev.rafeeqapp.screens.homeInk
import com.satechdev.rafeeqapp.screens.homePage
import com.satechdev.rafeeqapp.screens.homeSoft
import com.satechdev.rafeeqapp.screens.homeStyle
import com.satechdev.rafeeqapp.screens.openAppSearch
import com.satechdev.rafeeqapp.screens.tabularFigures
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** The part made of the duas saved. */
private const val SAVED = "saved"
private val SheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
private val glide = CubicBezierEasing(.45f, 0f, .15f, 1f)

/**
 * The duas in a house: each room holds those said in it, the car those of a journey, the roof those
 * for rain. A tap goes into the room; a dua opens on a paper that unrolls.
 */
@Composable
fun DuaScreen(route: Route.Duas) {
    val nav = LocalNavigator.current
    val dark = palette.dark
    val urdu = Settings.language.rtl
    val still = reducedMotion()
    val scope = rememberCoroutineScope()
    val pictures = rememberHouse(dark)
    val book = Duas.book
    LaunchedEffect(Unit) { Duas.load() }

    var inside by rememberSaveable { mutableStateOf(route.part) }
    var reading by rememberSaveable { mutableStateOf(route.dua) }
    val savedName = tr(R.string.duasSaved)
    // While the camera goes back, the room it leaves is still there.
    var part by remember { mutableStateOf<DuaPart?>(null) }
    fun find(id: String?): DuaPart? = if (id == SAVED) book?.let { b -> DuaPart(SAVED, savedName, savedName, "prayer", Duas.saved.mapNotNull { b[it] }) } else id?.let { book?.part(it) }
    val near = remember { Animatable(if (route.part != null) 1f else 0f) }
    // Asked while composing: every step of the way would otherwise build the screen again.
    val arrived by remember { derivedStateOf { near.value >= 1f } }
    val drive = remember { Animatable(if (still || route.part != null) 1f else 0f) }
    val open = remember { Animatable(0f) }
    val shown = remember { Animatable(0f) }

    LaunchedEffect(book, inside) {
        val to = find(inside)
        if (to != null) part = to
        if (book == null) return@LaunchedEffect
        if (to != null) {
            launch { pictures.enter(to.scene) }
            if (to.id == "home" && !still) launch { delay(620); open.animateTo(1f, tween(900, easing = FastOutSlowInEasing)) }
            if (near.value < 1f) near.animateTo(1f, tween(if (still) 0 else 820, easing = glide))
        } else {
            if (near.value > 0f) near.animateTo(0f, tween(if (still) 0 else 620, easing = glide))
            open.snapTo(0f)
            part = null
        }
    }
    // The theme was changed while in a room.
    LaunchedEffect(pictures) { part?.let { pictures.enter(it.scene) } }
    LaunchedEffect(pictures.house) {
        if (pictures.house == null) return@LaunchedEffect
        launch { shown.animateTo(1f, tween(260)) }
        if (drive.value < 1f) { delay(350); drive.animateTo(1f, tween(1_900, easing = CubicBezierEasing(.12f, .7f, .2f, 1f))) }
    }
    BackHandler(inside != null && reading == null && route.part == null) { inside = null }

    BoxWithConstraints(Modifier.fillMaxSize().background(DuaHouse.ground(dark))) {
        val density = LocalDensity.current
        val w = constraints.maxWidth.toFloat()
        val h = constraints.maxHeight.toFloat()
        val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        val foot = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        val heart = 158.dp + foot
        val roomTall = minOf(maxWidth * .87f, maxHeight * .44f)
        val from = with(density) {
            val top = (status + 50.dp).toPx()
            val end = h - heart.toPx()
            val scale = minOf(w / DuaHouse.WIDE, (end - top) / DuaHouse.TALL)
            HousePlace.on(Offset(0f, DuaHouse.MIDDLE), scale, w / 2, (top + end) / 2)
        }
        val to = part?.let { DuaHouse.rooms.getValue(it.scene) }?.let { view ->
            val tall = with(density) { roomTall.toPx() }
            HousePlace.on(Offset(view.x, view.y), tall / (view.wide * .87f), w / 2, tall / 2 + tall * .03f)
        }
        House(pictures, part?.scene, from, to, near::value, drive::value, open::value, shown::value, Modifier.fillMaxSize().pointerInput(book, from, inside) {
            if (inside != null || book == null) return@pointerInput
            // Anywhere in a room opens it, not only its name.
            detectTapGestures { at ->
                DuaHouse.labels.minBy { (from.at(it.value) - at).getDistance() }.takeIf { (from.at(it.value) - at).getDistance() < from.scale * .95f }?.let { inside = it.key }
            }
        })
        if (part?.id == "rain" && !still) Rain({ ((near.value - .55f) / .45f).coerceIn(0f, 1f) }, dark, Modifier.fillMaxWidth().height(roomTall))

        if (book != null) {
            val now = remember { DuaBook.partAt(LocalTime.now().hour) }
            if (inside == null || !arrived) Box(Modifier.fillMaxSize().graphicsLayer { alpha = (1 - near.value * 4).coerceIn(0f, 1f) * shown.value }, contentAlignment = AbsoluteAlignment.TopLeft) {
                for (id in DuaBook.rooms) {
                    val its = book.part(id) ?: continue
                    val at = from.at(DuaHouse.labels.getValue(id))
                    RoomName(its.name(urdu), its.duas.size, id == now, Modifier.centredAt(at)) { if (inside == null) inside = id }
                }
            }
            // What belongs to no room.
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(heart).graphicsLayer { translationY = near.value.coerceAtMost(.5f) * 2 * size.height }.clip(SheetShape).background(homePage),
            ) {
                Txt(tr(R.string.duasForHeart), homeStyle(17, 20, homeInk, FontWeight.SemiBold), Modifier.padding(start = 18.dp, top = 16.dp, end = 18.dp, bottom = 10.dp), maxLines = 1)
                val others = book.parts.filter { it.id !in DuaBook.rooms }.sortedByDescending { it.id == now }
                LazyHorizontalStaggeredGrid(
                    StaggeredGridCells.Fixed(2), Modifier.fillMaxWidth().height(92.dp), contentPadding = PaddingValues(horizontal = HomeSide),
                    horizontalItemSpacing = 8.dp, verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (Duas.saved.isNotEmpty()) item(key = SAVED) { HeartChip(savedName, Duas.saved.size, false, heart = true) { inside = SAVED } }
                    items(others, key = { it.id }) { HeartChip(it.name(urdu), it.duas.size, it.id == now) { inside = it.id } }
                }
            }
        }

        part?.let { its ->
            // Kept up to date with what is saved.
            val duas = if (its.id == SAVED) find(SAVED)?.duas.orEmpty() else its.duas
            val room = maxHeight - roomTall + 26.dp
            Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(room)
                    .graphicsLayer { translationY = (1 - ((near.value - .25f) / .75f).coerceIn(0f, 1f)) * size.height }.clip(SheetShape).background(homePage),
            ) {
                LazyColumn(Modifier.align(Alignment.CenterHorizontally).widthIn(max = 760.dp).fillMaxSize(), contentPadding = PaddingValues(start = HomeSide, end = HomeSide, bottom = foot + 24.dp)) {
                    item(key = "title") {
                        Row(Modifier.fillMaxWidth().padding(start = 10.dp, top = 18.dp, end = 10.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Txt(its.name(urdu), homeStyle(24, 27, homeInk, FontWeight.Bold), Modifier.weight(1f), maxLines = 1)
                            Txt(localNumber(duas.size), homeStyle(17, 17, homeSoft).merge(tabularFigures), maxLines = 1)
                        }
                    }
                    if (duas.isEmpty()) item(key = "none") { Txt(tr(R.string.duasNoneSaved), homeStyle(16, 18, homeSoft), Modifier.padding(horizontal = 10.dp)) }
                    itemsIndexed(duas, key = { _, d -> d.id }) { i, dua ->
                        ListRow(i == 0, i == duas.lastIndex, NumberInset) { DuaRow(i + 1, dua, urdu) { reading = dua.id } }
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = HomeSide, vertical = 6.dp).heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically) {
            HomeButton(Glyph.ArrowBack, tr(R.string.back), mirrored = true) { if (inside != null && route.part == null) inside = null else nav.pop() }
            Txt(
                tr(R.string.duasAtHome), homeStyle(19, 22, homeInk, FontWeight.SemiBold).copy(textAlign = TextAlign.Center),
                Modifier.weight(1f).graphicsLayer { alpha = (1 - near.value * 4).coerceIn(0f, 1f) }, maxLines = 1,
            )
            HomeButton(Glyph.Search, tr(R.string.search), Modifier.onGloballyPositioned { if (!SearchUi.open) SearchUi.origin = it.boundsInRoot() }) { openAppSearch() }
        }

        val dua = reading?.let { book?.get(it) }
        if (dua != null) {
            val of = part ?: find(inside)
            // One taken out of those saved stays until its paper is closed.
            val all = remember(of?.id, book) { (if (of?.id == SAVED) find(SAVED) else of)?.duas.orEmpty().ifEmpty { listOf(dua) } }
            DuaPaper(all, all.indexOfFirst { it.id == dua.id }.coerceAtLeast(0), onShow = { reading = it.id }) {
                // From search, back goes to what was found.
                if (route.dua != null) scope.launch { nav.pop() } else reading = null
            }
        }
    }
}

/** Centres it on [at], in pixels. */
private fun Modifier.centredAt(at: Offset) = layout { measurable, constraints ->
    val it = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
    layout(it.width, it.height) { it.place((at.x - it.width / 2).toInt(), (at.y - it.height / 2).toInt()) }
}

@Composable
private fun RoomName(name: String, count: Int, now: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = palette
    val ground = if (now) Color(0xFF125E5C) else if (p.dark) Color(0xF01B2224) else Color(0xFFFFFEFA)
    val ink = if (now || p.dark) Color.White else Color(0xFF1D3A38)
    // What the finger finds is taller than what the eye does.
    Box(modifier.heightIn(min = 44.dp).pressable(onClick, scale = .93f).semantics { role = Role.Button }, contentAlignment = Alignment.Center) {
        Row(
            Modifier.shadow(3.dp, CircleShape, ambientColor = Color.Black.copy(alpha = .4f), spotColor = Color.Black.copy(alpha = .4f)).background(ground, CircleShape).padding(horizontal = 11.dp, vertical = if (Settings.language.rtl) 2.dp else 5.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt(name, homeStyle(14, 17, ink, FontWeight.SemiBold), maxLines = 1)
            Spacer(Modifier.width(5.dp))
            Txt(localNumber(count), homeStyle(13, 13, ink.copy(alpha = .62f)).merge(tabularFigures), maxLines = 1)
        }
    }
}

@Composable
private fun HeartChip(name: String, count: Int, now: Boolean, heart: Boolean = false, onClick: () -> Unit) {
    val p = palette
    val ground = if (now) Color(0xFF125E5C) else homeCardColor
    val ink = if (now) Color.White else homeInk
    Row(Modifier.height(42.dp).pressable(onClick, scale = .95f).background(ground, CircleShape).padding(horizontal = 15.dp), verticalAlignment = Alignment.CenterVertically) {
        if (heart) { AppIcon(Glyph.Favorite, p.accent, 16.dp); Spacer(Modifier.width(7.dp)) }
        Txt(name, homeStyle(15, 18, ink, FontWeight.Medium), maxLines = 1)
        Spacer(Modifier.width(6.dp))
        Txt(localNumber(count), homeStyle(14, 14, if (now) ink.copy(alpha = .7f) else homeSoft).merge(tabularFigures), maxLines = 1)
    }
}

@Composable
private fun DuaRow(number: Int, dua: Dua, urdu: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().pressable(onClick).heightIn(min = 56.dp).padding(start = 12.dp, top = 8.dp, end = 14.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RowNumber(number)
        Spacer(Modifier.width(17.dp))
        Txt(dua.title(urdu), homeStyle(17, 19, homeInk), Modifier.weight(1f), maxLines = 2)
        if (dua.times > 1) {
            Spacer(Modifier.width(10.dp))
            Txt("${localNumber(dua.times)}×", homeStyle(15, 15, homeSoft).merge(tabularFigures), maxLines = 1)
        }
        if (dua.id in Duas.saved) { Spacer(Modifier.width(10.dp)); AppIcon(Glyph.Favorite, palette.accent, 16.dp) }
        Spacer(Modifier.width(8.dp))
        RowChevron()
    }
}
