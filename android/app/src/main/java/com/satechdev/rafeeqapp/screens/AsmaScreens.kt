package com.satechdev.rafeeqapp.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.hero
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Reveal
import com.satechdev.rafeeqapp.ui.Spinner
import com.satechdev.rafeeqapp.ui.Swap
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.ui.style
import kotlin.math.absoluteValue
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch


/** The 99 names; null until read. */
@Composable
internal fun rememberAllNames(): List<AsmaName>? {
    val context = LocalContext.current
    var names by remember { mutableStateOf(AsmaStore.cached()) }
    LaunchedEffect(Unit) { if (names == null) names = AsmaStore.get(context) }
    return names
}

// ---------- List ----------

/**
 * Allah's 99 names, one under another on a page of cream paper, and the ones kept in a second
 * tab. A tap opens a name, to go through this list's names from there.
 */
@Composable
fun AsmaListScreen() {
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    val names = rememberAllNames()
    var startTab by rememberSaveable { mutableStateOf(0) }
    val pager = rememberPagerState(startTab) { 2 }
    LaunchedEffect(pager.currentPage) { startTab = pager.currentPage }
    val favourites = Settings.asmaFavourites.filter { it.startsWith("a") }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val focus = LocalFocusManager.current
    fun closeSearch() { searching = false; query = ""; focus.clearFocus() }
    // Back leaves the search first, then the screen.
    BackHandler(searching) { closeSearch() }

    Column(Modifier.fillMaxSize().background(homePage)) {
        SearchAppBar(
            title = tr(R.string.asmaulhusna),
            searching = searching,
            query = query,
            onQuery = { query = it },
            onBack = { if (searching) closeSearch() else nav.pop() },
            onToggle = { if (searching) closeSearch() else searching = true },
        )
        PillTabs(
            listOf(tr(R.string.asmaAll), tr(R.string.asmaTabFavourites) + if (favourites.isEmpty()) "" else "  ${localNumber(favourites.size)}"),
            pager.currentPage,
        ) { scope.launch { pager.animateScrollToPage(it) } }
        if (names == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner(palette.accent, 36.dp, 3.dp) }
            return@Column
        }
        HorizontalPager(pager, Modifier.fillMaxSize(), beyondViewportPageCount = 1) { page ->
            val all = if (page == 0) names else favourites.mapNotNull(AsmaStore::find)
            val list = remember(all, query) { AsmaSearch.search(all, query) }
            when {
                list.isNotEmpty() -> NameList(list, if (page == 0) "all" else "fav")
                query.isNotBlank() -> EmptyState(search = true)
                else -> EmptyState(search = false)
            }
        }
    }
}

/**
 * Title with back and search; search turns the title into a field (sliding in
 * from the search icon's side) and the icon into a cross that closes it.
 */
