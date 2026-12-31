package com.satechdev.rafeeqapp.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Shader
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.satechdev.rafeeqapp.BuildConfig
import com.satechdev.rafeeqapp.R

/**
 * The app's icon, chosen in Settings: [Light] unless another is picked. The home screen shows it,
 * and so does every place in the app with the icon in it (a shared ayah, a notification, dialogs).
 * Drawn by scripts/icons.sh.
 *
 * Each is an activity-alias that opens the app (AndroidManifest.xml; the choices are in Rafeeq's own,
 * src/rafeeq), and only the chosen one is enabled. That works on every Android the app runs on.
 */
enum class LauncherIcon(val id: String, private val alias: String, @param:DrawableRes val picture: Int, @param:StringRes val title: Int) {
    Light("light", "MainActivity", R.drawable.logo, R.string.iconLight),
    Medium("medium", "IconMedium", R.drawable.icon_medium, R.string.iconMedium),
    Dark("dark", "IconDark", R.drawable.icon_dark, R.string.iconDark),
    Calligraphy("calligraphy", "IconCalligraphy", R.drawable.icon_calligraphy, R.string.iconCalligraphy),
    Moon("moon", "IconMoon", R.drawable.icon_moon, R.string.iconMoon),
    Classic("classic", "IconClassic", R.drawable.icon_classic, R.string.iconClassic);

    companion object {
        /** The Quran app has its one icon. */
        const val OFFERED = !BuildConfig.QURAN
        private const val KEY = "icon"

        var current by mutableStateOf(Light)
            private set

        private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("launcher_icon", Context.MODE_PRIVATE)

        /** Reads what was chosen; a notification does this too, before the app has opened. */
        fun load(context: Context) {
            val id = if (OFFERED) prefs(context).getString(KEY, null) else null
            current = entries.find { it.id == id } ?: Light
        }

        fun choose(context: Context, icon: LauncherIcon) {
            if (icon == current) return
            current = icon
            prefs(context).edit().putString(KEY, icon.id).apply()
            Analytics.event("settings_app_icon_changed", "icon" to icon.id)
        }

        /**
         * Puts the chosen icon on the home screen. Android closes the app's page as its icon changes,
         * so this is done once the app has left the screen.
         */
        fun apply(context: Context) {
            if (!OFFERED) return
            val packages = context.packageManager
            // The chosen one comes on first: the app is never without an icon.
            for (icon in entries.sortedByDescending { it == current }) {
                val name = ComponentName(context.packageName, "com.satechdev.rafeeqapp.${icon.alias}")
                val on = when (packages.getComponentEnabledSetting(name)) {
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED -> true
                    PackageManager.COMPONENT_ENABLED_STATE_DEFAULT -> icon == Light
                    else -> false
                }
                if (on == (icon == current)) continue
                val state = if (on) PackageManager.COMPONENT_ENABLED_STATE_DISABLED else PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                packages.setComponentEnabledSetting(name, state, PackageManager.DONT_KILL_APP)
            }
        }

        /** The chosen icon with its corners rounded, [size] pixels wide. */
        fun rounded(context: Context, size: Int): Bitmap {
            val picture = BitmapFactory.decodeResource(context.resources, current.picture)
            val small = Bitmap.createScaledBitmap(picture, size, size, true)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { shader = BitmapShader(small, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
            val corner = size * .23f
            return Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).also {
                Canvas(it).drawRoundRect(0f, 0f, size.toFloat(), size.toFloat(), corner, corner, paint)
            }
        }
    }
}
