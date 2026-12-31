package com.satechdev.rafeeqapp.screens

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.LocalNavigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Spinner
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.localNumber
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.quranStyle
import com.satechdev.rafeeqapp.ui.reducedMotion
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString

/*
 * The namaz guide (lib/ui/namaz): the five prayers with their rak'at, the
 * complete guide to praying, and wudu. Like the Flutter screens, the words
 * here are written in both languages in place rather than in the ARB files.
 */

data class NamazStep(
    val id: String,
    val titleEn: String,
    val titleUr: String,
    val arabic: String?,
    val urdu: String?,
    val repeat: Int?,
)

data class NamazPrayer(val id: String, val nameEn: String, val nameUr: String, val fard: Int, val sunnah: Int, val steps: List<NamazStep>)

data class WuduStep(val step: Int, val titleEn: String, val titleUr: String, val descriptionEn: String, val descriptionUr: String, val arabic: String?, val repeat: Int?)

/** res/raw/namaz_prayers.json and wudu_steps.json (scripts/flutter_data_to_native.py), read once. */
object NamazStore {
    @Volatile var prayers: List<NamazPrayer>? = null
        private set
    @Volatile var wudu: List<WuduStep>? = null
        private set

    private fun JSONObject.text(key: String) = optString(key).takeIf { has(key) && !isNull(key) && it.isNotEmpty() }
    private fun JSONObject.count(key: String) = if (has(key) && !isNull(key)) getInt(key) else null

    suspend fun load(context: Context) = withContext(Dispatchers.IO) {
        fun read(id: Int) = JSONArray(context.resources.openRawResource(id).bufferedReader().use { it.readText() })
        if (prayers == null) {
            val json = read(R.raw.namaz_prayers)
            prayers = List(json.length()) { i ->
                json.getJSONObject(i).run {
                    val c = getJSONArray("components")
                    NamazPrayer(
                        getString("id"), getString("nameEn"), getString("nameUr"), getInt("rakaatFard"), getInt("rakaatSunnah"),
                        List(c.length()) { j ->
                            c.getJSONObject(j).run { NamazStep(getString("id"), getString("titleEn"), getString("titleUr"), text("arabicText"), text("urduTranslation"), count("repeatCount")) }
                        },
                    )
                }
            }
        }
        if (wudu == null) {
            val json = read(R.raw.wudu_steps)
            wudu = List(json.length()) { i ->
                json.getJSONObject(i).run {
                    WuduStep(getInt("step"), getString("titleEn"), getString("titleUr"), getString("descriptionEn"), getString("descriptionUr"), text("arabicText"), count("repeatCount"))
                }
            }
        }
    }
}

@Composable
internal fun rememberNamaz(): Boolean {
    val context = LocalContext.current
    var ready by remember { mutableStateOf(NamazStore.prayers != null && NamazStore.wudu != null) }
    LaunchedEffect(Unit) {
        if (!ready) {
            NamazStore.load(context)
            ready = true
        }
    }
    return ready
}

private class RakatPart(val type: String, val count: Int) {
    fun label(urdu: Boolean) = when (type) {
        "sunnah" -> if (urdu) "سنت" else "Sunnah"
        "fard" -> if (urdu) "فرض" else "Fard"
        "nafl" -> if (urdu) "نفل" else "Nafl"
        "witr" -> if (urdu) "وتر" else "Witr"
        else -> type
    }
}

/** The rak'at of each prayer in order, as prayerBreakdown. */
private fun breakdown(prayer: NamazPrayer): List<RakatPart> = when (prayer.id) {
    "fajr" -> listOf(RakatPart("sunnah", 2), RakatPart("fard", 2))
    "duhr" -> listOf(RakatPart("sunnah", 4), RakatPart("fard", 4), RakatPart("sunnah", 2), RakatPart("nafl", 2))
    "asr" -> listOf(RakatPart("sunnah", 4), RakatPart("fard", 4))
    "maghrib" -> listOf(RakatPart("fard", 3), RakatPart("sunnah", 2), RakatPart("nafl", 2))
    "isha" -> listOf(RakatPart("sunnah", 4), RakatPart("fard", 4), RakatPart("sunnah", 2), RakatPart("nafl", 2), RakatPart("witr", 3), RakatPart("nafl", 2))
    else -> listOfNotNull(prayer.sunnah.takeIf { it > 0 }?.let { RakatPart("sunnah", it) }, prayer.fard.takeIf { it > 0 }?.let { RakatPart("fard", it) })
}

