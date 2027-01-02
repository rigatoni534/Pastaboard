package com.rigatoni534.betterwidgets

import android.app.Activity
import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import org.json.JSONArray
import org.json.JSONObject

/*
 * Better Widgets, version 1: everything an app needs, in one file without dependencies. Copy it into your app.
 * The guide is at https://github.com/rigatoni534/Hearth/tree/betterwidgets
 *
 *     class MyWidgets : BetterWidgetProvider() {
 *         override fun content(context: Context, id: String, size: Size) = widget {
 *             column(gap = 8) {
 *                 text("1,234 steps", "headline", bold = true)
 *                 button("Reset").tap(action("reset"))
 *             }
 *         }
 *         override fun action(context: Context, id: String, action: String, value: Any?) = reset()
 *     }
 */

/** Tells the homescreen what's in your widgets. None of this runs on the main thread. */
abstract class BetterWidgetProvider : ContentProvider() {
    /** The room there is, in dp. [instance] tells two of the same widget apart. [elements] is what this homescreen can draw. */
    class Size(val widthDp: Int, val heightDp: Int, val dark: Boolean, val instance: String, val elements: Set<String>)

    /** What's in widget [id] when it's this big. */
    abstract fun content(context: Context, id: String, size: Size): Widget?

    /** Something in widget [id] was touched. [value] is what a switch (Boolean), slider (Double) or choice (String) is now. */
    open fun action(context: Context, id: String, action: String, value: Any?) = Unit

    open fun added(context: Context, id: String, instance: String) = Unit
    open fun removed(context: Context, id: String, instance: String) = Unit

    /** Who gets to see your widgets. Usually that's only the homescreen the user picked. */
    open fun allowed(context: Context, app: String): Boolean = BetterWidgets.isHomescreen(context, app)

    final override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val context = requireNotNull(context)
        val answer = Bundle().apply { putInt("protocol", 1) }
        val app = callingPackage
        if (app == null || app != context.packageName && !allowed(context, app)) return answer.apply { putString("error", "not_allowed") }
        val id = extras?.getString("widget") ?: arg ?: return answer.apply { putString("error", "no_widget") }
        val instance = extras?.getString("instance").orEmpty()
        when (method) {
            "content" -> Unit
            "action" -> {
                @Suppress("DEPRECATION")
                action(context, id, arg.orEmpty(), extras?.get("value"))
            }
            "added" -> return answer.also { added(context, id, instance) }
            "removed" -> return answer.also { removed(context, id, instance) }
            else -> return answer.apply { putString("error", "unknown_method") }
        }
        val size = Size(
            extras?.getInt("width_dp", 320) ?: 320, extras?.getInt("height_dp", 160) ?: 160, extras?.getBoolean("dark") ?: false, instance,
            extras?.getStringArray("elements")?.toSet().orEmpty(),
        )
        val widget = content(context, id, size) ?: return answer.apply { putString("error", "unknown_widget") }
        return answer.apply { widget.into(this) }
    }

    override fun onCreate() = true
    override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?) = 0
}

object BetterWidgets {
    private const val ActionProvider = "com.rigatoni534.betterwidgets.PROVIDER"
    private const val ActionHost = "com.rigatoni534.betterwidgets.HOST"

    /** Something in widget [id] is different now: the homescreen asks again. Call it as often as you like. */
    fun changed(context: Context, id: String) {
        for (found in context.packageManager.queryIntentContentProviders(Intent(ActionProvider).setPackage(context.packageName), 0)) {
            runCatching { context.contentResolver.notifyChange(Uri.parse("content://${found.providerInfo.authority}/${Uri.encode(id)}"), null) }
        }
    }

    /** The homescreens on this phone that show Better Widgets, by their package, and where to call them. */
    fun hosts(context: Context): Map<String, Uri> = context.packageManager.queryIntentContentProviders(Intent(ActionHost), 0)
        .associate { it.providerInfo.packageName to Uri.parse("content://${it.providerInfo.authority}") }

