package com.satechdev.rafeeqapp.screens

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.audio.Reciter
import com.satechdev.rafeeqapp.ui.AppFonts
import com.satechdev.rafeeqapp.ui.Txt
import com.satechdev.rafeeqapp.ui.palette
import com.satechdev.rafeeqapp.ui.style
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** A reciter's photo, round; their initial until it has loaded, or if there is none. */
@Composable
internal fun ReciterPhoto(reciter: Reciter, size: Dp, modifier: Modifier = Modifier) =
    ReciterPicture(reciter, modifier.size(size).clip(CircleShape), palette.accent, with(LocalDensity.current) { (size * .42f).toSp() })

/** A reciter's photo filling its place, or their [initial] while there is none. */
@Composable
internal fun ReciterPicture(reciter: Reciter, modifier: Modifier, accent: Color, initial: TextUnit = 40.sp) {
    val context = LocalContext.current
    var image by remember(reciter) { mutableStateOf(ReciterPhotos.memory[reciter]) }
    LaunchedEffect(reciter) { if (image == null) image = ReciterPhotos.get(context, reciter) }
    Box(modifier.background(accent.copy(alpha = .14f)), contentAlignment = Alignment.Center) {
        Crossfade(image, animationSpec = tween(250), label = "photo") { shown ->
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                // Portraits: keep the face, near the top.
                if (shown != null) Image(shown, null, Modifier.fillMaxSize(), Alignment.TopCenter, ContentScale.Crop)
                else Txt((if (Settings.language.rtl) reciter.nativeName else reciter.englishName).take(1), style(initial, accent, FontWeight.SemiBold, family = AppFonts.sans), Modifier.clearAndSetSemantics {})
            }
        }
    }
}

/**
 * Reciters' photos: freely licensed ones are fetched once from Wikimedia Commons and kept in the
 * cache folder; the reciters without one there carry a small photo in the app. The same on iOS.
 */
private object ReciterPhotos {
    val memory = HashMap<Reciter, ImageBitmap>()

    suspend fun get(context: Context, reciter: Reciter): ImageBitmap? {
        memory[reciter]?.let { return it }
        return withContext(Dispatchers.IO) { runCatching { load(context, reciter) }.getOrNull() }?.also { memory[reciter] = it }
    }

    private fun load(context: Context, reciter: Reciter): ImageBitmap? {
        inApp(reciter)?.let { return BitmapFactory.decodeResource(context.resources, it)?.asImageBitmap() }
        val link = link(reciter) ?: return null
        val file = File(context.cacheDir, "reciters/${reciter.identifier}.img")
        BitmapFactory.decodeFile(file.path)?.let { return it.asImageBitmap() }
        val connection = URL(link).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 15_000
            connection.readTimeout = 15_000
            connection.setRequestProperty("User-Agent", "Rafeeq/1.0 (Android app)")
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val data = connection.inputStream.use { it.readBytes() }
            val image = BitmapFactory.decodeByteArray(data, 0, data.size) ?: return null
            file.parentFile?.mkdirs()
            file.writeBytes(data)
            return image.asImageBitmap()
        } finally {
            connection.disconnect()
        }
    }

    private fun inApp(reciter: Reciter): Int? = when (reciter) {
        Reciter.Abdullahbasfar -> R.drawable.reciter_abdullahbasfar
        Reciter.Shaatree -> R.drawable.reciter_shaatree
        Reciter.Hanirifai -> R.drawable.reciter_hanirifai
        Reciter.Ibrahimakhbar -> R.drawable.reciter_ibrahimakhbar
        Reciter.Muhammadayyoub -> R.drawable.reciter_muhammadayyoub
        Reciter.Muhammadjibreel -> R.drawable.reciter_muhammadjibreel
        Reciter.Parhizgar -> R.drawable.reciter_parhizgar
        Reciter.Aymanswoaid -> R.drawable.reciter_aymanswoaid
        else -> null
    }

    private fun link(reciter: Reciter): String? = when (reciter) {
        Reciter.Abdurrahmaansudais -> "https://upload.wikimedia.org/wikipedia/commons/thumb/1/18/Abdul-Rahman_Al-Sudais_%28Cropped%2C_2011%29.jpg/500px-Abdul-Rahman_Al-Sudais_%28Cropped%2C_2011%29.jpg"
        Reciter.Abdulsamad -> "https://upload.wikimedia.org/wikipedia/commons/thumb/b/b9/Abdul_Basit_Abd_us-Samad_in_South_Africa_in_1966_%283%29_%28cropped%29.jpg/500px-Abdul_Basit_Abd_us-Samad_in_South_Africa_in_1966_%283%29_%28cropped%29.jpg"
        Reciter.Ahmedajamy -> "https://upload.wikimedia.org/wikipedia/commons/thumb/e/e5/Ahmad_bin_Ali_Al-Ajmi.png/500px-Ahmad_bin_Ali_Al-Ajmi.png"
        Reciter.Alafasy -> "https://upload.wikimedia.org/wikipedia/commons/2/24/%D0%9C%D0%B8%D1%88%D0%B0%D1%80%D0%B8_%D0%A0%D0%B0%D1%88%D0%B8%D0%B4.jpg"
        Reciter.Husary -> "https://upload.wikimedia.org/wikipedia/commons/thumb/7/70/Hussary.jpg/500px-Hussary.jpg"
        Reciter.Husarymujawwad -> "https://upload.wikimedia.org/wikipedia/commons/thumb/7/70/Hussary.jpg/500px-Hussary.jpg"
        Reciter.Hudhaify -> "https://upload.wikimedia.org/wikipedia/commons/d/d7/Huthaify.jpg"
        Reciter.Mahermuaiqly -> "https://upload.wikimedia.org/wikipedia/commons/9/90/Maher_Al_Mueaqly.png"
        Reciter.Saoodshuraym -> "https://upload.wikimedia.org/wikipedia/commons/thumb/1/1e/The_IMAM_of_Holy_Mosque_in_Makka_Al_Mukarramah%2C_Saudi_Arabia%2C_Sheikh_Dr._Saud_Bin_Ibrahem_Al_Shuraim_meeting_the_Vice_President%2C_Shri_Mohd._Hamid_Ansari%2C_in_New_Delhi_on_March_03%2C_2012_%28cropped%29.jpg/500px-The_IMAM_of_Holy_Mosque_in_Makka_Al_Mukarramah%2C_Saudi_Arabia%2C_Sheikh_Dr._Saud_Bin_Ibrahem_Al_Shuraim_meeting_the_Vice_President%2C_Shri_Mohd._Hamid_Ansari%2C_in_New_Delhi_on_March_03%2C_2012_%28cropped%29.jpg"
        Reciter.YasserAlDousaryAyahs -> "https://upload.wikimedia.org/wikipedia/commons/8/8b/Yasser_Al-Dosari_%28cropped%29.jpg"
        else -> null
    }
}
