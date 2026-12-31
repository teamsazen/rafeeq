package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.AppLanguage
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.quran.DailyAyah
import com.satechdev.rafeeqapp.data.quran.Editions
import com.satechdev.rafeeqapp.data.quran.QuranStore
import com.satechdev.rafeeqapp.data.quran.SurahNames
import com.satechdev.rafeeqapp.data.quran.withoutBismillah
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import java.time.LocalDate

// ---------- The ayah of the day ----------

private class ShownAyah(val arabic: String, val meaning: String, val script: HomeScript, val surah: String)

/**
 * The ayah of the day: where it is in the Quran and its surah, the Arabic, and its meaning in the
 * translation picked for the reader. A tap reads it in its place;
 * [glow] lights the card for a moment when the notification led here.
 */
@Composable
internal fun DailyAyahCard(date: LocalDate, glow: () -> Float, modifier: Modifier = Modifier) {
    val p = palette
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val language = Settings.language
    val edition = Settings.quranView.translationEditionId
    val pick = remember(date) { DailyAyah.of(date) }
    var shown by remember(pick) { mutableStateOf<ShownAyah?>(null) }
    LaunchedEffect(pick, language, edition) {
        val quran = runCatching { QuranStore.get(context) }.getOrNull() ?: return@LaunchedEffect
        fun show(meaning: String, from: String) {
            val code = from.substringBefore('.').lowercase()
            val script = if (code == "ur") HomeScript.Urdu else if (code in rtlLanguages) HomeScript.RightToLeft else HomeScript.Latin
            val name = if (language == AppLanguage.Urdu) SurahNames.urdu[pick.surah] else quran.surah(pick.surah).englishName
            shown = ShownAyah(quran.ayahs[pick.index].withoutBismillah(), meaning, script, name)
        }
        // The app's own translation until the picked one is here (it may have to be downloaded).
        val own = DailyAyah.edition(language)
        if (edition !in Editions.BUNDLED) DailyAyah.text(context, pick, language)?.let { show(it, own) }
        val picked = DailyAyah.text(context, pick, edition)
        if (picked != null) show(picked, edition) else if (shown == null) DailyAyah.text(context, pick, language)?.let { show(it, own) }
    }
    val accent = p.accent
    Column(
        modifier
            .pressable({ nav.push(Route.QuranReader(surah = pick.surah, ayah = pick.ayah)) })
            .homeCard(light = { accent.copy(alpha = .14f * glow()) })
            .padding(start = 18.dp, top = 15.dp, end = 18.dp, bottom = 17.dp),
    ) {
        Row(Modifier.fillMaxWidth()) {
            Txt("${tr(R.string.quran)} ${localNumber(pick.surah)}:${localNumber(pick.ayah)}", homeStyle(15, 16, accent, FontWeight.SemiBold), Modifier.weight(1f), maxLines = 1)
            Txt(shown?.surah.orEmpty(), homeStyle(15, 16, homeSoft), maxLines = 1)
        }
        Spacer(Modifier.height(12.dp))
        AnimatedContent(shown, transitionSpec = { fadeIn(tween(AppMotion.PAGE)) togetherWith fadeOut(tween(AppMotion.FAST)) }, label = "ayah") { ayah ->
            if (ayah == null) Box(Modifier.fillMaxWidth().height(130.dp)) else Column {
                HomeParagraph(ayah.arabic, HomeScript.Arabic, homeInk)
                HomeParagraph(ayah.meaning, ayah.script, homeSoft)
            }
        }
    }
}
