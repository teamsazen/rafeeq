package com.satechdev.rafeeqapp.screens

import com.satechdev.rafeeqapp.data.shareCounted

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.layout.statusBarsPadding
import com.satechdev.rafeeqapp.data.prayer.DayTime

import com.satechdev.rafeeqapp.data.HomeLayout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.style
import com.satechdev.rafeeqapp.LocalThemeReveal
import androidx.compose.runtime.rememberCoroutineScope
import com.satechdev.rafeeqapp.data.Analytics
import com.satechdev.rafeeqapp.ui.pressable

import com.satechdev.rafeeqapp.ui.AppIcon

import androidx.compose.ui.Alignment
import androidx.annotation.DrawableRes
import com.satechdev.rafeeqapp.data.audio.QuranAudio

import androidx.compose.foundation.layout.size

import androidx.compose.foundation.layout.Box

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import com.satechdev.rafeeqapp.BuildConfig
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.AppLanguage
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.ThemeMode
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.palette
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import com.satechdev.rafeeqapp.data.Haptics
import com.satechdev.rafeeqapp.data.LauncherIcon
import com.satechdev.rafeeqapp.data.prayer.NotifKey
import java.time.LocalDate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.satechdev.rafeeqapp.ui.hijriShort
import com.satechdev.rafeeqapp.ui.localNumber
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.layout.ContentScale

/** Where Settings and search send people. */
object Links {
    /** The Quran app's Play listing (build.gradle.kts, productFlavors). */
    private const val QURAN_STORE = "https://play.google.com/store/apps/details?id=com.bvoir.quran.qibla.prayer.times.indopak.hijri.calendar.namaz"
    val PLAY_STORE = if (BuildConfig.QURAN) QURAN_STORE else "https://play.google.com/store/apps/details?id=com.satechdev.rafeeqapp"
    /** Rafeeq's alone: the Quran app shows no Contribute. */
    const val REPOSITORY = "https://github.com/teamsazen/Rafeeq"
    /** The brand's own site: rafeeq.teamsazen.com, or quran.bvoir.com for the Quran app. */
    private val SITE = if (BuildConfig.QURAN) "https://quran.bvoir.com" else "https://rafeeq.teamsazen.com"
    val PRIVACY = "$SITE/privacy"
    val TERMS = "$SITE/terms"
    /** The page that sends each phone to its store; what Share this app shares. The Quran app has its Play listing. */
    val DOWNLOAD = if (BuildConfig.QURAN) QURAN_STORE else "https://rafeeq.teamsazen.com/download"
    val SUPPORT_EMAIL = "support@teamsazen.com"
    /** Where feedback goes: the Quran app's to bVoir and to us. */
    val FEEDBACK_EMAILS = if (BuildConfig.QURAN) listOf("infoBvoir@gmail.com", SUPPORT_EMAIL) else listOf(SUPPORT_EMAIL)
}

private class Row(val key: String, val icon: Glyph, val title: String, val value: String? = null, @DrawableRes val mark: Int? = null, val markColors: Boolean = false, val markTint: Color? = null, val switch: Boolean? = null, val onClick: () -> Unit)

/**
 * The Settings tab: the four things changed most as coloured cards (the prayer times, their
 * notifications, reading the Qur'an and the location), then the rest in white lists, each row
 * with what is chosen now.
 */
