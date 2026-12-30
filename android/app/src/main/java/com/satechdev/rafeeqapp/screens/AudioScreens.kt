package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.LocalStrings
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.audio.PlaybackScope
import com.satechdev.rafeeqapp.data.audio.QuranAudio
import com.satechdev.rafeeqapp.data.audio.Reciter
import com.satechdev.rafeeqapp.data.audio.SleepTimer
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.localNumber

/** The sleep timer's choices: a while, or the end of the surah or juz; and off, while one is set. */
fun showSleepSheet(scope: PlaybackScope) = Sheets.show {
    SheetHeading(Glyph.Bedtime, tr(R.string.sleepTimer))
    val current = QuranAudio.sleep
    val choices = listOf(15, 30).map { tr(R.string.sleepTimerMinutes, localNumber(it)) to SleepTimer.Minutes(it) } +
        listOf(1, 2).map { LocalStrings.current.getQuantityString(R.plurals.sleepTimerHours, it, localNumber(it)) to SleepTimer.Minutes(it * 60) } +
        (tr(if (scope == PlaybackScope.Juz) R.string.sleepEndOfJuz else R.string.sleepEndOfSurah) to SleepTimer.EndOfSection)
    choices.forEach { (label, timer) ->
        PickerTile(label, selected = current == timer) {
            QuranAudio.setSleepTimer(timer)
            Sheets.close()
        }
        Spacer(Modifier.height(8.dp))
    }
    if (current != null) {
        PickerTile(tr(R.string.sleepTimerOff), selected = false) {
            QuranAudio.setSleepTimer(null)
            Sheets.close()
        }
    }
}

/** How many times each ayah is recited, for learning it by heart. */
fun showRepeatSheet() = Sheets.show {
    SheetHeading(Glyph.RestartAlt, tr(R.string.repeatAyah))
    listOf(1 to tr(R.string.repeatOff), 3 to tr(R.string.repeatTimes, localNumber(3)), 5 to tr(R.string.repeatTimes, localNumber(5)), 0 to tr(R.string.repeatEndless)).forEach { (times, label) ->
        PickerTile(label, selected = QuranAudio.repeats == times) {
            QuranAudio.repeatEach(times)
            Sheets.close()
        }
        Spacer(Modifier.height(8.dp))
    }
}

/** The ayah reciters; choosing one carries on from the same ayah (choose_recitor_screen.dart). */
@Composable
fun ChooseReciterScreen() {
    val context = LocalContext.current
    val urdu = Settings.language.rtl
    val selected = QuranAudio.selectedReciter
    PushedScreen(tr(R.string.chooseReciter)) {
        items(Reciter.entries.size) { i ->
            val reciter = Reciter.entries[i]
            PickerTile(if (urdu) reciter.nativeName else reciter.englishName, selected = reciter == selected) {
                playAudio(context) { QuranAudio.chooseReciter(context, reciter) }
            }
        }
    }
}
