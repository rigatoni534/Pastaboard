package com.rigatoni534.pastaboard.ime

import android.icu.text.BreakIterator
import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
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
import com.rigatoni534.pastaboard.ime.emoji.EmojiData
import com.rigatoni534.pastaboard.settings.KeyboardSettings
import com.rigatoni534.pastaboard.settings.SettingsRepository
import com.rigatoni534.pastaboard.ui.theme.PastaboardTheme
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

/**
 * The keyboard service. InputMethodService isn't a ComponentActivity, so we provide the
 * lifecycle / ViewModel / saved-state owners that Compose expects ourselves.
 */
class PastaboardIME : InputMethodService(), LifecycleOwner, ViewModelStoreOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateController = SavedStateRegistryController.create(this)
    private val store = ViewModelStore()

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateController.savedStateRegistry

    private var enterAction by mutableIntStateOf(EditorInfo.IME_ACTION_UNSPECIFIED)
    private var session by mutableIntStateOf(0)
    private var settings by mutableStateOf(KeyboardSettings())
    private lateinit var haptics: KeyHaptics

    override fun onCreate() {
        super.onCreate()
        savedStateController.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        haptics = KeyHaptics(this)

        // Read settings once up front (tiny file) so the first frame already has the right theme.
        settings = runBlocking { SettingsRepository.current(applicationContext) }
        haptics.intensity = settings.vibration
        lifecycleScope.launch {
            SettingsRepository.flow(applicationContext).collect {
                settings = it
                haptics.intensity = it.vibration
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
                PastaboardTheme(settings) {
                    // New session per text field: resets page/shift back to letters.
                    key(session) {
                        KeyboardRoot(
                            enterAction = enterAction,
                            haptics = haptics,
                            showPressPreview = settings.keyPopup,
                            onKey = ::handleKey,
                        )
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
        val headroom = (PreviewHeadroom.value * resources.displayMetrics.density).toInt()
        outInsets.contentTopInsets += headroom
        outInsets.visibleTopInsets += headroom
        val decor = window.window?.decorView ?: return
        outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
        outInsets.touchableRegion.set(0, outInsets.contentTopInsets, decor.width, decor.height)
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val options = info?.imeOptions ?: 0
        enterAction = if (options and EditorInfo.IME_FLAG_NO_ENTER_ACTION != 0) {
            EditorInfo.IME_ACTION_NONE
        } else {
            options and EditorInfo.IME_MASK_ACTION
        }
        if (!restarting) session++
        moveTo(Lifecycle.State.RESUMED)
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        moveTo(Lifecycle.State.CREATED)
    }

    override fun onDestroy() {
        // super.onDestroy() calls onFinishInputView(), so it must run before we mark DESTROYED.
        super.onDestroy()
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

    /** Length of the last user-visible character, so emoji like 👩‍👩‍👧 are deleted whole. */
    private fun lastGraphemeLength(text: CharSequence): Int {
        val it = BreakIterator.getCharacterInstance()
        it.setText(text.toString())
        val end = it.last()
        val start = it.previous()
        return if (start == BreakIterator.DONE) 1 else end - start
    }

    private fun handleKey(key: Key) {
        val ic = currentInputConnection ?: return
        when (key) {
            is Key.Char -> ic.commitText(key.text, 1)
            Key.Space -> ic.commitText(" ", 1)
            Key.Backspace -> {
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
            Key.Enter -> when (enterAction) {
                EditorInfo.IME_ACTION_NONE, EditorInfo.IME_ACTION_UNSPECIFIED ->
                    sendDownUpKeyEvents(KeyEvent.KEYCODE_ENTER)
                else -> ic.performEditorAction(enterAction)
            }
        }
    }
}
