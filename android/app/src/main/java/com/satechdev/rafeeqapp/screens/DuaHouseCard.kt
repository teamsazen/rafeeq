package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.screens.duas.DuaHouse
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable

/** The duas under the khatm: their house, by day or, in the dark theme, by night. */
@Composable
internal fun DuaHouseCard(modifier: Modifier = Modifier) {
    val nav = LocalNavigator.current
    val dark = palette.dark
    val ink = if (dark) Color.White else Color(0xFF1D3A38)
    Box(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.pressable({ nav.push(Route.Duas()) }).height(200.dp).clip(RoundedCornerShape(HomeCorner)).background(DuaHouse.ground(dark)),
    ) {
        Image(painterResource(if (dark) R.drawable.dua_card_night else R.drawable.dua_card_day), null, Modifier.align(Alignment.CenterEnd).width(212.dp).fillMaxHeight(), contentScale = ContentScale.Crop)
        Column(Modifier.fillMaxHeight().padding(start = 16.dp, top = if (Settings.language.rtl) 12.dp else 16.dp, bottom = 16.dp)) {
            Txt(tr(R.string.duas), homeStyle(20, 24, ink, FontWeight.SemiBold), maxLines = 1)
            Spacer(Modifier.height(3.dp))
            Txt(tr(R.string.duasCard), homeStyle(14, 17, ink.copy(alpha = .82f)), Modifier.width(140.dp), maxLines = 3)
            Spacer(Modifier.weight(1f))
            Box(Modifier.height(38.dp).background(Color(0xFF125E5C), CircleShape).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                Txt(tr(R.string.duasOpenHouse), homeStyle(15, 18, Color.White, FontWeight.SemiBold), maxLines = 1)
            }
        }
    }
}
