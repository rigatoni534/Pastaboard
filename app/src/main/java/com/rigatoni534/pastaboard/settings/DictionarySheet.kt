@file:OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalMaterial3Api::class)

package com.rigatoni534.pastaboard.settings

import com.rigatoni534.pastaboard.ui.glass.glassBackground

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import com.rigatoni534.pastaboard.ui.glass.FilledIconButton
import com.rigatoni534.pastaboard.ui.glass.FilledTonalButton
import androidx.compose.material3.Icon
import com.rigatoni534.pastaboard.ui.glass.IconButton
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import com.rigatoni534.pastaboard.ui.glass.ModalBottomSheet
import com.rigatoni534.pastaboard.ui.glass.OutlinedTextField
import com.rigatoni534.pastaboard.ui.glass.Surface
import androidx.compose.material3.Text
import com.rigatoni534.pastaboard.ui.glass.ToggleButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.rigatoni534.pastaboard.R
import com.rigatoni534.pastaboard.text.UserCorrections
import com.rigatoni534.pastaboard.text.UserWords
import com.rigatoni534.pastaboard.text.WordList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class DictTab(val label: String) { Words("Words"), Fixes("Shortcuts"), Blocked("Blocked") }

/**
 * Text correction → Personal dictionary. Everything autocorrect learned or you taught it, in one
 * place, editable:
 *  - Words: spellings it should accept and suggest (it never "fixes" them).
 *  - Shortcuts: typo → fix pairs. Ones you add yourself apply every time ("omw" → "On my way!").
 *  - Blocked: words it must never change anything into, and corrections you undid.
 */
@Composable
internal fun DictionarySheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val words = remember { UserWords.get(context) }
    val fixes = remember { UserCorrections.get(context) }
    var version by remember { mutableIntStateOf(0) }
    var tab by rememberSaveable { mutableStateOf(DictTab.Words) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val height = (LocalConfiguration.current.screenHeightDp * 0.85f).dp

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().height(height).padding(horizontal = 20.dp)) {
            Text("Personal dictionary", style = MaterialTheme.typography.headlineSmallEmphasized)
            Text(
                "Stays on this phone. Autocorrect learns from your fixes too.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                DictTab.entries.forEachIndexed { i, t ->
                    ToggleButton(
                        checked = tab == t,
                        onCheckedChange = { tab = t },
                        modifier = Modifier.weight(1f),
                        shapes = when (i) {
                            0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                            DictTab.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                            else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                        },
                    ) { Text(t.label) }
                }
            }
            Spacer(Modifier.height(16.dp))
            val enter = MaterialTheme.motionScheme.defaultEffectsSpec<Float>()
            val exit = MaterialTheme.motionScheme.fastEffectsSpec<Float>()
            AnimatedContent(
                targetState = tab,
                transitionSpec = { fadeIn(enter) togetherWith fadeOut(exit) },
                modifier = Modifier.weight(1f),
                label = "dictTab",
            ) { t ->
                // Reading version makes the lists refresh after every change.
                @Suppress("UNUSED_EXPRESSION") version
                when (t) {
                    DictTab.Words -> WordsTab(words) { version++ }
                    DictTab.Fixes -> FixesTab(fixes) { version++ }
                    DictTab.Blocked -> BlockedTab(fixes) { version++ }
                }
            }
        }
    }
}

@Composable
private fun WordsTab(words: UserWords, onChanged: () -> Unit) {
    val context = LocalContext.current
    val list = words.all()
    Column(Modifier.fillMaxHeight()) {
        AddRow("Add words", "Names, slang, anything. Autocorrect leaves them alone, and glide typing can swipe them", several = true) { text ->
            val parsed = WordList.parse(text)
            words.addWritten(parsed.words)
            onChanged()
            WordList.problem(parsed)?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
        }
        WordFileButtons(words, onChanged)
        Spacer(Modifier.height(12.dp))
        EntryList(
            empty = "No words yet. Words you add (or keep by undoing an autocorrection) show up here.",
            icon = R.drawable.ms_text_fields,
            items = list,
            key = { it },
            title = { it },
            subtitle = { null },
            onDelete = {
                words.remove(it)
                onChanged()
            },
        )
    }
}

