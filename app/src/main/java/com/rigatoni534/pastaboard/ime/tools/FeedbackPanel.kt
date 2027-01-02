package com.rigatoni534.pastaboard.ime.tools

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.feedback.FeedbackIssue
import com.rigatoni534.pastaboard.feedback.FeedbackKind
import com.rigatoni534.pastaboard.ime.frosted
import com.rigatoni534.pastaboard.text.TextChange

/** Feedback (Experimental): tell autocorrect it got a word wrong, or start a GitHub issue. */
@Composable
fun FeedbackPanel(changes: List<TextChange>, onWrong: (TextChange) -> Unit, onNeverUse: (TextChange) -> Unit, onLeave: () -> Unit) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var includeWords by remember { mutableStateOf(false) }
    val wrong = changes.filter { it.wrong && !it.punctuation }
    Column(Modifier.fillMaxSize()) {
        PanelHeader("Feedback", R.drawable.tb_feedback_fill)
        LazyColumn(Modifier.weight(1f).padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (changes.isEmpty()) item {
                Text(
                    "When autocorrect or autopunctuation changes something, it shows up here so you can say it was wrong.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(20.dp),
                )
            }
            items(changes.asReversed(), key = { it.id }) { change ->
                val shape = RoundedCornerShape(20.dp)
                Row(
                    Modifier.fillMaxWidth().clip(shape).frosted(colors.surfaceContainerHighest, shape).padding(start = 16.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                        Text(
                            if (change.punctuation) "Added  ${change.became}" else "${change.typed}  →  ${change.became}",
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (change.wrong) Text("Got it, it won't do that again", style = MaterialTheme.typography.labelSmall, color = colors.primary)
                    }
                    if (!change.wrong) {
                        if (!change.punctuation) TextButton(onClick = { onNeverUse(change) }) { Text("Never use") }
                        FilledTonalButton(onClick = { onWrong(change) }) { Text("Wrong") }
                    }
                }
            }
        }
        Box(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("GitHub:", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
                FeedbackKind.entries.forEach { kind ->
                    FilledTonalButton(onClick = {
                        FeedbackIssue.open(context, kind, if (includeWords) wrong.map { it.typed to it.became } else emptyList())
                        onLeave()
                    }) { Text(kind.label) }
                }
                // Issues are public, so your words only go in when you say so.
                if (wrong.isNotEmpty()) {
                    FilterChip(selected = includeWords, onClick = { includeWords = !includeWords }, label = { Text("Include words I marked wrong") })
                }
            }
        }
    }
}
