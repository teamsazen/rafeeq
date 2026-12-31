package com.satechdev.rafeeqapp.screens

import com.satechdev.rafeeqapp.data.HomeLayout
import com.satechdev.rafeeqapp.data.prayer.NotificationTiming

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.data.LauncherIcon
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.getValue
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.border
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.Spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.satechdev.rafeeqapp.BuildConfig
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.Toast
import com.satechdev.rafeeqapp.data.Analytics
import com.satechdev.rafeeqapp.data.AppLanguage
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.ThemeMode
import com.satechdev.rafeeqapp.data.hijri.HijriCorrection
import com.satechdev.rafeeqapp.data.prayer.AsrMethod
import com.satechdev.rafeeqapp.data.prayer.HighLatitude
import com.satechdev.rafeeqapp.data.prayer.TimeFormat
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Reveal
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.hijriShort
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

/*
 * Settings choices on the app's sheet (the "before you begin" note's style):
 * an icon and title, then the options. Picking one moves the check, then the
 * sheet slides away. Theme and language change after it has gone, so their
 * reveal and the right-to-left flip play on the settings screen itself.
 */

/** Long enough to see the check land before the sheet leaves. */
private const val SETTLE_MS = 260L
/** The sheet's slide away, before a change that redraws the whole app. */
private const val AWAY_MS = 300L

fun showThemeSheet(scope: CoroutineScope, switchTheme: (ThemeMode) -> Unit) = Sheets.show {
    Options(Glyph.Palette, tr(R.string.appTheme), listOf(ThemeMode.Light, ThemeMode.System, ThemeMode.Dark), Settings.themeMode, { themeLabel(it) }) { mode ->
        scope.launch { delay(SETTLE_MS); Sheets.close(); delay(AWAY_MS); switchTheme(mode) }
    }
}

fun showLanguageSheet(scope: CoroutineScope) = Sheets.show {
    Options(Glyph.Translate, tr(R.string.language), AppLanguage.entries, Settings.language, { languageLabel(it) }) { language ->
        scope.launch { delay(SETTLE_MS); Sheets.close(); delay(AWAY_MS); Settings.setLanguage(language) }
    }
}

fun showJuristicSheet(scope: CoroutineScope) = Sheets.show {
    Options(Glyph.Layers, tr(R.string.juristicMethod), AsrMethod.entries, Settings.asrMethod, { tr(it.label) }) {
        Settings.setAsrMethod(it)
        scope.launch { delay(SETTLE_MS); Sheets.close() }
    }
}

fun showHighLatitudeSheet(scope: CoroutineScope) = Sheets.show {
    Options(Glyph.Public, tr(R.string.highLatitudeRule), HighLatitude.entries, Settings.highLatitude, { tr(it.label) }) {
        Settings.setHighLatitude(it)
        scope.launch { delay(SETTLE_MS); Sheets.close() }
    }
}

/** Each correction shows the Hijri date it would give today. */
fun showHijriCorrectionSheet(scope: CoroutineScope) = Sheets.show {
    val today = remember { LocalDate.now() }
    Options(
        Glyph.Calendar, tr(R.string.hijriCorrection), HijriCorrection.entries, Settings.hijriCorrection, { tr(it.label) },
        subtitle = { hijriShort(it.hijri(today)) },
    ) {
        Settings.setHijriCorrection(it)
        scope.launch { delay(SETTLE_MS); Sheets.close() }
    }
}

/** How early the reminders come: on time, or 5, 10 or 15 minutes before. */
fun showNotificationTimingSheet(scope: CoroutineScope) = Sheets.show {
    val language = Settings.language
    Options(Glyph.Schedule, timingTitle(language), NotificationTiming.entries, Settings.notifications.timing, { timingLabel(it, language) }) {
        Settings.setNotificationTiming(it)
        scope.launch { delay(SETTLE_MS); Sheets.close() }
    }
}

fun showTimeFormatSheet(scope: CoroutineScope) = Sheets.show {
    Options(Glyph.Schedule, tr(R.string.timeFormat), TimeFormat.entries, Settings.timeFormat, { tr(it.label) }) {
        Settings.setTimeFormat(it)
        scope.launch { delay(SETTLE_MS); Sheets.close() }
    }
}

