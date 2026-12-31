package com.satechdev.rafeeqapp.screens

import androidx.compose.runtime.Composable
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.prayer.PrayerCalcMethod
import com.satechdev.rafeeqapp.tr

/*
 * The prayer settings pickers, as the Flutter picker screens in lib/ui/app_home/home: one
 * card per choice, in the Flutter app's order.
 */

@Composable
fun CalculationMethodScreen() = PushedScreen(tr(R.string.calculationMethod)) {
    whiteList("method", inset = TextInset) {
        PrayerCalcMethod.entries.forEach { method ->
            row(method.stored) { PickerTile(tr(method.label), selected = Settings.calcMethod == method) { Settings.setCalcMethod(method) } }
        }
    }
}
