package com.satechdev.rafeeqapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.satechdev.rafeeqapp.data.Analytics
import com.satechdev.rafeeqapp.data.Features
import com.satechdev.rafeeqapp.data.HomeLayout
import com.satechdev.rafeeqapp.data.Insights
import com.satechdev.rafeeqapp.data.LauncherIcon
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.tasbih.Tasbih
import com.satechdev.rafeeqapp.data.fasting.FastTracker
import com.satechdev.rafeeqapp.data.duas.Duas
import com.satechdev.rafeeqapp.data.khatm.Khatm
import com.satechdev.rafeeqapp.data.prayertracker.PrayerTracker
import com.satechdev.rafeeqapp.data.quran.DailyAyah
import com.satechdev.rafeeqapp.data.prayer.Reminders
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.widgets.Widgets

/** The app's one activity. The home screen opens it by its icon's name (LauncherIcon), .MainActivity at first. */
class AppActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        Settings.load(this)
        Analytics.init(this)
        Features.init(this)
        HomeLayout.init(this)
        LauncherIcon.load(this)
        DailyAyah.init(this)
        Insights.init(this)
        Tasbih.init(this)
        PrayerTracker.init(this)
        FastTracker.init(this)
        Khatm.init(this)
        Duas.init(this)
        opened(intent)
        AppFonts.init(this)
        setContent { AppRoot() }
        // Tops up the reminders if anything changed since they were last scheduled (Flutter does this on start too).
        lifecycleScope.launch(Dispatchers.Default) { Reminders.schedule(applicationContext) }
    }

    // Insights counts time in the app while it is on screen.
    override fun onResume() {
        super.onResume()
        Insights.setActive(true)
    }

    override fun onPause() {
        super.onPause()
        Insights.setActive(false)
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) LauncherIcon.apply(this)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        opened(intent)
    }

    /** The ayah of the day's notification opens the app at Home's ayah; the trackers' questions and the widgets open theirs. */
    private fun opened(intent: Intent?) {
        when (intent?.getStringExtra(DailyAyah.OPEN_EXTRA)) {
            DailyAyah.OPEN_VALUE -> DailyAyah.request()
            PrayerTracker.OPEN_VALUE -> PrayerTracker.request()
            FastTracker.OPEN_VALUE -> FastTracker.request()
            null -> return
            else -> Widgets.opened(intent.getStringExtra(DailyAyah.OPEN_EXTRA))
        }
        intent?.removeExtra(DailyAyah.OPEN_EXTRA)
    }
}
