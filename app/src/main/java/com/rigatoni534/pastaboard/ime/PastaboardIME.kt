package com.rigatoni534.pastaboard.ime

import com.rigatoni534.pastaboard.touch.TrainerSession
import android.content.ClipDescription
import android.content.Context
import androidx.core.view.inputmethod.EditorInfoCompat
import androidx.core.view.inputmethod.InputConnectionCompat
import androidx.core.view.inputmethod.InputContentInfoCompat
import com.rigatoni534.pastaboard.ime.tools.FreshScreenshot
import com.rigatoni534.pastaboard.ime.tools.ScreenshotWatcher
import android.content.Intent
import android.icu.text.BreakIterator
import android.net.Uri
import android.os.SystemClock
import android.widget.Toast
import android.inputmethodservice.InputMethodService
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import androidx.compose.ui.geometry.Rect
import com.rigatoni534.pastaboard.MainActivity
import com.rigatoni534.pastaboard.ime.emoji.EmojiData
import com.rigatoni534.pastaboard.ime.tools.ClipboardStore
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import com.rigatoni534.pastaboard.modules.ModuleRuntime
import com.rigatoni534.pastaboard.modules.ModuleStore
import com.rigatoni534.pastaboard.modules.withModules
import com.rigatoni534.pastaboard.stats.TypingStats
import com.rigatoni534.pastaboard.text.TypingAssist
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.SettingsRepository
import com.rigatoni534.pastaboard.touch.TouchModel
import com.rigatoni534.pastaboard.touch.TypingLearner
import com.rigatoni534.pastaboard.ui.theme.PastaboardTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * The keyboard service. InputMethodService isn't a ComponentActivity, so we provide the
 * lifecycle / ViewModel / saved-state owners that Compose expects ourselves.
 */
private const val TranslatePackage = "com.google.android.apps.translate"
/** Apps that only notice the keyboard's new height when it opens (see reopenForStuckApps). */
private val StuckHeightApps = setOf("com.discord")
private const val WordEndingPunctuation = ".,!?;:"
/** After a space swipe answers autocomplete, the rest of that swipe is ignored until it pauses this long. */
private const val SwipeAnswerMs = 600L

