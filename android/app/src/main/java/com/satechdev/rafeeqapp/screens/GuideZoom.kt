package com.satechdev.rafeeqapp.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.satechdev.rafeeqapp.data.Settings

/** How big the words of the namaz, janaza, Eid and wudu pages are: one size for all of them, kept. */
private object GuideText {
    private const val KEY = "guideTextScale"
    private val sizes = .8f..2f

    var scale by mutableFloatStateOf(Settings.string(KEY)?.toFloatOrNull()?.coerceIn(sizes) ?: 1f)
        private set

    fun limits() = sizes.start / scale to sizes.endInclusive / scale

    fun zoom(factor: Float) {
        scale = (scale * factor).coerceIn(sizes)
        Settings.setString(KEY, scale.toString())
    }
}

/** The screen's own density, with its text [zoom] times as big. */
private data class ZoomedText(private val screen: Density, private val zoom: Float) : Density {
    override val density get() = screen.density
    override val fontScale get() = screen.fontScale * zoom
    override fun TextUnit.toDp(): Dp = with(screen) { this@toDp.toDp() } * zoom
    override fun Dp.toSp(): TextUnit = with(screen) { (this@toSp / zoom).toSp() }
}

private val LocalScreenDensity = staticCompositionLocalOf<Density?> { null }

/** What keeps its size on a page that is zoomed: buttons and cards with pictures. */
@Composable
internal fun Unzoomed(content: @Composable () -> Unit) =
    CompositionLocalProvider(LocalDensity provides (LocalScreenDensity.current ?: LocalDensity.current), content = content)

/** A page of the guides, whose words two fingers make bigger or smaller. */
@Composable
internal fun GuidePage(top: Dp = 0.dp, content: LazyListScope.() -> Unit) {
    val list = rememberLazyListState()
    val zoom = rememberReaderZoom(list, GuideText::limits, GuideText::zoom)
    val screen = LocalDensity.current
    val scale = GuideText.scale * zoom.factor
    val density = remember(screen, scale) { if (scale == 1f) screen else ZoomedText(screen, scale) }
    Box(Modifier.fillMaxSize().readerZoom(zoom), contentAlignment = Alignment.TopCenter) {
        CompositionLocalProvider(LocalScreenDensity provides screen, LocalDensity provides density) {
            LazyColumn(
                Modifier.widthIn(max = 760.dp).fillMaxSize(),
                state = list,
                contentPadding = PaddingValues(start = HomeSide, top = top, end = HomeSide, bottom = playerAwareBottom),
                content = content,
            )
        }
    }
}
