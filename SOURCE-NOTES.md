AF TTS V100 - source archive

This archive matches the signed AF TTS V100 APK (package com.af.tts, versionCode 110).
The installed app is named AF TTS; V100 is the version.

Contents
- app/src, app/res, app/assets, app/libs, app/lib, AndroidManifest.xml: the complete app source and the
  resources, assets and native libraries it ships with.
- fasih-neural: source of the Fasih neural engine (PlanetBlindTech/Fasih-Android, native/neural), GPL-3.0.
- fasih-engine/patches, fasih-engine/data: the Fasih patches and data the shipped RHVoice library was
  built from - RHVOICE_BASE_COMMIT names the upstream RHVoice commit, and ar_fixed.tsv is the fixed-word
  table used for Arabic pronunciation. RHVoice itself is public at github.com/RHVoice/RHVoice.
- LICENSES: every licence and notice shipped in the app.

Build
  cd app && BT=<android build-tools> AJ=<android.jar> bash compile-only.sh
This produces an unsigned APK; sign it with your own key. The APK in the release is signed with the
publisher's key, so an in-place update needs that key.

Nothing in this app bundles Apple, Nuance or Microsoft speech material. The voices it lists for those
engines are the ones already installed on the device, reached through Android's own text-to-speech
interface; no model, voice or audio of theirs is shipped.
