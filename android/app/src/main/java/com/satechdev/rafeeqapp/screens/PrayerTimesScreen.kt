package com.satechdev.rafeeqapp.screens

import androidx.compose.runtime.rememberCoroutineScope

import com.satechdev.rafeeqapp.data.LauncherIcon
import com.satechdev.rafeeqapp.data.prayer.DayTime
import com.satechdev.rafeeqapp.data.prayer.formatDayTime
import com.satechdev.rafeeqapp.data.prayer.isRamadan
import com.satechdev.rafeeqapp.data.prayer.times

import com.satechdev.rafeeqapp.ui.Sheets
import androidx.compose.ui.graphics.lerp
import com.satechdev.rafeeqapp.data.quran.DailyAyah
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings as AndroidSettings
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.AppLanguage
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.prayer.NotifKey
import com.satechdev.rafeeqapp.data.prayer.NotificationTiming
import com.satechdev.rafeeqapp.data.prayer.PrayerDay
import com.satechdev.rafeeqapp.data.prayer.Reminders
import com.satechdev.rafeeqapp.data.prayer.formatTime
import com.satechdev.rafeeqapp.data.prayer.local
import com.satechdev.rafeeqapp.hero
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.AppSwitch
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.delay
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import com.satechdev.rafeeqapp.data.prayer.DayTimeEntry
import com.satechdev.rafeeqapp.data.prayer.NotificationSound
import com.satechdev.rafeeqapp.data.prayer.PrayerTimes
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import com.satechdev.rafeeqapp.ui.hijriShort
import com.satechdev.rafeeqapp.data.prayer.UserLocation

/**
 * The day's times with their reminders: the sky with the sun or the moon where it is now over
 * them, what is on and what is next, then the five prayers with sunrise, noon and sunset (each a
 * span) between them, Tahajjud, and Suhoor and Iftar in Ramadan, all in one list. The arrows, or
 * a swipe, turn to other days. A tap opens a time's reminder.
 */
@Composable
fun PrayerTimesScreen() {
    val nav = LocalNavigator.current
    val location = Settings.location
    Column(Modifier.fillMaxSize().background(homePage)) {
        AppBar(tr(R.string.prayerTimes), onBack = nav::pop) {
            LocationPill(location?.city?.takeIf { it.isNotBlank() } ?: location?.country ?: tr(R.string.locationNotSet)) { showLocationSheet(nav) }
        }
        CenteredList(bottom = ScreenBottomPadding) {
            if (location == null) {
                item(key = "no-location") { NoLocation { showLocationSheet(nav) } }
            } else {
                item(key = "content") { PrayerTimesContent() }
            }
        }
    }
}

@Composable
private fun NoLocation(onClick: () -> Unit) {
    val p = palette
    Column(
        Modifier.homeCard().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        AppIcon(Glyph.LocationOff, p.accent, 38.dp)
        Spacer(Modifier.height(12.dp))
        Txt(tr(R.string.locationRequiredTitle), homeStyle(20, 22, homeInk, FontWeight.Bold).copy(textAlign = TextAlign.Center))
        Spacer(Modifier.height(8.dp))
        Txt(tr(R.string.locationRequiredDescription), homeStyle(16, 17, homeSoft).copy(textAlign = TextAlign.Center))
        Spacer(Modifier.height(18.dp))
        Row(
            Modifier.fillMaxWidth().height(52.dp).pressable(onClick).clip(RoundedCornerShape(50)).background(p.accent),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppIcon(Glyph.Location, p.checkForeground, 18.dp)
            Spacer(Modifier.width(8.dp))
            Txt(tr(R.string.grantLocationPermission), homeStyle(17, 19, p.checkForeground, FontWeight.SemiBold))
        }
    }
}

private val sixTimes = listOf(DayTime.Fajr, DayTime.Sunrise, DayTime.Dhuhr, DayTime.Asr, DayTime.Maghrib, DayTime.Isha)