@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val switchTheme = LocalThemeReveal.current
    val today = LocalDate.now()

    val general = listOf(
        Row("language", Glyph.Translate, tr(R.string.language), languageLabel(Settings.language)) { Analytics.event("settings_language_screen_opened"); showLanguageSheet(scope) },
        Row("theme", Glyph.Palette, tr(R.string.appTheme), themeLabel(Settings.themeMode)) { Analytics.event("settings_theme_screen_opened"); showThemeSheet(scope, switchTheme) },
        Row("time", Glyph.Schedule, tr(R.string.timeFormat), tr(Settings.timeFormat.label)) { showTimeFormatSheet(scope) },
        Row("hijri", Glyph.Calendar, tr(R.string.hijriCorrection), hijriShort(Settings.hijriCorrection.hijri(today))) { Analytics.event("settings_hijri_correction_screen_opened"); showHijriCorrectionSheet(scope) },
        Row("bar", Glyph.Apps, tr(R.string.tabBarStyle), tr(if (HomeLayout.tabIconsOnly) R.string.tabBarIconsOnly else R.string.tabBarLabels)) { showTabBarSheet(scope) },
        Row("icon", Glyph.Apps, tr(R.string.appIcon), tr(LauncherIcon.current.title), mark = LauncherIcon.current.picture, markColors = true) { Analytics.event("settings_app_icon_opened"); showAppIconSheet(scope) },
        Row("haptics", Glyph.Vibration, tr(R.string.haptics), switch = Haptics.on) { Haptics.set(!Haptics.on) },
    ).filter { LauncherIcon.OFFERED || it.key != "icon" }
    val support = listOf(
        Row("feedback", Glyph.ChatBubble, tr(R.string.feedback)) { Analytics.event("settings_feedback_tapped"); nav.push(Route.Feedback) },
        Row("rate", Glyph.StarBorder, tr(R.string.rateThisApp)) { Analytics.event("settings_rate_app_tapped"); context.open(Links.PLAY_STORE) },
        Row("share", Glyph.Share, tr(R.string.shareThisApp)) { Analytics.event("settings_share_app_tapped"); context.shareText(Links.DOWNLOAD) },
        Row("contribute", Glyph.Code, tr(R.string.contribute), mark = R.drawable.brand_github) { context.open(Links.REPOSITORY) },
    ).filter { !BuildConfig.QURAN || it.key != "contribute" }
    val about = listOf(
        Row("privacy", Glyph.PrivacyTip, tr(R.string.privacyPolicy)) { Analytics.event("settings_privacy_opened"); context.open(Links.PRIVACY) },
        Row("terms", Glyph.Gavel, tr(R.string.termsAndConditions)) { Analytics.event("settings_terms_opened"); context.open(Links.TERMS) },
        Row("licences", Glyph.Description, tr(R.string.licenses)) { nav.push(Route.Licences) },
        // The maker's website: Sazen's for Rafeeq, bVoir's (its V in its own blues) for the Quran app.
        Row("website", Glyph.Public, tr(R.string.website), mark = if (BuildConfig.QURAN) R.drawable.brand_bvoir else R.drawable.brand_sazen, markColors = BuildConfig.QURAN, markTint = if (palette.dark) Color.White else Color.Black) { Analytics.event("settings_website_opened"); context.open(MAKER_WEBSITE) },
        Row("version", Glyph.Tag, tr(R.string.version), BuildConfig.VERSION_NAME) { nav.push(Route.Version) },
    )

    // The tab's own search, over the settings only, as the Qur'an tab's.
    var searching by rememberSaveable { mutableStateOf(false) }
    val search = rememberTextFieldState()
    val keyboard = LocalSoftwareKeyboardController.current
    fun closeSearch() { keyboard?.hide(); searching = false; search.clearText() }
    BackHandler { if (searching) closeSearch() else onBack() }

    Column(Modifier.fillMaxSize().background(homePage).statusBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        TabHeader(
            tr(R.string.settings), tr(R.string.settingsSearchHint), searching, search,
            // Debug builds only, as Flutter's kDebugMode action.
            actions = { if (BuildConfig.DEBUG) HomeButton(Glyph.DeveloperMode, "Developer") { nav.push(Route.DeveloperPanel) } },
        ) { if (searching) closeSearch() else searching = true }
        if (searching && search.text.isNotBlank()) {
            SettingsSearchResults(search.text.toString()) { keyboard?.hide() }
            return@Column
        }
        CenteredList(bottom = TabBottomPadding + if (QuranAudio.now.isVisible) MiniPlayerHeight else 0.dp) {
            item(key = "cards") { SettingCards() }
            fun list(key: String, rows: List<Row>) = whiteList(key) {
                rows.forEach { r ->
                    row(r.key) { SettingsCard(r.icon, r.title, value = r.value, switch = r.switch, mark = r.mark, markColors = r.markColors, markTint = r.markTint, onClick = r.onClick) }
                }
            }
            listTitle("general-title") { tr(R.string.general) }
            list("general", general)
            listTitle("support-title") { tr(R.string.settingsSectionSupport) }
            list("support", support)
            listTitle("about-title") { tr(R.string.settingsSectionAppInfo) }
            list("about", about)
            if (!BuildConfig.QURAN) {
                listTitle("more-title") { tr(R.string.moreFromSazen) }
                item(key = "more-apps") { MoreApps() }
            }
        }
    }
}

