package com.satechdev.rafeeqapp.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import com.satechdev.rafeeqapp.data.LauncherIcon
import com.satechdev.rafeeqapp.ui.AppIcon
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.graphicsLayer
import kotlinx.coroutines.delay
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings as AndroidSettings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.LocalStrings
import com.satechdev.rafeeqapp.LocalThemeReveal
import com.satechdev.rafeeqapp.ONBOARDING_DONE
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.Toast
import com.satechdev.rafeeqapp.data.AppLanguage
import com.satechdev.rafeeqapp.data.LocationService
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.ThemeMode
import com.satechdev.rafeeqapp.data.prayer.Reminders
import com.satechdev.rafeeqapp.data.prayer.TimeFormat
import com.satechdev.rafeeqapp.data.prayer.formatTime
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Spinner
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.reducedMotion
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDateTime
import androidx.compose.runtime.derivedStateOf
import androidx.compose.ui.unit.em
import com.satechdev.rafeeqapp.StatusBarOnDark

private enum class Step { Welcome, Language, Notifications, Location, Theme }

private const val ACTIONS_HEIGHT = 52

/** First run, as lib/ui/onboarding/onboarding_screen.dart: welcome, language, notifications, location, theme. */
@Composable
fun OnboardingScreen() {
    val nav = LocalNavigator.current
    val context = LocalContext.current
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    val p = palette
    val still = reducedMotion()
    // The steps side by side: swiped between, or moved on by Next.
    val pager = rememberPagerState { Step.entries.size }
    val step = Step.entries[pager.currentPage]
    var busy by remember { mutableStateOf(false) }
    var locationTouched by remember { mutableStateOf(Settings.location != null) }
    remember { LocationDraft.reset() }

    // Onboarding starts on the system theme, as in Flutter.
    LaunchedEffect(Unit) { if (Settings.themeMode != ThemeMode.System) Settings.setThemeMode(ThemeMode.System) }

    fun go(next: Step) {
        scope.launch { pager.animateScrollToPage(next.ordinal, animationSpec = tween(if (still) 0 else AppMotion.PAGE, easing = AppMotion.drawer)) }
    }
    fun next() {
        if (step == Step.Theme) {
            Settings.setFlag(ONBOARDING_DONE)
            Reminders.schedule(context, force = true)
            nav.reset(Route.Shell)
        } else {
            go(Step.entries[step.ordinal + 1])
        }
    }
    BackHandler(step != Step.Welcome) { go(Step.entries[step.ordinal - 1]) }

    // Notifications: the permission, then exact alarms, as Flutter's requestPermissions.
    fun askExactAlarms() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !Reminders.canScheduleExact(context)) {
            runCatching {
                context.startActivity(Intent(AndroidSettings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.fromParts("package", context.packageName, null)))
            }
        }
    }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) askExactAlarms()
        busy = false
        next()
    }

    // Location: GPS on request, or quietly on Next when nothing was chosen.
    // A fix can take a while indoors, so after four seconds onboarding moves
    // on and the search carries on in the background, saving when it lands.
    var quietOnNext by remember { mutableStateOf(false) }
    fun useGps() {
        busy = true
        val search = LocationService.locate(context)
        scope.launch {
            val quick = withTimeoutOrNull(4_000) { search.await() }
            busy = false
            if (quick == null) {
                quietOnNext = false
                if (step == Step.Location) next()
                val late = search.await()
                Toast.show(strings.getString(late.message))
                return@launch
            }
            if (quick == LocationService.Located.Updated) {
                LocationDraft.reset()
                LocationDraft.manualExpanded = false
            }
            if (quietOnNext) {
                quietOnNext = false
                next()
            } else {
                Toast.show(strings.getString(quick.message))
            }
        }
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        if (result.values.any { it }) {
            useGps()
        } else if (quietOnNext) {
            quietOnNext = false
            next()
        } else {
            Toast.show(strings.getString(R.string.locationPermissionDenied))
        }
    }
    fun requestLocation() {
        if (LocationService.hasPermission(context)) useGps()
        else locationPermission.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
    }

    val onNext: () -> Unit = {
        when (step) {
            Step.Notifications -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                busy = true
                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                askExactAlarms()
                next()
            }
            Step.Location -> if (locationTouched || Settings.location != null) {
                next()
            } else {
                quietOnNext = true
                requestLocation()
            }
            else -> next()
        }
    }

    val jali = WelcomeDesign.current == WelcomeDesign.Jali
    // How far the welcome's wall is still over the page: it goes as the next step comes in.
    fun wall() = if (jali) (1 - pager.currentPage - pager.currentPageOffsetFraction).coerceIn(0f, 1f) else 0f
    val onWall by remember(jali) { derivedStateOf { wall() > .5f } }
    if (jali) StatusBarOnDark(onWall)
    Box(Modifier.fillMaxSize().background(homePage)) {
    if (jali) TilawatWall(WallTone.Welcome, moving = onWall && !still, Modifier.fillMaxSize().graphicsLayer { alpha = wall() })
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        StepDots(step, onWall)
        HorizontalPager(pager, Modifier.weight(1f).fillMaxWidth(), beyondViewportPageCount = 1, key = { it }) { page ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                Box(Modifier.widthIn(max = 680.dp).fillMaxSize()) {
                    when (Step.entries[page]) {
                        Step.Welcome -> OnboardingWelcome(current = pager.settledPage == page)
                        Step.Language -> Page(tr(R.string.selectLanguage), tr(R.string.onboardingLanguageDescription), R.drawable.onboarding_language) {
                            WhiteList(inset = TextInset) {
                                AppLanguage.entries.forEach { language ->
                                    row(language.code) { PickerTile(languageLabel(language), selected = Settings.language == language) { Settings.setLanguage(language) } }
                                }
                            }
                        }
                        Step.Notifications -> Page(tr(R.string.allowNotifications), tr(R.string.onboardingNotificationsDescription), R.drawable.onboarding_notifications) {
                            NotificationPreview()
                        }
                        Step.Location -> Page(tr(R.string.location), tr(R.string.onboardingLocationDescription), R.drawable.onboarding_location) {
                            val location = Settings.location
                            LocationOptionCard(
                                icon = Glyph.MyLocation,
                                title = tr(R.string.allowLocation),
                                description = tr(R.string.allowLocationDescription),
                                selected = location?.source == "automatic",
                                loading = busy && !LocationDraft.manualExpanded,
                                onClick = {
                                    if (!busy) {
                                        locationTouched = true
                                        requestLocation()
                                    }
                                },
                            )
                            Spacer(Modifier.height(HomeGap))
                            val manual = location?.source == "manual"
                            LocationOptionCard(
                                icon = Glyph.LocationSlash,
                                title = tr(R.string.manualLocation),
                                description = tr(R.string.manualLocationDescription),
                                selected = manual,
                                onClick = {
                                    locationTouched = true
                                    LocationDraft.manualExpanded = !LocationDraft.manualExpanded
                                },
                            ) {
                                AnimatedVisibility(
                                    LocationDraft.manualExpanded,
                                    enter = expandVertically(tween(AppMotion.PAGE, easing = AppMotion.drawer)) + fadeIn(),
                                    exit = shrinkVertically(tween(AppMotion.FAST)) + fadeOut(tween(AppMotion.FAST)),
                                ) {
                                    Column {
                                        Spacer(Modifier.height(16.dp))
                                        Txt(tr(R.string.selectLocation), homeStyle(16, 18, if (manual) p.selectedTitle else homeInk, FontWeight.SemiBold))
                                        Spacer(Modifier.height(12.dp))
                                        ManualLocationField(LocationDraft.country?.name, tr(R.string.selectCountry), manual) { nav.push(Route.CountryPicker) }
                                        Spacer(Modifier.height(8.dp))
                                        ManualLocationField(
                                            LocationDraft.city, tr(R.string.selectCity), manual,
                                            enabled = LocationDraft.country != null && !LocationDraft.updatingManual,
                                            loading = LocationDraft.updatingManual,
                                        ) { nav.push(Route.CityPicker) }
                                    }
                                }
                            }
                        }
                        Step.Theme -> Page(tr(R.string.theme), tr(R.string.onboardingThemeDescription), R.drawable.onboarding_theme) {
                            Box(Modifier.homeCard().padding(vertical = 10.dp)) { ThemePhones() }
                        }
                    }
                }
            }
        }
        Actions(step, busy || LocationDraft.updatingManual, onWall, onBack = { go(Step.entries[step.ordinal - 1]) }, onNext = onNext)
    }
    }
}

