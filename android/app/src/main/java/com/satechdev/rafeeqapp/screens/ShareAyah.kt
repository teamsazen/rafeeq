package com.satechdev.rafeeqapp.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.satechdev.rafeeqapp.Navigator
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.Route
import com.satechdev.rafeeqapp.Toast
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.ShareKind
import com.satechdev.rafeeqapp.data.duas.Dua
import com.satechdev.rafeeqapp.data.shareCounted
import com.satechdev.rafeeqapp.ui.AppIcon
import com.satechdev.rafeeqapp.ui.AppMotion
import com.satechdev.rafeeqapp.ui.Glyph
import com.satechdev.rafeeqapp.ui.Sheets
import com.satechdev.rafeeqapp.ui.Spinner
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.pressable
import com.satechdev.rafeeqapp.ui.style
import com.satechdev.rafeeqapp.tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private const val SHARE_TEXT = "Shared From Rafeeq - Muslim Companion, Islamic App For Muslims.\n\n" +
    "You Can Also Install The App: https://play.google.com/store/apps/details?id=com.satechdev.rafeeqapp"

/** Opens the share sheet for an ayah: its picture, ready to send. */
fun shareAyah(nav: Navigator, surah: Int, ayah: Int) = Sheets.show {
    ShareSheet(tr(R.string.shareAyah), { ShareWords.load(it, surah, ayah, ayah, Settings.quranView.translationEditionId) }) { nav.push(Route.AyahPicture(surah, ayah, it.encode())) }
}

/** The same for a dua: its name stands where a surah's would. */
internal fun shareDua(dua: Dua) = Sheets.show { ShareSheet(tr(R.string.shareDua), { ShareWords.of(it, dua) }, { it.copy(name = ShareName.Plain, number = true, translation = true) }) }

/**
 * An ayah's or a dua's picture, ready to send in the design chosen last for good or in the first one. A swipe
 * shows the next design; Customize opens the picture with everything that can be changed.
 */
@Composable
private fun ShareSheet(title: String, load: suspend (Context) -> ShareWords, dress: (ShareLook) -> ShareLook = { it }, customize: ((ShareLook) -> Unit)? = null) {
    val p = palette
    val context = LocalContext.current
    val sender = rememberPictureSender()
    var words by remember { mutableStateOf<ShareWords?>(null) }
    var look by remember { mutableStateOf(dress(ShareLook.kept ?: ShareLook())) }
    LaunchedEffect(Unit) {
        val loaded = load(context)
        if (ShareLook.kept == null || loaded.dua != null) look = look.copy(shape = ShareCard.shapeFor(look, loaded))
        words = loaded
    }
    // The designs go round without an end, so that there is one on either side of each.
    val count = ShareDesign.entries.size
    val pager = rememberPagerState(count * 100 + look.design.ordinal) { count * 200 }
    val design = ShareDesign.entries[pager.currentPage % count]
    val chosen = look.copy(design = design)

    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(title, style(20.sp, p.title, FontWeight.Bold), Modifier.weight(1f), maxLines = 1)
            val close = tr(R.string.shareClose)
            Box(
                Modifier.size(34.dp).pressable(Sheets::close, scale = .9f).background(p.fill, CircleShape).semantics { contentDescription = close },
                contentAlignment = Alignment.Center,
            ) { AppIcon(Glyph.Close, p.subtitle, 18.dp) }
        }
        Spacer(Modifier.height(14.dp))
        // The pictures run past the sheet's own margins, to its edges.
        BoxWithConstraints(Modifier.outwards(12.dp).fillMaxWidth()) {
            val page = minOf(maxWidth - 88.dp, 340.dp, (LocalConfiguration.current.screenHeightDp * .4f).dp)
            val tall = page * if (look.shape == ShareShape.Square || look.shape == ShareShape.Wide) 1f else 1.15f
            HorizontalPager(
                pager, Modifier.fillMaxWidth().height(tall + 24.dp),
                contentPadding = PaddingValues(horizontal = (maxWidth - page) / 2), pageSpacing = 14.dp, beyondViewportPageCount = 1,
            ) { i ->
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val (w, h) = look.shape.fit(page, tall)
                    SharePicture(look.copy(design = ShareDesign.entries[i % count]), words, Modifier.size(w, h).shadow(7.dp, RoundedCornerShape(18.dp)).clip(RoundedCornerShape(18.dp)))
                }
            }
        }
        AnimatedContent(design, transitionSpec = { fadeIn(tween(160)) togetherWith fadeOut(tween(100)) }, label = "design") {
            Txt(tr(it.title), style(15.sp, p.title, FontWeight.SemiBold), maxLines = 1)
        }
        Row(Modifier.padding(top = 8.dp, bottom = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ShareDesign.entries.forEach {
                val wide by animateDpAsState(if (it == design) 18.dp else 6.dp, tween(AppMotion.FAST), label = "dot")
                val color by animateColorAsState(if (it == design) p.accent else p.subtitle.copy(alpha = .28f), tween(AppMotion.FAST), label = "dotColor")
                Box(Modifier.size(wide, 6.dp).background(color, CircleShape))
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            // Older phones would ask for the whole storage for it.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                QuietAction(LineIcon.Download, tr(R.string.shareSavePhoto)) { words?.let { sender.save(chosen, it) } }
                Spacer(Modifier.width(10.dp))
            }
            QuietAction(LineIcon.Copy, tr(R.string.shareCopyText)) { words?.let { sender.copy(it, chosen.translation) } }
        }
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (customize != null) PillButton(LineIcon.Sliders, tr(R.string.shareCustomize), filled = false, Modifier.weight(1f)) {
                Sheets.close()
                customize(chosen)
            }
            PillButton(LineIcon.Share, tr(R.string.share), filled = true, Modifier.weight(1.12f), busy = sender.busy) { words?.let { sender.share(chosen, it) } }
        }
    }
}