/** The bottom bar: icons and their names, or icons only. */
fun showTabBarSheet(scope: CoroutineScope) = Sheets.show {
    Options(Glyph.Apps, tr(R.string.tabBarStyle), listOf(false, true), HomeLayout.tabIconsOnly, { tr(if (it) R.string.tabBarIconsOnly else R.string.tabBarLabels) }) {
        HomeLayout.tabIconsOnly = it
        scope.launch { delay(SETTLE_MS); Sheets.close() }
    }
}

/** The app's icon: the choices as they look on the home screen, the chosen one ringed and ticked. */
fun showAppIconSheet(scope: CoroutineScope) = Sheets.show {
    val context = LocalContext.current
    SheetHeading(Glyph.Apps, tr(R.string.appIcon))
    Reveal(160) {
        Column(
            Modifier.fillMaxWidth().background(homeCardColor, RoundedCornerShape(HomeCorner)).padding(horizontal = 8.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LauncherIcon.entries.chunked(3).forEach { three ->
                Row(Modifier.fillMaxWidth()) {
                    three.forEach { icon ->
                        IconTile(icon, icon == LauncherIcon.current, Modifier.weight(1f)) {
                            LauncherIcon.choose(context, icon)
                            scope.launch { delay(SETTLE_MS * 2); Sheets.close() }
                        }
                    }
                }
            }
        }
    }
    Reveal(220) { ListNote(tr(R.string.appIconNote)) }
    Spacer(Modifier.height(4.dp))
}

@Composable
private fun IconTile(icon: LauncherIcon, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val still = reducedMotion()
    val on by animateFloatAsState(if (selected) 1f else 0f, if (still) tween(0) else spring(dampingRatio = .55f, stiffness = Spring.StiffnessMedium), label = "icon")
    val accent = palette.accent
    Column(
        modifier.semantics(mergeDescendants = true) { this.selected = selected; role = Role.RadioButton }.pressable(onClick).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.size(80.dp), contentAlignment = Alignment.Center) {
            Box(Modifier.size(80.dp).graphicsLayer { val k = .9f + .1f * on; scaleX = k; scaleY = k; alpha = on.coerceIn(0f, 1f) }.border(2.5.dp, accent, RoundedCornerShape(21.dp)))
            Image(painterResource(icon.picture), null, Modifier.size(68.dp).clip(RoundedCornerShape(16.dp)).border(.5.dp, homeInk.copy(alpha = .14f), RoundedCornerShape(16.dp)))
            if (on > .01f) CheckDisc(Modifier.align(Alignment.BottomEnd).graphicsLayer { scaleX = on; scaleY = on; alpha = on.coerceIn(0f, 1f) })
        }
        Spacer(Modifier.height(5.dp))
        Txt(tr(icon.title), homeStyle(14, 17, homeInk, if (selected) FontWeight.SemiBold else FontWeight.Normal), maxLines = 1)
    }
}

/** The sheet's heading: an icon in a soft circle, then the title. */
@Composable
internal fun SheetHeading(icon: Glyph, title: String) {
    val p = palette
    Reveal(60) {
        Box(Modifier.size(64.dp).clip(CircleShape).background(p.accent.copy(alpha = .1f)), contentAlignment = Alignment.Center) {
            AppIcon(icon, p.accent, 30.dp)
        }
    }
    Spacer(Modifier.height(14.dp))
    Reveal(120) {
        Txt(title, style(21.sp, p.title, FontWeight.Bold, lineHeight = if (Settings.language.rtl) 1.6f else 1.25f, align = TextAlign.Center), Modifier.fillMaxWidth())
    }
    Spacer(Modifier.height(18.dp))
}

@Composable
private fun <T> ColumnScope.Options(
    icon: Glyph,
    title: String,
    options: List<T>,
    selected: T,
    label: @Composable (T) -> String,
    subtitle: @Composable (T) -> String? = { null },
    onPick: (T) -> Unit,
) {
    SheetHeading(icon, title)
    Reveal(160) {
        WhiteList {
            options.forEachIndexed { i, option -> row("$i") { PickerTile(label(option), selected = option == selected, subtitle = subtitle(option)) { onPick(option) } } }
        }
    }
    Spacer(Modifier.height(4.dp))
}