/** The four cards at the top of Settings, each in its own colour with its picture, and what is chosen now under its name. */
@Composable
private fun SettingCards() {
    val nav = LocalNavigator.current
    val on = NotifKey.entries.count(Settings.notifications::isEnabled)
    val reciter = QuranAudio.selectedReciter
    // The method's own place, without its university: "Karachi · Hanafi".
    val method = tr(Settings.calcMethod.label).substringAfterLast(", ").substringAfterLast("، ")
    Column(verticalArrangement = Arrangement.spacedBy(HomeGap)) {
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
            PictureCard(tr(R.string.prayerTimes), "$method · ${tr(Settings.asrMethod.label)}", PictureCardArt.Mosque, Modifier.weight(1f)) { nav.push(Route.PrayerAdvanced) }
            PictureCard(tr(R.string.notification), tr(R.string.settingsNotificationsOn, localNumber(on)), PictureCardArt.Bell, Modifier.weight(1f)) { nav.push(Route.NotificationSettings) }
        }
        androidx.compose.foundation.layout.Row(horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
            PictureCard(tr(R.string.settingsQuranReading), if (Settings.language.rtl) reciter.nativeName else reciter.englishName, PictureCardArt.Quran, Modifier.weight(1f)) { nav.push(Route.QuranSettings) }
            PictureCard(tr(R.string.location), locationLabel(), PictureCardArt.Place, Modifier.weight(1f)) { Analytics.event("settings_location_screen_opened"); showLocationSheet(nav) }
        }
    }
}

/** What stands in a [PictureCard]'s corner, one of Explore's pictures (placed as it is there) or a large glyph, and the card's colour. */
internal enum class PictureCardArt(@DrawableRes val image: Int?, val glyph: Glyph?, val light: Color, val deep: Color, val end: Int = 0, val mirrored: Int = 0, val bottom: Int = 0) {
    Mosque(R.drawable.explore_mosque, null, Color(0xFFFDE3CC), Color(0xFFE0823A), -16, -50, -16),
    Bell(null, Glyph.BellFill, Color(0xFFF9DEDB), Color(0xFFB5433C)),
    Quran(R.drawable.explore_quran, null, Color(0xFFFFEFC9), Color(0xFFC8952B), -24, -29, -36),
    Place(null, Glyph.LocationOn, Color(0xFFD8EFF3), Color(0xFF1D7F93)),
    Rug(R.drawable.explore_rug, null, Color(0xFFF9DEDB), Color(0xFFB5433C), -10, -10, -34),
    Water(null, null, Color(0xFFD8EFF3), Color(0xFF1D7F93)),
}

