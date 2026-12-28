# AF TTS, the ultimate open source TTS

**English** | [العربية](README.ar.md)

AF TTS is a text-to-speech engine for Android, in Arabic and English. It is not a demo or a single-voice app: it installs as a real Android TTS engine, so any app that can speak can use it, and it carries the open-source speech engines and their voices together.

**One place for the open-source engines.** This app exists to bring the open-source speech engines together in one place. Instead of installing a different app for every engine and every voice, you get them all behind one engine: one list of voices, one set of controls, one set of Arabic reading rules, and the engines already on your phone reachable from the same screen.

Made by **Abu Fareed**.

- Package `com.af.tts` · Android 7.0 and up
- Arabic and English, plus an optional online voice ([Gemini](https://ai.google.dev/gemini-api/docs/speech-generation)) if you add your own API key
- Every offline voice is downloaded inside the app, one voice at a time, from the publisher that made it

## What it is for

**A screen reader user's daily voice.** The whole app is built for TalkBack. Voice lists are one line per voice: the name and size as a button that opens that voice's own page, and the actions beside it. Only the language titles are headings. Controls are labelled, targets are large enough, and the page you are on is the page you hear.

**Controls you can feel.** Speed, pitch and volume on a 50-is-normal scale: one button each way for a single point, a swipe for five, a reset back to normal, and a tick on every change. Every list-style choice in Settings shows its current value while it is closed.

**A test you can hear.** The box on the main screen starts with one English line and one Arabic line, so a single press of Speak tests an English voice and an Arabic voice in the same request.

**Any app that speaks.** Because it is a real Android TTS engine, it serves reading apps, browsers, navigation, messaging apps and anything else that uses the system voice. You set it once in Android's text-to-speech settings and every app follows.

**Reading Arabic properly.** The app carries its own reading rules rather than handing raw text to a voice: numbers, dates, Hijri dates, times, prices and currencies, phone numbers and codes, abbreviations, and Quranic text. Arabic vowel marks (tashkeel) are optional and applied only where you ask for them.

**A voice for every ear and every device.** From tiny and fast to large and natural, Arabic and English, with several Arabic dialects and dozens of English speakers. A voice you do not like costs one download to try, and one tap to delete.

**Offline by default.** After a voice is downloaded it works with no network at all. Nothing is sent anywhere unless you choose the online voice and add your own key.

## Four ways to speak

- **The built-in engines**, with their voices, downloaded inside the app from their own publishers and used offline.
- **The engines already on your device.** AF TTS lists the other text-to-speech engines installed on the phone and speaks through them too, so the voice you already paid for or set up is still reachable from here.
- **Mixing them.** In the reading preferences you can give the emoji, the numbers and the punctuation their own voice, from any engine, built-in or from the device, while the main text keeps another. One sentence can be read by two engines.
- **Online mode.** Add your own [Gemini](https://ai.google.dev/gemini-api/docs/speech-generation) API key and the online voice speaks with it. If one Gemini speech model reaches its daily free limit, the app moves to the next one by itself and comes back to the best one when the limit returns. No key is included and none is needed for the offline voices.

## The voice pages

Tap a voice's name and you get its own page: size, language, engine, licence, any note from its publisher, whether it is installed and which version, the speaker number when the voice holds several speakers, a field to rename it, and the buttons that act on it. In the list you see only what you need to choose: the name, the size, Download, and Play sample where the voice publishes one.

## Engines and where each one comes from

| Engine | Languages | Source |
| --- | --- | --- |
| [Cadence](https://github.com/notex29/cadence-pulse-android-sdk) | Arabic, English | [notex29/cadence-pulse-android-sdk](https://github.com/notex29/cadence-pulse-android-sdk) |
| [Clarity Synth](https://github.com/riadassoum/ClaritySynth) | Arabic | [riadassoum/ClaritySynth](https://github.com/riadassoum/ClaritySynth) |
| [Coqui](https://github.com/coqui-ai/TTS) | English | [coqui-ai/TTS](https://github.com/coqui-ai/TTS) |
| [eSpeak NG](https://github.com/espeak-ng/espeak-ng) | Arabic, English | [espeak-ng/espeak-ng](https://github.com/espeak-ng/espeak-ng) |
| [Fasih](https://github.com/PlanetBlindTech/Fasih-Android) | Arabic, English | 63 | [PlanetBlindTech/Fasih-Android](https://github.com/PlanetBlindTech/Fasih-Android) on [RHVoice](https://github.com/RHVoice/RHVoice) |
| [Fasih Neural](https://github.com/PlanetBlindTech/Fasih-Android) | Arabic | [PlanetBlindTech/Fasih-Android](https://github.com/PlanetBlindTech/Fasih-Android) |
| [Kitten](https://github.com/KittenML/KittenTTS) | English | [KittenML/KittenTTS](https://github.com/KittenML/KittenTTS) |
| [Kokoro](https://huggingface.co/hexgrad/Kokoro-82M) | English | [hexgrad/Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) |
| [Matcha](https://github.com/shivammehta25/Matcha-TTS) | English | [shivammehta25/Matcha-TTS](https://github.com/shivammehta25/Matcha-TTS) |
| [Melo TTS](https://github.com/myshell-ai/MeloTTS) | English | [myshell-ai/MeloTTS](https://github.com/myshell-ai/MeloTTS) |
| [MMS](https://huggingface.co/facebook/mms-tts-ara) | Arabic, English | [facebook/mms-tts-ara](https://huggingface.co/facebook/mms-tts-ara) |
| [Nabra](https://huggingface.co/oddadmix/Nabra-82M-v0.1) | Arabic | [oddadmix/Nabra-82M-v0.1](https://huggingface.co/oddadmix/Nabra-82M-v0.1) |
| [Phonon](https://huggingface.co/gradium/phonon-40m-multilingual) | Arabic, English | [gradium/phonon-40m-multilingual](https://huggingface.co/gradium/phonon-40m-multilingual) |
| [Piper](https://huggingface.co/rhasspy/piper-voices) | Arabic, English | [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices) |
| [PocketTTS](https://github.com/k2-fsa/sherpa-onnx) | English | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |
| [RH Voice](https://github.com/RHVoice/RHVoice) | English | [RHVoice/RHVoice](https://github.com/RHVoice/RHVoice) |
| [Supertonic](https://huggingface.co/Supertone/supertonic-3) | Arabic, English | [Supertone/supertonic-3](https://huggingface.co/Supertone/supertonic-3) |
| [Tiny Voca](https://huggingface.co/n4ze3m/tiny-voca) | Arabic, English | [n4ze3m/tiny-voca](https://huggingface.co/n4ze3m/tiny-voca) |
| [VITS](https://github.com/k2-fsa/sherpa-onnx) | English | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |

The ONNX engines run on [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) (Apache-2.0) and [ONNX Runtime](https://github.com/microsoft/onnxruntime) (MIT).

## Languages this project is built in

- **Arabic** and **English** for everything the app says and shows, with a language switch inside the app.
- **Kotlin** for the app's own code: the screens, the settings, the speech service and the text handling.
- **Java** kept for the engines and the libraries they came from, because that is the language those engines were written in.
- Built with the Android SDK command line tools; there is no Gradle project.

## Code

The source is in this repository: [`app/src`](app/src) is the app's own code, Kotlin and Java together, [`app/res`](app/res) the resources and strings in both languages, [`app/AndroidManifest.xml`](app/AndroidManifest.xml) the manifest, [`app/compile-only.sh`](app/compile-only.sh) the build script, and [`LICENSES`](LICENSES) every licence and notice the app ships.

## Building

```
cd app
BT= AJ=<android.jar> bash compile-only.sh
```

That produces an unsigned APK; sign it with your own key. The APK on the release is signed with the publisher's key, so updating over an older install needs the same key. The signing key is not in this repository and never will be.

## Licences

Every engine and every voice keeps the licence of the people who made it, and the app shows each voice's licence on its own page.

- [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx): Apache-2.0 · [ONNX Runtime](https://github.com/microsoft/onnxruntime): MIT · [eSpeak NG](https://github.com/espeak-ng/espeak-ng): GPL-3.0 · [RHVoice](https://github.com/RHVoice/RHVoice) and [Fasih](https://github.com/PlanetBlindTech/Fasih-Android): GPL-3.0 · [Cadence](https://github.com/notex29/cadence-pulse-android-sdk): Cadence Pulse licence ([Zakaria Belhadi / Notex29](https://github.com/notex29)), used unmodified
- The Arabic [MMS](https://huggingface.co/facebook/mms-tts-ara) voice is **CC BY-NC 4.0**, which means non-commercial, and the app says so on its page
- Every other voice keeps its publisher's licence, and anything non-commercial says so inside the app


## Thank you

This app is mostly other people's work, given away. Thank you to every project and every person whose voices or code are inside it:

- [**PlanetBlindTech**](https://github.com/PlanetBlindTech) for [Fasih](https://github.com/PlanetBlindTech/Fasih-Android), for its voice catalogue, its neural voices, the [Barq](https://github.com/PlanetBlindTech/barq) Arabic diacritizer and the Rawi model, and for the Fasih changes to RHVoice.
- [**Riad Assoum**](https://github.com/riadassoum) for the [Fasih desktop catalogue](https://github.com/riadassoum/Fasih) and for [ClaritySynth](https://github.com/riadassoum/ClaritySynth).
- [**The RHVoice project**](https://github.com/RHVoice/RHVoice) and everyone who recorded for it, including the CMU ARCTIC recordings that its English voices come from.
- [**The eSpeak NG project**](https://github.com/espeak-ng/espeak-ng) for the small, fast engine that works everywhere.
- [**k2-fsa**](https://github.com/k2-fsa/sherpa-onnx) for sherpa-onnx and its voice releases, and [**Microsoft**](https://github.com/microsoft/onnxruntime) for ONNX Runtime.
- [**rhasspy and the Piper project**](https://huggingface.co/rhasspy/piper-voices) for the Piper voices and their recordings.
- [**hexgrad**](https://huggingface.co/hexgrad/Kokoro-82M) for Kokoro, [**KittenML**](https://github.com/KittenML/KittenTTS) for Kitten TTS, [**shivammehta25**](https://github.com/shivammehta25/Matcha-TTS) for Matcha TTS, [**myshell-ai**](https://github.com/myshell-ai/MeloTTS) for Melo TTS and [**coqui-ai**](https://github.com/coqui-ai/TTS) for Coqui TTS.
- [**Meta**](https://huggingface.co/facebook/mms-tts-ara) for the MMS voices, and [**Xenova**](https://huggingface.co/Xenova/mms-tts-ara) for the converted Arabic MMS files this app downloads.
- [**oddadmix**](https://huggingface.co/oddadmix/Nabra-82M-v0.1) for the Nabra voice, [**n4ze3m**](https://huggingface.co/n4ze3m/tiny-voca) for Tiny Voca, [**gradium**](https://huggingface.co/gradium/phonon-40m-multilingual) for Phonon and [**Supertone**](https://huggingface.co/Supertone/supertonic-3) for Supertonic.
- [**Notex29 (Zakaria Belhadi)**](https://github.com/notex29/cadence-pulse-android-sdk) for the Cadence Pulse SDK, and Jumping Fridge for the Cadence voice models.
- [**vadimbelsky**](https://huggingface.co/vadimbelsky/arabic-emirati-female-piper) for the Emirati Arabic Piper voice that ClaritySynth offers.
- [**Google**](https://ai.google.dev/gemini-api/docs/speech-generation) for the Gemini speech service, which the online voice uses with your own key.
- And every voice publisher in the [Fasih catalogue](https://github.com/PlanetBlindTech/Fasih-Android) who recorded and shared their own voice, whose name is shown on that voice's page.

Nothing here would exist without them.
