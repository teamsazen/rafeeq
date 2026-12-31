package com.satechdev.rafeeqapp.screens

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.BuildConfig
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.tr
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Spinner
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** A page of reading: the app bar and a centred column of items. */
@Composable
private fun ReadingPage(
    title: String,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
    content: androidx.compose.foundation.lazy.LazyListScope.() -> Unit,
) {
    val nav = LocalNavigator.current
    Column(Modifier.fillMaxSize().background(homePage)) {
        AppBar(title, onBack = nav::pop, actions = actions)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            LazyColumn(
                Modifier.widthIn(max = 760.dp).fillMaxSize(),
                contentPadding = PaddingValues(start = HomeSide, top = 6.dp, end = HomeSide, bottom = 32.dp),
                content = content,
            )
        }
    }
}

/** One earlier release's notes, from assets/releases.json (shared with the iOS app). */
class Release(val title: String, val notes: List<String>)

private fun Context.earlierReleases(): List<Release> = runCatching {
    val json = org.json.JSONArray(assets.open("releases.json").bufferedReader().use { it.readText() })
    List(json.length()) { i ->
        val o = json.getJSONObject(i)
        val notes = o.getJSONArray("notes")
        Release(o.getString("title"), List(notes.length()) { notes.getString(it) })
    }
}.getOrDefault(emptyList())

/** What changed in this release, then in the ones before it. Google Play's mark in the app
 *  bar opens Rafeeq on the store. */