@Composable
private fun SearchAppBar(title: String, searching: Boolean, query: String, onQuery: (String) -> Unit, onBack: () -> Unit, onToggle: () -> Unit) {
    val p = palette
    val mirror = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1f else 1f
    Row(Modifier.fillMaxWidth().statusBarsPadding().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(56.dp).pressable(onBack, scale = .9f), contentAlignment = Alignment.Center) {
            AppIcon(Glyph.ArrowBack, p.title, 24.dp, Modifier.graphicsLayer { scaleX = mirror })
        }
        AnimatedContent(
            searching,
            Modifier.weight(1f),
            transitionSpec = {
                if (targetState) {
                    (fadeIn(tween(AppMotion.FAST)) + slideInHorizontally(tween(AppMotion.PAGE, easing = AppMotion.easeOut)) { it / 3 }) togetherWith
                        (fadeOut(tween(120)) + slideOutHorizontally(tween(AppMotion.FAST)) { -it / 6 })
                } else {
                    (fadeIn(tween(AppMotion.FAST)) + slideInHorizontally(tween(AppMotion.PAGE, easing = AppMotion.easeOut)) { -it / 6 }) togetherWith
                        (fadeOut(tween(120)) + slideOutHorizontally(tween(AppMotion.FAST)) { it / 3 })
                }
            },
            contentAlignment = Alignment.CenterStart,
            label = "asma-search",
        ) { on ->
            if (!on) {
                Txt(title, style(18.sp, p.title, FontWeight.SemiBold), maxLines = 1)
            } else {
                val focus = remember { FocusRequester() }
                val keyboard = LocalSoftwareKeyboardController.current
                LaunchedEffect(Unit) { focus.requestFocus(); keyboard?.show() }
                Row(
                    Modifier.fillMaxWidth().height(42.dp).clip(RoundedCornerShape(50)).background(homeCardColor).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(Glyph.Search, p.subtitle, 18.dp)
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                        if (query.isEmpty()) Txt(tr(R.string.asmaSearchHint), style(15.sp, p.subtitle), maxLines = 1)
                        BasicTextField(
                            query, onQuery,
                            Modifier.fillMaxWidth().focusRequester(focus),
                            textStyle = style(16.sp, p.title, FontWeight.Medium),
                            singleLine = true,
                            cursorBrush = SolidColor(p.accent),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                        )
                    }
                }
            }
        }
        // Search turns into a cross with a quarter turn.
        Box(Modifier.size(52.dp).pressable(onToggle, scale = .85f), contentAlignment = Alignment.Center) {
            AnimatedContent(
                searching,
                transitionSpec = {
                    (fadeIn(tween(AppMotion.FAST)) + scaleIn(tween(AppMotion.FAST, easing = AppMotion.easeOut), initialScale = .5f)) togetherWith
                        (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = .5f))
                },
                label = "asma-search-icon",
            ) { on ->
                val turn = remember { Animatable(if (on) -90f else 0f) }
                LaunchedEffect(Unit) { turn.animateTo(0f, tween(AppMotion.PAGE, easing = AppMotion.easeOut)) }
                AppIcon(if (on) Glyph.Close else Glyph.Search, p.title, 23.dp, Modifier.graphicsLayer { rotationZ = turn.value })
            }
        }
        Spacer(Modifier.width(4.dp))
    }
}

/** Two or three tabs in a pill; the accent slides to the chosen one. */
@Composable
internal fun PillTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val p = palette
    val at by animateFloatAsState(selected.toFloat(), spring(.85f, 500f), label = "tab")
    val mirror = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    Box(
        Modifier.widthIn(max = 760.dp).fillMaxWidth().padding(start = HomeSide, top = 4.dp, end = HomeSide, bottom = 10.dp)
            .height(46.dp).clip(CircleShape).background(homeCardColor).padding(4.dp),
    ) {
        Box(Modifier.fillMaxWidth(1f / labels.size).fillMaxHeight().graphicsLayer { translationX = size.width * at * mirror }.background(p.accent, CircleShape))
        Row(Modifier.fillMaxSize()) {
            labels.forEachIndexed { i, label ->
                val ink by animateColorAsState(if (i == selected) p.checkForeground else homeInk, tween(AppMotion.FAST), label = "tab-ink")
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                        .selectable(i == selected, remember { MutableInteractionSource() }, null, role = Role.Tab) { onSelect(i) },
                    contentAlignment = Alignment.Center,
                ) { Txt(label, homeStyle(15, 18, ink, FontWeight.SemiBold), maxLines = 1) }
            }
        }
    }
}

/** [hero] keeps each tab's flying names apart, as a name can show in two tabs. */
@Composable
private fun NameList(list: List<AsmaName>, hero: String) {
    val nav = LocalNavigator.current
    val refs = remember(list) { list.map { it.ref } }
    // Only the first screenful plays the entrance, once; scrolling back never replays it.
    val played = remember { mutableSetOf<String>() }
    val state = rememberLazyListState()
    // Coming back from a name that was swiped to: bring its row into view, so it is
    // the one that flies home.
    LaunchedEffect(AsmaFocus.ref, list) {
        val index = list.indexOfFirst { it.ref == AsmaFocus.ref }
        if (index >= 0 && state.layoutInfo.visibleItemsInfo.none { it.index == index && it.offset >= 0 }) state.scrollToItem(index)
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 760.dp).fillMaxSize(),
            state,
            contentPadding = PaddingValues(start = HomeSide, end = HomeSide, bottom = playerAwareBottom),
        ) {
            itemsIndexed(list, key = { _, n -> n.ref }) { index, name ->
                val first = remember(name.ref) { index < 9 && played.add(name.ref) }
                // One card, a row at a time: round at its first row's top and its last row's foot.
                val top = if (index == 0) 28.dp else 0.dp
                val foot = if (index == list.lastIndex) 28.dp else 0.dp
                Box(Modifier.animateItem().clip(RoundedCornerShape(top, top, foot, foot)).background(nameTone.paper)) {
                    val row = @Composable {
                        NameRow(name, "$hero-${name.ref}") {
                            AsmaFocus.ref = name.ref
                            nav.push(Route.AsmaDetail(refs, index, hero))
                        }
                    }
                    if (first) Reveal(40 + index * 35, offset = 16.dp) { row() } else row()
                    if (index > 0) Box(Modifier.padding(horizontal = 14.dp).fillMaxWidth().height(1.dp).background(NameTone.Gold.copy(alpha = .4f)))
                }
            }
        }
    }
}

