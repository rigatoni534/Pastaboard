import com.rigatoni534.pastaboard.modules.calculator.CalculatorModule
import kotlin.test.Test
import kotlin.test.assertEquals

class CalculatorTest {
    private fun calc(text: String, decimals: String = "4"): FakeHost {
        val host = FakeHost(text, settings = mapOf("decimals" to decimals))
        CalculatorModule().onLoad(host)
        host.tap("calculate")
        return host
    }

    @Test fun precedenceAndBrackets() = assertEquals("Total 12*(3+4) = 84", calc("Total 12*(3+4)").text)
    @Test fun equalsSignGetsAnswerOnly() = assertEquals("2^10=1024", calc("2^10=").text)
    @Test fun decimalsAndSymbols() = assertEquals("10 ÷ 4 × 3 = 7.5", calc("10 ÷ 4 × 3").text)
    @Test fun rounding() = assertEquals("1/3 = 0.33", calc("1/3", decimals = "2").text)
    @Test fun noSumShowsMessage() = assertEquals(listOf("Type a sum like 12*3 first"), calc("hello").messages)
}
