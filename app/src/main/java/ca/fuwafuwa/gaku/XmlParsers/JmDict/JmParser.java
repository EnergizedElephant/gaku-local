package ca.fuwafuwa.gaku.XmlParsers.JmDict;

import android.util.Log;

import com.google.common.base.Joiner;

import org.xmlpull.v1.XmlPullParser;
import org.xmlpull.v1.XmlPullParserException;

import java.io.IOException;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import ca.fuwafuwa.gaku.Constants;
import ca.fuwafuwa.gaku.Database.DatabaseHelper;
import ca.fuwafuwa.gaku.Database.IDatabaseHelper;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.Entry;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.EntryOptimized;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.EntryReading;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.Kanji;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.KanjiIrregularity;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.KanjiPriority;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.Meaning;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.MeaningAdditionalInfo;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.MeaningAntonym;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.MeaningCrossReference;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.MeaningDialect;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.MeaningField;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.MeaningGloss;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.MeaningKanjiRestriction;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.MeaningLoanSource;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.MeaningMisc;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.MeaningPartOfSpeech;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.MeaningReadingRestriction;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.Reading;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.ReadingIrregularity;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.ReadingPriority;
import ca.fuwafuwa.gaku.Database.JmDictDatabase.Models.ReadingRestriction;
import ca.fuwafuwa.gaku.LangUtils;
import ca.fuwafuwa.gaku.XmlParsers.Interfaces.DictParser;
import ca.fuwafuwa.gaku.XmlParsers.JmDict.JmDTO.JmEntry;
import ca.fuwafuwa.gaku.XmlParsers.JmDict.JmDTO.JmGloss;
import ca.fuwafuwa.gaku.XmlParsers.JmDict.JmDTO.JmKEle;
import ca.fuwafuwa.gaku.XmlParsers.JmDict.JmDTO.JmLsource;
import ca.fuwafuwa.gaku.XmlParsers.JmDict.JmDTO.JmREle;
import ca.fuwafuwa.gaku.XmlParsers.JmDict.JmDTO.JmSense;

/**
 * Created by 0xbad1d3a5 on 4/30/2016.
 */
public class JmParser implements DictParser {

    private static final String TAG = JmParser.class.getName();

    private IDatabaseHelper mDbHelper;
    private int parseCount = 0;
    private Map<String, String> mAccents;

    public JmParser(IDatabaseHelper dbHelper){
        mDbHelper = dbHelper;
    }

    /**
     * Kanjium's pitch accents, by written form and reading joined with a tab ("箸\tはし" → "1"); a word
     * written in kana has its kana as both. Without them the rows have no pitch.
     */
    public void setAccents(Map<String, String> accents){
        mAccents = accents;
    }

    /**
     * Kanjium's pitch accent for a reading of the word written as written; failing that, as one of the
     * entry's other written forms that the reading goes with; failing that, for a word usually written
     * in kana, as the kana alone. Empty if Kanjium has none.
     */
    static String pitchFor(Map<String, String> accents, String written, List<String> otherForms, String reading, boolean usuallyKana) {
        if (accents == null) {
            return "";
        }

        String pitch = accents.get(written + "\t" + reading);
        for (int i = 0; pitch == null && i < otherForms.size(); i++) {
            pitch = accents.get(otherForms.get(i) + "\t" + reading);
        }
        if (pitch == null && usuallyKana) {
            pitch = accents.get(reading + "\t" + reading);
        }
        return pitch == null ? "" : pitch;
    }

    @Override
    public void parseDict(XmlPullParser parser) throws IOException, XmlPullParserException, SQLException {

        while (!JmConsts.JMDICT.equals(parser.getName())){
            parser.nextToken();
        }

        parser.require(XmlPullParser.START_TAG, null, JmConsts.JMDICT);
        parser.nextToken();

        while (!JmConsts.JMDICT.equals(parser.getName())){
            String name = parser.getName() == null ? "" : parser.getName();
            switch(name){
                case JmConsts.ENTRY:
                    parseJmEntry(parser);
                    break;
            }
            parser.nextToken();
        }

        parser.require(XmlPullParser.END_TAG, null, JmConsts.JMDICT);
    }

