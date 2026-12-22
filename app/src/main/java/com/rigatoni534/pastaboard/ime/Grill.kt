package com.rigatoni534.pastaboard.ime

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.random.Random

/** How done a burger is, by the temperature in the middle (°C). */
internal enum class Doneness(val label: String, val from: Float, val to: Float) {
    Raw("Raw", 0f, 47f),
    Rare("Rare", 47f, 54f),
    MediumRare("Medium rare", 54f, 60f),
    Medium("Medium", 60f, 66f),
    MediumWell("Medium well", 66f, 71f),
    WellDone("Well done", 71f, 85f),
    Overdone("Hockey puck", 85f, 1000f),
    ;

    companion object {
        fun of(core: Float): Doneness = entries.last { core >= it.from || it == Raw }
    }
}

/** How browned one side is: 1 is a perfect crust. */
internal fun searName(sear: Float): String = when {
    sear < 0.35f -> "pale"
    sear < 0.8f -> "light brown"
    sear <= 1.5f -> "golden crust"
    sear <= 2.3f -> "dark"
    sear <= Charcoal -> "burnt"
    else -> "charcoal"
}

internal const val Charcoal = 3.5f

/** What the customer wants. */
internal data class Order(val doneness: Doneness, val cheese: Boolean) {
    val text: String get() = doneness.label + if (cheese) ", with cheese" else ", no cheese"

    companion object {
        private val wanted = listOf(Doneness.Rare, Doneness.MediumRare, Doneness.Medium, Doneness.MediumWell, Doneness.WellDone)
        fun next(random: Random = Random): Order = Order(wanted.random(random), random.nextBoolean())
    }
}

/**
 * A burger on the keys. [x] and [y] are its middle as a share of the key area. The side facing down
 * browns, faster the hotter the keys are, while the heat slowly works its way to the middle. So a
 * moderate grill cooks it through, and a scorching one burns it with the inside still raw.
 */
internal class Patty(var x: Float, var y: Float) {
    /** The temperature in the middle. */
    var core = FridgeTemp
        private set
    /** How browned each side is. */
    val sear = floatArrayOf(0f, 0f)
    /** Which side is on the keys. */
    var down = 0
        private set
    var cheese = false
        private set
    /** 0 = a cold slice, 1 = melted over the edges. */
    var cheeseMelt = 0f
        private set
    /** 0 to 1 while it's in the air after a flip. */
    var flip = 1f
        private set

    fun cook(plate: Float, dt: Float) {
        if (flip < 1f) {
            flip = (flip + dt / FlipSeconds).coerceAtMost(1f)
            return
        }
        // Hotter keys mostly burn the outside: little of the extra heat gets past the crust. And the
        // middle never gets much past boiling, since there's water in it.
        val through = if (plate <= CrustTemp) plate else CrustTemp + (plate - CrustTemp) * 0.15f
        core = (core + (through - core) * (1f - kotlin.math.exp(-CoreRate * dt))).coerceAtMost(105f)
        sear[down] = (sear[down] + searRate(plate) * dt).coerceAtMost(Charcoal + 1f)
        if (cheese) cheeseMelt = (cheeseMelt + ((core - 35f) / 25f).coerceIn(0f, 1f) * dt / 5f).coerceAtMost(1f)
    }

    fun flip() {
        if (flip < 1f) return
        down = 1 - down
        flip = 0f
        // Flip it cheese side down and the cheese stays on the keys.
        cheese = false
        cheeseMelt = 0f
    }

    fun addCheese() {
        cheese = true
    }

    val ruined: Boolean get() = sear.any { it > Charcoal }

    /** Out of 100: the middle (50), each side's crust (20 each) and the cheese (10). */
    fun score(order: Order): Int {
        if (ruined) return 0
        val want = order.doneness
        val off = if (core < want.from) want.from - core else if (core > want.to) core - want.to else 0f
        var points = 50f * (1f - off / 20f).coerceIn(0f, 1f)
        for (s in sear) points += 20f * when {
            s < 0.8f -> s / 0.8f
            s <= 1.5f -> 1f
            else -> (1f - (s - 1.5f) / 1.5f).coerceAtLeast(0f)
        }
        if (cheese == order.cheese) points += if (cheese) 5f + 5f * cheeseMelt else 10f
        return points.roundToInt()
    }