// ---------- Our other apps and games ----------

/** One of the team's apps: its name, a line on what it is for (English, Urdu), icon and package. */
class OtherApp(val name: String, val tagline: String, val taglineUr: String, @param:DrawableRes val icon: Int, val pkg: String) {
    val playUrl get() = "https://play.google.com/store/apps/details?id=$pkg"
}

/** The team's live apps and games on Google Play (developer "Sazen"), as its page orders them. */
val otherApps = listOf(
    OtherApp("Exit Rush", "A calm arrow puzzle. Tap them out in order", "تیر صحیح ترتیب سے نکالیں، ایک پرسکون پزل", R.drawable.other_app_exit_rush, "com.sazen.exit.rush"),
    OtherApp("Wedding Invitation Card Maker", "Beautiful wedding cards, ready to share", "خوبصورت شادی کارڈ، شیئر کرنے کے لیے تیار", R.drawable.other_app_wedding_invitation, "com.sazen.online.wedding.invitation.card.maker.free"),
    OtherApp("Quran Urdu Audio", "The Quran's Urdu translation, word by word", "قرآن کا اردو ترجمہ، لفظ بہ لفظ", R.drawable.other_app_quran_urdu_audio, "com.sazen.urdu.audio.quran.transcribed.shamshad.ali.khan"),
    OtherApp("Budget AI", "Track your spending and budgets with AI", "اپنے خرچ اور بجٹ کا آسان حساب", R.drawable.other_app_budget_ai, "com.budgetai.android"),
    OtherApp("Bg Remover & Photo Enhancer", "Remove backgrounds and sharpen photos", "تصویر کا پس منظر ہٹائیں اور اسے نکھاریں", R.drawable.other_app_bg_remover, "com.sazen.bg.remover"),
    OtherApp("Quran Khatam Tracker", "Plan and keep track of your khatam", "قرآن ختم کا منصوبہ اور ریکارڈ", R.drawable.other_app_quran_khatam_tracker, "com.quran.khatam.tracker"),
    OtherApp("FM Crafts", "Handmade crochet gifts", "ہاتھ سے بنے کروشیا کے تحفے", R.drawable.other_app_fm_crafts, "com.fmcrafts.fmcrafts"),
    OtherApp("99 Names", "The 99 names of Allah, with their meanings", "اللہ کے 99 نام، معانی کے ساتھ", R.drawable.other_app_asmaul_husna, "com.muzamil.asmaulhusna"),
    OtherApp("SalahLog", "Keep a record of your daily salah", "روزانہ نماز کا ریکارڈ رکھیں", R.drawable.other_app_salah_log, "com.track_prayer"),
)

const val SAZEN_WEBSITE = "https://teamsazen.com"
/** Who made the app, whose website Settings opens: Sazen for Rafeeq, bVoir for the Quran app. */
val MAKER_WEBSITE = if (BuildConfig.QURAN) "https://www.bvoir.com" else SAZEN_WEBSITE

fun showOtherAppsSheet() = Sheets.show {
    val context = LocalContext.current
    val p = palette
    val error = tr(R.string.aboutLinkOpenError)
    val apps = otherApps
    Reveal(60) {
        Image(painterResource(R.drawable.other_app_sazen), null, Modifier.size(64.dp).clip(RoundedCornerShape(16.dp)), contentScale = ContentScale.Crop)
    }
    Spacer(Modifier.height(14.dp))
    Reveal(120) {
        Txt(tr(R.string.settingsSectionOtherApps), style(21.sp, p.title, FontWeight.Bold, lineHeight = if (Settings.language.rtl) 1.6f else 1.25f, align = TextAlign.Center), Modifier.fillMaxWidth())
    }
    Spacer(Modifier.height(16.dp))
    Reveal(180) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(HomeCorner)).background(homeCardColor)) {
            apps.forEachIndexed { i, app ->
                AppRow(app.name, tr(R.string.otherAppsSubtitle), app.icon) {
                    Analytics.event("other_app_opened", "app" to app.pkg)
                    context.openLink(app.playUrl, error)
                }
                if (i != apps.lastIndex) Box(Modifier.padding(start = 76.dp, end = 16.dp).fillMaxWidth().height(1.dp).background(homeLine))
            }
        }
    }
    Spacer(Modifier.height(12.dp))
    Reveal(240) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(HomeCorner)).background(homeCardColor)) {
            AppRow(tr(R.string.aboutWebsiteTitle), "teamsazen.com", R.drawable.other_app_sazen) {
                Analytics.event("sazen_website_opened")
                context.openLink(SAZEN_WEBSITE, error)
            }
        }
    }
}

