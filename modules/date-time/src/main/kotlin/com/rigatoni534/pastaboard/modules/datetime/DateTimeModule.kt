package com.rigatoni534.pastaboard.modules.datetime

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Date & Time: toolbar buttons that type today's date or the current time in your format. */
class DateTimeModule : PastaboardModule {
    override fun onLoad(host: ModuleHost) {
        host.onToolbarAction("date") {
            host.commitText(spaced(host, format(DATE_FORMATS[host.getSetting("dateFormat")] ?: "MMM d, yyyy")))
        }
        host.onToolbarAction("time") {
            val pattern = if (host.getSetting("clock") == "24-hour") "HH:mm" else "h:mm a"
            host.commitText(spaced(host, format(pattern)))
        }
    }

    private fun format(pattern: String) = SimpleDateFormat(pattern, Locale.getDefault()).format(Date())

    /** Adds a space before the text if it would otherwise touch the previous word. */
    private fun spaced(host: ModuleHost, text: String): String {
        val before = host.textBeforeCursor(1)
        return if (before.isEmpty() || before.last().isWhitespace()) text else " $text"
    }

    private companion object {
        val DATE_FORMATS = mapOf(
            "Nov 28, 2026" to "MMM d, yyyy",
            "November 28, 2026" to "MMMM d, yyyy",
            "Saturday, Nov 28" to "EEEE, MMM d",
            "2026-11-28" to "yyyy-MM-dd",
            "11/28/2026" to "MM/dd/yyyy",
            "28/11/2026" to "dd/MM/yyyy",
        )
    }
}
