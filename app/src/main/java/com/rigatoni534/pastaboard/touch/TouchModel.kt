package com.rigatoni534.pastaboard.touch

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sqrt

/**
 * A manual fix for one key's hitbox, for when learning went wrong on just that key.
 * [locked] ignores what was learned for it (and stops learning it); [dx]/[dy] move its center and
 * [scale] grows or shrinks its touch area, in key widths/heights.
 */
data class KeyOverride(val locked: Boolean = false, val dx: Float = 0f, val dy: Float = 0f, val scale: Float = 1f) {
    val isDefault get() = !locked && dx == 0f && dy == 0f && scale == 1f
}

/** A key's on-screen rectangle, identified by its model key (e.g. "q", ","). */
data class KeyGeom(val key: String, val rect: Rect)

/** Where a key's touches land, relative to its center, in key widths/heights. */
data class TouchEstimate(val mx: Float, val my: Float, val vx: Float, val vy: Float, val cxy: Float) {
    val sx get() = sqrt(vx)
    val sy get() = sqrt(vy)
}

/**
 * Dynamic hitboxes. Each key has a 2D Gaussian describing where the user actually taps it.
 * A tap goes to the key with the best score = touch likelihood + (a capped) letter-model bonus.
 *
 * Layers, from most general to most personal:
 *  1. Built-in default: centered slightly low, ~0.3 key size spread.
 *  2. Baked prior from assets/touch_prior.json (an exported model, e.g. the developer's).
 *  3. The user's global bias (all keys pooled) shifts every key a little.
 *  4. The user's per-key samples, which take over as they accumulate.
 */
object TouchModel {
    private const val FILE = "touch_model.json"
    private const val PRIOR_ASSET = "touch_prior.json"

    private val Default = TouchEstimate(0f, 0.08f, 0.30f * 0.30f, 0.30f * 0.30f, 0f)
    private const val PriorWeight = 10f        // pseudo-samples pulling a key toward its prior
    private const val GlobalPriorWeight = 20f  // pseudo-samples for the global bias
    private const val KeyWindow = 300f         // forget older samples beyond this many per key
    private const val GlobalWindow = 2000f
    private const val LetterWeight = 0.6f      // how much the letter model may sway ambiguous taps
    private const val LetterFloor = -5.5f      // ln(~0.004): caps how hard it can push away
    private const val MinVar = 0.05f * 0.05f
    private const val MaxVar = 0.8f * 0.8f

    private class Stats {
        var n = 0f; var sx = 0f; var sy = 0f; var sxx = 0f; var syy = 0f; var sxy = 0f
        fun add(x: Float, y: Float, w: Float) {
            n += w; sx += w * x; sy += w * y; sxx += w * x * x; syy += w * y * y; sxy += w * x * y
        }
        fun capTo(window: Float) {
            if (n <= window) return
            val f = window / n
            n *= f; sx *= f; sy *= f; sxx *= f; syy *= f; sxy *= f
        }
        fun toJson() = JSONObject().put("n", n).put("sx", sx).put("sy", sy).put("sxx", sxx).put("syy", syy).put("sxy", sxy)
        companion object {
            fun fromJson(o: JSONObject) = Stats().apply {
                n = o.optDouble("n").toFloat(); sx = o.optDouble("sx").toFloat(); sy = o.optDouble("sy").toFloat()
                sxx = o.optDouble("sxx").toFloat(); syy = o.optDouble("syy").toFloat(); sxy = o.optDouble("sxy").toFloat()
            }
        }
    }

    private var appContext: Context? = null
    private var letters: LetterModel? = null
    private val priors = HashMap<String, TouchEstimate>()
    private val keys = HashMap<String, Stats>()
    private val overrides = HashMap<String, KeyOverride>()
    private var gN = 0f; private var gRx = 0f; private var gRy = 0f // global residual vs priors
    private var dirty = 0

    /** Bumped on every change so Compose UI (trainer heatmap, counts) can redraw. */
    var version by mutableIntStateOf(0)
        private set

    val sampleCount: Int get() = keys.values.sumOf { it.n.toDouble() }.toInt()

    @Synchronized
    fun init(context: Context) {
        if (appContext != null) return
        val app = context.applicationContext
        appContext = app
        letters = LetterModel.load(app)
        runCatching {
            val prior = app.assets.open(PRIOR_ASSET).bufferedReader().use { it.readText() }
            loadPriors(JSONObject(prior))
        }
        runCatching { readUserModel(JSONObject(File(app.filesDir, FILE).readText())) }
        version++
    }

    // ---- Scoring -------------------------------------------------------------------------------

    fun prior(key: String): TouchEstimate = priors[key] ?: Default

