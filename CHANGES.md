# What this version changes

gaku-local is a fork of Gaku, which continued Kaku. This page lists what the fork changes and why; the [README](README.md) covers installing and using it.

These changes were made by [Claude Code](https://claude.com/claude-code), Anthropic's AI coding assistant, with some direction from the repo's owner. Each one is explained in its commit message. They're the commits after Gaku's "Migrate Kaku to Gaku", which is tagged `v1.4.00-beta`, so `git log v1.4.00-beta..` lists them.

## Where it comes from

| Project | What it brought |
|---|---|
| [Kaku](https://github.com/0xbad1d3a5/Kaku) by 0xbad1d3a5, 2016–2022 | The app itself: the floating capture box, OCR with Tesseract, JMdict and KANJIDIC look-ups with deinflection, instant mode, fixing misread characters, and looking up text selected in other apps. |
| [Gaku](https://github.com/ExecuteOrd66/Gaku) by Carl Oosthuizen, December 2025 | One migration commit: the rename to Gaku, Google ML Kit in place of Tesseract, crash fixes for the edit window, kanji alternatives and rotation, and a build updated for current Android. |
| gaku-local, this repo, October 2026 | Everything on this page. |

## Privacy and security

- **No network access** in the offline build. It has no internet or network-state permission. Ads were switched off, but Gaku still carried the Google Mobile Ads SDK, with an auto-starting initializer, WorkManager and the advertising ID permission. It's gone.
- **Screen captures never touch storage.** Gaku saved the whole screen and the crop as PNG files whenever a capture check failed, and its clean-up never deleted them. Nothing is written now, and captures left by earlier builds are deleted at startup.
- **Nothing on screen reaches the log.** Recognised text is never logged, and release builds strip all debug logging.
- **Library telemetry is off.** ML Kit's usage-reporting backend is unregistered, ONNX Runtime's Microsoft telemetry is removed and disabled, and ML Kit only starts when you ask for an ML Kit read.
- **Less exposed.** App data is excluded from cloud backup and device transfer, the capture service isn't exported, and text shared from another app can't start screen capture or crash Gaku.
- **No rating prompts.** They pointed at a Play Store listing that doesn't exist and at a placeholder email address.

In detail:

- Gaku only captures the screen while it's shown. When it's hidden it keeps the capture session but takes no frames, so Android's screen-sharing indicator stays on until you stop Gaku.
- Captures and recognised text stay in memory. They're never written to storage or logged.
- Reading and the dictionary run on the device. The offline build has no internet permission.
- In the lan build, text goes to the Ollama server you set when you tap *Translate* or *Ask*: the recognised text, the word you last looked up with its dictionary entry, and what you type in the chat. Conversations stay in memory and end when you open another sentence. The server's address and API key are kept in Gaku's private settings, which are excluded from backup.
- When you tap *Anki*, the word, its dictionary entry, the text and any translation go to AnkiDroid, on the device. AnkiDroid's own sync may then upload them to AnkiWeb.
- Otherwise, text leaves the device only when you open Google Translate, which gets the text, or when you copy it.
- One exception: when you use *Read with ML Kit*, ML Kit can report usage to Google Play services, which has its own network access. From its code, these reports are metadata such as call timings, not images or text.

## Reading

- **manga-ocr by default.** [manga-ocr](https://github.com/kha-white/manga-ocr) runs on the device with ONNX Runtime. It reads a whole bubble at once, vertical or horizontal, and leaves furigana out. *Read with ML Kit* in the results rereads the same crop with ML Kit, which copes better with a box spanning several bubbles.
- **A current dictionary.** JMdict and KANJIDIC2 are from 2 November 2026, where Gaku's were from February 2019: about 37,000 more entries, and more senses for many words. `tools/update_dictionary.sh` rebuilds them, as the EDRDG's licence asks apps to do regularly.
- **Words written in kana are found.** Gaku matched text only against how the dictionary writes a word, so a word usually written in kanji couldn't be looked up in kana: よけい found only よ, not 余計, and ちょっと, すごい, わかる or かわいい weren't found at all. Like Yomitan, it now looks kana up by reading too, katakana included (スゴイ finds 凄い), and ranks results as Yomitan does: the most text matched first, then the fewest conversions and deinflections, then the written form before a reading. Kana text can run across words, so a word found only by its reading has to be common, or usually written in kana, to push aside a word the text spells out: もうだめだ finds もう, not 猛打 (もうだ).
- **Pitch accent.** Readings show where the pitch is high, with a line over those morae and a short tick down where it falls, as Yomitan and most textbooks mark it: 箸 is はꜜし, 橋 is はしꜜ, 端 is はし with no fall. A word with more than one accent lists them after it as numbers, the one drawn first, with the part of speech each is for where Kanjium gives one (ふたつ [adv 0, n 3]). The accents come from [Kanjium](https://github.com/mifunetoshiro/kanjium) and are built into the dictionary, so a look-up doesn't take any longer. They cover about 93% of the readings JMdict marks as common, but fewer rare words.
- **Right reading order.** Vertical columns read right to left. ML Kit lists them left to right.
- **Furigana.** With ML Kit, furigana is left out of the text and used to correct the kanji beside it, matching inflected words by their dictionary form.
- **Fixing misreads again.** Each character offers alternatives: manga-ocr's next guesses, visually similar kanji from Lars Yencken's data, and look-alike kana. The edit window shows the character in context.

## An LLM, in the lan build

- **Two builds.** `offline` has no network permission. `lan` adds one, so it can ask an [Ollama](https://ollama.com) server to translate the text or explain it.
- **Translation from your own model.** With a server set, *Translate* shows the model's translation above the dictionary results, and *Google* opens Google Translate instead.
- **Ask about a sentence.** *Ask* opens a chat about the text. The model is also told the word you last looked up, its dictionary entry and the translation, if any. Buttons ask for the grammar, a word-by-word breakdown or the nuance, and you can type follow-up questions.
- **Any Ollama server.** It can be on your own network, reached over Tailscale, or hosted, with an optional API key. Gaku only connects when you tap *Connect*, *Translate* or *Ask*. Plain `http://` to a server outside your own network works, but the start screen warns that the text would cross the internet unencrypted.

## Capture

- **Single-app sharing works.** On Android 14 and later you can share one app instead of the whole screen. Captures are matched by frame time instead of by spotting the box's red border, which never appears when only one app is shared.
- **Fewer failed captures.** A square virtual display keeps rotation from misaligning captures, the box is located correctly on Android 15, and captures over dark content no longer time out.
- **Hiding keeps the session.** Capture pauses while Gaku is hidden, and showing it again neither asks for consent nor crashes.
- **Smaller app.** Kaku's unused Tesseract data is gone, which took the APK from 81 MB to 50 MB before manga-ocr's model was added.

## Interface

- **Controls in the app.** The start screen says whether Gaku is off, running or hidden, with Start, Show, Hide and Stop buttons.
- **The box stays put.** Hiding and showing Gaku, stopping it or restarting the phone no longer sends the capture box back to the middle of the screen.
- **Small boxes move.** The resize corner is at most a third of the box, so a small box, the kind instant mode reads, can be dragged instead of always resizing.
- **Permission prompts that recover.** They come one at a time, and declining one leaves a button to try again instead of closing the app.
- **Buttons for what were hidden gestures.** The results window has Translate, Copy, Anki, Read with ML Kit or manga-ocr, Instant and close buttons, and each character has its alternatives, Edit and Delete. The results open with the first word looked up, so these are in view without a tap. The rows scroll on narrow screens. Kaku's gestures still work too: long-press a character to copy the text, drag it for its lookalikes, Edit (up-left) or Delete (up-right), and tap just beside long text to page through it. Its flick upwards to close the results is still there, but it only registers on some devices, because the window moves with the finger.
- **Words to Anki.** With [AnkiDroid](https://github.com/ankidroid/Anki-Android) connected on the start screen, *Anki* in the results adds the word you looked up to a deck you choose. The card has the word's reading, with its pitch accent, its meaning, the text it was in with the word in bold, and, in the lan build, your model's translation. It's tagged `gaku`, and a word that already has a card isn't added again. It works on the device, through AnkiDroid's own permission, so the offline build can do it too.
- **Credits and licences**, a screen reached from the start screen, credit the dictionary, data and libraries Gaku bundles, with their licence texts, as the dictionary's licence asks.
- **Back closes the results**, instead of going to the app underneath and closing the page you were reading.
- **A Quick Settings tile** shows, hides or starts Gaku, and the notification's buttons are labelled.
- **No freezes while reading.** A double-tap during a read says so, and hiding Gaku mid-read is instant.
- **A new tutorial**, with videos of the current app, and no more beta screen on every launch.
- **No third-party artwork.** Kaku's start screen showed fan art, and its tutorial videos showed official game art. Neither was this repo's to publish, so both are gone, from the history too.

## Build

- **Its own app ID**, `io.github.energizedelephant.gaku`, so it installs alongside Kaku or Gaku instead of clashing with them. Its versions start at 2.0.0.
- Release builds are minified with R8, and only carry native libraries for 64-bit ARM. The emulator's x86_64 libraries made them about 50 MB larger.
- The manga-ocr model is downloaded by a script, pinned to a commit and checked against SHA-256 hashes. It's kept out of git.
- Unused dependencies are out of the app: kuromoji, now only used by a test, the JitPack repository and the legacy support library.
