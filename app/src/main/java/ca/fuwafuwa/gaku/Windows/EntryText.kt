@file:JvmName("EntryText")

package ca.fuwafuwa.gaku.Windows

import android.graphics.Color
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import ca.fuwafuwa.gaku.DB_JMDICT_NAME
import ca.fuwafuwa.gaku.DB_SPLIT_CHAR
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.EntryOptimized
import ca.fuwafuwa.gaku.LangUtils
import ca.fuwafuwa.gaku.Search.JmSearchResult
import ca.fuwafuwa.gaku.Search.Pitch

/** A word in [EntryLayout.text], from [start] to [end], to draw with its pitch falling after [downstep]. */
internal class PitchRange(val start: Int, val end: Int, val morae: List<String>, val downstep: Int)

/** The dictionary entries as text, with the words to draw a pitch over and the [notes] to show smaller. */
internal class EntryLayout(val text: String, val pitches: List<PitchRange>, val notes: List<IntRange>)

// A word's pitch line can't wrap, so longer words get their accent as a number instead
private const val MAX_DRAWN_MORAE = 12
private const val NOTE_COLOUR = 0xFF757575.toInt()

/**
 * The dictionary entries found, as the results window and the instant popup show them: each word, its
 * readings with their pitch accents, how it was deinflected, and up to [maxSenses] of its senses.
 */
fun renderEntries(results: List<JmSearchResult>, maxSenses: Int): CharSequence
{
    val layout = layoutEntries(results, maxSenses)
    val spannable = SpannableString(layout.text)
    for (pitch in layout.pitches)
    {
        spannable.setSpan(PitchSpan(pitch.morae, pitch.downstep), pitch.start, pitch.end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    for (note in layout.notes)
    {
        spannable.setSpan(RelativeSizeSpan(0.8f), note.first, note.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        spannable.setSpan(ForegroundColorSpan(NOTE_COLOUR), note.first, note.last + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
    }
    return spannable
}

internal fun layoutEntries(results: List<JmSearchResult>, maxSenses: Int): EntryLayout
{
    val sb = StringBuilder()
    val pitches = ArrayList<PitchRange>()
    val notes = ArrayList<IntRange>()

    for ((entry, deinfInfo) in results)
    {
        val jmdict = DB_JMDICT_NAME == entry.dictionary
        val words = Pitch.ofEntry(entry)

        if (entry.readings.isEmpty())
        {
            appendWord(sb, entry.kanji, words.single().second, pitches, notes)
        }
        else
        {
            sb.append(entry.kanji)
            sb.append(if (jmdict) " (" else " ")
            words.forEachIndexed { i, (word, accents) ->
                if (i > 0) sb.append(", ")
                appendWord(sb, word, accents, pitches, notes)
            }
            if (jmdict) sb.append(")")
        }

        val deinfReason = deinfInfo.reason
        if (deinfReason.isNotEmpty())
        {
            sb.append(" ").append(deinfReason)
        }

        sb.append("\n")
        sb.append(meaning(entry, maxSenses))
        sb.append("\n\n")
    }

    if (sb.length > 2)
    {
        sb.setLength(sb.length - 2)
    }

    return EntryLayout(sb.toString(), pitches, notes)
}

/**
 * [word] with its first accent drawn over it; when it has others, or can't be drawn, they're all listed
 * after it as numbers, first the one drawn.
 */
private fun appendWord(sb: StringBuilder, word: String, accents: List<Pitch.Accent>, pitches: MutableList<PitchRange>, notes: MutableList<IntRange>)
{
    val start = sb.length
    sb.append(word)
    if (accents.isEmpty()) return

    val morae = Pitch.morae(word)
    val drawn = morae.size <= MAX_DRAWN_MORAE
    if (drawn)
    {
        pitches.add(PitchRange(start, sb.length, morae, accents[0].downstep))
    }

    if (accents.size > 1 || !drawn)
    {
        sb.append(" ")
        val noteStart = sb.length
        sb.append(Pitch.numbers(accents))
        notes.add(noteStart until sb.length)
    }
}

private fun meaning(entry: EntryOptimized, maxSenses: Int): String
{
    val meanings = entry.meanings.split(DB_SPLIT_CHAR)
    val pos = entry.pos.split(DB_SPLIT_CHAR)
    val jmdict = DB_JMDICT_NAME == entry.dictionary

    val sb = StringBuilder()
    for (i in meanings.indices)
    {
        if (i >= maxSenses)
        {
            sb.append(" [......]")
            break
        }
        if (i != 0)
        {
            sb.append(" ")
        }
        sb.append(LangUtils.ConvertIntToCircledNum(i + 1))
        sb.append(" ")
        val partOfSpeech = pos.getOrNull(i) ?: ""
        if (jmdict && partOfSpeech.isNotEmpty())
        {
            sb.append("(").append(partOfSpeech).append(") ")
        }
        sb.append(meanings[i])
    }
    return sb.toString()
}