class PastaboardIME : InputMethodService(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private var enterAction by mutableIntStateOf(EditorInfo.IME_ACTION_UNSPECIFIED)
    private var session by mutableIntStateOf(0)
    private var textVersion by mutableIntStateOf(0)
    private var numpad by mutableStateOf<NumpadMode?>(null)
    /** Space (or nothing) put before the sentence being dictated; null when not dictating. */
    private var dictationPrefix: String? = null
    private var settings by mutableStateOf(KeyboardSettings())
    private lateinit var haptics: KeyHaptics
    private val learner = TypingLearner()
    private lateinit var stats: TypingStats
    private lateinit var clipboard: ClipboardStore
    private lateinit var assist: TypingAssist
    private lateinit var modules: ModuleRuntime
    private lateinit var screenshots: ScreenshotWatcher
    /** Floating keyboard's bounds in window coordinates (null when docked). */
    private var floatingBounds: Rect? = null
    /** Password / incognito field: no letter model, no learning. */
    private var sensitive by mutableStateOf(false)
    /** Gliding types dictionary words, so it's off wherever autocorrect is, and in private fields. */
    private var glideAllowed by mutableStateOf(false)

    override fun onCreate() {
        super.onCreate()
        // Draw behind the gesture bar ourselves. Otherwise the system paints a black strip there,
        // over the app too while the keyboard is floating.
        window.window?.let { w ->
            androidx.core.view.WindowCompat.setDecorFitsSystemWindows(w, false)
            @Suppress("DEPRECATION")
            w.navigationBarColor = android.graphics.Color.TRANSPARENT
            if (android.os.Build.VERSION.SDK_INT >= 29) w.isNavigationBarContrastEnforced = false
        }
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        haptics = KeyHaptics(this)
        TouchModel.init(this)
        com.rigatoni534.pastaboard.ime.emoji.EmojiFont.init(this)
        stats = TypingStats(this)
        clipboard = ClipboardStore(this).also { it.start() }
        assist = TypingAssist(this, lifecycleScope) { currentInputConnection }
        ModuleStore.init(this)
        modules = ModuleRuntime(object : ModuleRuntime.Bridge {
            override fun commitText(text: String) {
                currentInputConnection?.commitText(text, 1)
            }

            override fun textBeforeCursor(maxChars: Int): String =
                currentInputConnection?.getTextBeforeCursor(maxChars, 0)?.toString() ?: ""

            override fun textAfterCursor(maxChars: Int): String =
                currentInputConnection?.getTextAfterCursor(maxChars, 0)?.toString() ?: ""

            override fun selectedText(): String = currentInputConnection?.getSelectedText(0)?.toString() ?: ""

            override fun deleteBefore(count: Int) {
                currentInputConnection?.deleteSurroundingText(count, 0)
            }

            override fun clipboardText(): String = clipboard.currentText()

            override fun setClipboardText(text: String) = clipboard.setText(text)

            override val context: Context get() = this@PastaboardIME

            override fun showMessage(text: String) {
                Toast.makeText(this@PastaboardIME, text, Toast.LENGTH_SHORT).show()
            }

            override fun pressEnter() {
                when (enterAction) {
                    EditorInfo.IME_ACTION_NONE, EditorInfo.IME_ACTION_UNSPECIFIED -> sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                    else -> currentInputConnection?.performEditorAction(enterAction)
                }
            }
        })
        assist.wordHook = modules::transformWord
        assist.onMistake = { stats.onMistake(it) }
        assist.onRelabel = { sample, key, weight -> learner.relabel(sample, key, weight) }
        // "Automatically copy screenshots": each new one goes straight onto the clipboard.
        screenshots = ScreenshotWatcher(this) { shot -> clipboard.setImage(shot.uri, "Screenshot") }
        // (Re)load modules whenever they're installed, toggled or changed in the app.
        lifecycleScope.launch {
            snapshotFlow { ModuleStore.version }.collect { modules.reload(ModuleStore.appVersion) }
        }

        // Read settings once up front (tiny file) so the first frame already has the right theme.
        settings = runBlocking { SettingsRepository.current(applicationContext) }
        haptics.intensity = settings.vibration
        haptics.durationMs = settings.vibrationMs
        haptics.soundVolume = settings.keySound
        clipboard.configure(settings.clipboardEnabled, settings.clipRecentCount, settings.clipRecentMinutes)
        lifecycleScope.launch {
            SettingsRepository.flow(applicationContext).collect {
                val floatingChanged = it.floating != settings.floating
                settings = it
                haptics.intensity = it.vibration
                haptics.durationMs = it.vibrationMs
                haptics.soundVolume = it.keySound
                learner.enabled = it.learnFromTyping && !sensitive && !trainerField
                stats.enabled = it.statsEnabled && !sensitive && !trainerField
                assist.settings = it
                screenshots.setEnabled(it.screenshotChip)
                clipboard.configure(it.clipboardEnabled, it.clipRecentCount, it.clipRecentMinutes)
                if (floatingChanged) {
                    refreshInsets()
                    if (it.floating) reopenForStuckApps()
                }
            }
        }
        // Warm the emoji list in the background so the picker opens instantly.
        lifecycleScope.launch { EmojiData.load(applicationContext) }
    }

    override fun onCreateInputView(): View {
        // Compose looks up owners through the view tree, starting from the window's decor view.
        window.window?.decorView?.let(::attachOwners)
        return ComposeView(this).also { view ->
            attachOwners(view)
            view.setContent {
                val settings = settings.withModules(modules.overrides, modules.hiddenTools)
                val style = remember(modules.style) { StyleSheet(modules.style) }
                PastaboardTheme(settings) {
                    // Module theme styles (theme.seed / theme.<role>) recolor everything below.
                    StyledTheme(style) {
                    // Better Together (Experimental): colors from the song that's playing.
                    com.rigatoni534.pastaboard.integrations.SongTheme(settings.songColors) {
                        // Outside the session, so moving to another text field doesn't cool it down.
                        val heat = rememberKeyboardHeat(settings.heatOn, settings.heatTemp, settings.heatMelts)
                        // New session per text field: resets page/shift back to letters.
                        CompositionLocalProvider(LocalKeyboardHeat provides heat) {
                        key(session) {
                            KeyboardRoot(
                                settings = settings,
                                enterAction = enterAction,
                                haptics = haptics,
                                useLetterModel = !sensitive,
                                wordSoFar = ::currentWord,
                                observer = observers,
                                clipboard = clipboard,
                                textVersion = textVersion,
                                numpad = numpad,
                                suggestions = assist.suggestions,
                                onPickSuggestion = { assist.clearGhost(); assist.pick(it) },
                                onPickEmoji = { assist.clearGhost(); assist.pickEmoji(it) },
                                autoCaps = assist.capsRequested,
                                moduleItems = modules.items,
                                style = style,
                                screenshot = screenshots.fresh?.takeIf { settings.screenshotChip },
                                showHitboxes = settings.alwaysShowHitboxes || (trainerField && TrainerSession.showHitboxes),
                                onGlide = ::handleGlide.takeIf { settings.glideTyping && glideAllowed },
                                actions = actions,
                            )
                        }
                        }
                    }
                    }
                }
            }
        }
    }

    /**
     * The input view includes a transparent strip on top where key previews draw. Tell the system
     * the keyboard really starts below it, and only accept touches on the keyboard itself.
     */
    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (!isInputViewShown || isFullscreenMode) return
        val decorView = window.window?.decorView ?: return
        if (settings.floating) {
            // The app keeps the whole screen; only the floating card takes touches.
            outInsets.contentTopInsets = decorView.height
            outInsets.visibleTopInsets = decorView.height
            outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
            val b = floatingBounds
            if (b == null) outInsets.touchableRegion.setEmpty()
            else outInsets.touchableRegion.set(b.left.toInt(), b.top.toInt(), b.right.toInt(), b.bottom.toInt())
            return
        }
        val headroom = (PreviewHeadroom.value * resources.displayMetrics.density).toInt()
        outInsets.contentTopInsets += headroom
        outInsets.visibleTopInsets += headroom
        val decor = window.window?.decorView ?: return
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(0, outInsets.contentTopInsets, decor.width, decor.height)
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        // Photo access may have been granted since the keyboard started.
        screenshots.setEnabled(settings.screenshotChip)
        val options = info?.imeOptions ?: 0
        enterAction = if (options and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) {
            EditorInfo.IME_ACTION_NONE
        } else {
            options and EditorInfo.IME_MASK_ACTION
        }
        if (!restarting) session++
        sensitive = isSensitive(info)
        numpad = numpadModeFor(info)
        // The app's touch trainer: its taps are labeled there, and nothing gets corrected.
        trainerField = info?.privateImeOptions?.contains(TrainerSession.FieldMarker) == true
        assist.settings = settings
        assist.inputType = info?.inputType ?: 0
        // Search boxes and address bars don't want a "?" added when you press enter.
        assist.questionOnEnter = enterAction != EditorInfo.IME_ACTION_SEARCH && enterAction != EditorInfo.IME_ACTION_GO
        assist.correctionAllowed = allowsCorrection(info) && !trainerField
        assist.learningAllowed = !sensitive
        glideAllowed = assist.correctionAllowed && !sensitive
        assist.reset()
        assist.refresh()
        learner.clear()
        learner.enabled = settings.learnFromTyping && !sensitive && !trainerField
        stats.enabled = settings.statsEnabled && !sensitive && !trainerField
        clipboard.prune()
        clipboard.capture()
        moveTo(Lifecycle.State.RESUMED)
    }

    /** Latest selection, for swiping the caret along the space bar. */
    private var selStart = 0
    /** Typing into the app's touch trainer. */
    private var trainerField by mutableStateOf(false)
    private var selEnd = 0

    override fun onUpdateSelection(
        oldSelStart: Int, oldSelEnd: Int, newSelStart: Int, newSelEnd: Int,
        candidatesStart: Int, candidatesEnd: Int,
    ) {
        selStart = newSelStart
        selEnd = newSelEnd
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        textVersion++
        assist.onSelectionMoved(newSelStart, candidatesStart)
        assist.refresh()
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        assist.clearGhost()
        // Anything a module was repeating (like Spammer) stops when the keyboard closes.
        modules.cancelTimers()
        learner.clear()
        stats.flush()
        TouchModel.save()
        moveTo(Lifecycle.State.CREATED)
    }

    override fun onDestroy() {
        // super.onDestroy() calls onFinishInputView(), so it must run before we mark DESTROYED.
        super.onDestroy()
        clipboard.stop()
        screenshots.setEnabled(false)
        modules.unloadAll()
        moveTo(Lifecycle.State.DESTROYED)
        store.clear()
    }

    /** Lifecycle can't leave DESTROYED; ignore late callbacks instead of crashing. */
    private fun moveTo(state: Lifecycle.State) {
        if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED) {
            lifecycleRegistry.currentState = state
        }
    }

    private fun attachOwners(view: View) {
        view.setViewTreeLifecycleOwner(this)
        view.setViewTreeViewModelStoreOwner(this)
        view.setViewTreeSavedStateRegistryOwner(this)
    }

    /** Learning and stats both listen to every key. */
    private val observers = object : TouchObserver {
        override fun onCharCommitted(sample: TouchSample, key: String) {
            if (trainerField) return TrainerSession.onCharCommitted(sample, key)
            if (key.length == 1 && key[0].isLetter()) assist.onLetterTapped(sample)
            learner.onCharCommitted(sample, key)
            stats.onCharCommitted(sample, key)
        }

        override fun onSpecial(id: String) {
            if (trainerField) return TrainerSession.onSpecial(id)
            learner.onSpecial(id)
            stats.onSpecial(id)
        }
    }

    private var swipeTakenUntil = 0L

    private val actions = object : KeyboardActions {
        override fun onKey(key: Key) = handleKey(key)

        override fun commitText(text: String) {
            val ic = currentInputConnection ?: return
            assist.clearGhost()
            // Voice results and pastes join the text with a space where needed.
            val before = ic.getTextBeforeCursor(1, 0)
            val needsSpace = text.firstOrNull()?.isLetterOrDigit() == true &&
                !before.isNullOrEmpty() && !before.last().isWhitespace()
            ic.commitText(if (needsSpace && text.length > 1 && !text.contains('\n')) " $text" else text, 1)
        }

        override fun dictate(text: String, final: Boolean) {
            val ic = currentInputConnection ?: return
            assist.clearGhost()
            val prefix = dictationPrefix ?: run {
                val before = ic.getTextBeforeCursor(1, 0)
                (if (!before.isNullOrEmpty() && !before.last().isWhitespace()) " " else "").also { dictationPrefix = it }
            }
            ic.setComposingText(if (text.isEmpty()) "" else prefix + text, 1)
            if (final) {
                ic.finishComposingText()
                dictationPrefix = null
            }
        }

        override fun finishDictation() {
            if (dictationPrefix == null) return
            currentInputConnection?.finishComposingText()
            dictationPrefix = null
        }

        override fun undo() {
            val ic = currentInputConnection ?: return
            assist.clearGhost()
            val now = SystemClock.uptimeMillis()
            val meta = KeyEvent.META_CTRL_ON or KeyEvent.META_CTRL_LEFT_ON
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_Z, 0, meta))
            ic.sendKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_Z, 0, meta))
        }

        override fun translate() = translateWithGoogle()

        override fun textForTranslation(): String {
            val ic = currentInputConnection ?: return ""
            ic.getSelectedText(0)?.toString()?.takeIf { it.isNotBlank() }?.let { return it }
            return ic.getTextBeforeCursor(500, 0)?.toString() ?: ""
        }

        override fun replaceText(original: String, translated: String) {
            val ic = currentInputConnection ?: return
            ic.beginBatchEdit()
            val selected = ic.getSelectedText(0)?.toString()
            if (selected == original) {
                ic.commitText(translated, 1)
            } else if (ic.getTextBeforeCursor(original.length, 0)?.toString() == original) {
                ic.deleteSurroundingText(original.length, 0)
                ic.commitText(translated, 1)
            } else {
                ic.commitText(translated, 1) // text changed meanwhile: just insert
            }
            ic.endBatchEdit()
        }

        override fun openSettings() {
            startActivity(Intent(this@PastaboardIME, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }

        override fun requestMicPermission() {
            startActivity(
                Intent(this@PastaboardIME, MainActivity::class.java)
                    .putExtra(MainActivity.EXTRA_REQUEST_MIC, true)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }

        override fun updateSettings(transform: (KeyboardSettings) -> KeyboardSettings) {
            lifecycleScope.launch { SettingsRepository.update(applicationContext, transform) }
        }

        override fun insertScreenshot(screenshot: FreshScreenshot) {
            screenshots.dismiss()
            val ic = currentInputConnection ?: return
            val info = currentInputEditorInfo
            val accepts = info != null && EditorInfoCompat.getContentMimeTypes(info).any { ClipDescription.compareMimeTypes("image/png", it) }
            if (accepts) {
                val content = InputContentInfoCompat(screenshot.uri, ClipDescription("Screenshot", arrayOf("image/png")), null)
                InputConnectionCompat.commitContent(ic, info, content, InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
            } else {
                // This app can't take images from keyboards: copy it so it can be pasted instead.
                clipboard.setImage(screenshot.uri, "Screenshot")
                Toast.makeText(this@PastaboardIME, "Screenshot copied. Paste it where you need it.", Toast.LENGTH_SHORT).show()
            }
        }

        override fun dismissScreenshot() = screenshots.dismiss()

        override fun quickPaste(text: String) {
            commitText(text)
            // Only fields with a real Send button get sent; anything else just pastes.
            if (enterAction == EditorInfo.IME_ACTION_SEND) currentInputConnection?.performEditorAction(EditorInfo.IME_ACTION_SEND)
        }

        override fun runModuleAction(id: String) {
            assist.clearGhost()
            modules.run(id)
        }

        override val recentChanges get() = assist.changes

        override fun markWrong(change: com.rigatoni534.pastaboard.text.TextChange, neverUse: Boolean) {
            assist.clearGhost()
            assist.markWrong(change, neverUse)
        }

        override fun shareSong(withAudio: Boolean) {
            val ci = com.rigatoni534.pastaboard.integrations.CoolIntegrations
            val song = ci.nowPlaying?.takeIf { ci.canShareSong(this@PastaboardIME) } ?: run {
                Toast.makeText(this@PastaboardIME, "Nothing playing to share", Toast.LENGTH_SHORT).show()
                return
            }
            val text = song.text()
            val audio = song.audioUri?.takeIf { withAudio }
            if (audio == null) {
                commitText(text)
                return
            }
            lifecycleScope.launch {
                val copy = runCatching { copySongAudio(android.net.Uri.parse(audio), song.audioName) }.getOrElse {
                    Toast.makeText(this@PastaboardIME, "Couldn't get the audio file: ${it.message}", Toast.LENGTH_LONG).show()
                    commitText(text)
                    return@launch
                }
                val mime = song.audioMime ?: "audio/*"
                val ic = currentInputConnection
                val info = currentInputEditorInfo
                val accepts = ic != null && info != null &&
                    EditorInfoCompat.getContentMimeTypes(info).any { ClipDescription.compareMimeTypes(mime, it) }
                if (accepts) {
                    // This app takes audio straight from keyboards: the song info, then the file.
                    commitText(text)
                    val content = InputContentInfoCompat(copy, ClipDescription(song.title, arrayOf(mime)), null)
                    InputConnectionCompat.commitContent(ic!!, info!!, content, InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION, null)
                } else {
                    // Most apps don't: open the share sheet with the file and the text instead.
                    val send = Intent(Intent.ACTION_SEND)
                        .setType(mime)
                        .putExtra(Intent.EXTRA_STREAM, copy)
                        .putExtra(Intent.EXTRA_TEXT, text)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    send.clipData = android.content.ClipData.newRawUri(song.title, copy)
                    startActivity(Intent.createChooser(send, "Share Song").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
        }

        override fun onFloatingBounds(bounds: Rect?) {
            if (bounds == floatingBounds) return
            floatingBounds = bounds
            refreshInsets()
        }
    }

    /**
     * Share Song: copies the song's audio (the Better Together app gave us read access to it) into
     * our own cache, so we can pass it on to whichever app you share it to. At most 50 MB.
     */
    private suspend fun copySongAudio(source: android.net.Uri, name: String?): android.net.Uri =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            val dir = java.io.File(cacheDir, "song").apply { deleteRecursively(); mkdirs() }
            val safe = (name ?: "song").replace(Regex("[^A-Za-z0-9 ._()-]"), "_").take(80).ifBlank { "song" }
            val file = java.io.File(dir, safe)
            var total = 0L
            contentResolver.openInputStream(source)!!.use { input ->
                file.outputStream().use { out ->
                    val buf = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        total += n
                        require(total <= 50L * 1024 * 1024) { "it's bigger than 50 MB" }
                        out.write(buf, 0, n)
                    }
                }
            }
            androidx.core.content.FileProvider.getUriForFile(this@PastaboardIME, "$packageName.transfer", file)
        }

    /**
     * Discord keeps the docked keyboard's space when an open keyboard starts floating, even though
     * Android tells it the height is now 0. It only looks again when the keyboard opens, so close
     * and reopen it. Only for apps known to need it: others may close a search box or a sheet when
     * the keyboard hides.
     */
    private fun reopenForStuckApps() {
        if (android.os.Build.VERSION.SDK_INT < 28 || !isInputViewShown) return
        val app = currentInputEditorInfo?.packageName?.takeIf { it in StuckHeightApps } ?: return
        lifecycleScope.launch {
            delay(150) // the new height reaches the app first
            if (!isInputViewShown || !settings.floating) return@launch
            requestHideSelf(0)
            delay(350) // the app finishes its own hide animation
            // Still in the same app's text field, and nothing else opened the keyboard.
            if (!isInputViewShown && currentInputStarted && currentInputEditorInfo?.packageName == app) requestShowSelf(0)
        }
    }

    /** Ask the window to recompute [onComputeInsets] (touch region, app resize). */
    private fun refreshInsets() {
        window.window?.decorView?.requestLayout()
    }

    /**
     * Hands the selected text (or the text around the cursor) to the Google Translate app.
     * Translating inside the keyboard would need on-device models downloaded from the internet,
     * which Pastaboard deliberately doesn't have permission to do.
     */
    private fun translateWithGoogle() {
        val ic = currentInputConnection
        val selected = ic?.getSelectedText(0)?.toString()
        val text = selected?.takeIf { it.isNotBlank() }
            ?: ((ic?.getTextBeforeCursor(1000, 0) ?: "").toString() + (ic?.getTextAfterCursor(1000, 0) ?: "")).trim()
        val translate = Intent(Intent.ACTION_PROCESS_TEXT)
            .setType("text/plain")
            .setPackage(TranslatePackage)
            .putExtra(Intent.EXTRA_PROCESS_TEXT, text)
            .putExtra(Intent.EXTRA_PROCESS_TEXT_READONLY, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val launched = text.isNotEmpty() && runCatching { startActivity(translate) }.isSuccess ||
            runCatching {
                startActivity(packageManager.getLaunchIntentForPackage(TranslatePackage)!!.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.isSuccess
        if (!launched) {
            runCatching {
                startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$TranslatePackage"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                )
            }.onFailure {
                Toast.makeText(this, "Google Translate isn't installed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /** The letters of the word being typed (for the letter model). Never stored. */
    private fun currentWord(): String {
        val before = currentInputConnection?.getTextBeforeCursor(16, 0) ?: return ""
        return before.takeLastWhile { it.isLetter() }.toString()
    }

    /** Autocorrect, suggestions and auto-caps only make sense in normal text fields. */
    private fun allowsCorrection(info: EditorInfo?): Boolean {
        val type = info?.inputType ?: return false
        if (type and InputType.TYPE_MASK_CLASS != InputType.TYPE_CLASS_TEXT) return false
        if (type and InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS != 0) return false
        return when (type and InputType.TYPE_MASK_VARIATION) {
            InputType.TYPE_TEXT_VARIATION_PASSWORD, InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS, InputType.TYPE_TEXT_VARIATION_URI,
            InputType.TYPE_TEXT_VARIATION_FILTER -> false
            else -> true
        }
    }

    private fun isSensitive(info: EditorInfo?): Boolean {
        if (info == null) return false
        if (info.imeOptions and EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING != 0) return true
        val cls = info.inputType and InputType.TYPE_MASK_CLASS
        val variation = info.inputType and InputType.TYPE_MASK_VARIATION
        return when (cls) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    /** Length of the last user-visible character, so emoji like 👩‍👩‍👧 are deleted whole. */
    private fun lastGraphemeLength(text: CharSequence): Int {
        val it = BreakIterator.getCharacterInstance()
        it.setText(text.toString())
        val end = it.last()
        val start = it.previous()
        return if (start == BreakIterator.DONE) 1 else end - start
    }

    private fun handleGlide(path: com.rigatoni534.pastaboard.text.GlidePath, caps: GlideCaps) {
        assist.clearGhost()
        val word = assist.onGlide(path, caps) ?: return
        learner.onSpecial("space")
        stats.onWordGlided(word.count { it.isLetter() })
    }

    private fun handleKey(key: Key) {
        val ic = currentInputConnection ?: return
        if (key is Key.MoveCursor) {
            // With gray text showing, a space swipe answers it instead of moving the caret. The rest
            // of that same swipe is swallowed too.
            val now = SystemClock.uptimeMillis()
            if (now < swipeTakenUntil) {
                swipeTakenUntil = now + SwipeAnswerMs
                return
            }
            if (assist.ghost.isNotEmpty()) {
                if (key.steps > 0) assist.acceptGhost() else assist.declineGhost()
                swipeTakenUntil = now + SwipeAnswerMs
                return
            }
        }
        assist.clearGhost()
        when (key) {
            is Key.Char -> {
                assist.onOtherKey()
                // Punctuation finishes a word: autocorrect it first.
                val finishes = key.text.length == 1 && key.text[0] in WordEndingPunctuation
                if (!(finishes && assist.finishWord(key.text))) ic.commitText(key.text, 1)
            }
            Key.Space -> {
                assist.onOtherKey()
                if (!assist.finishWord(" ")) ic.commitText(" ", 1)
            }
            Key.Backspace -> {
                if (assist.onBackspace()) return
                if (!ic.getSelectedText(0).isNullOrEmpty()) {
                    ic.commitText("", 1)
                } else {
                    val before = ic.getTextBeforeCursor(64, 0)
                    if (before.isNullOrEmpty()) {
                        sendDownUpKeyEvents(KeyEvent.KEYCODE_DEL)
                    } else {
                        ic.deleteSurroundingText(lastGraphemeLength(before), 0)
                    }
                }
            }
            is Key.MoveCursor -> {
                assist.onOtherKey()
                val after = ic.getTextAfterCursor(4000, 0)?.length ?: 0
                val maxPos = maxOf(selStart, selEnd) + after
                if (key.select) {
                    // Caps lock + swipe: keep the anchor, move the other end.
                    val end = (selEnd + key.steps).coerceIn(0, maxPos)
                    ic.setSelection(selStart, end)
                    selEnd = end
                } else {
                    val base = if (key.steps < 0) minOf(selStart, selEnd) else maxOf(selStart, selEnd)
                    val pos = (base + key.steps).coerceIn(0, maxPos)
                    ic.setSelection(pos, pos)
                    // The app reports the new selection a moment later; a quick swipe sends steps
                    // faster than that, so count from where we just put the caret.
                    selStart = pos
                    selEnd = pos
                }
            }
            Key.Enter -> {
                assist.onOtherKey()
                assist.finishWord("")
                when (enterAction) {
                EditorInfo.IME_ACTION_NONE, EditorInfo.IME_ACTION_UNSPECIFIED ->
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                    else -> ic.performEditorAction(enterAction)
                }
            }
        }
    }
}
