package com.satechdev.rafeeqapp.screens

import android.animation.ValueAnimator
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import com.satechdev.rafeeqapp.data.Settings
import com.satechdev.rafeeqapp.data.quran.QuranViewSettings
import com.satechdev.rafeeqapp.ui.AppMotion
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Two fingers on a page make its words bigger or smaller, inside its [limits], and [save] keeps
 * the new size once the fingers lift. What is under the fingers stays under them while the page
 * around it, the [list], is set again.
 */
@Stable
class ReaderZoom(
    private val list: LazyListState?,
    private val scope: CoroutineScope,
    private val haptics: HapticFeedback,
    private val limits: () -> Pair<Float, Float>,
    private val save: (Float) -> Unit,
    private val words: HeldWords? = null,
) {
    /** What the fingers have made of the kept sizes, 1 when they are off the page. */
    var factor by mutableFloatStateOf(1f)
        private set
    /** The page is still being set around the held place. */
    var holding by mutableStateOf(false)
        private set

    private var target = 1f
    private var atLimit = false
    private var letGo: Job? = null

    // The held item, how far down it the fingers are, and where they are on the list.
    private var index = 0
    private var fraction = 0f
    private var fingers = 0f

    fun start(y: Float) {
        letGo?.cancel()
        commit()
        target = 1f
        atLimit = false
        holding = true
        words?.take(y)
        val layout = list?.layoutInfo ?: return
        fingers = y - layout.beforeContentPadding
        val held = layout.visibleItemsInfo.firstOrNull { fingers < it.offset + it.size } ?: layout.visibleItemsInfo.lastOrNull() ?: return
        index = held.index
        fraction = ((fingers - held.offset) / held.size).coerceIn(0f, 1f)
    }

    fun zoomBy(change: Float) {
        val (least, most) = limits()
        // A little give past each end, taken back on letting go.
        target = (target * change).coerceIn(least * .95f, most * 1.05f)
        val now = target <= least || target >= most
        if (now && !atLimit) haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        atLimit = now
        factor = target
    }

    fun end() {
        val (least, most) = limits()
        letGo = scope.launch {
            val within = factor.coerceIn(least, most)
            if (within != factor && ValueAnimator.areAnimatorsEnabled()) animate(factor, within, animationSpec = tween(AppMotion.FAST, easing = AppMotion.easeOut)) { value, _ -> factor = value }
            factor = within
            commit()
            // The last words are still gliding to their places.
            val until = withFrameNanos { it } + 500_000_000
            while (withFrameNanos { it } < until) Unit
            holding = false
        }
    }

    /** Keeps the held place under the fingers, whatever is above it has grown to. */
    fun hold() {
        val held = list?.layoutInfo?.visibleItemsInfo?.firstOrNull { it.index == index } ?: return
        list.requestScrollToItem(index, (fraction * held.size - fingers).roundToInt())
    }

    private fun commit() {
        if (factor == 1f) return
        // Together, so that no frame sees one without the other.
        Snapshot.withMutableSnapshot {
            save(factor)
            factor = 1f
        }
    }
}

/**
 * The words of a page that is not a list but one long piece on a [scroll], [above] and [below]
 * which nothing grows. What is under the fingers stays there when [keep] is called each time the
 * page is measured: its words then move in the very frame they grow.
 */
class HeldWords(private val scroll: ScrollState) {
    var above = 0f
    var below = 0f
    private var fraction = 0f
    private var fingers = 0f
    private val tall get() = scroll.maxValue + scroll.viewportSize - above - below

    fun take(y: Float) {
        fingers = y
        fraction = if (tall > 0) ((scroll.value + y - above) / tall).coerceIn(0f, 1f) else 0f
    }

    fun keep() {
        scroll.dispatchRawDelta(above + fraction * tall - fingers - scroll.value)
    }
}

/** How much smaller and bigger the reader's words can get than [view] has them. */
private fun quranLimits(view: QuranViewSettings): Pair<Float, Float> {
    var least = ARABIC_SIZES.start / view.arabicFontSize
    var most = ARABIC_SIZES.endInclusive / view.arabicFontSize
    // Both stop together, or going to an end and back would change one against the other.
    if (view.showTranslation) {
        least = max(least, TRANSLATION_SIZES.start / view.translationFontSize)
        most = min(most, TRANSLATION_SIZES.endInclusive / view.translationFontSize)
    }
    return min(least, 1f) to max(most, 1f)
}

/** The view settings with the Arabic and the translation [factor] times as big. */
private fun QuranViewSettings.zoomed(factor: Float) = copy(
    arabicFontSize = (arabicFontSize * factor).coerceIn(ARABIC_SIZES),
    translationFontSize = (translationFontSize * factor).coerceIn(TRANSLATION_SIZES),
)

/** The sizes the Arabic and the translation can be set to, by the sliders and by two fingers. */
internal val ARABIC_SIZES = 18f..60f
internal val TRANSLATION_SIZES = 11f..36f

/** The zoom of the Quran's pages, which the view settings keep; other pages give their own [limits] and [save]. */
@Composable
fun rememberReaderZoom(
    list: LazyListState? = null,
    limits: () -> Pair<Float, Float> = { quranLimits(Settings.quranView) },
    save: (Float) -> Unit = { Settings.setQuranView(Settings.quranView.zoomed(it)) },
    words: HeldWords? = null,
): ReaderZoom {
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current
    val zoom = remember(list) { ReaderZoom(list, scope, haptics, limits, save, words) }
    LaunchedEffect(zoom.holding) { while (zoom.holding) withFrameNanos { zoom.hold() } }
    return zoom
}

/** Two fingers belong to the zoom before the list or anything on it sees them. */
fun Modifier.readerZoom(zoom: ReaderZoom) = pointerInput(zoom) {
    awaitEachGesture {
        var zooming = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val down = event.changes.count { it.pressed }
            if (down >= 2) {
                if (!zooming) {
                    zooming = true
                    zoom.start(event.calculateCentroid(useCurrent = true).y)
                }
                zoom.zoomBy(event.calculateZoom())
            }
            if (zooming) event.changes.forEach { it.consume() }
            if (down == 0) break
        }
        if (zooming) zoom.end()
    }
}