@Composable
fun VersionScreen() {
    val p = palette
    val context = LocalContext.current
    // The Quran app has its own history: only its version and what it holds, not Rafeeq's releases.
    val earlier = remember { if (BuildConfig.QURAN) emptyList() else context.earlierReleases() }
    val storeError = tr(R.string.aboutLinkOpenError)
    val sections = if (BuildConfig.QURAN) emptyList() else listOf(
        R.string.versionDetailsFeatures to R.string.release200FeaturesBody,
        R.string.versionDetailsDesign to R.string.release200DesignBody,
        R.string.versionDetailsEnhancements to R.string.release200EnhancementsBody,
        R.string.versionDetailsBugFixes to R.string.release200BugFixesBody,
    )
    ReadingPage(tr(R.string.version), actions = {
        Box(Modifier.size(44.dp).pressable({ context.openLink(Links.PLAY_STORE, storeError) }, scale = .88f).background(homeCardColor, CircleShape), contentAlignment = Alignment.Center) {
            androidx.compose.foundation.Image(
                androidx.compose.ui.res.painterResource(R.drawable.brand_google_play), tr(R.string.openInStore), Modifier.size(21.dp),
                colorFilter = androidx.compose.ui.graphics.ColorFilter.tint(p.title),
            )
        }
    }) {
        item {
            Column(Modifier.homeCard().padding(18.dp)) {
                Txt(BuildConfig.VERSION_NAME, homeStyle(34, 34, homeInk, FontWeight.Bold))
                Spacer(Modifier.height(6.dp))
                Txt(tr(R.string.release200Intro), homeStyle(16, 18, homeSoft).copy(lineHeight = 1.5.em))
            }
        }
        sections.forEach { (title, body) ->
            item {
                Column(Modifier.padding(top = HomeGap).homeCard().padding(18.dp)) {
                    Txt(tr(title), homeStyle(18, 20, homeInk, FontWeight.SemiBold))
                    Spacer(Modifier.height(6.dp))
                    Txt(tr(body), homeStyle(16, 18, homeSoft).copy(lineHeight = 1.55.em))
                }
            }
        }
        if (earlier.isNotEmpty()) {
            item { HomeSectionTitle(tr(R.string.versionEarlier)) }
            earlier.forEach { release ->
                // The notes are English: they read left to right in Urdu too.
                item {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Column(Modifier.padding(bottom = HomeGap).homeCard().padding(18.dp)) {
                            Txt(release.title, style(17.sp, homeInk, FontWeight.SemiBold, family = AppFonts.sans))
                            release.notes.forEach { note ->
                                Row(Modifier.padding(top = 8.dp)) {
                                    Box(Modifier.padding(top = 7.dp).size(5.dp).clip(CircleShape).background(p.accent))
                                    Spacer(Modifier.width(8.dp))
                                    Txt(note, style(15.sp, homeSoft, lineHeight = 1.45f, family = AppFonts.sans))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One entry in Licences: a library, font or text and its licence. */
class Licence(val name: String, val text: String)

/** res/raw/licenses.json (scripts/flutter_data_to_native.py), read once. */
object LicenceStore {
    @Volatile var cached: List<Licence>? = null
        private set

    suspend fun get(context: Context): List<Licence> = cached ?: withContext(Dispatchers.IO) {
        val json = org.json.JSONArray(context.resources.openRawResource(R.raw.licenses).bufferedReader().use { it.readText() })
        val list = List(json.length()) { json.getJSONObject(it).let { o -> Licence(o.getString("package"), o.getString("text")) } }
        if (BuildConfig.QURAN) listOf(RAFEEQ_LICENCE) + list else list
    }.also { cached = it }
}

/** The Quran app is built from Rafeeq, whose MIT licence asks for its notice in every copy (LICENSE). */
private val RAFEEQ_LICENCE = Licence(
    "Rafeeq",
    "This app is built from Rafeeq.\nhttps://github.com/teamsazen/Rafeeq\n\nMIT License\n\nCopyright (c) 2026 Rafeeq contributors\n\nPermission is hereby granted, free of charge, to any person obtaining a copy of this software and associated documentation files (the \"Software\"), to deal in the Software without restriction, including without limitation the rights to use, copy, modify, merge, publish, distribute, sublicense, and/or sell copies of the Software, and to permit persons to whom the Software is furnished to do so, subject to the following conditions:\n\nThe above copyright notice and this permission notice shall be included in all copies or substantial portions of the Software.\n\nTHE SOFTWARE IS PROVIDED \"AS IS\", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE SOFTWARE.",
)

/** What Rafeeq is built on (licenses_screen.dart). */
@Composable
fun LicencesScreen() {
    val context = LocalContext.current
    val nav = LocalNavigator.current
    val p = palette
    var licences by remember { mutableStateOf(LicenceStore.cached) }
    LaunchedEffect(Unit) { if (licences == null) licences = LicenceStore.get(context) }
    ReadingPage(tr(R.string.licenses)) {
        item { Txt(tr(R.string.licensesIntro), homeStyle(16, 18, homeSoft).copy(lineHeight = 1.5.em), Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) }
        val list = licences
        if (list == null) {
            item { Box(Modifier.fillMaxWidth().padding(48.dp), contentAlignment = Alignment.Center) { Spinner(p.accent, 36.dp, 3.dp) } }
            return@ReadingPage
        }
        list.forEachIndexed { i, licence ->
            item(key = licence.name) {
                ListRow(i == 0, i == list.lastIndex) {
                    Row(
                        Modifier.fillMaxWidth().pressable({ nav.push(com.satechdev.rafeeqapp.Route.LicenceDetail(i)) }).heightIn(min = 54.dp).padding(start = 16.dp, end = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Names are identifiers, so they stay Latin.
                        Txt(licence.name, style(17.sp, homeInk, family = AppFonts.sans).copy(textDirection = TextDirection.Ltr), Modifier.weight(1f), maxLines = 1)
                        RowChevron()
                    }
                }
            }
        }
    }
}

/** One licence in full. */
@Composable
fun LicenceDetailScreen(index: Int) {
    val p = palette
    val licence = LicenceStore.cached?.getOrNull(index) ?: return
    ReadingPage(licence.name) {
        // Licence texts are English and hard-wrapped: each paragraph's lines flow
        // together again, as Flutter's LicenseEntryWithLineBreaks does.
        licence.text.split(Regex("\n\\s*\n")).map { it.trim().replace(Regex("\\s*\n\\s*"), " ") }.forEach { paragraph ->
            item {
                SelectionContainer {
                    Txt(
                        paragraph.trim(),
                        style(14.sp, homeSoft, family = AppFonts.sans, lineHeight = 1.5f).copy(textDirection = TextDirection.Ltr),
                        Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 12.dp),
                    )
                }
            }
        }
    }
}