    fun estimate(key: String): TouchEstimate {
        val o = overrides[key] ?: return learned(key)
        val base = if (o.locked) prior(key) else learned(key)
        val s2 = o.scale * o.scale
        return TouchEstimate(base.mx + o.dx, base.my + o.dy, base.vx * s2, base.vy * s2, base.cxy * s2)
    }

    /** What learning alone says about [key], before any manual override. */
    fun learned(key: String): TouchEstimate {
        val p = prior(key)
        val rx = gRx / (gN + GlobalPriorWeight)
        val ry = gRy / (gN + GlobalPriorWeight)
        val m0x = p.mx + rx
        val m0y = p.my + ry
        val s = keys[key] ?: return p.copy(mx = m0x, my = m0y)
        val w = PriorWeight + s.n
        val mx = (PriorWeight * m0x + s.sx) / w
        val my = (PriorWeight * m0y + s.sy) / w
        val vx = ((PriorWeight * (p.vx + m0x * m0x) + s.sxx) / w - mx * mx).coerceIn(MinVar, MaxVar)
        val vy = ((PriorWeight * (p.vy + m0y * m0y) + s.syy) / w - my * my).coerceIn(MinVar, MaxVar)
        val limit = 0.8f * sqrt(vx * vy)
        val cxy = ((PriorWeight * (p.cxy + m0x * m0y) + s.sxy) / w - mx * my).coerceIn(-limit, limit)
        return TouchEstimate(mx, my, vx, vy, cxy)
    }

    /** Touch offset from a key's center, in units of that key's width/height. */
    fun offset(point: Offset, rect: Rect) = Offset(
        (point.x - rect.center.x) / rect.width,
        (point.y - rect.center.y) / rect.height,
    )

    private fun logLikelihood(e: TouchEstimate, d: Offset): Float {
        val dx = d.x - e.mx
        val dy = d.y - e.my
        val det = max(e.vx * e.vy - e.cxy * e.cxy, 1e-6f)
        val maha = (e.vy * dx * dx - 2 * e.cxy * dx * dy + e.vx * dy * dy) / det
        return -0.5f * maha - 0.5f * ln(det)
    }

    /** How well a tap at [point] fits [key] (log-likelihood; higher = more likely). Used by autocorrect. */
    fun tapScore(point: Offset, key: KeyGeom): Float = logLikelihood(estimate(key.key), offset(point, key.rect))

    /**
     * Picks the intended key among [candidates] for a tap at [point].
     * [wordSoFar] enables the letter model (null for symbols, passwords, etc.).
     */
    fun resolve(point: Offset, candidates: List<KeyGeom>, wordSoFar: String?): String? {
        var best: String? = null
        var bestScore = Float.NEGATIVE_INFINITY
        for (c in candidates) {
            var score = logLikelihood(estimate(c.key), offset(point, c.rect))
            val lm = letters
            if (wordSoFar != null && lm != null && c.key.length == 1 && c.key[0] in 'a'..'z') {
                score += LetterWeight * max(lm.logProb(wordSoFar, c.key[0]), LetterFloor)
            }
            if (score > bestScore) {
                bestScore = score
                best = c.key
            }
        }
        return best
    }

    // ---- Learning ------------------------------------------------------------------------------

    /** Records that a tap at normalized offset [d] (from [key]'s center) was meant for [key]. */
    fun addSample(key: String, d: Offset, weight: Float = 1f) {
        if (overrides[key]?.locked == true) return
        // Ignore wild taps (probably not aimed at this key at all).
        if (d.x * d.x + d.y * d.y > 2.5f * 2.5f) return
        val s = keys.getOrPut(key) { Stats() }
        s.add(d.x, d.y, weight)
        s.capTo(KeyWindow)
        val p = prior(key)
        gN += weight; gRx += weight * (d.x - p.mx); gRy += weight * (d.y - p.my)
        if (gN > GlobalWindow) {
            val f = GlobalWindow / gN
            gN *= f; gRx *= f; gRy *= f
        }
        version++
        if (++dirty >= 25) save()
    }

    // ---- Manual fixes for single keys ----------------------------------------------------------------

    fun override(key: String): KeyOverride = overrides[key] ?: KeyOverride()

    /** Keys that have a manual fix. */
    val overriddenKeys: Set<String> get() = overrides.keys

    /** Taps learned for [key] (0 if none). */
    fun samplesFor(key: String): Int = keys[key]?.n?.toInt() ?: 0

    fun setOverride(key: String, o: KeyOverride) {
        val fixed = o.copy(
            dx = o.dx.coerceIn(-MaxNudge, MaxNudge),
            dy = o.dy.coerceIn(-MaxNudge, MaxNudge),
            scale = o.scale.coerceIn(MinScale, MaxScale),
        )
        if (fixed.isDefault) overrides.remove(key) else overrides[key] = fixed
        version++
        save()
    }