    public void parseJmEntryOptimized(JmEntry jmEntry) throws SQLException {

        List<EntryOptimized> optimizedEntries = new ArrayList<>();

        // May be multiple kanji entries - first entry in k_ele is the primary entry. JMdict marks some
        // spellings search-only, kanji (sK) and kana (sk): their rows stay, so text spelled that way is
        // found, but they're never the primary entry
        Set<EntryOptimized> searchOnlyRows = new HashSet<>();
        boolean isFirstEntry = true;
        for (JmKEle kEle : jmEntry.getKEle())
        {
            EntryOptimized entryOptimized = new EntryOptimized();
            entryOptimized.setKanji(kEle.getKeb());
            entryOptimized.setPriorities(Joiner.on(",").join(kEle.getKePri()));
            optimizedEntries.add(entryOptimized);

            if (kEle.getKeInf().contains("sK"))
            {
                searchOnlyRows.add(entryOptimized);
                continue;
            }

            if (isFirstEntry)
            {
                entryOptimized.setPrimaryEntry(true);
            }
            isFirstEntry = false;
        }

        // If no kanji entries, the reading entry is the kanji. So too if the kanji are all search-only:
        // the particle の, listed under 乃 and 之, is written の
        if (isFirstEntry)
        {
            for (JmREle rEle : jmEntry.getREle())
            {
                EntryOptimized entryOptimized = new EntryOptimized();
                entryOptimized.setKanji(rEle.getReb());
                entryOptimized.setOnlyKana(true);
                entryOptimized.setPriorities(Joiner.on(",").join(rEle.getRePri()));
                optimizedEntries.add(entryOptimized);

                if (isFirstEntry && !rEle.getReInf().contains("sk"))
                {
                    entryOptimized.setPrimaryEntry(true);
                    isFirstEntry = false;
                }
            }
        }

        // Each reading of an entry written in kanji, and the first of its written forms it applies to
        Map<String, Integer> readingRows = new LinkedHashMap<>();

        boolean usuallyKana = false;
        for (JmSense sense : jmEntry.getSense())
        {
            usuallyKana |= sense.getMisc().contains("uk");
        }

        for (EntryOptimized entryOptimized : optimizedEntries)
        {
            String kanji = entryOptimized.getKanji();
            List<String> eoReadings = new ArrayList<>();
            // Search-only kana (かわいーい) isn't shown, but is still looked up by
            List<String> searchReadings = new ArrayList<>();
            List<String> eoMeanings = new ArrayList<>();
            Set eoPriorities = new HashSet<>(Arrays.asList(entryOptimized.getPriorities().split(",")));
            List<String> eoPos = new ArrayList<>();
            // One for each of eoReadings, or for the kana of a row written in kana
            List<String> eoPitch = new ArrayList<>();

            if (!entryOptimized.isOnlyKana())
            {
                for (JmREle rEle : jmEntry.getREle())
                {
                    List<String> readingRestriction = rEle.getReRestr();

                    if (readingRestriction.isEmpty() || readingRestriction.contains(kanji))
                    {
                        searchReadings.add(rEle.getReb());
                        if (!rEle.getReInf().contains("sk"))
                        {
                            eoReadings.add(rEle.getReb());
                            eoPitch.add(pitchFor(mAccents, kanji, writtenForms(jmEntry, readingRestriction), rEle.getReb(), usuallyKana));
                        }
                        eoPriorities.addAll(rEle.getRePri());
                    }
                }
            }
            else
            {
                eoPitch.add(pitchFor(mAccents, kanji, new ArrayList<>(), kanji, true));
            }

            String previousPos = null;
            for (JmSense sense : jmEntry.getSense())
            {
                List<String> kanjiRestriction = sense.getStagk();
                List<String> meaningSense = new ArrayList<>();

                StringBuilder fullSense = new StringBuilder();

                if (!kanjiRestriction.isEmpty() && kanjiRestriction.contains(kanji))
                {
                    for (JmGloss gloss : sense.getGloss())
                    {
                        if (gloss.isEnglish())
                        {
                            meaningSense.add(gloss.getText());
                        }
                    }
                }
                else if (kanjiRestriction.isEmpty())
                {
                    for (JmGloss gloss : sense.getGloss())
                    {
                        if (gloss.isEnglish())
                        {
                            meaningSense.add(gloss.getText());
                        }
                    }
                }

                fullSense.append(Joiner.on(", ").join(meaningSense));

                eoMeanings.add(fullSense.toString());

                // JMdict used to give a part of speech only where it changed, and the results show it
                // before each sense that has one. It now repeats it on every sense, so keep the changes.
                String pos = Joiner.on(",").join(sense.getPos());
                eoPos.add(pos.equals(previousPos) ? "" : pos);
                previousPos = pos;
            }

            eoPriorities.remove(null);
            eoPriorities.remove("");

            // JMdict's "usually written in kana" (uk) on any sense, kept with the priority tags: the
            // search trusts a word found by its reading more when kana is how it's usually written
            if (usuallyKana)
            {
                eoPriorities.add("uk");
            }

            entryOptimized.setReadings(Joiner.on(", ").join(eoReadings));
            entryOptimized.setMeanings(Joiner.on(Constants.DB_SPLIT_CHAR).join(eoMeanings));
            entryOptimized.setPos(Joiner.on(Constants.DB_SPLIT_CHAR).join(eoPos));
            entryOptimized.setPriorities(Joiner.on(",").join(eoPriorities));
            entryOptimized.setDictionary(Constants.DB_JMDICT_NAME);
            boolean hasPitch = false;
            for (String pitch : eoPitch)
            {
                hasPitch |= !pitch.isEmpty();
            }
            entryOptimized.setPitch(hasPitch ? Joiner.on(Constants.DB_SPLIT_CHAR).join(eoPitch) : null);

            if (eoMeanings.size() != eoPos.size()){
                throw new RuntimeException();
            }

            mDbHelper.getDbDao(EntryOptimized.class).create(entryOptimized);

            // Not from search-only kanji: an entry with only those has its kana rows instead
            if (!searchOnlyRows.contains(entryOptimized))
            {
                for (String reading : searchReadings)
                {
                    readingRows.putIfAbsent(reading, entryOptimized.getId());
                }
            }
        }

        for (Map.Entry<String, Integer> readingRow : readingRows.entrySet())
        {
            mDbHelper.getDbDao(EntryReading.class).create(new EntryReading(readingRow.getKey(), readingRow.getValue()));
        }
    }