@Composable
private fun FixesTab(fixes: UserCorrections, onChanged: () -> Unit) {
    val list = fixes.entries()
    var typed by rememberSaveable { mutableStateOf("") }
    var fixed by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxHeight()) {
        Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Column(Modifier.padding(16.dp)) {
                Text("Add a shortcut", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Type the short version and it becomes the long one, every time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it.filter { c -> !c.isWhitespace() } },
                        label = { Text("Type") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(0.8f),
                    )
                    Icon(painterResource(R.drawable.ms_arrow_forward), null, Modifier.padding(horizontal = 6.dp).size(20.dp))
                    OutlinedTextField(
                        value = fixed,
                        onValueChange = { fixed = it },
                        label = { Text("Becomes") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            if (typed.isNotBlank() && fixed.isNotBlank()) {
                                fixes.addManual(typed, fixed)
                                typed = ""
                                fixed = ""
                                onChanged()
                            }
                        }),
                        modifier = Modifier.weight(1.2f),
                    )
                    Spacer(Modifier.width(8.dp))
                    FilledIconButton(
                        enabled = typed.isNotBlank() && fixed.isNotBlank(),
                        onClick = {
                            fixes.addManual(typed, fixed)
                            typed = ""
                            fixed = ""
                            onChanged()
                        },
                        shape = MaterialShapes.Cookie6Sided.toShape(),
                    ) { Icon(painterResource(R.drawable.ms_add), "Add") }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        EntryList(
            empty = "No shortcuts yet. When you fix the same typo twice, autocorrect learns it and it shows up here.",
            icon = R.drawable.ms_spellcheck,
            items = list,
            key = { it.first },
            title = { "${it.first}  →  ${it.second}" },
            subtitle = { if (it.third >= UserCorrections.Manual) "Added by you" else "Learned from ${it.third} fix${if (it.third == 1) "" else "es"}" },
            onDelete = {
                fixes.remove(it.first)
                onChanged()
            },
        )
    }
}

@Composable
private fun BlockedTab(fixes: UserCorrections, onChanged: () -> Unit) {
    val blocked = fixes.blockedWords()
    val undone = fixes.rejectedPairs()
    Column(Modifier.fillMaxHeight()) {
        AddRow("Block a word", "Autocorrect will never change anything into it") { w ->
            fixes.block(w)
            onChanged()
        }
        Spacer(Modifier.height(12.dp))
        val items: List<Pair<String, String?>> = blocked.map { it to null } + undone.map { it.first to it.second }
        EntryList(
            empty = "Nothing blocked. Corrections you undo with backspace show up here too, so you can allow them again.",
            icon = R.drawable.ms_lock,
            items = items,
            key = { "${it.first}>${it.second}" },
            title = { if (it.second == null) it.first else "${it.first}  →  ${it.second}" },
            subtitle = { if (it.second == null) "Never used as a correction" else "You undid this one" },
            onDelete = {
                val second = it.second
                if (second == null) fixes.unblock(it.first) else fixes.unreject(it.first, second)
                onChanged()
            },
        )
    }
}

@Composable
private fun AddRow(label: String, hint: String, several: Boolean = false, onAdd: (String) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    fun add() {
        val t = text.trim()
        if (t.isNotEmpty()) onAdd(t)
        text = ""
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = text,
            // Room for a pasted list, or just the one word.
            onValueChange = { text = if (several) it.replace('\n', ' ') else it.filter { c -> !c.isWhitespace() } },
            label = { Text(label) },
            supportingText = { Text(hint) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { add() }),
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        FilledIconButton(
            enabled = text.isNotBlank(),
            onClick = ::add,
            shape = MaterialShapes.Cookie6Sided.toShape(),
            modifier = Modifier.padding(bottom = 20.dp),
        ) { Icon(painterResource(R.drawable.ms_add), "Add") }
    }
}