    /** "new" (not asked yet), "allowed" or "blocked", or null if [host] doesn't answer. Not on the main thread. */
    fun status(context: Context, host: Uri): String? = runCatching { context.contentResolver.call(host, "hello", null, null) }.getOrNull()?.getString("status")

    /** Opens the homescreen, which asks the user whether to add widget [id]. Gives back whether it did. */
    fun requestAdd(activity: Activity, host: Uri, id: String): Boolean {
        val answer = runCatching { activity.contentResolver.call(host, "request_add", id, null) }.getOrNull() ?: return false
        @Suppress("DEPRECATION")
        val question = answer.getParcelable<PendingIntent>("confirm") ?: return false
        val options = if (Build.VERSION.SDK_INT >= 34) {
            @Suppress("DEPRECATION")
            ActivityOptions.makeBasic().setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED).toBundle()
        } else null
        return runCatching { activity.startIntentSender(question.intentSender, null, 0, 0, 0, options) }.isSuccess
    }

    /** Whether [app] is the homescreen the user picked. A TV's can't always be picked, so there it only has to be one. */
    fun isHomescreen(context: Context, app: String): Boolean {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val packages = context.packageManager
        if (packages.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName == app) return true
        val tv = context.resources.configuration.uiMode and Configuration.UI_MODE_TYPE_MASK == Configuration.UI_MODE_TYPE_TELEVISION
        return tv && packages.queryIntentActivities(home.setPackage(app), 0).isNotEmpty()
    }
}

/** What a touch does: see [action] and [open]. */
class Tap internal constructor(internal val json: JSONObject)

/** Calls [BetterWidgetProvider.action] with [name]. */
fun action(name: String, value: Any? = null) = Tap(JSONObject().put("action", name).put("value", value))

/** Opens the app, or the place that's in the widget's intents as [intent]. */
fun open(intent: String = "app") = Tap(JSONObject().put("open", intent))

/** A widget's content. [seed] gives it a color scheme of its own. Colors are names from the theme, or "#RRGGBB". */
fun widget(seed: String? = null, background: String? = null, padding: Int = 16, tap: Tap? = open(), refreshMs: Long? = null, body: Group.() -> Unit): Widget {
    val inside = JSONArray()
    val made = Widget(JSONObject().put("seed", seed).put("background", background).put("padding", padding).put("tap", tap?.json ?: JSONObject.NULL).put("refresh_ms", refreshMs))
    Group(inside).body()
    made.json.put("body", if (inside.length() == 1) inside.getJSONObject(0) else JSONObject().put("type", "column").put("children", inside))
    return made
}

class Widget internal constructor(internal val json: JSONObject) {
    private val images = Bundle()
    private val intents = Bundle()

    /** A picture for the elements that ask for [name]. */
    fun image(name: String, icon: Icon) = apply { images.putParcelable(name, icon) }
    fun image(name: String, bitmap: Bitmap) = apply { images.putParcelable(name, bitmap) }

    /** A place for [open] to go. */
    fun intent(name: String, intent: PendingIntent) = apply { intents.putParcelable(name, intent) }

    internal fun into(answer: Bundle) {
        answer.putString("content", json.toString())
        if (!images.isEmpty) answer.putBundle("images", images)
        if (!intents.isEmpty) answer.putBundle("intents", intents)
    }
}

class Element internal constructor(private val json: JSONObject) {
    /** Its share of the room that's left in its row or column. */
    fun weight(share: Float = 1f) = apply { json.put("weight", share.toDouble()) }
    fun size(width: Int? = null, height: Int? = null) = apply { json.put("width", width).put("height", height) }
    fun fill() = apply { json.put("fill", true) }
    fun padding(dp: Int) = apply { json.put("padding", dp) }
    fun background(color: String) = apply { json.put("background", color) }

