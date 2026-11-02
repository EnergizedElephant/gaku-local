package ca.fuwafuwa.gaku.XmlParsers.JmDict

import org.junit.Assert.assertEquals
import org.junit.Test

class PitchForTest
{
    private val accents = mapOf(
            "箸\tはし" to "1",
            "橋\tはし" to "2",
            "分かる\tわかる" to "2",
            "ありがとう\tありがとう" to "2",
            "はし\tはし" to "0")

    @Test
    fun theWrittenFormAndReadingTogether()
    {
        assertEquals("1", JmParser.pitchFor(accents, "箸", listOf("箸"), "はし", false))
        assertEquals("2", JmParser.pitchFor(accents, "橋", listOf("橋"), "はし", false))
    }

    @Test
    fun anotherSpellingOfTheSameWord()
    {
        assertEquals("2", JmParser.pitchFor(accents, "分る", listOf("分かる", "解る"), "わかる", false))
    }

    @Test
    fun kanaAloneOnlyForAWordUsuallyWrittenInKana()
    {
        assertEquals("2", JmParser.pitchFor(accents, "有難う", listOf("有難う"), "ありがとう", true))
        // 端 isn't usually written はし, and the kana はし could be any of them
        assertEquals("", JmParser.pitchFor(accents, "端", listOf("端"), "はし", false))
    }

    @Test
    fun nothingWithoutKanjium()
    {
        assertEquals("", JmParser.pitchFor(null, "箸", listOf("箸"), "はし", false))
    }
}
