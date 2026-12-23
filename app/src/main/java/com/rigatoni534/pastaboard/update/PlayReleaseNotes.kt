package com.rigatoni534.pastaboard.update

/**
 * What changed in each Google Play version, newest first. The GitHub apps' notes stay in
 * [ReleaseNotes], so merging main never touches these.
 */
val PlayReleaseNotes = listOf(
    ReleaseNote(
        "2.0.0",
        "Pastaboard on Google Play",
        listOf(
            "Ten modules are built in. Turn on the ones you want in the Modules tab",
            "Coming from the GitHub app? Export a .board file there, then import it here in More",
        ),
    ),
)

fun playNoteFor(appVersion: String): ReleaseNote? =
    PlayReleaseNotes.firstOrNull { appVersion.substringBefore('-') == it.version }