/** A name's row: its number on a star, its transliteration and meaning, a heart when kept, and the name in Arabic at the end. */
@Composable
private fun NameRow(item: AsmaName, heroKey: String, onOpen: () -> Unit) {
    val tone = nameTone
    val urdu = Settings.language.rtl
    val heart by animateFloatAsState(if (Settings.isAsmaFavourite(item.ref)) 1f else 0f, spring(dampingRatio = .45f, stiffness = 500f), label = "fav")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 86.dp).pressable(onOpen, scale = .98f).padding(start = 14.dp, top = 8.dp, end = 18.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        StarNumber(item.number)
        Spacer(Modifier.width(13.dp))
        Column(Modifier.weight(1f)) {
            Txt(item.transliteration, latinText(18, tone.text), maxLines = 2)
            Txt(item.meaning(urdu), nameText(14, 17, tone.text.copy(alpha = .72f)))
        }
        if (heart > 0f) HeartIcon(tone.label, 15.dp, filled = true, modifier = Modifier.padding(horizontal = 6.dp).graphicsLayer {
            alpha = heart.coerceIn(0f, 1f); scaleX = heart; scaleY = heart
        })
        NameInk(item.name, 46.dp, tone.ink, Modifier.hero(heroKey).size(108.dp, 60.dp))
    }
}

