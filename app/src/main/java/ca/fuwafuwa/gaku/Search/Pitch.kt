package ca.fuwafuwa.gaku.Search

import ca.fuwafuwa.gaku.DB_SPLIT_CHAR
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.EntryOptimized

/**
 * Pitch accent, from Kanjium's downstep numbers: the mora after which the pitch falls, or 0 if it doesn't.
 * A word starts low and rises on its second mora, unless it falls after the first (1, atamadaka), and
 * stays high up to the fall. So 0 (heiban) stays high into a particle after it, and a fall after the last
 * mora (odaka) only shows on the particle.
 */
object Pitch
{
    /** A word's pitch accent, and the part of speech it's for when they differ (ふたつ: adv 0, n 3). */
    data class Accent(val downstep: Int, val label: String? = null)

    // Join the mora before them: きょ is one mora, while っ, ん and ー are morae of their own
    private const val SMALL_KANA = "ぁぃぅぇぉゃゅょゎァィゥェォャュョヮ"

    // The parts of speech Kanjium labels accents with, as JMdict abbreviates them
    private val LABELS = mapOf("名" to "n", "副" to "adv", "形動" to "adj-na", "代" to "pn", "感" to "int")

    private val ACCENT = Regex("""(?:\(([^)]*)\))?(\d+)""")

    /** [reading] split into morae. */
    @JvmStatic
    fun morae(reading: String): List<String>
    {
        val morae = ArrayList<String>()
        for (c in reading)
        {
            if (c in SMALL_KANA && morae.isNotEmpty()) morae[morae.size - 1] = morae.last() + c else morae.add(c.toString())
        }
        return morae
    }

    /** Whether mora [mora], counting from 0, is high in a word whose pitch falls after mora [downstep]. */
    @JvmStatic
    fun isHigh(mora: Int, downstep: Int): Boolean
    {
        return when (downstep)
        {
            0 -> mora > 0
            1 -> mora == 0
            else -> mora in 1 until downstep
        }
    }

    /**
     * The accents in Kanjium's notation [raw] ("0", "4,0", "(副)0,(名)3") that fit a word of [moraCount]
     * morae, in Kanjium's order; none if the notation is one Gaku doesn't know.
     */
    @JvmStatic
    fun accents(raw: String, moraCount: Int): List<Accent>
    {
        if (raw.isEmpty()) return emptyList()

        val accents = ArrayList<Accent>()
        for (part in raw.split(','))
        {
            val match = ACCENT.matchEntire(part) ?: return emptyList()
            val downstep = match.groupValues[2].toInt()
            if (downstep > moraCount) continue
            val label = match.groups[1]?.value?.split(';')?.joinToString("/") { LABELS[it] ?: it }
            accents.add(Accent(downstep, label))
        }
        return accents
    }

    /** [accents] as numbers, "[4, 0]", with their parts of speech if Kanjium gives them, "[adv 0, n 3]". */
    @JvmStatic
    fun numbers(accents: List<Accent>): String
    {
        return accents.joinToString(", ", "[", "]") { accent ->
            if (accent.label != null && accents.size > 1) "${accent.label} ${accent.downstep}" else "${accent.downstep}"
        }
    }

    /**
     * What [entry] shows a pitch for, each with its accents: its readings, or a word written in kana
     * itself. A word Kanjium has no accent for, or that isn't all kana, has none.
     */
    @JvmStatic
    fun ofEntry(entry: EntryOptimized): List<Pair<String, List<Accent>>>
    {
        val words = if (entry.readings.isEmpty()) listOf(entry.kanji) else entry.readings.split(", ")
        val pitches = entry.pitch.split(DB_SPLIT_CHAR)
        if (entry.pitch.isEmpty() || pitches.size != words.size)
        {
            return words.map { it to emptyList() }
        }

        return words.mapIndexed { i, word ->
            word to if (isKana(word)) accents(pitches[i], morae(word).size) else emptyList()
        }
    }

    private fun isKana(text: String): Boolean
    {
        return text.isNotEmpty() && text.all { it in 'ぁ'..'ゟ' || it in '゠'..'ヿ' }
    }
}