    /** The entry's written forms, other than search-only ones, that a reading restricted to some of them goes with. */
    private static List<String> writtenForms(JmEntry jmEntry, List<String> restricted) {
        List<String> forms = new ArrayList<>();
        for (JmKEle kEle : jmEntry.getKEle()) {
            if (!kEle.getKeInf().contains("sK") && (restricted.isEmpty() || restricted.contains(kEle.getKeb()))) {
                forms.add(kEle.getKeb());
            }
        }
        return forms;
    }

    private void parseJmEntry(XmlPullParser parser) throws IOException, XmlPullParserException, SQLException {

        JmEntry jmEntry = new JmEntry(parser);

        // Unneeded for now due to optimized entry
        /*
        Entry newEntry = new Entry();
        newEntry.setId(jmEntry.getEntSeq());
        mDbHelper.getDbDao(Entry.class).create(newEntry);

        parseJmKanji(jmEntry, newEntry);
        parseJmMeaning(jmEntry, newEntry);
        parseJmReading(jmEntry, newEntry);
        */

        parseJmEntryOptimized(jmEntry);

        if (++parseCount % 100 == 0){
            Log.d(TAG, String.format("Parsed %d entries", parseCount));
        }
    }

    private void parseJmKanji(JmEntry jmEntry, Entry entry) throws SQLException {
        for (JmKEle jmKanji : jmEntry.getKEle()){
            Kanji newKanji = new Kanji();
            newKanji.setFkEntry(entry);
            newKanji.setKanji(jmKanji.getKeb());
            mDbHelper.getDbDao(Kanji.class).create(newKanji);

            parseJmKanjiIrregularity(jmKanji, newKanji);
            parseJmKanjiPriority(jmKanji, newKanji);
        }
    }

    private void parseJmKanjiIrregularity(JmKEle jmKEle, Kanji kanji) throws SQLException {
        for (String jmKeInf : jmKEle.getKeInf()){
            KanjiIrregularity newKanjiIrregularity = new KanjiIrregularity();
            newKanjiIrregularity.setFkKanji(kanji);
            newKanjiIrregularity.setKanjiIrregularity(jmKeInf);
            mDbHelper.getDbDao(KanjiIrregularity.class).create(newKanjiIrregularity);
        }
    }

    private void parseJmKanjiPriority(JmKEle jmKEle, Kanji kanji) throws SQLException {
        for (String jmKePri : jmKEle.getKePri()){
            KanjiPriority newKanjiPriority = new KanjiPriority();
            newKanjiPriority.setFkKanji(kanji);
            newKanjiPriority.setKanjiPriority(jmKePri);
            mDbHelper.getDbDao(KanjiPriority.class).create(newKanjiPriority);
        }
    }

