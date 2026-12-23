package com.rigatoni534.pastaboard.modules.share

import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.PastaboardModule

/**
 * Adds a "Share Pastaboard" toolbar action that types a short message about Pastaboard and a
 * download link into the current text field.
 */
class ShareModule : PastaboardModule {
    override fun onLoad(host: ModuleHost) {
        host.onToolbarAction("share") {
            val message = StringBuilder()
                .append("I've been typing with Pastaboard, a Material 3 Expressive keyboard for Android. ")
                .append("Download it here: $DOWNLOAD_URL")
            if (host.getSetting("includeWebsite") != "false") message.append(" (more at $WEBSITE)")
            val before = host.textBeforeCursor(1)
            host.commitText(if (before.isEmpty() || before.endsWith(" ") || before.endsWith("\n")) message.toString() else " $message")
        }
    }

    private companion object {
        const val DOWNLOAD_URL = "https://play.google.com/store/apps/details?id=com.rigatoni534.keyboard"
        const val WEBSITE = "https://rigatoni534.github.io/Pastaboard"
    }
}