/** The steps as dots at the top end, the current one drawn out in the accent and those done a little stronger than those to come. */
@Composable
private fun StepDots(step: Step, onWall: Boolean) {
    val ink = if (onWall) Color(0xFFF1D9A2) else palette.title
    val accent = if (onWall) ink else palette.accent
    Row(
        Modifier.fillMaxWidth().height(44.dp).padding(horizontal = 20.dp).semantics { contentDescription = "${step.ordinal + 1} / ${Step.entries.size}" },
        horizontalArrangement = Arrangement.End,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Step.entries.forEach { each ->
            val width by animateDpAsState(if (each == step) 20.dp else 7.dp, spring(dampingRatio = .8f, stiffness = 500f), label = "dot")
            val color by animateColorAsState(
                when {
                    each == step -> accent
                    each.ordinal < step.ordinal -> ink.copy(alpha = .35f)
                    else -> ink.copy(alpha = .2f)
                },
                tween(250), label = "dotColor",
            )
            Box(Modifier.padding(start = 6.dp).size(width, 7.dp).clip(CircleShape).background(color))
        }
    }
}

/**
 * Automatic, Light and Dark side by side, each a little phone showing Home in that look, with
 * a round tick under it; Automatic is light on the left half and dark on the right.
 */
@Composable
private fun ThemePhones() {
    val p = palette
    val switchTheme = LocalThemeReveal.current
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        listOf(ThemeMode.System, ThemeMode.Light, ThemeMode.Dark).forEach { mode ->
            val chosen = Settings.themeMode == mode
            Column(
                Modifier.weight(1f).pressable({ switchTheme(mode) }, scale = .95f)
                    .semantics { selected = chosen; role = Role.RadioButton },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val shape = RoundedCornerShape(15.dp)
                Box(Modifier.size(72.dp, 142.dp).shadow(3.dp, shape).clip(shape).border(2.5.dp, Color(0xFF1C1C1E), shape)) {
                    MiniHome(mode == ThemeMode.Dark)
                    if (mode == ThemeMode.System) {
                        // Dark on exactly the right half.
                        Box(Modifier.fillMaxSize()
                            .drawWithContent { clipRect(left = size.width / 2) { this@drawWithContent.drawContent() } }) {
                            MiniHome(dark = true)
                        }
                    }
                    Box(Modifier.align(Alignment.TopCenter).padding(top = 5.dp).size(18.dp, 5.dp).clip(CircleShape).background(Color.Black))
                }
                Spacer(Modifier.height(10.dp))
                Txt(themeLabel(mode), homeStyle(15, 17, homeInk, if (chosen) FontWeight.SemiBold else FontWeight.Normal))
                Spacer(Modifier.height(6.dp))
                AppIcon(if (chosen) Glyph.CheckCircle else Glyph.RadioUnchecked, if (chosen) p.accent else p.subtitle.copy(alpha = .5f), 24.dp)
            }
        }
    }
}

