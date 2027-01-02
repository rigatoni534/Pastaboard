package com.rigatoni534.pastaboard.feedback

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.rigatoni534.pastaboard.more.RepoUrl

/** What kind of GitHub issue to start. */
enum class FeedbackKind(val label: String, val title: String, val questions: List<String>) {
    Issue("Issue", "Issue: ", listOf("What happened?", "What did you expect?")),
    Suggestion("Suggestion", "Suggestion: ", listOf("What would you like Pastaboard to do?", "When would you use it?")),
    Feedback("Feedback", "Feedback: ", listOf("What's on your mind?")),
}

/**
 * A new GitHub issue, opened in the browser with the template filled in. Nothing is sent from here:
 * you see the whole thing, and can edit it, before you post it. Issues are public.
 */
object FeedbackIssue {
    fun url(kind: FeedbackKind, version: String, words: List<Pair<String, String>> = emptyList()): String {
        val body = buildString {
            kind.questions.forEach { append("**$it**\n\n\n") }
            if (words.isNotEmpty()) {
                append("**Corrections it got wrong**\n")
                words.forEach { (typed, became) -> append("- `$typed` became `$became`\n") }
                append('\n')
            }
            append("---\nPastaboard $version · Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT}) · ${Build.MANUFACTURER} ${Build.MODEL}")
        }
        return "$RepoUrl/issues/new?title=" + Uri.encode(kind.title) + "&body=" + Uri.encode(body)
    }

    fun open(context: Context, kind: FeedbackKind, words: List<Pair<String, String>> = emptyList()) {
        val version = runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "?"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url(kind, version, words))).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