    private void parseJmMeaning(JmEntry jmEntry, Entry entry) throws SQLException {
        for (JmSense jmSense : jmEntry.getSense()){
            Meaning newMeaning = new Meaning();
            newMeaning.setFkEntry(entry);
            mDbHelper.getDbDao(Meaning.class).create(newMeaning);

            parseJmMeaningAdditionalInfo(jmSense, newMeaning);
            parseJmMeaningAntonym(jmSense, newMeaning);
            parseJmMeaningCrossReference(jmSense, newMeaning);
            parseJmMeaningDialect(jmSense, newMeaning);
            parseJmMeaningField(jmSense, newMeaning);
            parseJmMeaningGloss(jmSense, newMeaning);
            parseJmMeaningKanjiRestriction(jmSense, newMeaning);
            parseJmMeaningLoanSource(jmSense, newMeaning);
            parseJmMeaningMisc(jmSense, newMeaning);
            parseJmMeaningPartOfSpeech(jmSense, newMeaning);
            parseJmMeaningReadingRestriction(jmSense, newMeaning);
        }
    }

    private void parseJmMeaningAdditionalInfo(JmSense jmSense, Meaning meaning) throws SQLException {
        for (String jmSInf : jmSense.getSInf()){
            MeaningAdditionalInfo newMeaningAdditionalInfo = new MeaningAdditionalInfo();
            newMeaningAdditionalInfo.setFkMeaning(meaning);
            newMeaningAdditionalInfo.setAdditionalInfo(jmSInf);
            mDbHelper.getDbDao(MeaningAdditionalInfo.class).create(newMeaningAdditionalInfo);
        }
    }

    private void parseJmMeaningAntonym(JmSense jmSense, Meaning meaning) throws SQLException {
        for (String jmAnt : jmSense.getAnt()){
            MeaningAntonym newMeaningAntonym = new MeaningAntonym();
            newMeaningAntonym.setFkMeaning(meaning);
            newMeaningAntonym.setAntonym(jmAnt);
            mDbHelper.getDbDao(MeaningAntonym.class).create(newMeaningAntonym);
        }
    }

    private void parseJmMeaningCrossReference(JmSense jmSense, Meaning meaning) throws SQLException {
        for (String jmXRef : jmSense.getXRef()){
            MeaningCrossReference newMeaningCrossReference = new MeaningCrossReference();
            newMeaningCrossReference.setFkMeaning(meaning);
            newMeaningCrossReference.setCrossReference(jmXRef);
            mDbHelper.getDbDao(MeaningCrossReference.class).create(newMeaningCrossReference);
        }
    }

    private void parseJmMeaningDialect(JmSense jmSense, Meaning meaning) throws SQLException {
        for (String jmDial : jmSense.getDial()){
            MeaningDialect newMeaningDialect = new MeaningDialect();
            newMeaningDialect.setFkMeaning(meaning);
            newMeaningDialect.setDialect(jmDial);
            mDbHelper.getDbDao(MeaningDialect.class).create(newMeaningDialect);
        }
    }

    private void parseJmMeaningField(JmSense jmSense, Meaning meaning) throws SQLException {
        for (String jmField : jmSense.getField()){
            MeaningField newMeaningField = new MeaningField();
            newMeaningField.setFkMeaning(meaning);
            newMeaningField.setField(jmField);
            mDbHelper.getDbDao(MeaningField.class).create(newMeaningField);
        }
    }

    private void parseJmMeaningGloss(JmSense jmSense, Meaning meaning) throws SQLException {
        for (JmGloss jmGloss : jmSense.getGloss()){
            if (jmGloss.getLang().equals("eng")){
                MeaningGloss newMeaningGloss = new MeaningGloss();
                newMeaningGloss.setFkMeaning(meaning);
                newMeaningGloss.setGender(jmGloss.getGender());
                newMeaningGloss.setGloss(jmGloss.getText());
                newMeaningGloss.setLang(jmGloss.getLang());
                mDbHelper.getDbDao(MeaningGloss.class).create(newMeaningGloss);
            }
        }
    }

    private void parseJmMeaningKanjiRestriction(JmSense jmSense, Meaning meaning) throws SQLException {
        for (String jmStagk : jmSense.getStagk()){
            MeaningKanjiRestriction newMeaningKanjiRestriction = new MeaningKanjiRestriction();
            newMeaningKanjiRestriction.setFkMeaning(meaning);
            newMeaningKanjiRestriction.setKanjiRestriction(jmStagk);
            mDbHelper.getDbDao(MeaningKanjiRestriction.class).create(newMeaningKanjiRestriction);
        }
    }

