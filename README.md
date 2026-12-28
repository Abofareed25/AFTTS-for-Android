# AF TTS, the ultimate open source TTS

**English** | [العربية](README.ar.md)

AF TTS is a text-to-speech engine for Android, in Arabic and English. It is not a demo or a single-voice app: it installs as a real Android TTS engine, so any app that can speak can use it, and it carries 19 engine families and 244 voices of its own.

**One place for the open-source engines.** This app exists to bring the open-source speech engines together in one place. Instead of installing a different app for every engine and every voice, you get them all behind one engine: one list of voices, one set of controls, one set of Arabic reading rules, and the engines already on your phone reachable from the same screen.

Made by **Abu Fareed**.

- Package `com.af.tts` · version V200 (versionCode 111) · Android 7.0 and up
- Arabic and English, plus an optional online voice (Gemini) if you add your own API key
- Every offline voice is downloaded inside the app, one voice at a time, from the publisher that made it

## What is new in V200

**The app's own code is now written in Kotlin.** Kotlin is the main language of this app. Java is kept for the engines, because Java is the language those engines were written in, and rewriting them would mean touching code that already works. So the app's screens, its settings, its speech service and its text handling are Kotlin, and the engine ports and the third-party libraries stay in their original Java.

**Pages open at once.** The voice catalogue and the list of the engines on your phone used to be read on the way into every page. Both are now loaded in the background, so Settings, Manage voices, Download voices, an engine's voice list and a single voice's page all appear immediately, and the voice dropdowns fill in a moment later if the catalogue is still arriving.

**The test sentence is two lines.** English on the first line, Arabic on the second, so one press of Speak tests an English voice and an Arabic voice in the same request. The name AF TTS stays in Latin letters inside the Arabic line and is spoken in English, not transliterated.

**One button.** Speak becomes Stop while it is speaking, and back to Speak when it ends.

**The online voice keeps working when a model runs out.** When a Gemini speech model reaches its daily free limit, the app moves to the next speech model by itself and comes back to the best one when that model's limit returns.

**Speed, pitch and volume.** Three sliders on a 50-is-normal scale: speed 25 to 250, pitch 25 to 100, volume 0 to 100. One button up and one down for a single point, a swipe for five, and a Reset back to 50, with a tick on every change. The online voice is the exception: it plays its own audio exactly as it arrives.

**Quieter and clearer messages.** Status messages take themselves away after a few seconds; errors stay long enough to read and carry the service's own words, so a refusal can be reported instead of guessed.

**Every list is a dropdown.** Each choice in Settings shows its current value while closed, which is what a screen reader user needs to hear before opening it.

## What it is for

**A screen reader user's daily voice.** The whole app is built for TalkBack. Voice lists are one line per voice: the name and size as a button that opens that voice's own page, and the actions beside it. Only the language titles are headings. Controls are labelled, targets are large enough, and the page you are on is the page you hear.

**Any app that speaks.** Because it is a real Android TTS engine, it serves reading apps, browsers, navigation, messaging apps and anything else that uses the system voice. You set it once in Android's text-to-speech settings and every app follows.

**Reading Arabic properly.** The app carries its own reading rules rather than handing raw text to a voice: numbers, dates, Hijri dates, times, prices and currencies, phone numbers and codes, abbreviations, and Quranic text. Arabic vowel marks (tashkeel) are optional and applied only where you ask for them.

**A voice for every ear and every device.** Nineteen families, from tiny and fast to large and natural, Arabic and English, with several Arabic dialects and dozens of English speakers. A voice you do not like costs one download to try, and one tap to delete.

**Offline by default.** After a voice is downloaded it works with no network at all. Nothing is sent anywhere unless you choose the online voice and add your own key.

## Four ways to speak

- **19 built-in engines** with 244 voices, downloaded inside the app from their own publishers and used offline.
- **The engines already on your device.** AF TTS lists the other text-to-speech engines installed on the phone and speaks through them too, so the voice you already paid for or set up is still reachable from here.
- **Mixing them.** In the reading preferences you can give the emoji, the numbers and the punctuation their own voice, from any engine, built-in or from the device, while the main text keeps another. One sentence can be read by two engines.
- **Online mode.** Add your own Gemini API key and the online voice speaks with it. No key is included and none is needed for the offline voices.

## The voice pages

Tap a voice's name and you get its own page: size, language, engine, licence, any note from its publisher, whether it is installed and which version, the speaker number when the voice holds several speakers, a field to rename it, and the buttons that act on it. In the list you see only what you need to choose: the name, the size, Download, and Play sample where the voice publishes one.

## Engines and where each one comes from

