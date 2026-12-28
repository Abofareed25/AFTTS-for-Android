# AF TTS

AF TTS is an Android text-to-speech app in Arabic and English. It is a full TTS engine for Android: other apps can pick it in their speech settings, and it reads on its own too.

Version in this repository: v100 (package `com.af.tts`, versionCode 110).

## What it does

- Speaks Arabic and English with offline voices, plus an optional online voice (Gemini) if you add your own API key.
- Ships 19 engine families and 244 voices. Every offline voice is downloaded inside the app, one voice at a time, from the publisher that made it.
- Reads numbers, dates, times, prices, codes, abbreviations and Quranic text with its own rules, with optional vowel marks (tashkeel) for the Arabic voices.
- Works with TalkBack: every voice is one element in a list, headings only mark the language groups, and the voice page holds everything about that voice.

## Engines and voices

Arabic and English: Cadence (2 Arabic, 4 English), eSpeak NG (1, 1), Fasih (56, 7), MMS (1, 1), Phonon (6, 42), Piper (5, 39), Supertonic (1, 1), Tiny Voca (47 across both).
Arabic only: Clarity Synth (1), Fasih Neural (5), Nabra (1).
English only: Coqui (3), Kitten (3), Kokoro (2), Matcha (1), Melo TTS (1), PocketTTS (1), RH Voice (9), VITS (2).

Voice samples and models are downloaded from their own publishers, not bundled here, except the engines that ship their voices inside the app.

## Sources and licences

The app is built on other people's work. The engines, the runtime and the voice models keep their own licences, and the app carries every licence and notice it ships with in `LICENSES/` in the source archive.

- sherpa-onnx (Apache-2.0) and ONNX Runtime (MIT) run the ONNX voice engines.
- eSpeak NG (GPL-3.0) is the eSpeak engine.
- RHVoice and the Fasih engine and voices (GPL-3.0) are the Fasih voices.
- Cadence (Cadence Pulse licence, Zakaria Belhadi / Notex29) is used unmodified.
- MMS Arabic is CC BY-NC 4.0 and is marked non-commercial in the app.
- Supertonic, PocketTTS, Piper, Kokoro, Coqui, VITS and the rest keep the licence of the publisher each voice comes from; the app shows each voice's licence on its own page.

Nothing in this app bundles Apple, Nuance or Microsoft speech material. The voices it lists for those engines are the ones already installed on the device, reached through Android's own text-to-speech interface.

## Building

The app is built with the Android SDK command line tools; there is no Gradle project. In `app/`:

```
BT=<android build-tools> AJ=<android.jar> bash compile-only.sh
```

That produces an unsigned APK. Sign it with your own key. The APK published in the release is signed with the publisher's key, so an in-place update needs that key; a build signed with a different key installs as a separate app.

The signing key is not in this repository and never will be.

## Download

The signed APK and its matching source archive are in the v100 release on this repository. If the assets are not attached there, the same two files are on one page: https://gofile.io/d/Tjw7FsAo

## Releases

Each release names the signed APK and the matching source archive, so the code and the binary always match.

## Not verified by ear

The app compiles and the engines synthesize on a desktop build of the same libraries, but the published APK has not been listened to on an Android device by the publisher of this page. Treat it as a build to test, not as a finished product.