@Composable
private fun PrayerTimesContent() {
    val nav = LocalNavigator.current
    val location = Settings.location ?: return
    val language = Settings.language
    // Ticks on the minute, so the sun and the highlighted time move on while the screen is open.
    var nowMillis by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000 - System.currentTimeMillis() % 60_000)
            nowMillis = System.currentTimeMillis()
        }
    }
    val now = nowMillis.local()
    val today = now.toLocalDate()
    // Days from today: the arrows and a swipe turn it.
    var turned by rememberSaveable { mutableIntStateOf(0) }
    val date = today.plusDays(turned.toLong())
    fun dayOf(date: LocalDate) = PrayerDay.of(location, date, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude)
    val day = remember(location, date, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude) { dayOf(date) }
    val entries = remember(day, Settings.hijriCorrection) { day.times(isRamadan(date)) }
    val friday = date.dayOfWeek == DayOfWeek.FRIDAY
    fun at(kind: DayTime) = entries.first { it.time == kind }.start
    // As on Home: each prayer keeps its time until the next one comes, Fajr until sunrise, and a span only while it lasts.
    val current = sixTimes.lastOrNull { !at(it).isAfter(now) } ?: DayTime.Isha
    fun isOn(entry: DayTimeEntry) = turned == 0 && if (entry.end != null) !now.isBefore(entry.start) && now.isBefore(entry.end) else entry.time == current
    val rtl = language.rtl
    Column(
        Modifier.pointerInput(rtl) {
            var moved = 0f
            detectHorizontalDragGestures(
                onDragStart = { moved = 0f },
                onDragEnd = { if (abs(moved) > 56.dp.toPx()) turned += if ((moved < 0) != rtl) 1 else -1 },
            ) { change, by -> change.consume(); moved += by }
        },
    ) {
        SkyCard(day, now, turned == 0, friday, entries.firstOrNull { isOn(it) && (it.time.isPrayer || it.time == DayTime.Sunrise) }?.time)
        DayTurner(date, turned) { turned = if (it == 0) 0 else turned + it }
        val rows = buildList {
            entries.forEach { add(Triple(it.time.notifKey, tr(it.time.label(friday)), it)) }
        }
        WhiteList(inset = IconInset) {
            rows.forEach { (key, name, entry) ->
                val on = isOn(entry)
                row(key.stored) {
                    PrayerTimeRow(entry.time.icon, name, formatDayTime(entry, Settings.timeFormat, language), key, on, if (on && entry.time.isPrayer) Modifier.hero("prayer-focus") else Modifier) {
                        nav.push(Route.NotificationEditor(key))
                    }
                }
            }
            // Eid prayer, half an hour after sunrise, from the last days of Ramadan to 1 Shawwal.
            val hijri = Settings.hijriCorrection.hijri(date)
            if ((hijri.month == 9 && hijri.day >= 29) || (hijri.month == 10 && hijri.day == 1)) row("eid") {
                PrayerTimeRow(Glyph.Mosque, tr(R.string.eidPrayer), formatTime(day.today.sunrise.local().plusMinutes(30), Settings.timeFormat, language), NotifKey.Eid, false, Modifier) {
                    nav.push(Route.NotificationEditor(NotifKey.Eid))
                }
            }
        }
    }
}

