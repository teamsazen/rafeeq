package com.satechdev.rafeeqapp.screens

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import com.satechdev.rafeeqapp.R
import com.satechdev.rafeeqapp.data.LauncherIcon
import com.satechdev.rafeeqapp.data.hijri.HijriDate
import com.satechdev.rafeeqapp.data.prayer.AsrMethod
import com.satechdev.rafeeqapp.data.prayer.HighLatitude
import com.satechdev.rafeeqapp.data.prayer.PrayerCalcMethod
import com.satechdev.rafeeqapp.data.prayer.SUHOOR_BEFORE_FAJR
import com.satechdev.rafeeqapp.data.prayer.UserLocation
import com.satechdev.rafeeqapp.data.prayer.prayerTimes
import com.satechdev.rafeeqapp.ui.Calligraphy
import com.satechdev.rafeeqapp.ui.QuranMark
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/** A Ramadan as the film shows it: its first and last days, and the first five with their times, worked out for Lahore as the app works out everyone's. */
internal class FilmRamadan(val year: Int, val first: LocalDate, val last: LocalDate, val days: List<Day>) {
    class Day(val date: LocalDate, val suhoor: LocalTime, val iftar: LocalTime)

    companion object {
        const val CITY = "Lahore"
        private val place = UserLocation(31.5497, 74.3436, CITY)
        private val zone = ZoneId.of("Asia/Karachi")

        private fun of(year: Int): FilmRamadan {
            val first = HijriDate.toGregorian(year, 9, 1)
            fun day(date: LocalDate): Day {
                val times = prayerTimes(place, date, PrayerCalcMethod.Karachi, AsrMethod.Hanafi, HighLatitude.AngleBased)
                fun at(time: Long) = Instant.ofEpochMilli(time).atZone(zone).toLocalTime()
                return Day(date, at(times.fajr).minusMinutes(SUHOOR_BEFORE_FAJR), at(times.maghrib))
            }
            return FilmRamadan(year, first, first.plusDays(HijriDate.daysInMonth(year, 9) - 1L), List(5) { day(first.plusDays(it.toLong())) })
        }

        /** The one that is coming (or on now), between the one before it and the one after. */
        fun three(today: LocalDate): List<FilmRamadan> {
            val now = HijriDate.of(today)
            val coming = (if (now.month > 9) now.year + 1 else now.year).coerceIn(1357, 1499)
            return listOf(coming - 1, coming, coming + 1).map(::of)
        }
    }
}

/** The film's pictures, made once for the size they are seen at: [unit] is the pixels in one of its points. */
internal class FilmPictures(context: Context, unit: Float) {
    /** The app's name, white, to be tinted, and the soft shade that keeps it clear of a bright sky. */
    val name: ImageBitmap
    val nameShade: ImageBitmap
    /** The icon's "القرآن الكريم". */
    val mark: ImageBitmap
    /** The icons with their corners rounded, in the order they pass; the app's own is first. */
    val icons: List<ImageBitmap>
    val views: List<FilmQibla>

    init {
        val wide = (NAME * unit).toInt()
        val scale = wide / Calligraphy.WIDTH
        fun word(edge: Float, paint: Paint) = Bitmap.createBitmap((wide + edge * 2).toInt(), (Calligraphy.HEIGHT * scale + edge * 2).toInt(), Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            canvas.translate(edge - Calligraphy.LEFT * scale, edge - Calligraphy.TOP * scale)
            canvas.scale(scale, scale)
            canvas.drawPath(Calligraphy.path(context).asAndroidPath(), paint)
        }.asImageBitmap()
        name = word(0f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE })
        nameShade = word(SHADE * unit, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(10, 20, 50)
            maskFilter = BlurMaskFilter(SHADE * unit * .55f / scale, BlurMaskFilter.Blur.NORMAL)
        })
        val side = MARK * unit / QuranMark.WIDTH
        mark = Bitmap.createBitmap((MARK * unit).toInt() + 1, (QuranMark.HEIGHT * side).toInt() + 1, Bitmap.Config.ARGB_8888).also {
            val canvas = Canvas(it)
            canvas.scale(side, side)
            canvas.drawPath(QuranMark.path(context).asAndroidPath(), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFF0A4F48.toInt() })
        }.asImageBitmap()
        icons = listOf(LauncherIcon.Light, LauncherIcon.Moon, LauncherIcon.Medium, LauncherIcon.Classic, LauncherIcon.Dark, LauncherIcon.Calligraphy)
            .map { rounded(context, it.picture, (ICON * unit).toInt()) }
        views = listOf(false, true).map { FilmQibla(context, it) }
    }

    private fun rounded(context: Context, @DrawableRes id: Int, size: Int): ImageBitmap {
        val small = Bitmap.createScaledBitmap(BitmapFactory.decodeResource(context.resources, id), size, size, true)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(small, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        val corner = size * ICON_CORNER
        return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
            Canvas(it).drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), corner, corner, paint)
            it.setHasMipMap(true)
        }.asImageBitmap()
    }

    companion object {
        const val NAME = 230f
        const val SHADE = 26f
        const val MARK = 246.4f
        const val ICON = 176f
        const val ICON_CORNER = .235f
    }
}

/** The app's own view of the Qibla (QiblaScene), by day or by night, in its layers. */
internal class FilmQibla(context: Context, night: Boolean) {
    private fun Context.read(@DrawableRes id: Int) = BitmapFactory.decodeResource(resources, id, BitmapFactory.Options().apply { inScaled = false })
        .also { it.setHasMipMap(true) }.asImageBitmap()

    val arcade = context.read(if (night) R.drawable.qibla_arcade_night else R.drawable.qibla_arcade_day)
    val floor = context.read(if (night) R.drawable.qibla_floor_night else R.drawable.qibla_floor_day)
    val beyond = context.read(if (night) R.drawable.qibla_beyond_night else R.drawable.qibla_beyond_day)
    val kaaba = context.read(if (night) R.drawable.qibla_kaaba_night else R.drawable.qibla_kaaba_day)
    val before = context.read(if (night) R.drawable.qibla_before_night else R.drawable.qibla_before_day)
}