/** Home, very small, in the app's light or dark look: the title and date, today's prayers with the next one picked out, the ayah of the day and the bottom bar. */
@Composable
private fun MiniHome(dark: Boolean) {
    val p = palette
    val look = if (dark) com.satechdev.rafeeqapp.ui.Palette.Dark else com.satechdev.rafeeqapp.ui.Palette.Light
    val ink = look.title.copy(alpha = .85f)
    val faint = look.title.copy(alpha = if (dark) .25f else .14f)
    val accent = look.accent
    @Composable fun bar(w: Dp, h: Dp, c: Color) = Box(Modifier.size(w, h).clip(CircleShape).background(c))
    Box(Modifier.fillMaxSize().background(look.background)) {
        Column(Modifier.padding(start = 6.dp, top = 15.dp, end = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            bar(26.dp, 5.dp, ink)
            bar(34.dp, 3.dp, faint)
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(look.card).padding(5.dp), verticalArrangement = Arrangement.spacedBy(3.5.dp)) {
                bar(20.dp, 3.dp, accent)
                bar(30.dp, 5.dp, ink)
                repeat(4) { row ->
                    val next = row == 1
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(2.dp)).background(if (next) accent.copy(alpha = .15f) else Color.Transparent).padding(horizontal = 2.dp, vertical = 1.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.size(3.5.dp).clip(CircleShape).background(if (next) accent else faint))
                        Spacer(Modifier.width(3.dp))
                        bar(14.dp, 2.5.dp, if (next) accent else faint)
                        Spacer(Modifier.weight(1f))
                        bar(9.dp, 2.5.dp, if (next) accent else faint)
                    }
                }
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(6.dp)).background(look.card).padding(5.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(3.dp)) {
                bar(30.dp, 3.dp, ink.copy(alpha = .7f))
                Box(Modifier.fillMaxWidth().height(2.5.dp).clip(CircleShape).background(faint))
                bar(28.dp, 2.5.dp, faint)
            }
        }
        // The bottom bar, Home chosen.
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp).clip(CircleShape).background(look.card).padding(horizontal = 7.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            Box(Modifier.size(4.5.dp).clip(CircleShape).background(accent))
            repeat(3) { Box(Modifier.size(4.5.dp).clip(CircleShape).background(faint)) }
        }
    }
}