/** A card in its own colour, white fading into it as Explore's do, with a name, a line under it and a picture leaving its corner. */
@Composable
internal fun PictureCard(title: String, subtitle: String, art: PictureCardArt, modifier: Modifier = Modifier, height: Dp = 116.dp, onClick: () -> Unit) {
    val rtl = Settings.language.rtl
    val tint = if (palette.dark) lerp(art.deep, Color.Black, .45f) else art.light
    val grown = height * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
    Box(
        modifier.height(grown).pressable(onClick, scale = .96f).clip(RoundedCornerShape(HomeCorner)).background(homeCardColor)
            .drawBehind { drawRect(Brush.verticalGradient(.3f to tint.copy(alpha = 0f), 1f to tint)) },
    ) {
        Box(Modifier.matchParentSize().wrapContentSize(Alignment.BottomEnd, unbounded = true)) {
            when {
                art.image != null -> androidx.compose.foundation.Image(painterResource(art.image), null, Modifier.offset(x = -(if (rtl) art.mirrored else art.end).dp, y = -art.bottom.dp))
                art.glyph != null -> AppIcon(art.glyph, art.deep, 74.dp, Modifier.offset(x = (-6).dp, y = 14.dp).rotate(if (art == PictureCardArt.Bell) (if (rtl) 10f else -10f) else 0f))
                else -> Drops(Modifier.offset(y = 8.dp).size(92.dp, 78.dp))
            }
        }
        Column(Modifier.padding(start = 16.dp, top = 13.dp, end = 12.dp)) {
            Txt(title, homeStyle(16, 19, homeInk, FontWeight.SemiBold), maxLines = 1, autoSize = true)
            Spacer(Modifier.height(1.dp))
            Txt(subtitle, homeStyle(14, 15, homeSoft).forWords(subtitle), Modifier.fillMaxWidth(), maxLines = 1, autoSize = true)
        }
    }
}

/** Three drops of water, for wudu. */
@Composable
private fun Drops(modifier: Modifier) = Canvas(modifier) {
    val u = 1.dp.toPx()
    drop(center + Offset(-4f, 4f) * u, 1.5f * u, Color(0xFF1D7F93))
    drop(center + Offset(26f, 14f) * u, .8f * u, Color(0xFF5DB4C6))
    drop(center + Offset(-32f, 18f) * u, .6f * u, Color(0xFF8FD0DD))
}

/** A drop of water about [at], 46 high at a [scale] of 1. */
internal fun DrawScope.drop(at: Offset, scale: Float, color: Color) = withTransform({ translate(at.x, at.y); scale(scale, scale, Offset.Zero) }) {
    drawPath(Path().apply { moveTo(0f, -22f); cubicTo(9f, -8f, 15f, 0f, 15f, 9f); cubicTo(15f, 17.3f, 8.3f, 24f, 0f, 24f); cubicTo(-8.3f, 24f, -15f, 17.3f, -15f, 9f); cubicTo(-15f, 0f, -9f, -8f, 0f, -22f); close() }, color)
}

/**
 * The team's other apps at the end of Settings: each one's icon, name and a line on what it
 * is for, so a glance tells what each is. A tap opens it on Google Play.
 */
@Composable
private fun MoreApps() {
    val context = LocalContext.current
    val p = palette
    val rtl = Settings.language.rtl
    val error = tr(R.string.aboutLinkOpenError)
    Column(Modifier.homeCard()) {
        otherApps.forEachIndexed { i, app ->
            if (i > 0) Box(Modifier.padding(start = 78.dp).fillMaxWidth().height(1.dp).background(homeLine))
            androidx.compose.foundation.layout.Row(
                Modifier.fillMaxWidth().pressable({ Analytics.event("other_app_opened", "app" to app.pkg); context.openLink(app.playUrl, error) })
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                androidx.compose.foundation.Image(
                    androidx.compose.ui.res.painterResource(app.icon), null,
                    Modifier.size(52.dp).clip(RoundedCornerShape(13.dp)), contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                )
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Txt(app.name, style(16.sp, homeInk, FontWeight.Medium, family = AppFonts.sans), maxLines = 1)
                    Spacer(Modifier.height(2.dp))
                    Txt(if (rtl) app.taglineUr else app.tagline, homeStyle(14, 15, homeSoft), maxLines = 2)
                }
                Spacer(Modifier.width(8.dp))
                RowChevron()
            }
        }
    }
}

