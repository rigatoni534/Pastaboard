import com.rigatoni534.pastaboard.modules.fancytext.FancyTextModule
import kotlin.test.Test
import kotlin.test.assertEquals

class FancyTextTest {
    private fun fancy(text: String, style: String, selection: String = ""): String {
        val host = FakeHost(text, selection, mapOf("style" to style))
        FancyTextModule().onLoad(host)
        host.tap("fancy")
        return host.text
    }

    @Test fun boldLastWord() = assertEquals("hi 𝐇𝐞𝐲", fancy("hi Hey", "Bold"))
    @Test fun doubleStruckUsesSpecialLetters() = assertEquals("ℂℝ𝕒𝟙", fancy("CRa1", "Double"))
    @Test fun smallCapsSelection() = assertEquals("ʜɪ ᴛʜᴇʀᴇ", fancy("hi there", "Small caps", selection = "hi there"))
    @Test fun bubbleDigits() = assertEquals("Ⓐ①⓪", fancy("A10", "Bubble"))
}
