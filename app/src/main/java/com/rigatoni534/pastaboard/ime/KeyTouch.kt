package com.rigatoni534.pastaboard.ime

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.layout.onPlaced
import com.rigatoni534.pastaboard.text.GlidePath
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
        /** Long-press menu (accents, more symbols): slide along it and let go to type one. */
        var alternates: List<String>? = null
        var onPick: ((String) -> Unit)? = null
    }

    val entries = LinkedHashMap<String, Entry>()
    val pressed = mutableStateMapOf<String, Boolean>()
    /** Glide typing: where the finger has just been, for drawing the line behind it. */
    var trail by mutableStateOf<List<Offset>>(emptyList())
}

val LocalKeyRegistry = staticCompositionLocalOf<KeyRegistry?> { null }

private const val RepeatDelayMs = 400L
private const val RepeatIntervalMs = 50L

/** Caret swipe on the space bar: how far to drag before it starts, and the distance per letter. */
private val SwipeStart = 14.dp
private val SlowStep = 13.dp
private val FastStep = 5.dp
/** Finger speeds (per ms) between which the step shrinks from [SlowStep] to [FastStep]. */
private val SlowSpeed = 0.15.dp
private val FastSpeed = 1.2.dp

/** Glide typing starts once the finger is this far from where it landed (in keys) and off that key. */
private const val GlideStart = 0.6f
/** How many points of the glide the line behind the finger keeps. */
private const val TrailPoints = 24

/**
 * Touch handling for a whole key area:
 *  - special keys are hit-tested (gaps go to the nearest key);
 *  - character keys are chosen by [TouchModel] (learned hitboxes + letter model);
 *  - multi-touch rollover: a new finger commits any key still held by another finger;
 *  - with [onGlide], a finger that slides from one letter across others types a word.
 */
