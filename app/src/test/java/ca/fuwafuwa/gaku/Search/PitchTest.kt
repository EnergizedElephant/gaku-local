package ca.fuwafuwa.gaku.Search

import ca.fuwafuwa.gaku.DB_JMDICT_NAME
import ca.fuwafuwa.gaku.DB_KANJIDICT_NAME
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.EntryOptimized
import ca.fuwafuwa.gaku.Search.Pitch.Accent
import org.junit.Assert.assertEquals
import org.junit.Test

class PitchTest
{
    private fun entry(kanji: String, readings: String, pitch: String?, dictionary: String = DB_JMDICT_NAME): EntryOptimized
    {
        val entry = EntryOptimized()
        entry.kanji = kanji
        entry.readings = readings
        entry.pitch = pitch
        entry.dictionary = dictionary
        return entry
    }

    /** H and L for each mora of a word of [count] morae */
    private fun pattern(count: Int, downstep: Int) = (0 until count).joinToString("") { if (Pitch.isHigh(it, downstep)) "H" else "L" }

    @Test
    fun smallKanaJoinTheMoraBeforeButSokuonAndLongVowelsCount()
    {
        assertEquals(listOf("きょ", "う"), Pitch.morae("きょう"))
        assertEquals(listOf("しゅ", "っ", "ぱ", "つ"), Pitch.morae("しゅっぱつ"))
        assertEquals(listOf("コ", "ー", "ヒ", "ー"), Pitch.morae("コーヒー"))
        assertEquals(listOf("ファ", "ン"), Pitch.morae("ファン"))
    }

    @Test
    fun theFourPatterns()
    {
        assertEquals("LHH", pattern(3, 0)) // heiban: さくら
        assertEquals("HLL", pattern(3, 1)) // atamadaka: いのち
        assertEquals("LHL", pattern(3, 2)) // nakadaka: たべる
        assertEquals("LHH", pattern(3, 3)) // odaka: おとこ, falling only on a particle
        assertEquals("HL", pattern(2, 1))  // 箸
        assertEquals("LH", pattern(2, 2))  // 橋
    }

    @Test
    fun kanjiumsNotationWithItsPartsOfSpeech()
    {
        assertEquals(listOf(Accent(1)), Pitch.accents("1", 2))
        assertEquals(listOf(Accent(4), Accent(0)), Pitch.accents("4,0", 4))
        assertEquals(listOf(Accent(0, "adv"), Accent(3, "n")), Pitch.accents("(副)0,(名)3", 3))
        assertEquals(listOf(Accent(1, "adv/n")), Pitch.accents("(副;名)1", 4))
        assertEquals(listOf(Accent(2, "形容")), Pitch.accents("(形容)2", 3))
    }

    @Test
    fun accentsPastTheEndOfTheWordAndUnknownNotationAreDropped()
    {
        // 言論機関 is seven morae
        assertEquals(listOf(Accent(7)), Pitch.accents("8,7", 7))
        assertEquals(emptyList<Accent>(), Pitch.accents("2a", 3))
        assertEquals(emptyList<Accent>(), Pitch.accents("", 3))
    }

    @Test
    fun partsOfSpeechAreOnlyNamedWhenThereIsAChoice()
    {
        assertEquals("[4, 0]", Pitch.numbers(listOf(Accent(4), Accent(0))))
        assertEquals("[adv 0, n 3]", Pitch.numbers(listOf(Accent(0, "adv"), Accent(3, "n"))))
        assertEquals("[2]", Pitch.numbers(listOf(Accent(2, "n"))))
    }

    @Test
    fun eachReadingHasItsOwnAccents()
    {
        val words = Pitch.ofEntry(entry("端", "はし, はじ, はな", "0￼￼1"))
        assertEquals(listOf("はし" to listOf(Accent(0)), "はじ" to emptyList(), "はな" to listOf(Accent(1))), words)
    }

    @Test
    fun aWordWrittenInKanaHasItsAccentOnItself()
    {
        assertEquals(listOf("がっかり" to listOf(Accent(3))), Pitch.ofEntry(entry("がっかり", "", "3")))
    }

    @Test
    fun noPitchWithoutAccentsOrWhenTheyDontLineUp()
    {
        assertEquals(listOf("あめ" to emptyList<Accent>()), Pitch.ofEntry(entry("雨", "あめ", null)))
        assertEquals(listOf("はし" to emptyList<Accent>(), "はじ" to emptyList()), Pitch.ofEntry(entry("端", "はし, はじ", "0")))
        assertEquals(listOf("ＣＤ" to emptyList<Accent>()), Pitch.ofEntry(entry("ＣＤ", "", "1")))
        assertEquals(listOf("(コウ" to emptyList<Accent>(), "ゴ) [ふ]" to emptyList()),
                Pitch.ofEntry(entry("降", "(コウ, ゴ) [ふ]", null, DB_KANJIDICT_NAME)))
    }
}
