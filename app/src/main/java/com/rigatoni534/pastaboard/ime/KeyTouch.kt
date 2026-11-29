package com.rigatoni534.pastaboard.ime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.changedToUpIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import com.rigatoni534.pastaboard.touch.KeyGeom
import com.rigatoni534.pastaboard.touch.TouchModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.max

/** A tap on a character key, with every nearby character key it could have been meant for. */
data class TouchSample(val point: Offset, val candidates: List<KeyGeom>) {
    fun offsetFor(key: String): Offset? =
        candidates.firstOrNull { it.key == key }?.let { TouchModel.offset(point, it.rect) }
}

/** Hears what the keyboard did with each touch: used for learning and by the trainer. */
interface TouchObserver {
    /** A character key was typed from a normal tap. [key] is the model key (e.g. "q"). */
    fun onCharCommitted(sample: TouchSample, key: String) {}

    /** Any other key: "backspace", "space", "enter", "shift", "alternate" (long-press), ... */
    fun onSpecial(id: String) {}
}

/** Keys register here so one handler can decide which key each touch was meant for. */
class KeyRegistry {
    class Entry(val id: String) {
        /** Set for character keys (e.g. "q", ","); null for special keys (shift, space, ...). */
        var modelKey: String? = null
        var coords: LayoutCoordinates? = null
        var onTap: () -> Unit = {}
        var onLongPress: (() -> Unit)? = null
        var repeat = false
        var pressPreview: String? = null
        var longPressPreview: String? = null
        /** Horizontal swipes on this key (the space bar moves the caret): called with ±1 per step. */
        var onSwipe: ((Int) -> Unit)? = null
    }

    val entries = LinkedHashMap<String, Entry>()
    val pressed = mutableStateMapOf<String, Boolean>()
}

val LocalKeyRegistry = staticCompositionLocalOf<KeyRegistry?> { null }

private const val RepeatDelayMs = 400L
private const val RepeatIntervalMs = 50L

/**
 * Touch handling for a whole key area:
 *  - special keys are hit-tested (gaps go to the nearest key);
 *  - character keys are chosen by [TouchModel] (learned hitboxes + letter model);
 *  - multi-touch rollover: a new finger commits any key still held by another finger.
 */
