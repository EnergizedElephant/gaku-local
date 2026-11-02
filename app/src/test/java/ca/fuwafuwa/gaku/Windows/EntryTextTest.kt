package ca.fuwafuwa.gaku.Windows

import ca.fuwafuwa.gaku.DB_JMDICT_NAME
import ca.fuwafuwa.gaku.DB_KANJIDICT_NAME
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.EntryOptimized
import ca.fuwafuwa.gaku.Deinflictor.DeinflectionInfo
import ca.fuwafuwa.gaku.Search.JmSearchResult
import org.junit.Assert.assertEquals
import org.junit.Test

class EntryTextTest
{
    private fun result(kanji: String, readings: String, meanings: List<String>, pos: List<String>, pitch: String? = null,
                       reason: String = "", dictionary: String = DB_JMDICT_NAME): JmSearchResult
    {
        val entry = EntryOptimized()
        entry.kanji = kanji
        entry.readings = readings
        entry.meanings = meanings.joinToString("￼")
        entry.pos = pos.joinToString("￼")
        entry.pitch = pitch
        entry.dictionary = dictionary
        return JmSearchResult(entry, DeinflectionInfo(kanji, 0xFF, reason), kanji)
    }

    private fun EntryLayout.drawn() = pitches.map { text.substring(it.start, it.end) to it.downstep }
    private fun EntryLayout.noted() = notes.map { text.substring(it) }

    @Test
    fun theTextIsAsItWasBeforePitch()
    {
        val layout = layoutEntries(listOf(
                result("食べる", "たべる", listOf("to eat", "to live on"), listOf("v1,vt", ""), reason = "< past"),
                result("降", "(コウ, ゴ) [お.りる, ふ.る]", listOf("descend", "fall"), listOf(""), dictionary = DB_KANJIDICT_NAME)),
                Int.MAX_VALUE)

        assertEquals("食べる (たべる) < past\n① (v1,vt) to eat ② to live on\n\n降 (コウ, ゴ) [お.りる, ふ.る]\n① descend ② fall", layout.text)
    }

    @Test
    fun theInstantPopupStopsAfterThreeSenses()
    {
        val layout = layoutEntries(listOf(result("掛ける", "かける", listOf("a", "b", "c", "d"), listOf("v1", "", "", ""))), 3)
        assertEquals("掛ける (かける)\n① (v1) a ② b ③ c [......]", layout.text)
    }

    @Test
    fun eachReadingWithAnAccentIsDrawnOver()
    {
        val layout = layoutEntries(listOf(result("端", "はし, はじ, はな", listOf("end"), listOf("n"), "0￼￼1")), Int.MAX_VALUE)

        assertEquals("端 (はし, はじ, はな)\n① (n) end", layout.text)
        assertEquals(listOf("はし" to 0, "はな" to 1), layout.drawn())
        assertEquals(emptyList<String>(), layout.noted())
    }

    @Test
    fun otherAccentsFollowAsNumbers()
    {
        val layout = layoutEntries(listOf(result("二つ", "ふたつ", listOf("two"), listOf("num"), "(副)0,(名)3")), Int.MAX_VALUE)

        assertEquals("二つ (ふたつ [adv 0, n 3])\n① (num) two", layout.text)
        assertEquals(listOf("ふたつ" to 0), layout.drawn())
        assertEquals(listOf("[adv 0, n 3]"), layout.noted())
    }

    @Test
    fun aWordInKanaIsDrawnOverItselfAndALongOneGetsANumber()
    {
        val layout = layoutEntries(listOf(
                result("がっかり", "", listOf("disappointed"), listOf("adv"), "3"),
                result("おたんじょうびおめでとうございます", "", listOf("happy birthday"), listOf("exp"), "9")),
                Int.MAX_VALUE)

        assertEquals("がっかり\n① (adv) disappointed\n\nおたんじょうびおめでとうございます [9]\n① (exp) happy birthday", layout.text)
        assertEquals(listOf("がっかり" to 3), layout.drawn())
        assertEquals(listOf("[9]"), layout.noted())
    }
}