/** The sky at this time of the day; on another day, at its noon with its sunrise and sunset. */
@Composable
private fun SkyCard(day: PrayerDay, now: LocalDateTime, today: Boolean, friday: Boolean, running: DayTime?) {
    val t = day.today
    val millis = now.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
    val place = if (!today || millis in t.fajr until t.maghrib) {
        val length = (t.maghrib - t.fajr).toFloat()
        fun on(at: Long) = (at - t.fajr) / length
        SkyPlace(true, on(if (today) millis else t.dhuhr), listOf(0f, on(t.dhuhr), on(t.asr), 1f), 0f)
    } else {
        val late = millis >= t.maghrib
        val from = if (late) t.maghrib else day.yesterday.maghrib
        val to = if (late) day.tomorrow.fajr else t.fajr
        fun on(at: Long) = (at - from).toFloat() / (to - from)
        SkyPlace(false, on(millis), listOf(0f, on(if (late) t.isha else day.yesterday.isha), 1f), moonPhase(from.local().toLocalDate()))
    }
    val next = sixTimes.map { it to timeOf(t, it) }.firstOrNull { it.second > millis } ?: (DayTime.Fajr to day.tomorrow.fajr)
    val shade = Shadow(Color(0xFF143C6E).copy(alpha = .4f), Offset(0f, 2f), 14f)
    val small = homeStyle(15, 17, Color.White, FontWeight.Medium).copy(shadow = shade)
    val large = homeStyle(30, 29, Color.White, FontWeight.Bold).copy(shadow = shade)
    val clock = style(22.sp, Color.White, FontWeight.SemiBold, family = AppFonts.sans, lineHeight = 1.55f).merge(tabularFigures).copy(shadow = shade)
    val time = @Composable { at: Long -> formatTime(at.local(), Settings.timeFormat, Settings.language) }
    Box(Modifier.homeCard().height(256.dp)) {
        SkyScene(place)
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, top = 16.dp, end = 20.dp)) {
            if (today && running != null) {
                Column(Modifier.weight(1f)) {
                    Txt(tr(R.string.homeNow).replaceFirstChar(Char::uppercase), small, maxLines = 1)
                    Txt(tr(running.label(friday)), large, maxLines = 1)
                }
            } else if (!today) {
                Column(Modifier.weight(1f)) {
                    Txt(tr(R.string.prayerSunrise), small, maxLines = 1)
                    Txt(time(t.sunrise), clock, maxLines = 1)
                }
            }
            Column(horizontalAlignment = if (today && running == null) Alignment.Start else Alignment.End) {
                if (today) {
                    Txt("${tr(R.string.homeNext).replaceFirstChar(Char::uppercase)}${if (Settings.language.rtl) "، " else ", "}${tr(next.first.label(friday))}", small, maxLines = 1)
                    Txt(time(next.second), clock, maxLines = 1)
                } else {
                    Txt(tr(R.string.homeSunset), small, maxLines = 1)
                    Txt(time(t.maghrib), clock, maxLines = 1)
                }
            }
        }
    }
}

private fun timeOf(t: PrayerTimes, kind: DayTime) = when (kind) {
    DayTime.Fajr -> t.fajr
    DayTime.Sunrise -> t.sunrise
    DayTime.Dhuhr -> t.dhuhr
    DayTime.Asr -> t.asr
    DayTime.Maghrib -> t.maghrib
    else -> t.isha
}

/** The day shown, with its Hijri date, between arrows to the days beside it; a tap on it comes back to today. */
@Composable
private fun DayTurner(date: LocalDate, turned: Int, onTurn: (Int) -> Unit) {
    val language = Settings.language
    val locale = Locale.forLanguageTag(language.code)
    val name = when (turned) {
        0 -> tr(R.string.homeToday)
        1 -> tr(R.string.calendarTomorrow)
        else -> date.format(DateTimeFormatter.ofPattern("EEEE", locale))
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        HomeButton(Glyph.ChevronLeft, tr(R.string.dayBefore), mirrored = true) { onTurn(-1) }
        Column(Modifier.weight(1f).pressable(if (turned == 0) null else ({ onTurn(0) }), scale = .97f), horizontalAlignment = Alignment.CenterHorizontally) {
            Txt("$name${if (language.rtl) "، " else ", "}${date.dayOfMonth} ${date.format(DateTimeFormatter.ofPattern("LLLL", locale))}", homeStyle(17, 19, homeInk, FontWeight.SemiBold), maxLines = 1)
            if (turned == 0) Txt(hijriShort(Settings.hijriCorrection.hijri(date)), homeStyle(14, 15, homeSoft), maxLines = 1)
            else Txt(tr(R.string.backToToday), homeStyle(14, 15, palette.accent, FontWeight.Medium), maxLines = 1)
        }
        HomeButton(Glyph.ChevronRight, tr(R.string.dayAfter), mirrored = true) { onTurn(1) }
    }
}