@Composable
private fun EmptyState(search: Boolean) {
    val p = palette
    Reveal {
        Column(
            Modifier.fillMaxWidth().padding(start = 32.dp, end = 32.dp, top = 64.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(Modifier.size(64.dp).clip(CircleShape).background(p.accent.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
                if (search) AppIcon(Glyph.Search, p.accent, 28.dp) else HeartIcon(p.accent, 28.dp, filled = false)
            }
            Spacer(Modifier.height(14.dp))
            Txt(tr(if (search) R.string.asmaNoResults else R.string.asmaFavouritesEmpty), style(17.sp, p.title, FontWeight.Bold, align = TextAlign.Center))
            if (!search) {
                Spacer(Modifier.height(6.dp))
                Txt(tr(R.string.asmaFavouritesHint), style(14.sp, p.subtitle, lineHeight = 1.45f, align = TextAlign.Center))
            }
        }
    }
}

// ---------- A name ----------

/** One name a page, as a page of an old Quran; swipe, or pick from the rail, through the list it was opened from. */
@Composable
fun AsmaDetailScreen(route: Route.AsmaDetail) {
    val nav = LocalNavigator.current
    val p = palette
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val names = rememberAllNames() ?: return
    // Favourites keep their order even if one is removed while open.
    val list = remember(names) { route.refs.mapNotNull(AsmaStore::find) }
    if (list.isEmpty()) return
    val pager = rememberPagerState(route.index.coerceIn(0, list.lastIndex)) { list.size }
    val name = list[pager.currentPage]
    var sharing by remember { mutableStateOf<AsmaName?>(null) }

    LaunchedEffect(pager) {
        snapshotFlow { pager.currentPage }.drop(1).collect { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    }
    LaunchedEffect(pager.settledPage) { AsmaFocus.ref = list[pager.settledPage].ref }

    Column(Modifier.fillMaxSize().background(homePage), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = HomeSide).height(56.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HomeButton(Glyph.ArrowBack, tr(R.string.back), mirrored = true) { nav.pop() }
            Swap(pager.currentPage + 1, Modifier.weight(1f)) {
                Txt(
                    "${localNumber(it)} / ${localNumber(list.size)}",
                    style(17.sp, homeInk, FontWeight.SemiBold, family = AppFonts.sans, align = TextAlign.Center).copy(textDirection = TextDirection.Ltr), Modifier.fillMaxWidth(),
                )
            }
            // As wide as the button, to keep the count in the middle.
            Spacer(Modifier.width(44.dp))
        }
        HorizontalPager(
            pager, Modifier.weight(1f).fillMaxWidth(), key = { list[it].ref },
            contentPadding = PaddingValues(horizontal = HomeSide), pageSpacing = 10.dp, beyondViewportPageCount = 1,
        ) { index ->
            // Pages ease in as they settle: a little smaller while off to the side.
            BoxWithConstraints(
                Modifier.fillMaxSize().padding(vertical = 4.dp).graphicsLayer {
                    val shift = ((pager.currentPage - index) + pager.currentPageOffsetFraction).absoluteValue.coerceIn(0f, 1f)
                    val s = 1f - .06f * shift
                    scaleX = s; scaleY = s
                },
                contentAlignment = Alignment.Center,
            ) {
                // A page of a book: never wider than it is tall.
                val width = minOf(maxWidth, maxHeight, 520.dp).let { if (maxWidth < 520.dp) maxWidth else it }
                val height = minOf(maxHeight, width * 1.52f)
                // Only the page in view flies, so leaving never moves a neighbour's name.
                val flies = if (index == pager.settledPage) Modifier.hero("${route.hero}-${list[index].ref}") else Modifier
                NamePage(list[index], Modifier.size(width, height), name = flies)
            }
        }
        NameRail(list, pager.currentPage) { scope.launch {
            if ((it - pager.currentPage).absoluteValue <= 3) pager.animateScrollToPage(it, animationSpec = tween(AppMotion.PAGE, easing = AppMotion.drawer))
            else pager.scrollToPage(it)
        } }
        val extra = (playerAwareBottom - ScreenBottomPadding).coerceAtLeast(0.dp)
        Row(
            Modifier.widthIn(max = 520.dp).fillMaxWidth().navigationBarsPadding()
                .padding(start = HomeSide, end = HomeSide, top = 4.dp, bottom = 10.dp + extra),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val kept = Settings.isAsmaFavourite(name.ref)
            PillButton(tr(R.string.asmaFavourite), p.accent, homeCardColor, { Settings.toggleAsmaFavourite(name.ref) }, Modifier.weight(1f)) {
                PoppingHeart(kept, p.accent, 20.dp)
            }
            PillButton(tr(R.string.share), p.checkForeground, p.accent, { if (sharing == null) sharing = name }, Modifier.weight(1f)) {
                if (sharing != null) Spinner(p.checkForeground, 18.dp, 2.dp) else AppIcon(Glyph.CupertinoShare, p.checkForeground, 20.dp)
            }
        }
    }
    sharing?.let { NamePicture(it) { sharing = null } }
}

/** The list's names in a row under the page, the one open ringed and kept in the middle. */
@Composable
private fun NameRail(list: List<AsmaName>, current: Int, onPick: (Int) -> Unit) {
    val p = palette
    val tone = nameTone
    val still = reducedMotion()
    val state = rememberLazyListState(current)
    val chip = 68.dp
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        val offset = with(LocalDensity.current) { ((maxWidth - chip) / 2).roundToPx() }
        var placed by remember { mutableStateOf(false) }
        LaunchedEffect(current, offset) {
            val near = state.layoutInfo.visibleItemsInfo.any { it.index == current }
            if (placed && near && !still) state.animateScrollToItem(current, -offset) else state.scrollToItem(current, -offset)
            placed = true
        }
        LazyRow(
            Modifier.fillMaxWidth(), state,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            contentPadding = PaddingValues(horizontal = HomeSide - 5.dp),
        ) {
            itemsIndexed(list, key = { _, n -> n.ref }) { index, name ->
                val ring by animateFloatAsState(if (index == current) 1f else 0f, tween(AppMotion.FAST), label = "ring")
                Box(
                    Modifier.size(chip).pressable({ onPick(index) }, scale = .92f)
                        .semantics { contentDescription = name.transliteration; selected = index == current }
                        .border(2.dp, p.accent.copy(alpha = ring), RoundedCornerShape(21.dp))
                        .padding(5.dp)
                        .border(1.dp, NameTone.Gold.copy(alpha = .53f), RoundedCornerShape(16.dp))
                        .background(tone.paper, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) { NameInk(name.name, 30.dp, tone.ink, Modifier.size(44.dp, 38.dp)) }
            }
        }
    }
}

/** The page as a picture of its own, drawn unseen and then handed to the share sheet; [done] once it is there. */
@Composable
private fun NamePicture(item: AsmaName, done: () -> Unit) {
    val context = LocalContext.current
    val layer = rememberGraphicsLayer()
    // 1080 pixels across, whatever the phone's own density and text size.
    CompositionLocalProvider(LocalDensity provides Density(1080f / 373f, 1f)) {
        NamePage(
            item,
            Modifier
                .layout { measurable, _ ->
                    val picture = measurable.measure(Constraints.fixed(1080, 1350))
                    layout(0, 0) { picture.place(0, 0) }
                }
                .drawWithContent { layer.record(IntSize(1080, 1350)) { this@drawWithContent.drawContent() } },
            corner = 0.dp,
        )
    }
    LaunchedEffect(item) {
        withFrameNanos { }
        while (layer.size == IntSize.Zero) withFrameNanos { }
        runCatching { sharePicture(context, layer.toImageBitmap().asAndroidBitmap()) }
        done()
    }
}

// ---------- Pieces ----------

/** The icon fonts are cut to the glyphs in use and have no heart, so it is drawn. */
@Composable
private fun HeartIcon(color: Color, size: Dp, filled: Boolean, modifier: Modifier = Modifier) {
    Canvas(modifier.size(size)) {
        val path = heartPath(this.size)
        if (filled) drawPath(path, color, style = Fill) else drawPath(path, color, style = Stroke(this.size.width * .09f))
    }
}

private fun heartPath(s: Size) = Path().apply {
    fun x(v: Float) = v * s.width
    fun y(v: Float) = v * s.height
    moveTo(x(.5f), y(.88f))
    cubicTo(x(.18f), y(.64f), x(.04f), y(.47f), x(.04f), y(.31f))
    cubicTo(x(.04f), y(.17f), x(.15f), y(.07f), x(.28f), y(.07f))
    cubicTo(x(.37f), y(.07f), x(.45f), y(.12f), x(.5f), y(.2f))
    cubicTo(x(.55f), y(.12f), x(.63f), y(.07f), x(.72f), y(.07f))
    cubicTo(x(.85f), y(.07f), x(.96f), y(.17f), x(.96f), y(.31f))
    cubicTo(x(.96f), y(.47f), x(.82f), y(.64f), x(.5f), y(.88f))
    close()
}

/** An outlined heart that fills with a little overshoot when a name is kept. */
@Composable
private fun PoppingHeart(kept: Boolean, color: Color, size: Dp) {
    val pop by animateFloatAsState(if (kept) 1f else 0f, spring(dampingRatio = .4f, stiffness = 600f), label = "heart-pop")
    Box(contentAlignment = Alignment.Center) {
        HeartIcon(color, size, filled = false, modifier = Modifier.graphicsLayer { alpha = 1f - pop.coerceIn(0f, 1f) })
        HeartIcon(color, size, filled = true, modifier = Modifier.graphicsLayer { scaleX = pop; scaleY = pop })
    }
}

/** Keeps a name, with a tap that is felt. */
@Composable
internal fun HeartButton(kept: Boolean, color: Color, onToggle: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    val label = tr(R.string.asmaFavourite)
    Box(
        Modifier.size(44.dp).pressable({
            haptics.performHapticFeedback(if (kept) HapticFeedbackType.TextHandleMove else HapticFeedbackType.LongPress)
            onToggle()
        }, scale = .85f).semantics { contentDescription = label; selected = kept },
        contentAlignment = Alignment.Center,
    ) { PoppingHeart(kept, color, 20.dp) }
}

/** One of the two buttons under a name's page. */
@Composable
private fun PillButton(label: String, ink: Color, fill: Color, onClick: () -> Unit, modifier: Modifier, icon: @Composable () -> Unit) {
    val haptics = LocalHapticFeedback.current
    Row(
        modifier.height(52.dp).pressable({ haptics.performHapticFeedback(HapticFeedbackType.VirtualKey); onClick() }, scale = .96f).clip(CircleShape).background(fill).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        icon()
        Txt(label, homeStyle(16, 19, ink, FontWeight.SemiBold), maxLines = 1)
    }
}