@Composable
fun rememberKeyTouchModifier(
    registry: KeyRegistry,
    wordSoFar: () -> String?,
    observer: TouchObserver?,
    onGlide: ((GlidePath) -> Unit)? = null,
): Modifier {
    val haptics = LocalKeyHaptics.current
    val previews = LocalKeyPreview.current
    val showPressPreview = LocalShowPressPreview.current
    val longPressMs by rememberUpdatedState(LocalKeyAppearance.current.longPressMs)
    val container = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val currentWord by rememberUpdatedState(wordSoFar)
    val currentObserver by rememberUpdatedState(observer)
    val currentGlide by rememberUpdatedState(onGlide)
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
                    var dragY = 0f
                    var swiped = false
                    /** Smoothed finger speed along the key, in px per ms. */
                    var speed = 0f
                    /** The long-press menu is open. */
                    var picking = false
                    /** Everywhere this finger has been, for glide typing. Only kept for letter keys. */
                    var path: ArrayList<Offset>? = null
                    var gliding = false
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

                /** The glide so far, measured in keys, with the letter keys it could be spelling with. */
                fun glidePath(points: List<Offset>): GlidePath? {
                    val c = container[0]?.takeIf { it.isAttached } ?: return null
                    val rects = registry.entries.values.mapNotNull { e ->
                        val k = e.modelKey?.singleOrNull()?.takeIf { it in 'a'..'z' } ?: return@mapNotNull null
                        e.coords?.takeIf { it.isAttached }?.let { k to c.localBoundingBoxOf(it) }
                    }
                    val first = rects.firstOrNull()?.second ?: return null
                    val w = first.width.coerceAtLeast(1f)
                    val h = first.height.coerceAtLeast(1f)
                    return GlidePath(
                        FloatArray(points.size) { points[it].x / w },
                        FloatArray(points.size) { points[it].y / h },
                        rects.associate { (k, r) -> k to (r.center.x / w to r.center.y / h) },
                    )
                }

                fun release(a: Active, commit: Boolean) {
                    if (a.done) return
                    a.done = true
                    a.job?.cancel()
                    registry.pressed.remove(a.entry.id)
                    previews?.hide(a.previewId)
                    if (!commit && a.picking) previews?.hidePicker()
                    if (a.gliding) {
                        registry.trail = emptyList()
                        if (commit) a.path?.let(::glidePath)?.let { currentGlide?.invoke(it) }
                        return
                    }
                    if (!commit || a.swiped) return
                    val e = a.entry
                    when {
                        e.repeat -> Unit // already fired on press
                        a.picking -> {
                            val picked = previews?.picker?.let { it.options.getOrNull(it.selected) }
                            previews?.hidePicker()
                            if (picked != null) e.onPick?.invoke(picked)
                            currentObserver?.onSpecial("alternate")
                        }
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
                    // The React background reacts to where you typed.
                    if (rootBounds != null) com.rigatoni534.pastaboard.home.ShapeReact.pulse(rootBounds.center.x, rootBounds.center.y)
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
                        entry.onLongPress != null || (entry.alternates?.size ?: 0) > 1 -> a.job = launch {
                            delay(longPressMs)
                            a.longFired = true
                            val options = entry.alternates
                            if (options != null && options.size > 1 && rootBounds != null && previews != null) {
                                // Several choices: open the menu, slide to pick.
                                previews.hide(a.previewId)
                                val rootW = container[0]?.takeIf { it.isAttached }?.findRootCoordinates()?.size?.width?.toFloat() ?: 0f
                                previews.showPicker(options, rootBounds, rootW, 44.dp.toPx())
                                a.picking = true
                                haptics?.longPress()
                                return@launch
                            }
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
                                    active[change.id] = press(entry, sample).also { a ->
                                        val letter = entry.modelKey?.singleOrNull()?.let { it in 'a'..'z' } == true
                                        if (currentGlide != null && letter) a.path = arrayListOf(change.position)
                                    }
                                }
                                change.changedToUpIgnoreConsumed() -> {
                                    change.consume()
                                    active.remove(change.id)?.let { release(it, commit = true) }
                                }
                                change.pressed -> {
                                    // Swipe along the space bar to move the caret.
                                    val a = active[change.id] ?: continue
                                    if (a.picking && !a.done) {
                                        val c = container[0]?.takeIf { it.isAttached }
                                        if (c != null) {
                                            val root = c.localToRoot(change.position)
                                            if (previews?.movePicker(root.x, root.y) == true) haptics?.tick()
                                        }
                                        change.consume()
                                        continue
                                    }
                                    val path = a.path
                                    if (path != null && currentGlide != null && !a.done && !a.longFired) {
                                        // Fast swipes send several points per frame; corners need all of them.
                                        change.historical.forEach { path += it.position }
                                        path += change.position
                                        if (!a.gliding) {
                                            val c = container[0]?.takeIf { it.isAttached }
                                            val key = a.entry.coords?.takeIf { it.isAttached }?.let { c?.localBoundingBoxOf(it) } ?: continue
                                            val dx = (change.position.x - path.first().x) / key.width
                                            val dy = (change.position.y - path.first().y) / key.height
                                            if (dx * dx + dy * dy < GlideStart * GlideStart || key.contains(change.position)) continue
                                            a.gliding = true
                                            a.job?.cancel()
                                            previews?.hide(a.previewId)
                                            registry.pressed.remove(a.entry.id)
                                        }
                                        registry.trail = path.takeLast(TrailPoints)
                                        change.consume()
                                        continue
                                    }
                                    val onSwipe = a.entry.onSwipe ?: continue
                                    if (a.done) continue
                                    val dx = change.position.x - change.previousPosition.x
                                    val dt = (change.uptimeMillis - change.previousUptimeMillis).coerceAtLeast(1L)
                                    a.dragX += dx
                                    a.dragY += change.position.y - change.previousPosition.y
                                    a.speed = a.speed * 0.6f + abs(dx) / dt * 0.4f
                                    if (!a.swiped) {
                                        // A tap that wobbles a little is still a tap: start only after a
                                        // clearly sideways drag.
                                        if (abs(a.dragX) < SwipeStart.toPx() || abs(a.dragX) < abs(a.dragY) * 1.3f) continue
                                        a.swiped = true
                                        a.job?.cancel()
                                        previews?.hide(a.previewId)
                                        // Keep the part past the threshold so the caret doesn't jump.
                                        a.dragX -= kotlin.math.sign(a.dragX) * SwipeStart.toPx()
                                    }
                                    // Slow drags move one letter at a time; quick flicks cover more ground.
                                    val accel = ((a.speed - SlowSpeed.toPx()) / (FastSpeed.toPx() - SlowSpeed.toPx())).coerceIn(0f, 1f)
                                    val step = SlowStep.toPx() + (FastStep.toPx() - SlowStep.toPx()) * accel
                                    var moved = 0
                                    while (abs(a.dragX) >= step) {
                                        val dir = if (a.dragX > 0) 1 else -1
                                        a.dragX -= dir * step
                                        onSwipe(dir)
                                        moved++
                                    }
                                    if (moved > 0) haptics?.tick()
                                    change.consume()
                                }
                            }
                        }
                    }
                }
            }
        }
}