@Composable
private fun PrayerTimeRow(icon: Glyph, name: String, time: String, key: NotifKey, on: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val p = palette
    val bell = Settings.notifications.isEnabled(key)
    val ground by animateColorAsState(if (on) p.accent else p.accent.copy(alpha = 0f), tween(AppMotion.FAST), label = "row")
    val ink = if (on) p.checkForeground else homeInk
    Row(
        modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 2.dp).pressable(onClick, scale = .98f).clip(RoundedCornerShape(17.dp)).background(ground)
            .heightIn(min = 50.dp).padding(start = 10.dp, end = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(24.dp), contentAlignment = Alignment.Center) { AppIcon(icon, if (on) ink else p.accent, 21.dp) }
        Spacer(Modifier.width(13.dp))
        Txt(name, homeStyle(17, 19, ink, FontWeight.SemiBold), maxLines = 1)
        if (on) {
            Spacer(Modifier.width(7.dp))
            Txt(tr(R.string.homeNow), homeStyle(14, 15, ink.copy(alpha = .85f)), maxLines = 1)
        }
        Txt(time, style(16.sp, ink, FontWeight.Medium, family = AppFonts.sans, align = TextAlign.End).merge(tabularFigures), Modifier.weight(1f).padding(horizontal = 12.dp), maxLines = 1, autoSize = true)
        AppIcon(if (bell) Glyph.BellFill else Glyph.Bell, if (on) ink else if (bell) p.accent else homeSoft.copy(alpha = .45f), 19.dp)
    }
}

@Composable
private fun rememberNotificationToggle(): (NotifKey, Boolean) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<NotifKey?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        pending?.let { if (granted) Settings.setNotificationEnabled(it, true) }
        pending = null
        // As Flutter's requestPermissions: exact alarms are asked for along with notifications (Android 12+).
        if (granted && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !Reminders.canScheduleExact(context)) {
            runCatching {
                context.startActivity(
                    Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", context.packageName, null)),
                )
            }
        }
    }
    return { key, on ->
        val needsPermission = on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) {
            pending = key
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            Settings.setNotificationEnabled(key, on)
        }
    }
}

/** Turns the live prayer notification on or off, asking for notification permission (Android 13+) first. */
@Composable
private fun rememberLiveNotificationToggle(): (Boolean) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) Settings.setLiveNotification(true)
    }
    return { on ->
        val needsPermission = on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else Settings.setLiveNotification(on)
    }
}

/** Turns the ayah of the day's notification on or off, asking for notification permission (Android 13+) first. */
@Composable
private fun rememberAyahNotificationToggle(): (Boolean) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) DailyAyah.setNotify(context, true)
    }
    return { on ->
        val needsPermission = on && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsPermission) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else DailyAyah.setNotify(context, on)
    }
}

private fun soundTitle(language: AppLanguage) = if (language == AppLanguage.Urdu) "آواز" else "Sound"
internal fun timingTitle(language: AppLanguage) = if (language == AppLanguage.Urdu) "اطلاع کا وقت" else "Notification Time"
internal fun timingLabel(timing: NotificationTiming, language: AppLanguage): String {
    val urdu = language == AppLanguage.Urdu
    if (timing.minutesEarlier == 0) return if (urdu) "وقت پر" else "On time"
    return "${timing.minutesEarlier} ${if (urdu) "منٹ پہلے" else "minutes earlier"}"
}

/** The day's reminders still to come, the soonest first: what each is for and when it arrives. */
private fun comingReminders(location: UserLocation, now: LocalDateTime): List<Pair<NotifKey, LocalDateTime>> {
    val settings = Settings.notifications
    return (0L..1L).flatMap { ahead ->
        val date = now.toLocalDate().plusDays(ahead)
        PrayerDay.of(location, date, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude).times(isRamadan(date)).map { it.time.notifKey to it.start }
    }.filter { settings.isEnabled(it.first) && it.second.minusMinutes(settings.timing.minutesEarlier.toLong()).isAfter(now) }.sortedBy { it.second }
}