    /** One of Material's: "circle", "cookie_9", "sunny", "clover_4"... */
    fun shape(name: String) = apply { json.put("shape", name) }
    fun corner(dp: Int) = apply { json.put("corner", dp) }
    fun tap(tap: Tap) = apply { json.put("tap", tap.json) }

    /** What a screen reader says. */
    fun describe(text: String) = apply { json.put("description", text) }
}

class Choice(val id: String, val text: String? = null, val colors: List<String> = emptyList(), val image: String? = null)

/** What elements go into. */
class Group internal constructor(private val children: JSONArray) {
    private fun add(type: String, fill: JSONObject.() -> Unit): Element {
        val json = JSONObject().put("type", type).apply(fill)
        children.put(json)
        return Element(json)
    }

    private fun group(type: String, gap: Int, align: String?, arrange: String?, scroll: Boolean, inside: Group.() -> Unit) = add(type) {
        put("gap", gap).put("align", align).put("arrange", arrange).put("scroll", scroll)
        put("children", JSONArray().also { Group(it).inside() })
    }

    fun column(gap: Int = 0, align: String? = null, arrange: String? = null, inside: Group.() -> Unit) = group("column", gap, align, arrange, false, inside)
    fun row(gap: Int = 0, align: String? = null, arrange: String? = null, scroll: Boolean = false, inside: Group.() -> Unit) = group("row", gap, align, arrange, scroll, inside)
    fun box(align: String? = null, inside: Group.() -> Unit) = group("box", 0, align, null, false, inside)

    /** [style]: "display", "headline", "title_large", "title", "body", "small" or "label". */
    fun text(text: String, style: String = "body", bold: Boolean = false, color: String? = null, maxLines: Int = 1, align: String? = null, marquee: Boolean = false) =
        add("text") { put("text", text).put("style", style).put("bold", bold).put("color", color).put("max_lines", maxLines).put("align", align).put("marquee", marquee) }

    /** The time now, or one that counts from [since] or to [until] (System.currentTimeMillis). */
    fun time(since: Long? = null, until: Long? = null, style: String = "headline", bold: Boolean = false, color: String? = null) =
        add("time") { put("since", since).put("until", until).put("style", style).put("bold", bold).put("color", color) }

    fun image(name: String, contain: Boolean = false) = add("image") { put("image", name).put("fit", if (contain) "contain" else "cover") }
    fun icon(name: String, size: Int = 24, color: String? = null) = add("icon") { put("image", name).put("size", size).put("color", color) }

    /** [style]: "filled", "tonal", "tertiary" or "text". */
    fun button(text: String? = null, image: String? = null, style: String = "filled", enabled: Boolean = true) =
        add("button") { put("text", text).put("image", image).put("style", style).put("enabled", enabled) }

    fun switch(on: Boolean, text: String? = null) = add("switch") { put("on", on).put("text", text) }
    fun slider(value: Double, min: Double = 0.0, max: Double = 1.0, steps: Int = 0) = add("slider") { put("value", value).put("min", min).put("max", max).put("steps", steps) }

    /** From 0 to 1. With [since] and [until] it goes on by itself. */
    fun progress(value: Double = 0.0, circle: Boolean = false, wavy: Boolean = true, since: Long? = null, until: Long? = null, color: String? = null) =
        add("progress") { put("value", value).put("style", if (circle) "circle" else "line").put("wavy", wavy).put("since", since).put("until", until).put("color", color) }

    fun bars(values: List<Number>, labels: List<String> = emptyList(), marked: Int? = null, color: String? = null) =
        add("bars") { put("values", JSONArray(values)).put("labels", JSONArray(labels)).put("marked", marked).put("color", color) }

    fun choices(all: List<Choice>, picked: String? = null) = add("choices") {
        put("picked", picked)
        put("choices", JSONArray(all.map { JSONObject().put("id", it.id).put("text", it.text).put("colors", JSONArray(it.colors)).put("image", it.image) }))
    }

    fun spacer(size: Int = 8) = add("spacer") { put("size", size) }
}
