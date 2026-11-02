package ca.fuwafuwa.gaku.Anki

import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.EntryOptimized
import ca.fuwafuwa.gaku.DB_JMDICT_NAME
import ca.fuwafuwa.gaku.LangUtils
import ca.fuwafuwa.gaku.Search.Pitch

/**
 * The fields of a Gaku note in AnkiDroid, as HTML: the word looked up, its reading, the reading with its
 * pitch accent (if the dictionary has one), its meaning, the text it was found in with the word in bold,
 * and the LLM's translation of that text (lan build), if there is one.
 */
class AnkiCard(val word: String, val reading: String, val pitch: String, val meaning: String, val sentence: String, val translation: String)
{
    /** The values for [fieldNames], the note type's fields in order; fields Gaku doesn't know stay empty. */
    fun fieldsFor(fieldNames: List<String>): Array<String>
    {
        val values = mapOf(FIELD_WORD to word, FIELD_READING to reading, FIELD_PITCH to pitch, FIELD_MEANING to meaning,
                FIELD_SENTENCE to sentence, FIELD_TRANSLATION to translation)
        return fieldNames.map { values[it] ?: "" }.toTypedArray()
    }

    companion object
    {
        const val FIELD_WORD = "Word"
        const val FIELD_READING = "Reading"
        const val FIELD_PITCH = "Pitch"
        const val FIELD_MEANING = "Meaning"
        const val FIELD_SENTENCE = "Sentence"
        const val FIELD_TRANSLATION = "Translation"
        val FIELDS = listOf(FIELD_WORD, FIELD_READING, FIELD_PITCH, FIELD_MEANING, FIELD_SENTENCE, FIELD_TRANSLATION)

        // A line over the high morae, and a short one down from it where the pitch falls. Styled inline, as
        // a note type made before the Pitch field has none of these classes in its CSS.
        private const val HIGH = "<span class=\"pitch-high\" style=\"border-top: 2px solid\">"
        private const val FALL = "<span class=\"pitch-high pitch-fall\" style=\"border-top: 2px solid; position: relative\">"
        private const val FALL_TICK = "<span style=\"position: absolute; right: -2px; top: -2px; height: 0.4em; border-right: 2px solid\"></span>"

        /**
         * [matched] is the text the dictionary matched, starting at [offset] (in chars) in [text]; it may
         * be an inflected form of the entry's word.
         */
        @JvmStatic
        fun from(entry: EntryOptimized, matched: String, text: String, offset: Int, translation: String?): AnkiCard
        {
            return AnkiCard(escape(entry.kanji),
                    escape(entry.readings),
                    pitch(entry),
                    meaning(entry),
                    sentence(text, matched, offset),
                    escape(translation?.trim() ?: "").replace("\n", "<br>"))
        }

        /**
         * The readings, or the word written in kana, with the first of their pitch accents drawn as in the
         * results, and the rest as numbers. Empty if none has an accent, so the card shows the plain reading.
         */
        internal fun pitch(entry: EntryOptimized): String
        {
            val words = Pitch.ofEntry(entry)
            if (words.all { it.second.isEmpty() }) return ""

            return words.joinToString(", ") { (word, accents) ->
                if (accents.isEmpty()) return@joinToString escape(word)

                val downstep = accents[0].downstep
                val drawn = Pitch.morae(word).mapIndexed { i, mora ->
                    when
                    {
                        i == downstep - 1 -> FALL + escape(mora) + FALL_TICK + "</span>"
                        Pitch.isHigh(i, downstep) -> HIGH + escape(mora) + "</span>"
                        else -> escape(mora)
                    }
                }.joinToString("")
                val others = if (accents.size > 1) " <small>${escape(Pitch.numbers(accents))}</small>" else ""
                "<span class=\"pitch\">$drawn</span>$others"
            }
        }

        /** Numbered like the results window, one sense per line, with the part of speech for JMdict. */
        private fun meaning(entry: EntryOptimized): String
        {
            val meanings = entry.meanings.split("\ufffc")
            val pos = entry.pos.split("\ufffc")
            val jmdict = DB_JMDICT_NAME == entry.dictionary

            return meanings.mapIndexed { i, meaning ->
                val partOfSpeech = if (jmdict) pos.getOrNull(i)?.takeIf { it.isNotEmpty() }?.let { "($it) " } ?: "" else ""
                "${LangUtils.ConvertIntToCircledNum(i + 1)} ${escape(partOfSpeech + meaning)}"
            }.joinToString("<br>")
        }

        /** [text] with [matched] in bold where it was found; without bold if it isn't there any more. */
        internal fun sentence(text: String, matched: String, offset: Int): String
        {
            if (matched.isEmpty() || offset < 0 || !text.regionMatches(offset, matched, 0, matched.length))
            {
                return escape(text)
            }

            return escape(text.substring(0, offset)) + "<b>" + escape(matched) + "</b>" + escape(text.substring(offset + matched.length))
        }

        internal fun escape(text: String): String
        {
            return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
        }
    }
}