    /** Forgets what was learned for one key only; the rest of the keyboard keeps its learning. */
    fun resetKey(key: String) {
        val s = keys.remove(key) ?: return
        // Take this key's share back out of the global bias too (as far as it still adds up).
        if (s.n > 0f) {
            val p = prior(key)
            val rx = s.sx - s.n * p.mx
            val ry = s.sy - s.n * p.my
            gRx = if (abs(rx) >= abs(gRx)) 0f else gRx - rx
            gRy = if (abs(ry) >= abs(gRy)) 0f else gRy - ry
            gN = (gN - s.n).coerceAtLeast(0f)
        }
        version++
        save()
    }

    /** Removes the manual fix and the learning for one key: it starts fresh from the defaults. */
    fun restoreKey(key: String) {
        overrides.remove(key)
        if (key in keys) {
            resetKey(key)
        } else {
            version++
            save()
        }
    }

    const val MaxNudge = 0.45f
    const val MinScale = 0.5f
    const val MaxScale = 1.8f

    fun reset() {
        keys.clear()
        overrides.clear()
        gN = 0f; gRx = 0f; gRy = 0f
        version++
        save()
    }

    // ---- Persistence ---------------------------------------------------------------------------

    fun exportJson(): String = JSONObject()
        .put("format", "pastaboard-touch-1")
        .put("global", JSONObject().put("n", gN).put("rx", gRx).put("ry", gRy))
        .put("keys", JSONObject().apply { keys.forEach { (k, s) -> put(k, s.toJson()) } })
        .put("overrides", JSONObject().apply {
            overrides.forEach { (k, o) ->
                put(k, JSONObject().put("locked", o.locked).put("dx", o.dx).put("dy", o.dy).put("scale", o.scale))
            }
        })
        .toString(2)

    /** Replaces the user's model with an exported one. Returns false if the file isn't valid. */
    fun importJson(json: String): Boolean = runCatching {
        val o = JSONObject(json)
        require(o.optString("format") == "pastaboard-touch-1")
        keys.clear()
        overrides.clear()
        readUserModel(o)
        version++
        save()
    }.isSuccess

    fun save() {
        val app = appContext ?: return
        dirty = 0
        val json = exportJson()
        thread(name = "touch-model-save") {
            runCatching {
                val tmp = File(app.filesDir, "$FILE.tmp")
                tmp.writeText(json)
                tmp.renameTo(File(app.filesDir, FILE))
            }
        }
    }

    private fun readUserModel(o: JSONObject) {
        o.optJSONObject("global")?.let {
            gN = it.optDouble("n").toFloat(); gRx = it.optDouble("rx").toFloat(); gRy = it.optDouble("ry").toFloat()
        }
        o.optJSONObject("keys")?.let { ks -> ks.keys().forEach { k -> keys[k] = Stats.fromJson(ks.getJSONObject(k)) } }
        o.optJSONObject("overrides")?.let { os ->
            os.keys().forEach { k ->
                val j = os.getJSONObject(k)
                overrides[k] = KeyOverride(
                    locked = j.optBoolean("locked"),
                    dx = j.optDouble("dx", 0.0).toFloat(),
                    dy = j.optDouble("dy", 0.0).toFloat(),
                    scale = j.optDouble("scale", 1.0).toFloat(),
                )
            }
        }
    }

    /** A baked-in export becomes each key's starting point (blended with the default). */
    private fun loadPriors(o: JSONObject) {
        val ks = o.optJSONObject("keys") ?: return
        ks.keys().forEach { k ->
            val s = Stats.fromJson(ks.getJSONObject(k))
            val w = PriorWeight + minOf(s.n, 200f)
            val f = if (s.n > 0f) minOf(s.n, 200f) / s.n else 0f
            val d = Default
            val mx = (PriorWeight * d.mx + f * s.sx) / w
            val my = (PriorWeight * d.my + f * s.sy) / w
            val vx = ((PriorWeight * (d.vx + d.mx * d.mx) + f * s.sxx) / w - mx * mx).coerceIn(MinVar, MaxVar)
            val vy = ((PriorWeight * (d.vy + d.my * d.my) + f * s.syy) / w - my * my).coerceIn(MinVar, MaxVar)
            val limit = 0.8f * sqrt(vx * vy)
            val cxy = ((PriorWeight * (d.mx * d.my) + f * s.sxy) / w - mx * my).coerceIn(-limit, limit)
            priors[k] = TouchEstimate(mx, my, vx, vy, cxy)
        }
    }
}
