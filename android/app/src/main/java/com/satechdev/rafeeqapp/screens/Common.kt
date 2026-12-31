package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.LazyListState
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppSwitch
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.data.search.SearchText
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextDirection
import com.satechdev.rafeeqapp.ui.AppFonts

/** Room for the bottom bar under a tab's list (Flutter's navigationScreenBottomPadding). */
val TabBottomPadding = 128.dp

/** Room under a pushed screen's list (Flutter's standardScreenBottomPadding). */
val ScreenBottomPadding = 60.dp

/** A screen's header: a round way back when [onBack] is set, the title, and what the screen adds at the end. */
@Composable
fun AppBar(title: String, onBack: (() -> Unit)? = null, ground: Color = homePage, ink: Color = homeInk, actions: @Composable RowScope.() -> Unit = {}) {
    Row(
        Modifier.fillMaxWidth().background(ground).statusBarsPadding().padding(horizontal = HomeSide, vertical = 6.dp).heightIn(min = 44.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) HomeButton(Glyph.ArrowBack, tr(R.string.back), mirrored = true, onClick = onBack)
        Txt(
            title, homeStyle(if (onBack != null) 18 else 26, if (onBack != null) 21 else 28, ink, if (onBack != null) FontWeight.SemiBold else FontWeight.Bold),
            Modifier.weight(1f).padding(start = if (onBack != null) 12.dp else 8.dp, end = 8.dp), maxLines = 1, autoSize = true,
        )
        actions()
    }
}

/** A pushed screen: its header with a way back, then a centred list at most 760 wide. */
@Composable
fun PushedScreen(title: String, actions: @Composable RowScope.() -> Unit = {}, content: LazyListScope.() -> Unit) {
    val nav = LocalNavigator.current
    Column(Modifier.fillMaxSize().background(homePage)) {
        AppBar(title, onBack = nav::pop, actions = actions)
        CenteredList(bottom = playerAwareBottom, content = content)
    }
}

@Composable
fun CenteredList(
    bottom: Dp,
    spacing: Dp = 0.dp,
    modifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    content: LazyListScope.() -> Unit,
) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 760.dp).fillMaxSize(),
            state = state,
            contentPadding = PaddingValues(start = HomeSide, top = 6.dp, end = HomeSide, bottom = bottom),
            verticalArrangement = Arrangement.spacedBy(spacing),
            content = content,
        )
    }
}

// ---------- White lists ----------

/** The rows of a white list, in order. */
internal class ListRows {
    internal val all = mutableListOf<Pair<String, @Composable () -> Unit>>()
    fun row(key: String, content: @Composable () -> Unit) { all += key to content }
}

/** How far in a list's lines start: past a row's icon, or at its text when it has none. */
internal val IconInset = 53.dp
internal val TextInset = 16.dp

/** A row's part of the white list it is in: round at the [first] row's top and the [last] one's foot, a fine line above the others. */
@Composable
internal fun ListRow(first: Boolean, last: Boolean, inset: Dp = TextInset, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val top = if (first) HomeCorner else 0.dp
    val foot = if (last) HomeCorner else 0.dp
    Box(modifier.fillMaxWidth().clip(RoundedCornerShape(top, top, foot, foot)).background(homeCardColor)) {
        content()
        if (!first) Box(Modifier.padding(start = inset).fillMaxWidth().height(1.dp).background(homeLine))
    }
}

/** A white list in a lazy one, a row to an item; [key] sets its rows apart from the other lists'. */
internal fun LazyListScope.whiteList(key: String, inset: Dp = IconInset, build: ListRows.() -> Unit) {
    val rows = ListRows().apply(build).all
    rows.forEachIndexed { i, (id, content) ->
        item(key = "$key-$id") { ListRow(i == 0, i == rows.lastIndex, inset, content = content) }
    }
}

/** The same, all at once: for sheets and short pages. */
@Composable
internal fun WhiteList(modifier: Modifier = Modifier, inset: Dp = TextInset, build: ListRows.() -> Unit) {
    val rows = ListRows().apply(build).all
    Column(modifier.fillMaxWidth()) {
        rows.forEachIndexed { i, (id, content) -> androidx.compose.runtime.key(id) { ListRow(i == 0, i == rows.lastIndex, inset, content = content) } }
    }
}

/** The title over a white list. */
@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Txt(text, homeStyle(15, 18, homeSoft, FontWeight.SemiBold), modifier.padding(start = 16.dp, top = 22.dp, end = 16.dp, bottom = 9.dp), maxLines = 1)
}

/** The same in a lazy list. */
internal fun LazyListScope.listTitle(key: String, text: @Composable () -> String) = item(key = key) { SectionTitle(text()) }

/** A line under a white list that explains it. */
@Composable
internal fun ListNote(text: String) {
    Txt(text, homeStyle(14, 16, homeSoft).copy(lineHeight = if (Settings.language.rtl) 1.7.em else 1.4.em), Modifier.padding(start = 16.dp, top = 9.dp, end = 16.dp))
}

/** The chevron at the end of a row that opens something. */
@Composable
internal fun RowChevron(color: Color = homeSoft.copy(alpha = .45f)) =
    AppIcon(Glyph.CupertinoChevronForward, color, 15.dp, Modifier.graphicsLayer { scaleX = if (Settings.language.rtl) -1f else 1f })

/** The mark of the chosen one of a list. */
@Composable
internal fun CheckDisc(modifier: Modifier = Modifier) = Box(modifier.size(24.dp).background(palette.accent, CircleShape), contentAlignment = Alignment.Center) {
    AppIcon(Glyph.CheckMark, palette.checkForeground, 15.dp)
}

