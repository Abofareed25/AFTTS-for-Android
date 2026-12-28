# AFTTS, the ultimate open source TTS

**English** | [العربية](README.ar.md)

AF TTS is a text-to-speech engine for Android, in Arabic and English. It is not a demo or a single-voice app: it installs as a real Android TTS engine, so any app that can speak can use it, and it carries 19 engine families and 244 voices of its own.

Made by **Abu Fareed**.

- Package `com.af.tts` · version v100 (versionCode 110) · Android 7.0 and up
- Arabic and English, plus an optional online voice (Gemini) if you add your own API key
- Every offline voice is downloaded inside the app, one voice at a time, from the publisher that made it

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
- **Java** for the code, built with the Android SDK command line tools; there is no Gradle project.

## Code

The source is in this repository: [`app/src`](app/src) is the Java source (86 files), [`app/res`](app/res) the resources and strings in both languages, [`app/AndroidManifest.xml`](app/AndroidManifest.xml) the manifest, [`app/compile-only.sh`](app/compile-only.sh) the build script, and [`LICENSES`](LICENSES) every licence and notice the app ships.

The signed APK is attached to the [v100 release](../../releases/tag/v100). The source for that exact build is this repository at the v100 tag, which GitHub also serves as its own source archive.

## Building

```
cd app
BT=<android build-tools> AJ=<android.jar> bash compile-only.sh
```

That produces an unsigned APK; sign it with your own key. The APK in the release is signed with the publisher's key, so an in-place update needs that key. The signing key is not in this repository and never will be.

## Licences

Each engine and each voice keeps the licence of the person who made it, and the app shows each voice's licence on that voice's page.

- sherpa-onnx: Apache-2.0 · ONNX Runtime: MIT · eSpeak NG: GPL-3.0 · RHVoice and Fasih: GPL-3.0 · Cadence: Cadence Pulse licence (Zakaria Belhadi / Notex29), used unmodified
- MMS Arabic is **CC BY-NC 4.0**, so it is non-commercial and labelled that way in the app
- Every other voice keeps its publisher's licence; anything non-commercial says so in the app

Nothing here bundles Apple, Nuance or Microsoft speech material. The voices listed for those engines are the ones already installed on the device, reached through Android's own text-to-speech interface.

## Honest status

The app compiles, and every engine's model was run on a desktop build of the same libraries before it was added, but the published APK has not been listened to on an Android device by the author of this page. Treat it as a build to test, and report what you hear.