/** Wider than it is given room for, by [by] on either side. */
private fun Modifier.outwards(by: Dp) = layout { measurable, constraints ->
    val edge = by.roundToPx()
    val box = measurable.measure(constraints.offset(horizontal = 2 * edge))
    layout(box.width - 2 * edge, box.height) { box.place(-edge, 0) }
}

/** The largest this shape can be in [w] × [h]. */
internal fun ShareShape.fit(w: Dp, h: Dp): Pair<Dp, Dp> = minOf(w / this.w, h / this.h).let { it * this.w to it * this.h }

/** The picture as it will be shared, drawn off the main thread; the last one stays until the next is ready. */
@Composable
internal fun SharePicture(look: ShareLook, words: ShareWords?, modifier: Modifier = Modifier) {
    val p = palette
    val context = LocalContext.current
    BoxWithConstraints(modifier.background(p.card), contentAlignment = Alignment.Center) {
        val px = constraints.maxWidth
        val asked by rememberUpdatedState(DrawnPicture(look, words, look.dark(p.dark), px))
        var shown by remember { mutableStateOf<Pair<DrawnPicture, ImageBitmap>?>(null) }
        LaunchedEffect(Unit) {
            snapshotFlow { asked }.conflate().collect { ask ->
                val text = ask.words ?: return@collect
                if (ask.px > 0) shown = ask to ShareCard.draw(context, ask.look, text, ask.dark, ask.px).asImageBitmap()
            }
        }
        // Another design fades in; the words on it change at once, to follow a slider.
        AnimatedContent(shown, contentKey = { it?.first?.run { listOf(look.design, look.shape, look.name == ShareName.None, dark) } }, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(260)) }, label = "picture") { now ->
            if (now != null) Image(now.second, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) else Box(Modifier.fillMaxSize())
        }
    }
}

private data class DrawnPicture(val look: ShareLook, val words: ShareWords?, val dark: Boolean, val px: Int)

/** Shares, saves and copies pictures; [busy] while one is being drawn in full. */
internal class PictureSender(private val context: Context, private val text: (Int) -> String, private val dark: () -> Boolean, private val launch: (suspend () -> Unit) -> Unit) {
    var busy by mutableStateOf(false); private set

    fun share(look: ShareLook, words: ShareWords) = draw(look, words) { sharePicture(context, it) }

    fun save(look: ShareLook, words: ShareWords) = draw(look, words) { picture ->
        val saved = withContext(Dispatchers.IO) { runCatching { keep(picture, "Rafeeq ${words.reference.replace(':', '-')}") }.getOrDefault(false) }
        Toast.show(text(if (saved) R.string.sharePhotoSaved else R.string.sharePhotoFailed))
    }