/**
 * Title, subtitle, the step's controls, and the artwork filling what is
 * left above the buttons. Scrolls when the controls need the room.
 */
@Composable
private fun Page(
    title: String,
    subtitle: String,
    @DrawableRes picture: Int? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val density = LocalDensity.current
    var contentHeight by remember { mutableIntStateOf(0) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val available = maxHeight
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = HomeSide, top = 20.dp, end = HomeSide, bottom = 28.dp)) {
            Column(Modifier.onSizeChanged { contentHeight = it.height }) {
                Txt(title, homeStyle(30, 32, homeInk, FontWeight.Bold), Modifier.padding(horizontal = 10.dp))
                Spacer(Modifier.height(6.dp))
                Txt(subtitle, homeStyle(17, 19, homeSoft).copy(lineHeight = 1.5.em), Modifier.fillMaxWidth().padding(horizontal = 10.dp))
                Spacer(Modifier.height(24.dp))
                content()
            }
            if (picture != null) {
                // What the text and the page padding leave; the art's own padding sits inside it.
                val used = with(density) { contentHeight.toDp() } + 48.dp
                val room: Dp = (available - used).coerceAtLeast(160.dp)
                Box(Modifier.fillMaxWidth().height(room).padding(top = 12.dp, bottom = (12 + ACTIONS_HEIGHT).dp), contentAlignment = Alignment.Center) {
                    OnboardingPicture(picture)
                }
            }
        }
    }
}

/** A sample prayer reminder, as it will appear. */
@Composable
private fun NotificationPreview() {
    Row(Modifier.homeCard().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(LauncherIcon.current.picture), null, Modifier.size(44.dp).clip(RoundedCornerShape(11.dp)), contentScale = ContentScale.Crop)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt(tr(R.string.onboardingAppName), homeStyle(14, 15, homeSoft), Modifier.weight(1f), maxLines = 1)
                Txt(formatTime(LocalDateTime.now(), TimeFormat.TwelveHour, Settings.language), homeStyle(13, 14, homeSoft), maxLines = 1)
            }
            Txt(tr(R.string.onboardingNotificationTitle), homeStyle(16, 18, homeInk, FontWeight.SemiBold))
            Txt(tr(R.string.onboardingNotificationBody), homeStyle(14, 16, homeSoft))
        }
    }
}

@Composable
private fun Actions(step: Step, loading: Boolean, onWall: Boolean, onBack: () -> Unit, onNext: () -> Unit) {
    val p = palette
    val fill by animateColorAsState(if (onWall) Color(0xFFF1D9A2) else p.accent, tween(250), label = "next")
    val ink = if (onWall) Color(0xFF0B3B38) else p.checkForeground
    Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.Center) {
        Row(
            Modifier.widthIn(max = 680.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (step != Step.Welcome) {
                Box(
                    Modifier.weight(1f).height(ACTIONS_HEIGHT.dp).pressable(if (loading) null else onBack).background(homeCardColor, CircleShape),
                    contentAlignment = Alignment.Center,
                ) { Txt(tr(R.string.back), homeStyle(17, 19, homeInk, FontWeight.SemiBold)) }
            }
            Box(
                Modifier.weight(1f).height(ACTIONS_HEIGHT.dp).pressable(if (loading) null else onNext).background(fill, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (loading) {
                    Spinner(ink, 20.dp)
                } else {
                    Txt(
                        tr(if (step == Step.Welcome) R.string.getStarted else if (step == Step.Theme) R.string.finish else R.string.next),
                        homeStyle(17, 19, ink, FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

/** The step's picture (made with Codex), fading and settling in. */
@Composable
private fun OnboardingPicture(@DrawableRes picture: Int) {
    val still = reducedMotion()
    val t = remember { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (!still) {
            delay(250)
            t.animateTo(1f, tween(800, easing = AppMotion.easeOut))
        }
    }
    Image(
        painterResource(picture), null,
        Modifier.heightIn(max = 320.dp).graphicsLayer {
            alpha = t.value
            val k = .92f + .08f * t.value
            scaleX = k
            scaleY = k
        },
        contentScale = ContentScale.Fit,
    )
}