/** The prayer settings most people never change: calculation, juristic method, high latitudes. */
@Composable
fun PrayerAdvancedScreen() {
    val nav = LocalNavigator.current
    val scope = rememberCoroutineScope()
    PushedScreen(tr(R.string.advancedOptions)) {
        whiteList("methods") {
            row("calculation") { SettingsCard(Glyph.Clock, tr(R.string.calculationMethod), tr(Settings.calcMethod.label)) { Analytics.event("settings_calculation_screen_opened"); nav.push(Route.CalculationMethod) } }
            row("juristic") { SettingsCard(Glyph.Layers, tr(R.string.juristicMethod), tr(Settings.asrMethod.label)) { Analytics.event("settings_juristic_screen_opened"); showJuristicSheet(scope) } }
            row("latitude") { SettingsCard(Glyph.Public, tr(R.string.highLatitudeRule), tr(Settings.highLatitude.label)) { Analytics.event("settings_high_latitude_screen_opened"); showHighLatitudeSheet(scope) } }
        }
    }
}

/** A note on why a choice can't be changed, an info mark beside it. */
@Composable
fun LockedNote(text: String) {
    androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 9.dp, end = 16.dp), verticalAlignment = Alignment.Top) {
        AppIcon(Glyph.InfoCircle, palette.accent, 17.dp, Modifier.padding(top = 1.dp))
        Spacer(Modifier.width(8.dp))
        Txt(text, homeStyle(14, 16, homeSoft), Modifier.weight(1f))
    }
}

/**
 * Customize Today (a long press on Home's prayer card): which times the card lists. The five prayers always show, their switches on and
 * dimmed; sunrise, noon, sunset, Tahajjud, and Suhoor and Iftar (in Ramadan only) can be turned
 * on and off.
 */
@Composable
fun CustomizeTodayScreen() {
    PushedScreen(tr(R.string.customizeToday)) {
        listTitle("prayers-title") { tr(R.string.customizeTodayPrayers) }
        whiteList("prayer") {
            DayTime.entries.filter { it.isPrayer }.forEach { time ->
                row(time.id) { SettingsCard(time.icon, tr(time.label()), switch = true, locked = true) }
            }
        }
        item(key = "note") { LockedNote(tr(R.string.customizeTodayPrayersNote)) }
        listTitle("more-title") { tr(R.string.customizeTodayMore) }
        whiteList("more") {
            DayTime.entries.filter { !it.isPrayer }.forEach { time ->
                row(time.id) {
                    val on = HomeLayout.showsOnToday(time)
                    SettingsCard(time.icon, tr(time.label()), time.subtitle?.let { tr(it) }, switch = on) { HomeLayout.setOnToday(time, !on) }
                }
            }
        }
    }
}

// ---------- Labels, as the Flutter enums' getLabel ----------

@Composable
fun languageLabel(language: AppLanguage) = when (language) {
    AppLanguage.English -> tr(R.string.languageEnglish)
    AppLanguage.Urdu -> tr(R.string.languageUrdu)
}

@Composable
fun themeLabel(mode: ThemeMode) = when (mode) {
    ThemeMode.Light -> tr(R.string.themeModeLight)
    ThemeMode.System -> tr(R.string.themeModeSystem)
    ThemeMode.Dark -> tr(R.string.themeModeDark)
}

@Composable
fun locationLabel(): String {
    val parts = listOfNotNull(Settings.location?.city, Settings.location?.country)
    return if (parts.isEmpty()) tr(R.string.locationNotSet) else parts.joinToString(", ")
}

// ---------- Intents ----------

private fun Context.open(url: String) {
    try {
        startActivity(Intent(Intent.ACTION_VIEW, url.toUri()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: ActivityNotFoundException) {
    }
}

fun Context.shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    shareCounted(send, com.satechdev.rafeeqapp.data.ShareKind.App, newTask = true)
}
