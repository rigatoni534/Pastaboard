import com.rigatoni534.pastaboard.module.api.FetchCallback
import com.rigatoni534.pastaboard.module.api.ModuleHost
import com.rigatoni534.pastaboard.module.api.ModuleStorage
import com.rigatoni534.pastaboard.module.api.ToolbarActionHandler
import com.rigatoni534.pastaboard.module.api.WordHandler

/** A pretend keyboard: a text field (with optional selection), settings and captured messages. */
class FakeHost(var text: String = "", var selection: String = "", private val settings: Map<String, String> = emptyMap()) : ModuleHost {
    val actions = HashMap<String, ToolbarActionHandler>()
    val wordHandlers = ArrayList<WordHandler>()
    val messages = ArrayList<String>()
    private val store = HashMap<String, String>()

    fun tap(action: String) = actions.getValue(action).onClick()

    override val apiVersion = 1
    override val pastaboardVersion = "0.5.0"
    override fun onToolbarAction(actionId: String, handler: ToolbarActionHandler) { actions[actionId] = handler }
    override fun commitText(text: String) {
        if (selection.isNotEmpty()) { this.text = this.text.removeSuffix(selection); selection = "" }
        this.text += text
    }
    override fun textBeforeCursor(maxChars: Int) = text.takeLast(maxChars)
    override fun setValue(key: String, value: String) {}
    override fun hideTool(toolId: String) {}
    override fun getSetting(key: String) = settings[key]
    override fun showMessage(text: String) { messages += text }
    override fun setStyle(property: String, value: String) {}
    override fun textAfterCursor(maxChars: Int) = ""
    override fun selectedText() = selection
    override fun deleteTextBeforeCursor(count: Int) { text = text.dropLast(count) }
    override fun replaceSelection(text: String) = commitText(text)
    override fun onWordFinished(handler: WordHandler) { wordHandlers += handler }
    override fun clipboardText() = ""
    override fun setClipboardText(text: String) {}
    override fun fetch(url: String, callback: FetchCallback) = callback.onResult(null)
    override val storage = object : ModuleStorage {
        override fun get(key: String) = store[key]
        override fun put(key: String, value: String?) { if (value == null) store.remove(key) else store[key] = value }
    }
    override fun hasPermission(permission: String) = true
    override fun runLater(delayMs: Long, task: Runnable) = task.run()
    override fun pressEnter() { text += "\n" }
}
