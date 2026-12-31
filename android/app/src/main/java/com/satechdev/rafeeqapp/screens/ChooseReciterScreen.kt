package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.audio.QuranAudio
import com.satechdev.rafeeqapp.data.audio.Reciter
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.tr
import java.text.Collator
import java.util.Locale

/** The photos' heights against their width, one after another, so that no two neighbours end level. */
private val PHOTO_HEIGHTS = floatArrayOf(1.24f, 1f, 1.13f, .95f, 1.3f, 1.08f, 1.26f, 1.04f, 1.18f)

/** The ayah reciters from A to Z, each a photo over a name; choosing one carries on from the same ayah. */
@Composable
fun ChooseReciterScreen() {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val urdu = Settings.language.rtl
    val search = rememberTextFieldState()
    val sorted = remember(urdu) {
        val arabic = Collator.getInstance(Locale.forLanguageTag("ar"))
        if (urdu) Reciter.entries.sortedWith { a, b -> arabic.compare(a.nativeName, b.nativeName) } else Reciter.entries.sortedBy { it.englishName }
    }
    val wanted = search.text.trim().toString()
    val shown = sorted.filter { it.englishName.contains(wanted, ignoreCase = true) || it.nativeName.contains(wanted) }
    Column(Modifier.fillMaxSize().background(homePage)) {
        AppBar(tr(R.string.chooseReciter), onBack = nav::pop)
        SearchField(search, tr(R.string.search))
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (shown.isEmpty()) {
                Txt(tr(R.string.noResultsFound), homeStyle(16, 18, homeSoft), Modifier.padding(top = 48.dp))
                return@Box
            }
            LazyVerticalStaggeredGrid(
                StaggeredGridCells.Adaptive(104.dp),
                Modifier.widthIn(max = 760.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = HomeSide, end = HomeSide, bottom = playerAwareBottom),
                verticalItemSpacing = HomeGap,
                horizontalArrangement = Arrangement.spacedBy(HomeGap),
            ) {
                items(shown, key = { it.identifier }) { reciter ->
                    ReciterCard(
                        reciter, reciter.name(urdu), reciter == QuranAudio.selectedReciter,
                        PHOTO_HEIGHTS[sorted.indexOf(reciter) % PHOTO_HEIGHTS.size], Modifier.animateItem(),
                    ) { playAudio(context) { QuranAudio.chooseReciter(context, reciter) } }
                }
            }
        }
    }
}

private fun Reciter.name(urdu: Boolean) = if (urdu) nativeName else englishName

/** A reciter: the photo to the card's own edges and round corners, the name under it. The chosen one is outlined and ticked. */
@Composable
private fun ReciterCard(reciter: Reciter, name: String, chosen: Boolean, height: Float, modifier: Modifier, onClick: () -> Unit) {
    val p = palette
    val shape = RoundedCornerShape(HomeCorner)
    val edge by animateColorAsState(if (chosen) p.accent else p.accent.copy(alpha = 0f), tween(220), label = "chosen")
    Box(
        modifier
            .fillMaxWidth()
            .semantics { selected = chosen; role = Role.RadioButton }
            .pressable(onClick, scale = .97f)
            .clip(shape)
            .background(homeCardColor)
            .border(2.5.dp, edge, shape),
    ) {
        Column {
            ReciterPicture(reciter, Modifier.fillMaxWidth().aspectRatio(1 / height), p.accent)
            Txt(
                name, homeStyle(15, 17, homeInk, if (chosen) FontWeight.SemiBold else FontWeight.Medium).copy(textAlign = TextAlign.Center),
                Modifier.fillMaxWidth().padding(start = 8.dp, top = 9.dp, end = 8.dp, bottom = 12.dp), maxLines = 3,
            )
        }
        if (chosen) Box(Modifier.align(Alignment.TopEnd).padding(9.dp).size(24.dp).background(p.accent, CircleShape), contentAlignment = Alignment.Center) {
            AppIcon(Glyph.Check, p.checkForeground, 16.dp)
        }
    }
}