    fun copy(words: ShareWords, translated: Boolean) {
        context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(words.reference, words.plain(translated)))
        // Android 13 and later say so themselves.
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) Toast.show(text(R.string.shareTextCopied))
    }

    /** The picture in full: 1080 pixels on its shortest side. */
    private fun draw(look: ShareLook, words: ShareWords, then: suspend (Bitmap) -> Unit) {
        if (busy) return
        busy = true
        launch {
            runCatching { then(ShareCard.draw(context, look, words, look.dark(dark()), (look.shape.w * 3).toInt())) }
            busy = false
        }
    }

    private fun keep(picture: Bitmap, name: String): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "$name.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Rafeeq")
        }
        val place = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        val written = runCatching { resolver.openOutputStream(place)?.use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) } == true }.getOrDefault(false)
        if (!written) resolver.delete(place, null, null)
        return written
    }
}

@Composable
internal fun rememberPictureSender(): PictureSender {
    val context = LocalContext.current
    val resources by rememberUpdatedState(LocalResources.current)
    val dark by rememberUpdatedState(palette.dark)
    val scope = rememberCoroutineScope()
    return remember { PictureSender(context, { resources.getString(it) }, { dark }) { scope.launch { it() } } }
}

/** Saves the picture in the cache and hands it to the share sheet with the install line. */
internal suspend fun sharePicture(context: Context, bitmap: Bitmap) {
    val file = withContext(Dispatchers.IO) {
        File(context.cacheDir, "shared").apply { mkdirs() }.resolve("rafeeq_ayah_picture.png").also { f ->
            f.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", file)
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, SHARE_TEXT)
        clipData = ClipData.newRawUri(null, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.shareCounted(send, ShareKind.Picture)
}

// ---------- Parts ----------

/** The app's round line icons that its icon fonts lack, on a 24 × 24 grid. */
internal enum class LineIcon(data: String) {
    Share("M12 14.5V3.5M8.2 7L12 3.2 15.8 7M7.5 10.5H6.2A1.7 1.7 0 0 0 4.5 12.2v6.6a1.7 1.7 0 0 0 1.7 1.7h11.6a1.7 1.7 0 0 0 1.7-1.7v-6.6a1.7 1.7 0 0 0-1.7-1.7h-1.3"),
    Copy("M9 9h9.5a1 1 0 0 1 1 1v9.5a1 1 0 0 1-1 1H9a1 1 0 0 1-1-1V10a1 1 0 0 1 1-1zM5 15H4.5a1 1 0 0 1-1-1V4.5a1 1 0 0 1 1-1H14a1 1 0 0 1 1 1V5"),
    Download("M12 4v11M7.5 11L12 15.5 16.5 11M5 19.5h14"),
    Sliders("M4 7h9M17 7h3M4 17h3M11 17h9M15 4.8a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4zM9 14.8a2.2 2.2 0 1 0 0 4.4 2.2 2.2 0 0 0 0-4.4z"),
    Minus("M6 12h12"),
    Heart("M12 20.2C5.6 15.8 3 12.6 3 9a4.7 4.7 0 0 1 9-2.2A4.7 4.7 0 0 1 21 9c0 3.6-2.6 6.8-9 11.2z"),
    Plus("M6 12h12M12 6v12");

    val path = PathParser().parsePathString(data).toPath()
}

@Composable
internal fun LineIcon(icon: LineIcon, color: Color, size: Dp, width: Float = 2f) = Canvas(Modifier.size(size)) {
    scale(this.size.width / 24, androidx.compose.ui.geometry.Offset.Zero) {
        drawPath(icon.path, color, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}

@Composable
private fun QuietAction(icon: LineIcon, text: String, onClick: () -> Unit) {
    val p = palette
    Row(Modifier.pressable(onClick, scale = .95f).padding(horizontal = 12.dp).height(44.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        LineIcon(icon, p.accent, 19.dp, 1.9f)
        Txt(text, style(15.sp, p.accent, FontWeight.SemiBold), maxLines = 1)
    }
}

@Composable
internal fun PillButton(icon: LineIcon, text: String, filled: Boolean, modifier: Modifier = Modifier, height: Dp = 54.dp, busy: Boolean = false, onClick: () -> Unit) {
    val p = palette
    val ink = if (filled) p.checkForeground else p.title
    Row(
        modifier.height(height).pressable(onClick, scale = .97f).background(if (filled) p.accent else p.fill, CircleShape).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (busy) Spinner(ink, 20.dp, 2.dp) else LineIcon(icon, ink, 20.dp)
        Txt(text, style(if (height < 50.dp) 15.sp else 17.sp, ink, FontWeight.SemiBold), maxLines = 1, autoSize = true)
    }
}