/** A reminder as it will come, on a warm card: when, the app's icon, its words and its sound. */
@Composable
private fun ReminderPreview(label: String, key: NotifKey, time: LocalDateTime) {
    val dark = palette.dark
    val deep = PictureCardArt.Bell.deep
    val tint = if (dark) lerp(deep, Color.Black, .45f) else PictureCardArt.Bell.light
    Column(Modifier.homeCard().drawBehind { drawRect(Brush.verticalGradient(.1f to tint.copy(alpha = 0f), 1f to tint)) }.padding(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 16.dp)) {
        Txt(label, homeStyle(15, 17, homeSoft), Modifier.padding(start = 4.dp, bottom = 9.dp), maxLines = 1)
        Row(
            Modifier.fillMaxWidth().shadow(if (dark) 0.dp else 7.dp, RoundedCornerShape(20.dp), ambientColor = deep.copy(alpha = .3f), spotColor = deep.copy(alpha = .3f))
                .background(if (dark) Color(0xFF2A3032) else Color.White, RoundedCornerShape(20.dp)).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(painterResource(LauncherIcon.current.picture), null, Modifier.size(42.dp).clip(RoundedCornerShape(11.dp)))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Txt(Reminders.title(key, Settings.language, time), homeStyle(16, 18, homeInk, FontWeight.SemiBold), maxLines = 1)
                Txt(Reminders.body(key, Settings.language, Settings.location?.city, time), homeStyle(14, 15, homeSoft), maxLines = 2)
            }
            Spacer(Modifier.width(10.dp))
            if (Settings.notifications.sound(key) != NotificationSound.Silent) AppIcon(Glyph.VolumeUp, if (dark) homeSoft else deep, 21.dp)
        }
    }
}

/** All the reminders: the next one as it will come, what goes for all of them, then each with its time and sound. */
@Composable
fun NotificationSettingsScreen() {
    val nav = LocalNavigator.current
    val toggle = rememberNotificationToggle()
    val liveToggle = rememberLiveNotificationToggle()
    val ayahToggle = rememberAyahNotificationToggle()
    val language = Settings.language
    val settings = Settings.notifications
    val all = NotifKey.entries.all(settings::isEnabled)
    val scope = rememberCoroutineScope()
    val now = remember { LocalDateTime.now() }
    val location = Settings.location
    val next = remember(location, settings) { location?.let { comingReminders(it, now).firstOrNull() } }
    val times = remember(location) {
        location?.let { PrayerDay.of(it, now.toLocalDate(), Settings.calcMethod, Settings.asrMethod, Settings.highLatitude).times(true) }.orEmpty().associate { it.time.notifKey to it.start }
    }
    PushedScreen(tr(R.string.notification)) {
        if (next != null) item(key = "next") {
            val at = formatTime(next.second.minusMinutes(settings.timing.minutesEarlier.toLong()), Settings.timeFormat, language)
            ReminderPreview(tr(R.string.notifNextAt, at), next.first, next.second)
            Spacer(Modifier.height(HomeGap))
        }
        whiteList("all") {
            // Every reminder at once; turning them all off asks first.
            row("all") {
                SettingsCard(Glyph.NotificationsActive, tr(R.string.notifAll), switch = all) {
                    if (all) {
                        showAllOffSheet { NotifKey.entries.forEach { if (Settings.notifications.isEnabled(it)) toggle(it, false) } }
                    } else {
                        NotifKey.entries.forEach { if (!settings.isEnabled(it)) toggle(it, true) }
                    }
                }
            }
            row("when") { SettingsCard(Glyph.Schedule, timingTitle(language), value = timingLabel(settings.timing, language)) { showNotificationTimingSheet(scope) } }
            row("live") {
                SettingsCard(Glyph.AccessTime, tr(R.string.livePrayerNotification), tr(R.string.livePrayerNotificationDescription), switch = Settings.liveNotification) { liveToggle(!Settings.liveNotification) }
            }
            row("ayah") {
                SettingsCard(Glyph.QuranSolid, tr(R.string.dailyAyah), tr(R.string.dailyAyahNotificationSubtitle), switch = DailyAyah.notify) { ayahToggle(!DailyAyah.notify) }
            }
        }
        fun list(key: String, keys: List<NotifKey>) = whiteList(key, inset = TextInset) {
            keys.forEach { each ->
                row(each.stored) {
                    val at = times[each]?.let { formatTime(it, Settings.timeFormat, language) }
                    NotificationRow(tr(each.label), listOfNotNull(at, tr(settings.sound(each).label)).joinToString(" · "), settings.isEnabled(each), { toggle(each, !settings.isEnabled(each)) }) {
                        nav.push(Route.NotificationEditor(each))
                    }
                }
            }
        }
        val (prayers, others) = NotifKey.dayOrder.partition { it.isDailyPrayer }
        listTitle("prayers-title") { tr(R.string.notifFivePrayers) }
        list("prayer", prayers)
        listTitle("others-title") { tr(R.string.notifOtherTimes) }
        list("other", others)
    }
}

