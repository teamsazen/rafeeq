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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.khatm.Khatm
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.style

private val Night = Color(0xFF150B07)

/** The khatm under Explore: the Mushaf on its stand, and how far it has been read. */
@Composable
internal fun KhatmCard(modifier: Modifier = Modifier) {
    val nav = LocalNavigator.current
    val rtl = Settings.language.rtl
    LaunchedEffect(Unit) { Khatm.load() }
    Box(
        modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.pressable({ nav.push(Route.Khatm) }).height(172.dp).clip(RoundedCornerShape(HomeCorner)).background(Night),
    ) {
        // At the far side, going into the dark under the words. Never mirrored: it has writing.
        Image(
            painterResource(R.drawable.khatm_book), null,
            Modifier.align(Alignment.CenterEnd).width(244.dp).fillMaxHeight().drawWithContent {
                drawContent()
                val fade = arrayOf(0f to Night, .25f to Night.copy(alpha = .55f), .5f to Color.Transparent)
                drawRect(if (rtl) Brush.horizontalGradient(*fade, startX = size.width, endX = 0f) else Brush.horizontalGradient(*fade))
            },
            contentScale = ContentScale.Crop,
        )
        Txt(tr(R.string.khatm), homeStyle(20, 22, Color.White, FontWeight.SemiBold), Modifier.padding(16.dp), maxLines = 1)
        Column(Modifier.fillMaxHeight().padding(start = 16.dp, top = if (rtl) 46.dp else 42.dp, bottom = 16.dp).width(if (Khatm.started) 136.dp else 150.dp)) {
            val soft = homeStyle(14, 16, Color.White.copy(alpha = .8f)).merge(tabularFigures)
            if (Khatm.started) {
                Txt("${tr(R.string.juz)} ${localNumber(Khatm.juz)}", soft, maxLines = 1)
                Txt(tr(R.string.khatmPageOf, localNumber(Khatm.marker), localNumber(548)), soft, maxLines = 1)
                Spacer(Modifier.weight(1f))
                Txt("${(Khatm.log.share * 100).toInt()}%", style(30.sp, Color.White, FontWeight.SemiBold, family = AppFonts.sans, lineHeight = 1.15f).merge(tabularFigures), maxLines = 1)
                Spacer(Modifier.height(6.dp))
                HomeProgressBar(Khatm.log.share, 7.dp, KhatmGold, Color.White.copy(alpha = .2f))
            } else {
                Txt(tr(R.string.khatmCardNew), soft, maxLines = 3)
                Spacer(Modifier.weight(1f))
                Box(Modifier.height(38.dp).background(KhatmGold, CircleShape).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) {
                    Txt(tr(R.string.khatmStart), homeStyle(15, 17, KhatmInk, FontWeight.SemiBold), maxLines = 1)
                }
            }
        }
    }
}