/** Where the lines of a numbered list start. */
internal val NumberInset = 61.dp

/** A surah's or juz's number at the start of its row. */
@Composable
internal fun RowNumber(number: Int) = Box(Modifier.width(32.dp), contentAlignment = Alignment.Center) {
    Txt(localNumber(number), homeStyle(16, 17, palette.accent, FontWeight.SemiBold).merge(tabularFigures), maxLines = 1)
}

/** A row of a white list: an icon, a title, a line under it, and at the end its [value], a switch or a chevron. */
@Composable
fun SettingsCard(
    icon: Glyph?,
    title: String,
    subtitle: String? = null,
    switch: Boolean? = null,
    foreground: Color? = null,
    /** A brand's own mark (a vector drawable), drawn in place of [icon] in the same tint. */
    @DrawableRes mark: Int? = null,
    /** Draws [mark] in its own colours instead (as bVoir's V, or the app's icon). */
    markColors: Boolean = false,
    /** Draws [mark] in this colour instead of the icon's (Sazen's S in black, or white in the dark). */
    markTint: Color? = null,
    /** What is chosen now, at the end of the row. */
    value: String? = null,
    supporting: (@Composable () -> Unit)? = null,
    /** Its switch shows its state but can't be changed: dimmed, and taps do nothing. */
    locked: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val p = palette
    Row(
        Modifier.fillMaxWidth().pressable(onClick).heightIn(min = 54.dp).padding(start = 16.dp, top = 10.dp, end = 14.dp, bottom = 10.dp),
        // By the title when there is more under it than a line.
        verticalAlignment = if (supporting != null) Alignment.Top else Alignment.CenterVertically,
    ) {
        if (icon != null || mark != null) {
            Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) {
                if (mark != null) {
                    androidx.compose.foundation.Image(painterResource(mark), null, Modifier.size(if (markColors) 23.dp else 21.dp).clip(RoundedCornerShape(if (markColors) 5.5.dp else 0.dp)), colorFilter = if (markColors) null else ColorFilter.tint(markTint ?: foreground ?: p.accent))
                } else if (icon != null) {
                    AppIcon(icon, foreground ?: p.accent, 22.dp)
                }
            }
            Spacer(Modifier.width(13.dp))
        }
        Column(Modifier.weight(1f)) {
            Txt(title, homeStyle(17, 19, foreground ?: homeInk), maxLines = 2)
            if (subtitle != null) {
                Spacer(Modifier.height(1.dp))
                Txt(subtitle, homeStyle(14, 15, homeSoft).forWords(subtitle), Modifier.fillMaxWidth())
            }
            if (supporting != null) {
                Spacer(Modifier.height(8.dp))
                supporting()
            }
        }
        if (value != null) {
            Spacer(Modifier.width(12.dp))
            Txt(value, homeStyle(16, 17, homeSoft).forWords(value).copy(textAlign = TextAlign.End), Modifier.widthIn(max = 190.dp), maxLines = 1, autoSize = true)
        }
        if (switch != null) {
            Spacer(Modifier.width(12.dp))
            if (locked) {
                Box(Modifier.graphicsLayer { alpha = .45f }) { AppSwitch(switch) {} }
            } else {
                AppSwitch(switch) { onClick?.invoke() }
            }
        } else if (onClick != null && foreground == null) {
            Spacer(Modifier.width(8.dp))
            RowChevron()
        }
    }
}

/** [style] for words that may have no Urdu in them, as a place's or a phone's: in the English font, and from its own side. */
internal fun TextStyle.forWords(text: String) =
    if (SearchText.hasArabic(text)) this else copy(fontFamily = AppFonts.sans, fontSize = fontSize * .94f, textDirection = TextDirection.Ltr, textAlign = if (Settings.language.rtl) TextAlign.Right else TextAlign.Left)

/** A choice in a white list (theme, language, methods): its check pops in on a spring when it is picked. */
@Composable
fun PickerTile(title: String, selected: Boolean, subtitle: String? = null, lead: (@Composable () -> Unit)? = null, onClick: () -> Unit) {
    val still = reducedMotion()
    val check by animateFloatAsState(
        if (selected) 1f else 0f,
        if (still) tween(0) else spring(dampingRatio = .55f, stiffness = Spring.StiffnessMedium),
        label = "check",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .semantics { this.selected = selected; role = Role.RadioButton }
            .pressable(onClick)
            .heightIn(min = 54.dp)
            .padding(start = 16.dp, top = 9.dp, end = 14.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (lead != null) {
            lead()
            Spacer(Modifier.width(13.dp))
        }
        Column(Modifier.weight(1f)) {
            Txt(title, homeStyle(17, 19, homeInk, if (selected) FontWeight.SemiBold else FontWeight.Normal).forWords(title), Modifier.fillMaxWidth(), maxLines = 2)
            if (subtitle != null) {
                Spacer(Modifier.height(1.dp))
                Txt(subtitle, homeStyle(14, 15, homeSoft), maxLines = 1)
            }
        }
        Spacer(Modifier.width(12.dp))
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
            if (check > 0.01f) CheckDisc(Modifier.graphicsLayer { scaleX = check; scaleY = check; alpha = check.coerceIn(0f, 1f) })
        }
    }
}

/** Space for the gesture bar under a list that has no bottom bar. */
@Composable
fun NavigationBarSpace() = Spacer(Modifier.navigationBarsPadding())
