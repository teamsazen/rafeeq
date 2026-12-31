package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.quran.BismillahStyle
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.BismillahCalligraphy
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable

/** How tall each hand stands over a surah, so that all four look the same size. */
internal val BismillahStyle.height: Dp
    get() = when (this) {
        BismillahStyle.Thuluth -> 66.dp
        BismillahStyle.Long -> 44.dp
        BismillahStyle.Nastaleeq -> 86.dp
        BismillahStyle.Script -> 48.dp
    }

internal val BismillahStyle.title: Int
    get() = when (this) {
        BismillahStyle.Thuluth -> R.string.bismillahThuluth
        BismillahStyle.Long -> R.string.bismillahLong
        BismillahStyle.Nastaleeq -> R.string.bismillahNastaleeq
        BismillahStyle.Script -> R.string.bismillahScript
    }

/** Holding a surah's bismillah opens this: the hands it can be written in, changed behind the sheet at a tap. */
fun showBismillahSheet() = Sheets.show {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(tr(R.string.bismillahStyle), homeStyle(20, 25, homeInk, FontWeight.Bold), Modifier.weight(1f), maxLines = 1)
            val close = tr(R.string.shareClose)
            Box(
                Modifier.size(34.dp).pressable(Sheets::close, scale = .9f).background(palette.fill, CircleShape).semantics { contentDescription = close },
                contentAlignment = Alignment.Center,
            ) { AppIcon(Glyph.Close, palette.subtitle, 18.dp) }
        }
        Spacer(Modifier.height(14.dp))
        BismillahChoices()
    }
}

/** The bismillah in every hand, one under the other; also in the view settings. */
@Composable
internal fun BismillahChoices(modifier: Modifier = Modifier) = Column(modifier, Arrangement.spacedBy(8.dp)) {
    val p = palette
    for (hand in BismillahStyle.entries) {
        val chosen = Settings.quranView.bismillah == hand
        val edge by animateColorAsState(if (chosen) p.accent else homeLine, tween(AppMotion.FAST), label = "edge")
        val ground by animateColorAsState(p.accent.copy(alpha = if (chosen) .08f else 0f), tween(AppMotion.FAST), label = "ground")
        val shape = RoundedCornerShape(18.dp)
        Row(
            Modifier.fillMaxWidth().height(84.dp)
                .pressable({ Settings.setQuranView(Settings.quranView.copy(bismillah = hand)) }, scale = .98f)
                .semantics { selected = chosen; role = Role.RadioButton }
                .background(ground, shape).border(if (chosen) 1.5.dp else 1.dp, edge, shape)
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Txt(tr(hand.title), homeStyle(15, 19, if (chosen) p.accent else homeSoft, FontWeight.Medium), Modifier.width(88.dp), maxLines = 1)
            BismillahCalligraphy(if (chosen) nameTone.ink else homeInk.copy(alpha = .8f), Modifier.weight(1f).height(hand.height * .78f), hand)
        }
    }
}