    private void parseJmMeaningLoanSource(JmSense jmSense, Meaning meaning) throws SQLException {
        for (JmLsource jmLSource : jmSense.getLSource()){
            MeaningLoanSource newMeaningLoanSource = new MeaningLoanSource();
            newMeaningLoanSource.setFkMeaning(meaning);
            newMeaningLoanSource.setLang(jmLSource.getLang());
            newMeaningLoanSource.setLoanSource(jmLSource.getText());
            newMeaningLoanSource.setType(jmLSource.getLsType());
            newMeaningLoanSource.setWaseieigo(jmLSource.getLsWasei());
            mDbHelper.getDbDao(MeaningLoanSource.class).create(newMeaningLoanSource);
        }
    }

    private void parseJmMeaningMisc(JmSense jmSense, Meaning meaning) throws SQLException {
        for (String jmMisc : jmSense.getMisc()){
            MeaningMisc newMeaningMisc = new MeaningMisc();
            newMeaningMisc.setFkMeaning(meaning);
            newMeaningMisc.setMisc(jmMisc);
            mDbHelper.getDbDao(MeaningMisc.class).create(newMeaningMisc);
        }
    }

    private void parseJmMeaningPartOfSpeech(JmSense jmSense, Meaning meaning) throws SQLException {
        for (String jmPos : jmSense.getPos()){
            MeaningPartOfSpeech newMeaningPartOfSpeech = new MeaningPartOfSpeech();
            newMeaningPartOfSpeech.setFkMeaning(meaning);
            newMeaningPartOfSpeech.setPartOfSpeech(jmPos);
            mDbHelper.getDbDao(MeaningPartOfSpeech.class).create(newMeaningPartOfSpeech);
        }
    }

    private void parseJmMeaningReadingRestriction(JmSense jmSense, Meaning meaning) throws SQLException {
        for (String jmStagr : jmSense.getStagr()){
            MeaningReadingRestriction newMeaningReadingRestriction = new MeaningReadingRestriction();
            newMeaningReadingRestriction.setFkMeaning(meaning);
            newMeaningReadingRestriction.setReadingRestriction(jmStagr);
            mDbHelper.getDbDao(MeaningReadingRestriction.class).create(newMeaningReadingRestriction);
        }
    }

    private void parseJmReading(JmEntry jmEntry, Entry entry) throws SQLException {
        for (JmREle jmREle : jmEntry.getREle()){
            Reading newReading = new Reading();
            newReading.setFkEntry(entry);
            newReading.setReading(jmREle.getReb());
            newReading.setFalseReading(jmREle.getReNoKanji());
            mDbHelper.getDbDao(Reading.class).create(newReading);

            parseJmReadingIrregularity(jmREle, newReading);
            parseJmReadingPriority(jmREle, newReading);
            parseJmReadingRestriction(jmREle, newReading);
        }
    }

    private void parseJmReadingIrregularity(JmREle jmREle, Reading reading) throws SQLException {
        for (String jmReInf : jmREle.getReInf()){
            ReadingIrregularity newReadingIrregularity = new ReadingIrregularity();
            newReadingIrregularity.setFkReading(reading);
            newReadingIrregularity.setReadingIrregularity(jmReInf);
            mDbHelper.getDbDao(ReadingIrregularity.class).create(newReadingIrregularity);
        }
    }

    private void parseJmReadingPriority(JmREle jmREle, Reading reading) throws SQLException {
        for (String jmRePri : jmREle.getRePri()){
            ReadingPriority newReadingPriority = new ReadingPriority();
            newReadingPriority.setFkReading(reading);
            newReadingPriority.setReadingPriority(jmRePri);
            mDbHelper.getDbDao(ReadingPriority.class).create(newReadingPriority);
        }
    }
    private void parseJmReadingRestriction(JmREle jmREle, Reading reading) throws SQLException {
        for (String jmReRestr : jmREle.getReRestr()){
            ReadingRestriction newReadingRestriction = new ReadingRestriction();
            newReadingRestriction.setFkReading(reading);
            newReadingRestriction.setReadingRestriction(jmReRestr);
            mDbHelper.getDbDao(ReadingRestriction.class).create(newReadingRestriction);
        }
    }
}




