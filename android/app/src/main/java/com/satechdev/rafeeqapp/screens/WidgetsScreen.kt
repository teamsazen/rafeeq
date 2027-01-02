package com.satechdev.rafeeqapp.screens

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Analytics
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.widgets.WidgetKind
import com.satechdev.rafeeqapp.widgets.Widgets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The home screen's widgets as they look now, each with a way to put it there. */
@Composable
fun WidgetsScreen() {
    val context = LocalContext.current
    val pins = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true
    PushedScreen(tr(R.string.widgets)) {
        item(key = "how") { ListNote(tr(R.string.widgetHow)) }
        WidgetKind.entries.forEach { kind -> item(key = kind.name) { WidgetSample(kind, pins) } }
    }
}

@Composable
private fun WidgetSample(kind: WidgetKind, pins: Boolean) {
    val p = palette
    val context = LocalContext.current
    Column(Modifier.fillMaxWidth()) {
        SectionTitle(tr(kind.title))
        Column(Modifier.fillMaxWidth().homeCard().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                val across = min(maxWidth, kind.across.dp)
                val density = LocalDensity.current.density
                val picture by produceState<ImageBitmap?>(null, kind, across, p.dark, Settings.language, Settings.location, Settings.timeFormat) {
                    value = withContext(Dispatchers.Default) {
                        val w = across.value * density
                        Widgets.picture(context, kind, Widgets.day(), w.toInt(), (w * kind.tall / kind.across).toInt(), p.dark, 24 * density, sample = true).first.asImageBitmap()
                    }
                }
                Box(Modifier.width(across).aspectRatio(kind.across / kind.tall.toFloat())) { picture?.let { Image(it, null, Modifier.fillMaxWidth()) } }
            }
            Spacer(Modifier.height(12.dp))
            Txt(tr(kind.about), homeStyle(15, 17, homeSoft), maxLines = 2)
            if (pins) {
                Spacer(Modifier.height(12.dp))
                Box(
                    Modifier.pressable({ pin(context, kind) }).background(p.accent, RoundedCornerShape(50)).padding(horizontal = 22.dp, vertical = 11.dp),
                    contentAlignment = Alignment.Center,
                ) { Txt(tr(R.string.widgetAdd), homeStyle(16, 18, p.checkForeground, FontWeight.SemiBold), maxLines = 1) }
            }
        }
    }
}

private fun pin(context: Context, kind: WidgetKind) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
    Analytics.event("widget_add_tapped", "widget" to kind.name)
    AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, kind.receiver), null, null)
}
