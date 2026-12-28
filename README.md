# AF TTS

**English** | [العربية](README.ar.md)

AF TTS is an Arabic and English text-to-speech engine for Android. It installs as a real Android TTS engine, so any app that can speak can use it, and it also reads on its own.

Made by **Abu Fareed**.

- Package: `com.af.tts` · version v100 (versionCode 110) · Android 7.0 and up
- Languages: Arabic and English, with an optional online voice (Gemini) if you add your own API key
- 19 engine families, 244 voices, all offline voices downloaded inside the app from their own publishers

## Who it is for

People who need Arabic speech that actually sounds like Arabic, and who use a screen reader. The voice lists are built for TalkBack: one line per voice with its name and size, a button that opens that voice's page, and the actions beside it. Only the language titles are headings. Everything the app shows is labelled, and the reading rules cover numbers, dates, times, prices, codes, abbreviations and Quranic text, with optional vowel marks (tashkeel) for the Arabic voices.

## Languages this project is built in

- **Arabic** and **English** for everything the app says and shows, with a language switch in the app.
- **Java** for the code, built with the Android SDK command line tools (no Gradle project).

## Code

The source is in this repository, under [`app/`](app): `app/src` is the Java source, `app/res` the resources, `app/AndroidManifest.xml` the manifest, and `app/compile-only.sh` the build script. The licences and notices the app ships with are in [`LICENSES/`](LICENSES).

The signed APK and the matching source archive are attached to the [v100 release](../../releases/tag/v100).

## Engines and where each one comes from

| Engine | Languages | Source |
| --- | --- | --- |
| Cadence | Arabic, English | [notex29/cadence-pulse-android-sdk](https://github.com/notex29/cadence-pulse-android-sdk) |
| Clarity Synth | Arabic | [riadassoum/ClaritySynth](https://github.com/riadassoum/ClaritySynth) |
| Coqui | English | [coqui-ai/TTS](https://github.com/coqui-ai/TTS) |
| eSpeak NG | Arabic, English | [espeak-ng/espeak-ng](https://github.com/espeak-ng/espeak-ng) |
| Fasih | Arabic, English | [PlanetBlindTech/Fasih-Android](https://github.com/PlanetBlindTech/Fasih-Android) on [RHVoice](https://github.com/RHVoice/RHVoice) |
| Fasih Neural | Arabic | [PlanetBlindTech/Fasih-Android](https://github.com/PlanetBlindTech/Fasih-Android) |
| Kitten | English | [KittenML/kitten-tts](https://github.com/KittenML/kitten-tts) |
| Kokoro | English | [hexgrad/Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) |
| Matcha | English | [shivammehta25/Matcha-TTS](https://github.com/shivammehta25/Matcha-TTS) |
| Melo TTS | English | [myshell-ai/MeloTTS](https://github.com/myshell-ai/MeloTTS) |
| MMS | Arabic, English | [facebook/mms-tts-ara](https://huggingface.co/facebook/mms-tts-ara) |
| Nabra | Arabic | [oddadmix/Nabra-82M-v0.1](https://huggingface.co/oddadmix/Nabra-82M-v0.1) |
| Phonon | Arabic, English | [gradium/phonon-40m-multilingual](https://huggingface.co/gradium/phonon-40m-multilingual) |
| Piper | Arabic, English | [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices) |
| PocketTTS | English | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |
| RH Voice | English | [RHVoice/RHVoice](https://github.com/RHVoice/RHVoice) |
| Supertonic | Arabic, English | [Supertone/supertonic-3](https://huggingface.co/Supertone/supertonic-3) |
| Tiny Voca | Arabic, English | [n4ze3m/tiny-voca](https://huggingface.co/n4ze3m/tiny-voca) |
| VITS | English | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |

The ONNX engines run on [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) (Apache-2.0) and [ONNX Runtime](https://github.com/microsoft/onnxruntime) (MIT).

## Licences

Each engine and each voice keeps the licence of the person who made it. The app carries every licence and notice it ships with in [`LICENSES/`](LICENSES), and shows each voice's licence on that voice's page.

- sherpa-onnx: Apache-2.0 · ONNX Runtime: MIT · eSpeak NG: GPL-3.0 · RHVoice and Fasih: GPL-3.0 · Cadence: Cadence Pulse licence (Zakaria Belhadi / Notex29), used unmodified
- MMS Arabic is **CC BY-NC 4.0**, so it is non-commercial and labelled that way in the app
- The rest keep their publisher's licence; a voice that is non-commercial says so in the app

Nothing here bundles Apple, Nuance or Microsoft speech material. The voices listed for those engines are the ones already installed on the device, reached through Android's own text-to-speech interface.

## Building

```
cd app
BT=<android build-tools> AJ=<android.jar> bash compile-only.sh
```

That produces an unsigned APK; sign it with your own key. The APK in the release is signed with the publisher's key, so an in-place update needs that key.

The signing key is not in this repository and never will be.

## Honest status

The app compiles and every engine's model was run on a desktop build of the same libraries, but the published APK has not been listened to on an Android device by the author of this page. Treat it as a build to test.
