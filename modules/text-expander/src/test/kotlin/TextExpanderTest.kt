import com.rigatoni534.pastaboard.modules.textexpander.TextExpanderModule
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class TextExpanderTest {
    private val host = FakeHost(settings = mapOf("shortcuts" to "brb = be right back\nsig = Thanks,\\nCarter")).also { TextExpanderModule().onLoad(it) }
    private fun expand(word: String) = host.wordHandlers.first().onWord(word)

    @Test fun expands() = assertEquals("be right back", expand("brb"))
    @Test fun matchesCapitals() = assertEquals("Be right back", expand("Brb"))
    @Test fun allCaps() = assertEquals("BE RIGHT BACK", expand("BRB"))
    @Test fun newLines() = assertEquals("Thanks,\nCarter", expand("sig"))
    @Test fun leavesOtherWords() = assertNull(expand("hello"))
}