/** Your words as a plain text file, one per line: bring some in, save them, or send them to someone. */
@Composable
private fun WordFileButtons(words: UserWords, onChanged: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    fun say(text: String) = Toast.makeText(context, text, Toast.LENGTH_LONG).show()
    val open = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { WordList.read(context, uri) } }
                .onSuccess { parsed ->
                    val new = words.addWritten(parsed.words)
                    onChanged()
                    val had = parsed.words.size - new
                    say(
                        when {
                            parsed.words.isEmpty() -> "No words in that file"
                            words.size >= UserWords.MaxWords -> "Added $new. Your dictionary is full at ${UserWords.MaxWords} words"
                            else -> "Added $new word${if (new == 1) "" else "s"}" + (if (had > 0) ", $had you already had" else "") +
                                (WordList.problem(parsed)?.let { ". $it" } ?: "")
                        },
                    )
                }
                .onFailure { say("Couldn't read that file: ${it.message}") }
        }
    }
    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val list = words.all()
        scope.launch {
            runCatching { withContext(Dispatchers.IO) { WordList.write(context, uri, list) } }
                .onSuccess { say("Saved ${list.size} word${if (list.size == 1) "" else "s"}") }
                .onFailure { say("Couldn't save: ${it.message}") }
        }
    }
    val any = words.size > 0
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledTonalButton(onClick = { open.launch(arrayOf("text/*")) }, modifier = Modifier.weight(1f)) { Text("Import", maxLines = 1) }
        FilledTonalButton(onClick = { save.launch(WordList.suggestedName()) }, enabled = any, modifier = Modifier.weight(1f)) { Text("Export", maxLines = 1) }
        FilledTonalButton(onClick = { runCatching { WordList.share(context, words.all()) }.onFailure { say("Too many words to share. Export them instead") } }, enabled = any, modifier = Modifier.weight(1f)) { Text("Share", maxLines = 1) }
    }
}

/** A grouped list (big outer corners, small inner ones) with a delete button on each row. */
@Composable
private fun <T> EntryList(
    empty: String,
    @DrawableRes icon: Int,
    items: List<T>,
    key: (T) -> String,
    title: (T) -> String,
    subtitle: (T) -> String?,
    onDelete: (T) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    if (items.isEmpty()) {
        Column(Modifier.fillMaxWidth().padding(top = 32.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                Modifier.size(72.dp).clip(MaterialShapes.Cookie9Sided.toShape()).glassBackground(colors.secondaryContainer, MaterialShapes.Cookie9Sided.toShape()),
                contentAlignment = Alignment.Center,
            ) { Icon(painterResource(icon), null, tint = colors.onSecondaryContainer, modifier = Modifier.size(32.dp)) }
            Spacer(Modifier.height(12.dp))
            Text(empty, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant, modifier = Modifier.padding(horizontal = 24.dp))
        }
        return
    }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(2.dp), contentPadding = PaddingValues(bottom = 24.dp)) {
        items(items.size, key = { key(items[it]) }) { i ->
            val item = items[i]
            val shape = when {
                items.size == 1 -> RoundedCornerShape(20.dp)
                i == 0 -> RoundedCornerShape(20.dp, 20.dp, 6.dp, 6.dp)
                i == items.lastIndex -> RoundedCornerShape(6.dp, 6.dp, 20.dp, 20.dp)
                else -> RoundedCornerShape(6.dp)
            }
            Surface(shape = shape, color = colors.surfaceContainer, modifier = Modifier.fillMaxWidth().animateItem()) {
                Row(Modifier.padding(start = 18.dp, end = 6.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title(item), style = MaterialTheme.typography.bodyLarge)
                        subtitle(item)?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant) }
                    }
                    IconButton(onClick = { onDelete(item) }) { Icon(painterResource(R.drawable.ms_delete), "Remove") }
                }
            }
        }
    }
}