@Composable
fun rememberKeyTouchModifier(
    registry: KeyRegistry,
    wordSoFar: () -> String?,
    observer: TouchObserver?,
): Modifier {
    val haptics = LocalKeyHaptics.current
    val previews = LocalKeyPreview.current
    val showPressPreview = LocalShowPressPreview.current
    val longPressMs by rememberUpdatedState(LocalKeyAppearance.current.longPressMs)
    val container = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val currentWord by rememberUpdatedState(wordSoFar)
    val currentObserver by rememberUpdatedState(observer)
    val currentShowPress by rememberUpdatedState(showPressPreview)

    return Modifier
        .onPlaced { container[0] = it }
        .pointerInput(registry) {
            coroutineScope {
                class Active(val entry: KeyRegistry.Entry, val sample: TouchSample?) {
                    var job: Job? = null
                    var longFired = false
                    var previewId = -1L
                    var done = false
                    var dragX = 0f
                    var swiped = false
                }
                val active = HashMap<PointerId, Active>()

                fun distanceToRect(p: Offset, r: Rect): Float {
                    val dx = max(max(r.left - p.x, 0f), p.x - r.right)
                    val dy = max(max(r.top - p.y, 0f), p.y - r.bottom)
                    return dx * dx + dy * dy
                }

                fun resolve(p: Offset): Pair<KeyRegistry.Entry, TouchSample?>? {
                    val c = container[0]?.takeIf { it.isAttached } ?: return null
                    val geoms = registry.entries.values.mapNotNull { e ->
                        e.coords?.takeIf { it.isAttached }?.let { e to c.localBoundingBoxOf(it) }
                    }
                    if (geoms.isEmpty()) return null
                    val nearest = geoms.minBy { distanceToRect(p, it.second) }
                    if (nearest.first.modelKey == null) return nearest.first to null

                    val chars = geoms.filter { it.first.modelKey != null }
                    val candidates = chars
                        .filter { (_, r) -> abs(p.x - r.center.x) < 2.5f * r.width && abs(p.y - r.center.y) < 2.5f * r.height }
                        .map { (e, r) -> KeyGeom(e.modelKey!!, r) }
                    val key = TouchModel.resolve(p, candidates, currentWord()) ?: return nearest.first to null
                    val entry = chars.firstOrNull { it.first.modelKey == key }?.first ?: nearest.first
                    return entry to TouchSample(p, candidates)
                }

                fun release(a: Active, commit: Boolean) {
                    if (a.done) return
                    a.done = true
                    a.job?.cancel()
                    registry.pressed.remove(a.entry.id)
                    previews?.hide(a.previewId)
                    if (!commit || a.swiped) return
                    val e = a.entry
                    when {
                        e.repeat -> Unit // already fired on press
                        a.longFired -> {
                            e.onLongPress?.invoke()
                            currentObserver?.onSpecial("alternate")
                        }
                        else -> {
                            e.onTap()
                            val key = e.modelKey
                            if (key != null && a.sample != null) currentObserver?.onCharCommitted(a.sample, key)
                            else currentObserver?.onSpecial(e.id)
                        }
                    }
                }

                fun press(entry: KeyRegistry.Entry, sample: TouchSample?): Active {
                    val a = Active(entry, sample)
                    registry.pressed[entry.id] = true
                    haptics?.tap()
                    val rootBounds = entry.coords?.takeIf { it.isAttached }?.boundsInRoot()
                    if (currentShowPress && rootBounds != null) {
                        entry.pressPreview?.let { a.previewId = previews?.show(it, rootBounds) ?: -1L }
                    }
                    when {
                        entry.repeat -> {
                            entry.onTap()
                            currentObserver?.onSpecial(entry.id)
                            a.job = launch {
                                delay(RepeatDelayMs)
                                while (isActive) {
                                    entry.onTap()
                                    currentObserver?.onSpecial(entry.id)
                                    haptics?.tap()
                                    delay(RepeatIntervalMs)
                                }
                            }
                        }
                        entry.onLongPress != null -> a.job = launch {
                            delay(longPressMs)
                            a.longFired = true
                            val alt = entry.longPressPreview
                            if (alt != null && rootBounds != null) {
                                a.previewId = previews?.show(alt, rootBounds, alternate = true) ?: -1L
                            }
                            haptics?.longPress()
                        }
                    }
                    return a
                }

                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        for (change in event.changes) {
                            when {
                                change.changedToDownIgnoreConsumed() -> {
                                    change.consume()
                                    // Rollover: commit whatever the other fingers are holding.
                                    active.values.forEach { if (!it.entry.repeat) release(it, commit = true) }
                                    val (entry, sample) = resolve(change.position) ?: continue
                                    active[change.id] = press(entry, sample)
                                }
                                change.changedToUpIgnoreConsumed() -> {
                                    change.consume()
                                    active.remove(change.id)?.let { release(it, commit = true) }
                                }
                                change.pressed -> {
                                    // Swipe along the space bar: one caret step per ~12dp.
                                    val a = active[change.id] ?: continue
                                    val onSwipe = a.entry.onSwipe ?: continue
                                    if (a.done) continue
                                    a.dragX += change.position.x - change.previousPosition.x
                                    val step = 12.dp.toPx()
                                    while (abs(a.dragX) >= step) {
                                        val dir = if (a.dragX > 0) 1 else -1
                                        a.dragX -= dir * step
                                        if (!a.swiped) {
                                            a.swiped = true
                                            a.job?.cancel()
                                            previews?.hide(a.previewId)
                                        }
                                        onSwipe(dir)
                                        haptics?.tap()
                                    }
                                    change.consume()
                                }
                            }
                        }
                    }
                }
            }
        }
}