    companion object {
        const val FridgeTemp = 5f
        private const val CrustTemp = 230f
        private const val CoreRate = 0.0135f
        private const val FlipSeconds = 0.35f

        /** How fast a side browns, in crusts per second. Nothing browns below 120 °C. */
        fun searRate(plate: Float): Float = if (plate <= 120f) 0f else ((plate - 120f) / 80f).pow(1.5f) / 11f
    }
}

/** A burger that's been served, for the verdict in the toolbar. */
internal data class Served(val patty: Patty, val order: Order, val score: Int) {
    val verdict: String
        get() = when {
            patty.ruined -> "That's charcoal"
            score >= 95 -> "Perfect!"
            score >= 80 -> "Delicious"
            score >= 60 -> "Not bad"
            Doneness.of(patty.core) == Doneness.Raw -> "It's still mooing"
            score >= 40 -> "They ate half"
            else -> "They sent it back"
        }

    /** What it types if you share it. */
    val message: String
        get() = "🍔 ${if (patty.ruined) "Charcoal" else Doneness.of(patty.core).label}${if (patty.cheese) " with cheese" else ""}, $score/100. Cooked on my keyboard"
}

/** The burgers on the keyboard. They stay put (and stop cooking) while the keyboard is closed. */
internal object Grill {
    const val MaxPatties = 6
    /** How big a burger is, as a share of the key area's width. */
    const val Radius = 0.085f

    val patties = mutableStateListOf<Patty>()
    /** The last one you touched: the one the toolbar talks about and serves. */
    var selected by mutableStateOf<Patty?>(null)
    var order by mutableStateOf(Order.next())
        private set
    var served by mutableStateOf<Served?>(null)
    /** Goes up with every bit of cooking, so whatever shows a burger knows to look again. */
    var tick by mutableIntStateOf(0)
        private set

    fun cook(plate: Float, dt: Float) {
        if (patties.isEmpty()) return
        patties.forEach { it.cook(plate, dt) }
        tick++
    }

    /** Puts a burger down, if there's room. */
    fun drop(x: Float, y: Float): Boolean {
        if (patties.size >= MaxPatties) return false
        val p = Patty(x.coerceIn(Radius, 1f - Radius), y.coerceIn(0.12f, 0.88f))
        patties += p
        selected = p
        served = null
        return true
    }

    /** The burger at a point, given how tall the key area is compared to its width. */
    fun at(x: Float, y: Float, aspect: Float): Patty? =
        patties.lastOrNull { hypot(it.x - x, (it.y - y) * aspect) <= Radius * 1.15f }

    /** Serves the selected burger and takes the next order. */
    fun serve(context: Context): Served? {
        val p = selected ?: patties.lastOrNull() ?: return null
        val result = Served(p, order, p.score(order))
        patties.remove(p)
        selected = patties.lastOrNull()
        served = result
        order = Order.next()
        GrillLog.add(context, result)
        return result
    }

    fun clear() {
        patties.clear()
        selected = null
        served = null
    }
}

/** How your burgers turned out so far. */
internal object GrillLog {
    data class Totals(val served: Int, val best: Int, val average: Int, val perfect: Int, val charcoal: Int)

    private fun prefs(context: Context) = context.applicationContext.getSharedPreferences("grill", Context.MODE_PRIVATE)

    fun add(context: Context, s: Served) {
        val p = prefs(context)
        p.edit()
            .putInt("served", p.getInt("served", 0) + 1)
            .putInt("points", p.getInt("points", 0) + s.score)
            .putInt("best", maxOf(p.getInt("best", 0), s.score))
            .putInt("perfect", p.getInt("perfect", 0) + if (s.score >= 95) 1 else 0)
            .putInt("charcoal", p.getInt("charcoal", 0) + if (s.patty.ruined) 1 else 0)
            .apply()
    }

    fun totals(context: Context): Totals {
        val p = prefs(context)
        val n = p.getInt("served", 0)
        return Totals(n, p.getInt("best", 0), if (n == 0) 0 else p.getInt("points", 0) / n, p.getInt("perfect", 0), p.getInt("charcoal", 0))
    }

    fun reset(context: Context) = prefs(context).edit().clear().apply()
}