/** A screen of cards that rise in one after another as it opens. */
@Composable
private fun StaggeredList(title: String, content: LazyListScope.() -> Unit) {
    val nav = LocalNavigator.current
    val p = palette
    Column(Modifier.fillMaxSize().background(homePage)) {
        AppBar(title, onBack = nav::pop)
        if (!rememberNamaz()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner(p.accent, 36.dp, 3.dp) }
            return@Column
        }
        GuidePage(top = 6.dp, content = content)
    }
}

/** Rises a little and fades in, [index] steps after the screen opens; only the first screenful waits. */
@Composable
internal fun Modifier.riseIn(index: Int): Modifier {
    val still = reducedMotion()
    val t = remember { Animatable(if (still || index > 8) 1f else 0f) }
    LaunchedEffect(Unit) {
        if (t.value < 1f) {
            delay(40L * index)
            t.animateTo(1f, tween(320))
        }
    }
    return graphicsLayer {
        alpha = t.value
        translationY = (1 - t.value) * 24.dp.toPx()
    }
}

/** A prayer's row: its name and rak'at, and every rak'ah as a small mihrab, by kind and in the order they are prayed. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PrayerTile(prayer: NamazPrayer) {
    val urdu = Settings.language.rtl
    val parts = breakdown(prayer)
    val total = localNumber(parts.sumOf { it.count })
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt((if (urdu) prayer.nameUr else prayer.nameEn), homeStyle(18, 21, homeInk, FontWeight.SemiBold), Modifier.weight(1f), maxLines = 1)
            Txt(if (urdu) "$total رکعت" else "$total rakat", homeStyle(15, 17, homeSoft), maxLines = 1)
        }
        Spacer(Modifier.height(10.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            parts.forEach { part ->
                Column {
                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) { repeat(part.count) { Mihrab(part.type) } }
                    Spacer(Modifier.height(4.dp))
                    Txt("${localNumber(part.count)} ${part.label(urdu)}", homeStyle(14, 15, homeSoft), maxLines = 1)
                }
            }
        }
    }
}

/** What the mihrabs' colours mean. */
@Composable
internal fun MihrabKey() = Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterHorizontally)) {
    listOf("fard", "sunnah", "nafl", "witr").forEach { type ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Mihrab(type, 10.dp)
            Spacer(Modifier.width(6.dp))
            Txt(RakatPart(type, 1).label(Settings.language.rtl), homeStyle(14, 15, homeSoft), maxLines = 1)
        }
    }
}

/** One rak'ah: filled for a fard, light for a sunnah, dashed for a nafl and golden for a witr. */
@Composable
private fun Mihrab(type: String, width: Dp = 13.dp) {
    val dark = palette.dark
    val (fill, edge) = when (type) {
        "fard" -> if (dark) Color(0xFF6CC4B8) to Color(0xFF6CC4B8) else Color(0xFF0F5E59) to Color(0xFF0F5E59)
        "sunnah" -> if (dark) Color(0xFF24453F) to Color(0xFF6CC4B8) else Color(0xFFCFE6E1) to Color(0xFF0F7370)
        "witr" -> Color(0xFFE9C46A) to if (dark) Color(0xFFE9C46A) else Color(0xFFB98A22)
        else -> Color.Transparent to if (dark) Color.White.copy(alpha = .45f) else Color(0xFF9AA5A3)
    }
    Canvas(Modifier.size(width, width * 1.72f)) {
        val u = size.width / 15f
        val arch = Path().apply {
            moveTo(u, 24.4f * u); lineTo(u, 11 * u)
            cubicTo(u, 6 * u, 5 * u, 5 * u, 7.5f * u, u)
            cubicTo(10 * u, 5 * u, 14 * u, 6 * u, 14 * u, 11 * u)
            lineTo(14 * u, 24.4f * u); close()
        }
        drawPath(arch, fill)
        drawPath(arch, edge, style = Stroke(1.3f * u, pathEffect = if (type == "nafl") PathEffect.dashPathEffect(floatArrayOf(2.4f * u, 1.9f * u)) else null))
    }
}

/** The ways into the guides: how to pray, and wudu. */
@Composable
internal fun GuideCards(prayer: Boolean = true) = Unzoomed {
    val nav = LocalNavigator.current
    val urdu = Settings.language.rtl
    Row(Modifier.fillMaxWidth().padding(bottom = HomeGap), horizontalArrangement = Arrangement.spacedBy(HomeGap)) {
        if (prayer) PictureCard(if (urdu) "نماز کا طریقہ" else "Namaz guide", if (urdu) "قدم بہ قدم" else "Step by step", PictureCardArt.Rug, Modifier.weight(1f)) { nav.push(Route.NamazGuide) }
        PictureCard(if (urdu) "وضو کا طریقہ" else "Wudu guide", if (urdu) "نماز سے پہلے" else "Before prayer", PictureCardArt.Water, Modifier.weight(1f), if (prayer) 116.dp else 92.dp) { nav.push(Route.Wudu) }
    }
}