| Engine | Languages | Voices | Source |
| --- | --- | --- | --- |
| Cadence | Arabic, English | 6 | [notex29/cadence-pulse-android-sdk](https://github.com/notex29/cadence-pulse-android-sdk) |
| Clarity Synth | Arabic | 1 | [riadassoum/ClaritySynth](https://github.com/riadassoum/ClaritySynth) |
| Coqui | English | 3 | [coqui-ai/TTS](https://github.com/coqui-ai/TTS) |
| eSpeak NG | Arabic, English | 2 | [espeak-ng/espeak-ng](https://github.com/espeak-ng/espeak-ng) |
| Fasih | Arabic, English | 63 | [PlanetBlindTech/Fasih-Android](https://github.com/PlanetBlindTech/Fasih-Android) on [RHVoice](https://github.com/RHVoice/RHVoice) |
| Fasih Neural | Arabic | 5 | [PlanetBlindTech/Fasih-Android](https://github.com/PlanetBlindTech/Fasih-Android) |
| Kitten | English | 3 | [KittenML/kitten-tts](https://github.com/KittenML/kitten-tts) |
| Kokoro | English | 2 | [hexgrad/Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) |
| Matcha | English | 1 | [shivammehta25/Matcha-TTS](https://github.com/shivammehta25/Matcha-TTS) |
| Melo TTS | English | 1 | [myshell-ai/MeloTTS](https://github.com/myshell-ai/MeloTTS) |
| MMS | Arabic, English | 2 | [facebook/mms-tts-ara](https://huggingface.co/facebook/mms-tts-ara) |
| Nabra | Arabic | 1 | [oddadmix/Nabra-82M-v0.1](https://huggingface.co/oddadmix/Nabra-82M-v0.1) |
| Phonon | Arabic, English | 48 | [gradium/phonon-40m-multilingual](https://huggingface.co/gradium/phonon-40m-multilingual) |
| Piper | Arabic, English | 44 | [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices) |
| PocketTTS | English | 1 | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |
| RH Voice | English | 9 | [RHVoice/RHVoice](https://github.com/RHVoice/RHVoice) |
| Supertonic | Arabic, English | 2 | [Supertone/supertonic-3](https://huggingface.co/Supertone/supertonic-3) |
| Tiny Voca | Arabic, English | 47 | [n4ze3m/tiny-voca](https://huggingface.co/n4ze3m/tiny-voca) |
| VITS | English | 2 | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |

The ONNX engines run on [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) (Apache-2.0) and [ONNX Runtime](https://github.com/microsoft/onnxruntime) (MIT).

## Languages this project is built in

- **Arabic** and **English** for everything the app says and shows, with a language switch inside the app.
- **Kotlin** for the app's own code: the screens, the settings, the speech service and the text handling.
- **Java** kept for the engines and the libraries they came from, because that is the language those engines were written in.
- Built with the Android SDK command line tools; there is no Gradle project.

## Code

The source is in this repository: [`app/src`](app/src) is the app's own code, Kotlin and Java together (86 files), [`app/res`](app/res) the resources and strings in both languages, [`app/AndroidManifest.xml`](app/AndroidManifest.xml) the manifest, [`app/compile-only.sh`](app/compile-only.sh) the build script, and [`LICENSES`](LICENSES) every licence and notice the app ships.

## Building

```
cd app
BT= AJ=<android.jar> bash compile-only.sh
```

That produces an unsigned APK; sign it with your own key. The APK on the release is signed with the publisher's key, so updating over an older install needs the same key. The signing key is not in this repository and never will be.

## Licences

Every engine and every voice keeps the licence of the people who made it, and the app shows each voice's licence on its own page.

- sherpa-onnx: Apache-2.0 · ONNX Runtime: MIT · eSpeak NG: GPL-3.0 · RHVoice and Fasih: GPL-3.0 · Cadence: Cadence Pulse licence (Zakaria Belhadi / Notex29), used unmodified
- The Arabic MMS voice is **CC BY-NC 4.0**, which means non-commercial, and the app says so on its page
- Every other voice keeps its publisher's licence, and anything non-commercial says so inside the app

No audio from Apple, Nuance or Microsoft is included here. The voices of those engines that are mentioned in the app are the ones already installed on the phone, and they are reached through Android's own text-to-speech interface.

## Thank you

This app is mostly other people's work, given away. Thank you to every project and every person whose voices or code are inside it:

- **PlanetBlindTech** for Fasih, for its voice catalogue, its neural voices, the Barq Arabic diacritizer and the Rawi model, and for the Fasih changes to RHVoice.
- **Riad Assoum** for the Fasih desktop catalogue and for ClaritySynth.
- **The RHVoice project and everyone who recorded for it**, including the CMU ARCTIC recordings (BDL and SLT) that its English voices come from.
- **The eSpeak NG project** for the small, fast engine that works everywhere.
- **k2-fsa** for sherpa-onnx and its voice releases, and **Microsoft** for ONNX Runtime.
- **rhasspy and the Piper project** for the Piper voices and their recordings.
- **hexgrad** for Kokoro, **KittenML** for Kitten TTS, **shivammehta25** for Matcha TTS, **myshell-ai** for Melo TTS and **coqui-ai** for Coqui TTS.
- **Meta** for the MMS voices, and **Xenova** for the converted Arabic MMS files this app downloads.
- **oddadmix** for the Nabra voice, **n4ze3m** for Tiny Voca, **gradium** for Phonon and **Supertone** for Supertonic.
- **Notex29 (Zakaria Belhadi)** for the Cadence Pulse SDK and **Jumping Fridge** for the Cadence voice models.
- **vadimbelsky** for the Emirati Arabic Piper voice that ClaritySynth offers.
- **Google** for the Gemini speech service, which the online voice uses with your own key.
- And every voice publisher in the Fasih catalogue who recorded and shared their own voice, whose name is shown on that voice's page.

Nothing here would exist without them.
