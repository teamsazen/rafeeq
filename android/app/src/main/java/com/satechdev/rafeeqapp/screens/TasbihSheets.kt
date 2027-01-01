package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.tasbih.BeadStone
import com.satechdev.rafeeqapp.data.tasbih.Tasbih
import com.satechdev.rafeeqapp.data.tasbih.TasbihDhikr
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppSwitch
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.quranArabicStyle

@Composable
private fun SheetTitle(text: String) {
    Txt(text, homeStyle(21, 24, homeInk, FontWeight.Bold).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth())
    Spacer(Modifier.height(14.dp))
}

/** What to read: each dhikr in Arabic with its name and how many make a round. */
internal fun showTasbihDhikr() = Sheets.show {
    SheetTitle(tr(R.string.tasbihChoose))
    WhiteList {
        TasbihDhikr.entries.forEach { dhikr ->
            row(dhikr.id) {
                val chosen = dhikr == Tasbih.dhikr
                Row(
                    Modifier.fillMaxWidth().background(palette.accent.copy(alpha = if (chosen) .12f else 0f)).pressable({ Tasbih.choose(dhikr); Sheets.close() })
                        .semantics { selected = chosen }.heightIn(min = 68.dp).padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Txt(tr(dhikr.phrase?.title ?: if (dhikr == TasbihDhikr.Free) R.string.dhikr_free else R.string.dhikr_fatimah), homeStyle(17, 19, homeInk, FontWeight.SemiBold))
                        Txt(
                            when (dhikr) {
                                TasbihDhikr.Free -> tr(R.string.dhikrMeaning_free)
                                TasbihDhikr.Fatimah -> tr(R.string.tasbihFatimahSets, localNumber(33), localNumber(33), localNumber(34))
                                else -> tr(R.string.tasbihTimes, localNumber(Tasbih.goal(dhikr)))
                            },
                            homeStyle(14, 15, homeSoft),
                        )
                    }
                    dhikr.phrase?.let { Txt(it.arabic, quranArabicStyle(22.sp, homeInk, TextAlign.End).copy(lineHeight = 1.5.em), Modifier.padding(start = 10.dp).widthIn(max = 190.dp), maxLines = 2) }
                }
            }
        }
    }
}

/** The tasbih's own settings: how many make a round, the beads, which way they hang, and their feel. */
internal fun showTasbihOptions() = Sheets.show {
    SheetTitle(tr(R.string.tasbihOptions))
    if (Tasbih.dhikr.hasGoal) {
        Heading(tr(R.string.tasbihGoal))
        Goal()
    }
    Heading(tr(R.string.tasbihBeads))
    Column(Modifier.homeCard().padding(horizontal = 6.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BeadStone.entries.chunked(5).forEach { five -> Row(Modifier.fillMaxWidth()) { five.forEach { Stone(it, Modifier.weight(1f)) } } }
    }
    Heading(tr(R.string.tasbihDirection))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(false to R.string.tasbihAcross, true to R.string.tasbihDown).forEach { (down, name) -> Chip(Tasbih.vertical == down, { Tasbih.hang(down) }) { ink -> Txt(tr(name), homeStyle(17, 18, ink, FontWeight.SemiBold), maxLines = 1) } }
    }
    Spacer(Modifier.height(16.dp))
    Row(Modifier.homeCard().padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Txt(tr(R.string.tasbihFeel), homeStyle(17, 19, homeInk))
            Txt(tr(R.string.tasbihFeelNote), homeStyle(14, 15, homeSoft))
        }
        AppSwitch(Tasbih.haptics) { Tasbih.feel(it) }
    }
}

@Composable
private fun Heading(text: String) = Txt(text, homeStyle(15, 17, homeSoft, FontWeight.Medium), Modifier.fillMaxWidth().padding(start = 16.dp, top = 16.dp, bottom = 8.dp))

@Composable
private fun RowScope.Chip(chosen: Boolean, onClick: (() -> Unit)?, content: @Composable (Color) -> Unit) = Box(
    Modifier.weight(1f).height(48.dp).then(if (onClick != null) Modifier.pressable(onClick, scale = .96f) else Modifier)
        .background(if (chosen) palette.accent else homeCardColor, CircleShape).semantics { selected = chosen },
    contentAlignment = Alignment.Center,
) { content(if (chosen) palette.checkForeground else homeInk) }

/** 33, 100 or the person's own number. */
@Composable
private fun Goal() {
    val focus = LocalFocusManager.current
    var own by remember { mutableStateOf(if (Tasbih.goal == 33 || Tasbih.goal == 100) "" else Tasbih.goal.toString()) }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf(33, 100).forEach { count ->
            Chip(own.isEmpty() && Tasbih.goal == count, { focus.clearFocus(); own = ""; Tasbih.aim(count) }) { ink -> Txt(localNumber(count), homeStyle(17, 18, ink, FontWeight.SemiBold)) }
        }
        Chip(own.isNotEmpty(), null) { ink ->
            BasicTextField(
                own,
                { typed ->
                    own = typed.filter { it in '0'..'9' }.take(4)
                    own.toIntOrNull()?.takeIf { it > 0 }?.let(Tasbih::aim)
                },
                Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                textStyle = homeStyle(17, 18, ink, FontWeight.SemiBold).copy(textAlign = TextAlign.Center),
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                cursorBrush = SolidColor(ink),
                decorationBox = { field ->
                    Box(contentAlignment = Alignment.Center) {
                        if (own.isEmpty()) Txt(tr(R.string.tasbihOwn), homeStyle(16, 17, homeSoft), maxLines = 1)
                        field()
                    }
                },
            )
        }
    }
}

@Composable
private fun Stone(stone: BeadStone, modifier: Modifier) {
    val chosen = Tasbih.stone == stone
    val context = LocalContext.current
    Column(modifier.pressable({ Tasbih.choose(stone) }, scale = .92f).semantics { selected = chosen }, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(52.dp).then(if (chosen) Modifier.border(2.5.dp, palette.accent, CircleShape) else Modifier), contentAlignment = Alignment.Center) {
            Image(BeadBox.of(context, stone)[0], null, Modifier.size(42.dp))
        }
        Txt(tr(stone.title), homeStyle(12, 13, homeInk, if (chosen) FontWeight.SemiBold else FontWeight.Normal).copy(textAlign = TextAlign.Center), Modifier.padding(top = 5.dp), maxLines = 1, autoSize = true)
    }
}

private val BeadStone.title get() = when (this) {
    BeadStone.Amber -> R.string.bead_amber
    BeadStone.Jade -> R.string.bead_jade
    BeadStone.Lapis -> R.string.bead_lapis
    BeadStone.Carnelian -> R.string.bead_carnelian
    BeadStone.Turquoise -> R.string.bead_turquoise
    BeadStone.Tiger -> R.string.bead_tiger
    BeadStone.Rose -> R.string.bead_rose
    BeadStone.Pearl -> R.string.bead_pearl
    BeadStone.Onyx -> R.string.bead_onyx
    BeadStone.Olive -> R.string.bead_olive
}