/** Asks before every reminder goes off at once. */
private fun showAllOffSheet(turnOff: () -> Unit) = Sheets.show {
    SheetHeading(Glyph.NotificationsActive, tr(R.string.notifAllOffTitle))
    Txt(tr(R.string.notifAllOffBody), homeStyle(16, 18, homeSoft).copy(textAlign = TextAlign.Center), Modifier.fillMaxWidth())
    Spacer(Modifier.height(20.dp))
    Pill(tr(R.string.notifAllOffConfirm), filled = true) {
        turnOff()
        Sheets.close()
    }
    Spacer(Modifier.height(8.dp))
    Pill(tr(R.string.cancel), filled = false) { Sheets.close() }
}

/** A reminder: a tap opens it, its switch turns it on or off. */
@Composable
private fun NotificationRow(title: String, subtitle: String, enabled: Boolean, onToggle: () -> Unit, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(end = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).pressable(onClick).padding(start = 16.dp, top = 9.dp, end = 12.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Txt(title, homeStyle(17, 19, homeInk, FontWeight.Medium), maxLines = 1)
                Txt(subtitle, homeStyle(14, 15, homeSoft).merge(tabularFigures), maxLines = 1)
            }
            RowChevron()
        }
        Box(Modifier.width(1.dp).height(26.dp).background(homeLine))
        Spacer(Modifier.width(12.dp))
        AppSwitch(enabled) { onToggle() }
    }
}

/** One reminder: how it will come, on or off, and its sound, chosen right here. */
@Composable
fun NotificationEditorScreen(key: NotifKey) {
    val toggle = rememberNotificationToggle()
    val language = Settings.language
    val settings = Settings.notifications
    val scope = rememberCoroutineScope()
    val location = Settings.location
    val at = remember(location, key) {
        val today = LocalDate.now()
        location?.let { PrayerDay.of(it, today, Settings.calcMethod, Settings.asrMethod, Settings.highLatitude) }?.let { day ->
            if (key == NotifKey.Eid) day.today.sunrise.local().plusMinutes(30) else day.times(true).firstOrNull { it.time.notifKey == key }?.start
        }
    }
    PushedScreen(tr(key.label)) {
        if (at != null) item(key = "preview") {
            ReminderPreview(formatTime(at.minusMinutes(settings.timing.minutesEarlier.toLong()), Settings.timeFormat, language), key, at)
            Spacer(Modifier.height(HomeGap))
        }
        whiteList("on") {
            row("enabled") { SettingsCard(Glyph.NotificationsActive, tr(R.string.notificationEnabled), switch = settings.isEnabled(key)) { toggle(key, !settings.isEnabled(key)) } }
            row("timing") { SettingsCard(Glyph.Schedule, timingTitle(language), value = timingLabel(settings.timing, language)) { showNotificationTimingSheet(scope) } }
        }
        listTitle("sound-title") { soundTitle(language) }
        whiteList("sound", inset = TextInset) {
            key.availableSounds.forEach { sound ->
                row(sound.stored) { PickerTile(tr(sound.label), selected = settings.sound(key) == sound) { Settings.setNotificationSound(key, sound) } }
            }
        }
        // Sunrise, noon and sunset: the default sound, no choice.
        if (key.availableSounds.size == 1) item(key = "note") { LockedNote(tr(R.string.notifSunTimeNote)) }
    }
}