private class GuideStep(val id: String, val titleEn: String, val titleUr: String, val english: String)

private const val FATIHA_EN = "All praise belongs to Allah, Lord of all worlds, the Most Compassionate, the Most Merciful, Master of the Day of Judgment. You alone we worship and You alone we ask for help. Guide us to the straight path, the path of those You have blessed, not those who earned anger nor those who went astray."
private const val IKHLAS_EN = "Say: He is Allah, the One. Allah, the Eternal Refuge. He neither begets nor is born, and none is comparable to Him."

/** The steps of a two rak'ah prayer, as _buildGuideSteps. */
private val guideSteps = listOf(
    GuideStep("takbeer", "Takbeer", "تکبیر", "Allah is the Greatest."),
    GuideStep("thana", "Sana", "ثناء", "Glory and praise are Yours, O Allah. Blessed is Your name, exalted is Your majesty, and there is no deity besides You."),
    GuideStep("tauz", "Ta'awwuz", "تعوذ", "I seek refuge in Allah from Satan, the rejected."),
    GuideStep("tasmiah", "Tasmiah", "تسمیہ", "In the name of Allah, the Most Compassionate, the Most Merciful."),
    GuideStep("fatiha", "Al-Fatiha", "الفاتحہ", FATIHA_EN),
    GuideStep("ameen", "Aameen", "آمین", "O Allah, accept this prayer."),
    GuideStep("surah_ikhlas", "Al-Ikhlas", "الاخلاص", IKHLAS_EN),
    GuideStep("ruku", "Ruku", "رکوع", "Glory be to my Lord, the Magnificent."),
    GuideStep("qiyam_ruku", "Standing From Ruku", "رکوع سے قیام", "Allah hears the one who praises Him."),
    GuideStep("response_qiyam", "Response", "جواب", "Our Lord, all praise belongs to You."),
    GuideStep("sajdah_1", "First Sajdah", "پہلا سجدہ", "Glory be to my Lord, the Most High."),
    GuideStep("jalsa_1", "Jalsa", "جلسہ", "Allah is the Greatest."),
    GuideStep("sajdah_2", "Second Sajdah", "دوسرا سجدہ", "Glory be to my Lord, the Most High."),
    GuideStep("second_rakat", "Second Raka - Standing", "دوسری رکعت کے لیے قیام", "Allah is the Greatest."),
    GuideStep("fatiha_2", "Al-Fatiha", "الفاتحہ", FATIHA_EN),
    GuideStep("surah_ikhlas", "Al-Ikhlas", "الاخلاص", IKHLAS_EN),
    GuideStep("ruku_2", "Ruku", "رکوع", "Glory be to my Lord, the Magnificent."),
    GuideStep("qiyam_ruku_2", "Standing From Ruku", "رکوع سے قیام", "Allah hears the one who praises Him."),
    GuideStep("response_qiyam_2", "Response", "جواب", "Our Lord, all praise belongs to You."),
    GuideStep("sajdah_1_2", "First Sajdah", "پہلا سجدہ", "Glory be to my Lord, the Most High."),
    GuideStep("jalsa_2", "Jalsa", "جلسہ", "Allah is the Greatest."),
    GuideStep("sajdah_2_2", "Second Sajdah", "دوسرا سجدہ", "Glory be to my Lord, the Most High."),
    GuideStep(
        "tashahhud", "Tashahhud", "تشہد",
        "All greetings, prayers, and pure words belong to Allah. Peace, mercy, and blessings of Allah be upon you, O Prophet. Peace be upon us and upon the righteous servants of Allah. I testify that there is no deity but Allah, and Muhammad ﷺ is His servant and messenger.",
    ),
    GuideStep(
        "darood", "Darood Sharif", "درود شریف",
        "O Allah, send mercy and blessings upon Muhammad ﷺ and the family of Muhammad ﷺ as You sent mercy and blessings upon Ibrahim and the family of Ibrahim. Surely You are Praiseworthy and Glorious.",
    ),
    GuideStep(
        "dua", "Dua", "دعا",
        "O Allah, I seek refuge in You from the punishment of Hell, the punishment of the grave, the trials of life and death, and the evil trial of the Dajjal.",
    ),
    GuideStep("salam_right", "Salam - Turn Right", "سلام - دائیں جانب", "Peace and the mercy of Allah be upon you."),
    GuideStep("salam_left", "Salam - Turn Left", "سلام - بائیں جانب", "Peace and the mercy of Allah be upon you."),
)

