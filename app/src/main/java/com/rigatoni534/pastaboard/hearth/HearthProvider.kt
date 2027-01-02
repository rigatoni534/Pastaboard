package com.rigatoni534.pastaboard.hearth

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.materialkolor.PaletteStyle
import com.materialkolor.dynamicColorScheme
import com.materialkolor.dynamiccolor.ColorSpec
import com.rigatoni534.pastaboard.hearth.HearthData.id
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.SettingsRepository
import com.rigatoni534.pastaboard.settings.ThemePresets
import com.rigatoni534.pastaboard.stats.StatsWidget
import com.rigatoni534.pastaboard.stats.Totals
import com.rigatoni534.pastaboard.stats.TypingStats
import java.security.MessageDigest
import java.time.LocalDate
import kotlinx.coroutines.runBlocking

/**
 * Feeds the stats and theme widget that Hearth (Pastaboard's sister homescreen app) draws itself.
 * Only Hearth, signed with its release key, gets an answer. Nothing typed is ever sent: only counts
 * and theme colors. The keys are documented in docs/hearth-widget.md; keep the two in step.
 */
class HearthProvider : ContentProvider() {

    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val context = requireNotNull(context)
        if (!isHearth(context, callingPackage)) throw SecurityException("Only Hearth may call this")
        return when (method) {
            "state" -> state(context)
            "setTheme" -> change(context) { HearthData.withTheme(it, arg.orEmpty(), wallpaperAvailable) }
            "setStatsEnabled" -> change(context) { s ->
                arg?.toBooleanStrictOrNull()?.let { s.copy(statsEnabled = it) }
            }
            else -> state(context).apply { putString("error", "unknown_method") }
        }
    }

    /** Applies [edit] (null: the argument made no sense) and answers with the new state. */
    private fun change(context: Context, edit: (KeyboardSettings) -> KeyboardSettings?): Bundle {
        var ok = false
        runBlocking {
            SettingsRepository.update(context) { old -> edit(old)?.also { ok = true } ?: old }
        }
        if (ok) StatsWidget.refresh(context)
        return state(context).apply { if (!ok) putString("error", "bad_argument") }
    }

    private fun state(context: Context): Bundle {
        val settings = runBlocking { SettingsRepository.current(context) }
        val history = TypingStats.history(context)
        val stats = TypingStats.read(context)
        val today = LocalDate.now()
        val all = Totals.of(history, LocalDate.MIN, LocalDate.MAX)
        val now = Totals.of(history, today, today)
        val typed = all.days.filter { it.words > 0 || it.letters > 0 }.mapTo(HashSet()) { it.date }
        return Bundle().apply {
            putInt("protocol", Protocol)
            putBoolean("stats_enabled", settings.statsEnabled)
            putString("date", today.toString())
            putLong("words", stats.words)
            putLong("letters", stats.letters)
            putLong("typing_ms", stats.typingMillis)
            // Speed from the all-time totals, which may go back further than the per-day counts.
            putDouble("wpm", Totals(stats.words, stats.letters, stats.typingMillis, emptyList()).wpm)
            putLong("today_words", now.words)
            putLong("today_letters", now.letters)
            putLong("today_typing_ms", now.millis)
            putDouble("today_wpm", now.wpm)
            putInt("streak_days", HearthData.currentStreak(typed, today))
            putInt("longest_streak_days", all.longestStreak)
            putLongArray("week_words", stats.days.map { it.words }.toLongArray())
            putString("theme", HearthData.currentTheme(settings, wallpaperAvailable))
            putParcelableArrayList("themes", themes(context))
        }
    }

    private fun themes(context: Context): ArrayList<Bundle> {
        val list = ArrayList<Bundle>()
        if (wallpaperAvailable) {
            fun system(id: Int) = context.getColor(id)
            list += theme(
                HearthData.WallpaperTheme, "Wallpaper",
                system(android.R.color.system_accent1_600), system(android.R.color.system_accent2_600),
                system(android.R.color.system_accent3_600), system(android.R.color.system_neutral1_50), dark = false,
            )
        }
        list += presetThemes.map { Bundle(it) }
        return list
    }

    /** Built once: generating the schemes takes a moment. Same colors as the app's theme row. */
    private val presetThemes: List<Bundle> by lazy {
        ThemePresets.map { preset ->
            val scheme = dynamicColorScheme(
                seedColor = Color(preset.seed),
                isDark = preset.amoled,
                style = PaletteStyle.valueOf(preset.style.name),
                specVersion = ColorSpec.SpecVersion.SPEC_2025,
            )
            theme(
                preset.id, preset.name, scheme.primary.toArgb(), scheme.secondary.toArgb(), scheme.tertiary.toArgb(),
                (if (preset.amoled) Color.Black else scheme.surfaceContainerHighest).toArgb(), preset.amoled,
            )
        }
    }

    private fun theme(id: String, name: String, primary: Int, secondary: Int, tertiary: Int, surface: Int, dark: Boolean) =
        Bundle().apply {
            putString("id", id)
            putString("name", name)
            putInt("primary", primary)
            putInt("secondary", secondary)
            putInt("tertiary", tertiary)
            putInt("surface", surface)
            putBoolean("dark", dark)
        }

    override fun query(uri: Uri, projection: Array<String>?, selection: String?, selectionArgs: Array<String>?, sortOrder: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?) = 0
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?) = 0

    companion object {
        const val Protocol = 1
        private const val Hearth = "com.rigatoni534.hearth"

        /** SHA-256 of the certificate Hearth's releases are signed with. */
        private const val HearthCertificate = "071433587c3a07a6f6f24fc6bbdfcd90e8b165760c0760e0c8c5354fec508baa"

        private val wallpaperAvailable get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

        /** Tells Hearth to ask for the state again. Says nothing about what changed. */
        fun notifyChanged(context: Context) {
            runCatching {
                context.contentResolver.notifyChange(Uri.parse("content://${context.packageName}.together/state"), null)
            }
        }

        @Suppress("DEPRECATION")
        private fun isHearth(context: Context, pkg: String?): Boolean {
            if (pkg != Hearth) return false
            val cert = HearthCertificate.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val pm = context.packageManager
            return runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pm.hasSigningCertificate(pkg, cert, PackageManager.CERT_INPUT_SHA256)
                } else {
                    val signatures = pm.getPackageInfo(pkg, PackageManager.GET_SIGNATURES).signatures
                    signatures?.size == 1 &&
                        MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray()).contentEquals(cert)
                }
            }.getOrDefault(false)
        }
    }
}