@Composable
private fun AppRow(title: String, subtitle: String, @DrawableRes icon: Int, onClick: () -> Unit) {
    val p = palette
    val flip = if (Settings.language.rtl) -1f else 1f
    Row(Modifier.fillMaxWidth().pressable(onClick).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(icon), null, Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)), contentScale = ContentScale.Crop)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Txt(title, style(15.sp, p.title, FontWeight.SemiBold, family = AppFonts.sans), maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Txt(subtitle, style(13.sp, p.subtitle), maxLines = 1)
        }
        AppIcon(Glyph.ChevronRight, p.subtitle, 20.dp, Modifier.graphicsLayer { scaleX = flip })
    }
}

/** Opens [url] outside the app, or says it could not. */
fun Context.openLink(url: String, error: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
        Toast.show(error)
    }
}

/** What a feedback message is about. */
fun showFeedbackKindSheet(scope: CoroutineScope, selected: FeedbackKind, onPick: (FeedbackKind) -> Unit) = Sheets.show {
    Options(Glyph.ChatBubble, tr(R.string.feedbackAbout), FeedbackKind.entries, selected, { tr(it.label) }) {
        onPick(it)
        scope.launch { delay(SETTLE_MS); Sheets.close() }
    }
}

/**
 * Which app to send feedback with: the phone's mail apps, each with its own icon and name so
 * it is plain where the message goes. With none, the address to write to, copied on a tap.
 */
fun showSendWithSheet(apps: List<MailApp>, email: String, onPick: (MailApp) -> Unit) = Sheets.show {
    val context = LocalContext.current
    val p = palette
    val flip = if (Settings.language.rtl) -1f else 1f
    SheetHeading(Glyph.Mail, tr(R.string.feedbackSendWith))
    Reveal(160) {
        Txt(
            tr(if (apps.isEmpty()) R.string.feedbackNoMailApp else R.string.feedbackSendWithSubtitle, email),
            style(14.sp, p.subtitle, lineHeight = 1.4f, align = TextAlign.Center), Modifier.fillMaxWidth(),
        )
    }
    Spacer(Modifier.height(16.dp))
    Reveal(220) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(HomeCorner)).background(homeCardColor)) {
            if (apps.isEmpty()) {
                Row(
                    Modifier.fillMaxWidth().pressable({
                        val clip = context.getSystemService(android.content.ClipboardManager::class.java)
                        clip?.setPrimaryClip(android.content.ClipData.newPlainText(email, email))
                        Toast.show(email)
                    }).padding(horizontal = 14.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(Glyph.Mail, p.accent, 22.dp)
                    Spacer(Modifier.width(12.dp))
                    Txt(email, style(15.sp, p.title, FontWeight.SemiBold, family = AppFonts.sans), maxLines = 1)
                }
            }
            apps.forEachIndexed { i, app ->
                Row(
                    Modifier.fillMaxWidth().pressable({ Sheets.close(); onPick(app) }).padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(app.icon, null, Modifier.size(44.dp))
                    Spacer(Modifier.width(14.dp))
                    Txt(app.label, style(16.sp, p.title, FontWeight.SemiBold, family = AppFonts.sans), Modifier.weight(1f), maxLines = 1)
                    AppIcon(Glyph.ChevronRight, p.subtitle, 20.dp, Modifier.graphicsLayer { scaleX = flip })
                }
                if (i != apps.lastIndex) Box(Modifier.padding(start = 72.dp, end = 16.dp).fillMaxWidth().height(1.dp).background(homeLine))
            }
        }
    }
    Spacer(Modifier.height(12.dp))
}