/** The complete guide: wudu, then each step of the prayer (namaz_guide_screen.dart). */
@Composable
fun NamazGuideScreen() {
    val nav = LocalNavigator.current
    val urdu = Settings.language.rtl
    StaggeredList(if (urdu) "مکمل نماز گائیڈ" else "Complete Namaz Guide") {
        item(key = "wudu") { GuideCards(prayer = false) }
        val components = NamazStore.prayers?.firstOrNull()?.steps.orEmpty().associateBy { it.id }
        val steps = guideSteps.mapNotNull { g -> components[g.id]?.let { g to it } }
        itemsIndexed(steps) { i, (guide, step) ->
            StepCard(
                i + 1, if (urdu) guide.titleUr else guide.titleEn, step.repeat, step.arabic,
                if (urdu) step.urdu.orEmpty() else guide.english, first = i == 0, last = i == steps.lastIndex,
            )
        }
    }
}

/** The steps of wudu (wudu_screen.dart). */
@Composable
fun WuduScreen() {
    val urdu = Settings.language.rtl
    StaggeredList(if (urdu) "وضو کا طریقہ" else "Wudu Guide") {
        itemsIndexed(NamazStore.wudu.orEmpty(), key = { _, it -> it.step }) { i, step ->
            StepCard(
                step.step, if (urdu) step.titleUr else step.titleEn, step.repeat, step.arabic,
                if (urdu) step.descriptionUr else step.descriptionEn, first = i == 0, last = i == NamazStore.wudu.orEmpty().lastIndex,
                arabicFirst = false, water = true,
            )
        }
    }
}

/** A part of the cream page the steps are written on: round at its [first] part's top and its [last] one's foot, with a fine gold line over the others. */
@Composable
internal fun PagePart(first: Boolean, last: Boolean, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val top = if (first) HomeCorner else 0.dp
    val foot = if (last) HomeCorner else 0.dp
    Column(modifier.fillMaxWidth().clip(RoundedCornerShape(top, top, foot, foot)).background(nameTone.paper)) {
        if (!first) Box(Modifier.padding(horizontal = 14.dp).fillMaxWidth().height(1.dp).background(NameTone.Gold.copy(alpha = .4f)))
        Column(Modifier.padding(start = 14.dp, top = 14.dp, end = 16.dp, bottom = 16.dp), content = content)
    }
}

/** A step's number on its star, its name, and how many times it is said or done: in drops of water for wudu. */
@Composable
internal fun StepTitle(number: Int?, title: String, repeat: Int? = null, water: Boolean = false) {
    val tone = nameTone
    Row(verticalAlignment = Alignment.CenterVertically) {
        if (number != null) {
            StarNumber(number)
            Spacer(Modifier.width(10.dp))
        }
        Txt(title, homeStyle(18, 21, tone.text, FontWeight.SemiBold), Modifier.weight(1f))
        if ((repeat ?: 1) > 1) {
            Spacer(Modifier.width(8.dp))
            if (water) repeat(repeat!!) { Canvas(Modifier.size(11.dp, 15.dp)) { drop(center, size.height / 48, Color(0xFF2E93A8)) } }
            Spacer(Modifier.width(5.dp))
            Txt("${localNumber(repeat!!)}×", style(15.sp, if (palette.dark) NameTone.Gold else Color(0xFF94651A), FontWeight.SemiBold, family = AppFonts.sans))
        }
    }
}

/** Arabic to recite, from the right, with a little more room between its words than the font leaves. */
@Composable
internal fun StepArabic(text: String) =
    BasicText(remember(text) { buildAnnotatedString { append(text); text.forEachIndexed { i, c -> if (c == ' ') addStyle(SpanStyle(letterSpacing = .2.em), i, i + 1) } } }, style = quranStyle(29.sp, nameTone.ink, TextAlign.Right).copy(lineHeight = 1.8.em, textDirection = TextDirection.Rtl), modifier = Modifier.fillMaxWidth().padding(top = 8.dp))

/** What a step means, or how it is done. */
@Composable
internal fun StepWords(text: String) =
    Txt(text, homeStyle(17, 20, nameTone.text.copy(alpha = .8f)).copy(lineHeight = if (Settings.language.rtl) 1.7.em else 1.45.em), Modifier.fillMaxWidth().padding(top = 8.dp))

/** A step of a prayer or of wudu on the page. Wudu puts how it is done before the Arabic. */
@Composable
internal fun StepCard(
    number: Int?, title: String, repeat: Int?, arabic: String?, words: String, first: Boolean, last: Boolean,
    arabicFirst: Boolean = true, water: Boolean = false,
) = PagePart(first, last) {
    StepTitle(number, title, repeat, water)
    if (!arabic.isNullOrEmpty() && arabicFirst) StepArabic(arabic)
    if (words.isNotEmpty()) StepWords(words)
    if (!arabic.isNullOrEmpty() && !arabicFirst) StepArabic(arabic)
}
