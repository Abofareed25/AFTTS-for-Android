package com.aftts.tts;

import java.util.ArrayList;
import java.util.List;

/** Offline voices that the app can download on demand. All from the sherpa-onnx GitHub release "tts-models". */
public class Catalog {
    public static final String BASE = "https://github.com/k2-fsa/sherpa-onnx/releases/download/tts-models/";
    public static final String VOCODER = "https://github.com/k2-fsa/sherpa-onnx/releases/download/vocoder-models/hifigan_v2.onnx";


    public static final int VITS = 0, KOKORO = 1, KITTEN = 2, MATCHA = 3, RHVOICE = 4, ESPEAK = 5, TINYVOCA = 11, PHONON = 12, FNEURAL = 13, CADENCE = 14, MMSAR = 15, SUPERT = 16, POCKET = 17;

    public static class Voice {
        public String id, name, lang, engine, license, note, localeTag;
        public int type, mb;
        public int speakers = 1;
        public String archive;   // file name under BASE
        public boolean vocoder;  // matcha needs extra hifigan file
        public String sample;    // pre-rendered public sample audio URL, null = none available
        public String version;   // fasih voice pack version, null for sherpa voices
        public String pack, sha256, md5; // fasih: package format and checksums
        public String rawModel, rawJson; // plain Piper onnx + json, converted on the phone (ClaritySynth list)
        public long downloadBytes;
        public boolean bilingual;
        public String requiresLanguage;
        public String engineName; // fasih: voice name inside voice.info, null for sherpa voices
        public String vocoderName() { return "hifigan_v2.onnx"; }
    }

    public static final List<Voice> ALL = new java.util.concurrent.CopyOnWriteArrayList<>();
    static List<Voice> stableSnapshot() { return java.util.Collections.unmodifiableList(new java.util.ArrayList<>(ALL)); }

    private static void add(String id, String name, String lang, String engine, int type, String archive, int mb,
                            String license, String note) {
        Voice v = new Voice();
        v.id = id; v.name = name; v.lang = lang; v.engine = engine; v.type = type; v.archive = archive;
        v.mb = mb; v.license = license; v.note = note;
        ALL.add(v);
    }

    static {
        // ---------- Cadence (Jumping Fridge), through the published Cadence Pulse SDK ----------
        // Two shared packages (Arabic 146 KB, English 2.8 MB) serve the six voices. The library and the models
        // are redistributed unmodified under the Cadence Pulse licence, with its text in assets/licenses.
        String cadenceLicence = "Cadence Pulse SDK (Zakaria Belhadi, Notex29): free to embed and redistribute unmodified with attribution. Voice models: Jumping Fridge. Licence text: LICENSES/Cadence-Pulse-LICENSE.txt";
        String[][] cadenceVoices = {
                {"cadence-ar-tariq", "Tariq (Cadence)", "ar", "Arabic male. Small, fast parametric voice."},
                {"cadence-ar-layla", "Layla (Cadence)", "ar", "Arabic female. Small, fast parametric voice."},
                {"cadence-en-daniel", "Daniel (Cadence)", "en", "English male. Small, fast parametric voice."},
                {"cadence-en-claire", "Claire (Cadence)", "en", "English female. Small, fast parametric voice."},
                {"cadence-en-daniel-legacy", "Daniel Legacy (Cadence)", "en", "English male, the older Cadence model."},
                {"cadence-en-claire-legacy", "Claire Legacy (Cadence)", "en", "English female, the older Cadence model."}
        };
        for (String[] row : cadenceVoices) {
            Voice cv = new Voice();
            cv.id = row[0]; cv.name = row[1]; cv.lang = row[2]; cv.engine = "Cadence Pulse " + Cadence.VERSION;
            // The Cadence Pulse package ships a demonstration clip for each of its voices; they travel
            // with the app so the sample plays before the voice is downloaded.
            cv.sample = "asset:cadence/samples/" + cadenceSample(row[0]);
            cv.type = CADENCE; cv.engineName = Cadence.nameOf(row[0]);
            cv.version = Cadence.VERSION;
            cv.downloadBytes = Cadence.bytesOf(row[2]);
            cv.mb = (int) Math.max(1, Math.round(cv.downloadBytes / 1_000_000d));
            cv.license = cadenceLicence;
            cv.note = row[3] + " One shared Cadence " + ("ar".equals(row[2]) ? "Arabic" : "English") + " package serves every Cadence voice in that language. Works offline after download.";
            ALL.add(cv);
        }

        // ---------- MMS Arabic (Meta), through its published ONNX export ----------
        Voice mmsAr = new Voice();
        mmsAr.id = "mms-ar"; mmsAr.name = "MMS Arabic (Meta)"; mmsAr.lang = "ar";
        mmsAr.engine = "MMS VITS (Meta)"; mmsAr.type = MMSAR; mmsAr.version = MmsTts.VERSION;
        mmsAr.downloadBytes = MmsTts.MODEL_BYTES + MmsTts.VOCAB_BYTES;
        mmsAr.mb = (int) Math.round(mmsAr.downloadBytes / 1_000_000d);
        mmsAr.license = "CC BY-NC 4.0 (Meta Massively Multilingual Speech). Non-commercial use only.";
        mmsAr.note = "Modern Standard Arabic, one voice. Downloads a 38 MB model inside the app and works offline after that. The ONNX export is the publisher's own, from facebook/mms-tts-ara.";
        ALL.add(mmsAr);

        // ---------- Supertonic 3 (Supertone), through the engine sherpa-onnx already carries ----------
        // One 129 MB download serves both languages; ten speakers are picked per voice.
        String supLicence = "MIT (Supertone Inc.), from the licence file in the model archive.";
        String supNote = "Ten speakers (pick a number on the voice row). The same download serves both Supertonic voices. Works offline after that.";
        Voice supAr = new Voice();
        supAr.id = "supertonic-ar"; supAr.name = "Supertonic Arabic"; supAr.lang = "ar";
        supAr.engine = "Supertonic 3 (Supertone)"; supAr.type = SUPERT; supAr.speakers = 10;
        supAr.archive = "sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2"; supAr.mb = 129;
        supAr.license = supLicence; supAr.note = supNote;
        ALL.add(supAr);
        Voice supEn = new Voice();
        supEn.id = "supertonic-en"; supEn.name = "Supertonic English"; supEn.lang = "en";
        supEn.engine = "Supertonic 3 (Supertone)"; supEn.type = SUPERT; supEn.speakers = 10;
        supEn.archive = "sherpa-onnx-supertonic-3-tts-int8-2026-05-11.tar.bz2"; supEn.mb = 129;
        supEn.license = supLicence; supEn.note = supNote;
        ALL.add(supEn);

        // ---------- PocketTTS (sherpa-onnx), English, voice cloning from a clip shipped inside the app ----------
        Voice pocket = new Voice();
        pocket.id = "pocket-en"; pocket.name = "PocketTTS English (voice cloning)"; pocket.lang = "en";
        pocket.engine = "PocketTTS"; pocket.type = POCKET;
        pocket.archive = "sherpa-onnx-pocket-tts-int8-2026-01-26.tar.bz2"; pocket.mb = 98;
        pocket.license = "CC BY 4.0, from the licence file in the publisher's archive.";
        pocket.note = "Zero-shot: it speaks with the voice of the reference clip that ships with the app. One 98 MB download, offline after that.";
        ALL.add(pocket);

        // ---------- built-in eSpeak NG voices (no download; GPL-3.0) ----------
        Voice ear = new Voice();
        ear.id = "espeak-ar"; ear.name = "eSpeak Arabic"; ear.lang = "ar"; ear.engine = "eSpeak NG 1.52";
        ear.type = ESPEAK; ear.engineName = "ar"; ear.mb = 25; ear.license = "GPL-3.0 (espeak-ng.org)"; ear.note = "Formant synthesis, robotic but very light. Bundled with the app: installing is instant, no internet needed.";
        ALL.add(ear);
        Voice een = new Voice();
        een.id = "espeak-en"; een.name = "eSpeak English"; een.lang = "en"; een.engine = "eSpeak NG 1.52";
        een.type = ESPEAK; een.engineName = "en"; een.mb = 25; een.license = "GPL-3.0 (espeak-ng.org)"; een.note = "Formant synthesis, robotic but very light. Bundled with the app: installing is instant, no internet needed.";
        ALL.add(een);

        // ---------- Arabic ----------
        add("cs-emirati", "Emirati female (UAE) - experimental", "ar", "Piper VITS (converted on the phone)", VITS, "", 61,
                "MIT (huggingface.co/vadimbelsky/arabic-emirati-female-piper). Listed in ClaritySynth (GPL-2.0-or-later, github.com/riadassoum/ClaritySynth)",
                "Experimental, not tested on a device: the app converts the download to the format it can play. Gulf Arabic, female.");
        find("cs-emirati").rawModel = "https://huggingface.co/vadimbelsky/arabic-emirati-female-piper/resolve/main/arabic-emirati-female-model.onnx";
        find("cs-emirati").rawJson = "https://huggingface.co/vadimbelsky/arabic-emirati-female-piper/resolve/main/arabic-emirati-female-model.onnx.json";
        add("ar-nabra", "Nabra 82M (MSA)", "ar", "Kokoro/StyleTTS2 (Nabra)", Catalog.KOKORO, "nabra-82m-arabic-int8.tar.bz2", 78,
                "Apache 2.0 (model card of the ONNX export, huggingface.co/marwanelamami/Nabra-82M-v0.1-ONNX; original oddadmix/Nabra-82M-v0.1)", "Modern Standard Arabic. Best-sounding Arabic here.");
        add("ar-kareem-medium", "Kareem (Jordan, medium)", "ar", "Piper VITS", VITS, "vits-piper-ar_JO-kareem-medium-int8.tar.bz2", 19,
                "Dataset license: see github.com/AliMokhammad/arabicttstrain (not stated clearly)", "Male voice.");
        add("ar-kareem-low", "Kareem (Jordan, low)", "ar", "Piper VITS", VITS, "vits-piper-ar_JO-kareem-low-int8.tar.bz2", 20,
                "Same as Kareem medium", "Male voice, smaller and faster, lower quality.");
        add("ar-dii", "SA Dii (high)", "ar", "Piper VITS", VITS, "vits-piper-ar_JO-SA_dii-high-int8.tar.bz2", 20,
                "See piper-voices ar_JO on Hugging Face (no clear license text)", "High quality setting.");
        add("ar-miro", "SA Miro (high)", "ar", "Piper VITS", VITS, "vits-piper-ar_JO-SA_miro-high-int8.tar.bz2", 21,
                "See piper-voices ar_JO on Hugging Face (no clear license text)", "High quality setting.");
        add("ar-miro2", "SA Miro V2 (high)", "ar", "Piper VITS", VITS, "vits-piper-ar_JO-SA_miro_V2-high-int8.tar.bz2", 20,
                "See piper-voices ar_JO on Hugging Face (no clear license text)", "High quality setting.");
        // ---------- English ----------
        add("en-kokoro", "Kokoro v0.19 (11 speakers)", "en", "Kokoro", KOKORO, "kokoro-int8-en-v0_19.tar.bz2", 98,
                "Apache 2.0", "Very natural English. Speaker number 0 to 10.");
        add("en-kokoro-multi", "Kokoro v1.1 (103 speakers)", "en", "Kokoro", KOKORO, "kokoro-int8-multi-lang-v1_1.tar.bz2", 141,
                "Apache 2.0", "Newer Kokoro model, 24 kHz: 103 speakers, speaker number 0 to 102. English here; the same download also carries other languages.");
        add("en-kitten", "KittenTTS nano 0.8", "en", "KittenTTS", KITTEN, "kitten-nano-en-v0_8-int8.tar.bz2", 29,
                "Apache 2.0", "Tiny and fast. Speaker number 0 to 7.");
        add("en-amy", "Amy (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-amy-medium-int8.tar.bz2", 20,
                "Mimic3/Mycroft dataset, see upstream", "Female.");
        add("en-amy-low", "Amy (US, low)", "en", "Piper VITS", VITS, "vits-piper-en_US-amy-low-int8.tar.bz2", 20,
                "Mimic3/Mycroft dataset, see upstream", "Female, faster, lower quality.");
        add("en-lessac", "Lessac (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-lessac-medium-int8.tar.bz2", 19,
                "Blizzard 2013 license (research / non-commercial)", "Female.");
        add("en-ryan", "Ryan (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-ryan-medium-int8.tar.bz2", 20,
                "CC BY-NC-SA 4.0 (non-commercial)", "Male.");
        add("en-joe", "Joe (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-joe-medium-int8.tar.bz2", 20,
                "CC0 (public domain)", "Male.");
        add("en-hfc-f", "HFC Female (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-hfc_female-medium-int8.tar.bz2", 20,
                "CC BY-NC-SA 4.0 (non-commercial)", "Female.");
        add("en-hfc-m", "HFC Male (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-hfc_male-medium-int8.tar.bz2", 20,
                "CC BY-NC-SA 4.0 (non-commercial)", "Male.");
        add("en-ljspeech", "LJSpeech (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-ljspeech-medium-int8.tar.bz2", 20,
                "LJ Speech dataset: public domain", "Female.");
        add("en-libritts", "LibriTTS-R (US, many speakers)", "en", "Piper VITS", VITS, "vits-piper-en_US-libritts_r-medium-int8.tar.bz2", 22,
                "CC BY 4.0", "Many speakers: try speaker numbers 0 to 900.");
        add("en-alba", "Alba (UK, medium)", "en", "Piper VITS", VITS, "vits-piper-en_GB-alba-medium-int8.tar.bz2", 20,
                "CC BY 4.0", "Scottish-accented British female.");
        add("en-jenny", "Jenny (UK/Irish, medium)", "en", "Piper VITS", VITS, "vits-piper-en_GB-jenny_dioco-medium-int8.tar.bz2", 19,
                "Jenny dataset license, see github.com/dioco-group/jenny-tts-dataset", "Female.");
        add("en-vctk", "VCTK (UK, many speakers)", "en", "Piper VITS", VITS, "vits-piper-en_GB-vctk-medium-int8.tar.bz2", 22,
                "CC BY 4.0 (VCTK corpus)", "About 100 speakers: speaker numbers 0 to 108.");
        add("en-kristin", "Kristin (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-kristin-medium-int8.tar.bz2", 19,
                "Public domain (LibriVox recordings)", "Female.");
        add("en-norman", "Norman (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-norman-medium-int8.tar.bz2", 20,
                "Public domain (LibriVox recordings)", "Male.");
        add("en-john", "John (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-john-medium-int8.tar.bz2", 19,
                "Public domain (LibriVox recordings)", "Male.");
        add("en-bryce", "Bryce (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-bryce-medium-int8.tar.bz2", 19,
                "Public domain", "Male.");
        add("en-kathleen", "Kathleen (US, low)", "en", "Piper VITS", VITS, "vits-piper-en_US-kathleen-low-int8.tar.bz2", 20,
                "CC0 (public domain)", "Female, faster, lower quality.");
        add("en-sam", "Sam (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-sam-medium-int8.tar.bz2", 19,
                "Apache 2.0", "Male.");
        add("en-cori", "Cori (UK, medium)", "en", "Piper VITS", VITS, "vits-piper-en_GB-cori-medium-int8.tar.bz2", 19,
                "Public domain (LibriVox recordings)", "British female.");
        add("en-cori-high", "Cori (UK, high)", "en", "Piper VITS", VITS, "vits-piper-en_GB-cori-high-int8.tar.bz2", 33,
                "Public domain (LibriVox recordings)", "British female, higher quality, bigger.");
        add("en-aru", "Aru (UK, medium)", "en", "Piper VITS", VITS, "vits-piper-en_GB-aru-medium-int8.tar.bz2", 22,
                "CC BY 4.0", "Many speakers: speaker numbers 0 to 11.");
        find("en-aru").speakers = 12;
        add("en-nem", "Northern English Male (UK, medium)", "en", "Piper VITS", VITS, "vits-piper-en_GB-northern_english_male-medium-int8.tar.bz2", 20,
                "CC BY-SA 4.0", "Northern English male.");
        // Added later from the same public Piper voices list; both are new speakers, not variants of a voice we already had.
        add("en-reza", "Reza Ibrahim (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-reza_ibrahim-medium-int8.tar.bz2", 21,
                "CC0 (public domain), piper-voices en_US/reza_ibrahim", "Male. Verified to synthesize before it was listed.");
        add("en-southern-female", "Southern English Female (UK, low)", "en", "Piper VITS", VITS, "vits-piper-en_GB-southern_english_female-low-int8.tar.bz2", 21,
                "CC BY-SA 4.0, piper-voices en_GB/southern_english_female", "Female, southern British accent. Small and fast, lower quality. Verified to synthesize before it was listed.");
        add("en-ljspeech-high", "LJSpeech (US, high)", "en", "Piper VITS", VITS, "vits-piper-en_US-ljspeech-high-int8.tar.bz2", 32,
                "LJ Speech dataset: public domain", "Female, higher quality, bigger.");
        add("en-libritts-high", "LibriTTS (US, high, many speakers)", "en", "Piper VITS", VITS, "vits-piper-en_US-libritts-high-int8.tar.bz2", 34,
                "CC BY 4.0", "Many speakers: speaker numbers 0 to 900.");
        find("en-libritts-high").speakers = 904;
        add("en-arctic", "CMU Arctic (US, 18 speakers)", "en", "Piper VITS", VITS, "vits-piper-en_US-arctic-medium-int8.tar.bz2", 22,
                "CMU Arctic licence (free to use, keep the notice; festvox.org/cmu_arctic)", "18 speakers: speaker numbers 0 to 17.");
        find("en-arctic").speakers = 18;
        add("en-kitten-micro", "KittenTTS micro 0.8", "en", "KittenTTS", KITTEN, "kitten-micro-en-v0_8.tar.bz2", 42,
                "Apache 2.0", "Small and fast. Speaker number 0 to 7.");
        find("en-kitten-micro").speakers = 8;
        add("en-kitten-mini", "KittenTTS mini 0.8", "en", "KittenTTS", KITTEN, "kitten-mini-en-v0_8.tar.bz2", 64,
                "Apache 2.0", "Better quality than nano and micro. Speaker number 0 to 7.");
        find("en-kitten-mini").speakers = 8;
        add("en-lessac-high", "Lessac (US, high)", "en", "Piper VITS", VITS, "vits-piper-en_US-lessac-high-int8.tar.bz2", 33,
                "Blizzard 2013 license (research / non-commercial)", "Female, higher quality, bigger.");
        add("en-ryan-high", "Ryan (US, high)", "en", "Piper VITS", VITS, "vits-piper-en_US-ryan-high-int8.tar.bz2", 32,
                "CC BY-NC-SA 4.0 (non-commercial)", "Male, higher quality, bigger.");
        add("en-l2arctic", "L2-ARCTIC (US, 24 speakers)", "en", "Piper VITS", VITS, "vits-piper-en_US-l2arctic-medium-int8.tar.bz2", 22,
                "CC BY-NC 4.0 (non-commercial)", "24 speakers with accents: speaker numbers 0 to 23.");
        find("en-l2arctic").speakers = 24;
        add("en-semaine", "Semaine (UK, 4 speakers)", "en", "Piper VITS", VITS, "vits-piper-en_GB-semaine-medium-int8.tar.bz2", 22,
                "CC BY-NC-SA 4.0 (non-commercial)", "4 speakers: speaker numbers 0 to 3.");
        find("en-semaine").speakers = 4;
        add("en-alan", "Alan (UK, medium)", "en", "Piper VITS", VITS, "vits-piper-en_GB-alan-medium-int8.tar.bz2", 20,
                "Mimic3/Mimic2 dataset, see upstream (github.com/MycroftAI/mimic3-voices)", "British male.");
        add("en-alan-low", "Alan (UK, low)", "en", "Piper VITS", VITS, "vits-piper-en_GB-alan-low-int8.tar.bz2", 20,
                "Mimic3/Mimic2 dataset, see upstream (github.com/MycroftAI/mimic3-voices)", "British male, faster, lower quality.");
        add("en-danny", "Danny (US, low)", "en", "Piper VITS", VITS, "vits-piper-en_US-danny-low-int8.tar.bz2", 20,
                "Mimic3/Mimic2 dataset, see upstream (github.com/MycroftAI/mimic3-voices)", "Male, faster, lower quality.");
        add("en-kusal", "Kusal (US, medium)", "en", "Piper VITS", VITS, "vits-piper-en_US-kusal-medium-int8.tar.bz2", 20,
                "Mimic2 dataset, see upstream (github.com/MycroftAI/mimic2)", "Male.");
        add("vits-ljs", "LJSpeech (VITS)", "en", "VITS (k2-fsa export)", VITS, "vits-ljs.tar.bz2", 103,
                "Apache 2.0 (huggingface.co/csukuangfj/vits-ljs); LJ Speech dataset: public domain", "Female. Not tested on a device.");
        add("vits-vctk", "VCTK (VITS, many speakers)", "en", "VITS (k2-fsa export)", VITS, "vits-vctk.tar.bz2", 144,
                "Apache 2.0 (huggingface.co/csukuangfj/vits-vctk); VCTK corpus: CC BY 4.0", "About 109 speakers: speaker numbers 0 to 108. Not tested on a device.");
        find("vits-vctk").speakers = 109;
        add("melo-en", "Melo TTS English", "en", "MeloTTS (MyShell)", VITS, "vits-melo-tts-en.tar.bz2", 155,
                "MIT (huggingface.co/myshell-ai/MeloTTS-English)", "5 accents: speaker numbers 0 to 4 (US, British, Indian, Australian, default). Not tested on a device.");
        find("melo-en").speakers = 5;

        // ---------- voices whose licence is not declared or is non-commercial: added on the user's request, personal use only ----------
        add("coqui-ljs", "Coqui LJSpeech (VITS)", "en", "Coqui VITS (k2-fsa export)", VITS, "vits-coqui-en-ljspeech.tar.bz2", 110,
                "Licence not declared on the model page (huggingface.co/csukuangfj/vits-coqui-en-ljspeech; Coqui TTS code MPL-2.0, LJ Speech data public domain). Personal use only.", "Female. Not tested on a device.");
        add("coqui-ljs-neon", "Coqui LJSpeech neon (VITS)", "en", "Coqui VITS (k2-fsa export)", VITS, "vits-coqui-en-ljspeech-neon.tar.bz2", 110,
                "Licence not declared on the model page (huggingface.co/csukuangfj/vits-coqui-en-ljspeech-neon). Personal use only.", "Female, a different training run of LJSpeech. Not tested on a device.");
        add("coqui-vctk", "Coqui VCTK (VITS, many speakers)", "en", "Coqui VITS (k2-fsa export)", VITS, "vits-coqui-en-vctk.tar.bz2", 116,
                "Licence not declared on the model page (huggingface.co/csukuangfj/vits-coqui-en-vctk); VCTK corpus is CC BY 4.0. Personal use only.", "About 109 speakers: speaker numbers 0 to 108. Not tested on a device.");
        find("coqui-vctk").speakers = 109;
        add("en-glados", "GLaDOS (Piper)", "en", "Piper VITS", VITS, "vits-piper-en_US-glados.tar.bz2", 64,
                "Licence not declared: fan-made imitation of a video game character's voice. Personal use only.", "Female, robotic character voice. Not tested on a device.");
        add("en-sweetbbak-amy", "Sweetbbak Amy (UK)", "en", "Piper VITS", VITS, "vits-piper-en_GB-sweetbbak-amy.tar.bz2", 110,
                "Licence not declared (community Piper voice, huggingface.co/sweetbbak/amy). Personal use only.", "Female. Large file (not compressed). Not tested on a device.");
        add("en-southern", "Southern English female (UK)", "en", "Piper VITS", VITS, "vits-piper-en_GB-southern_english_female_medium.tar.bz2", 76,
                "Licence not stated on the Piper voice page. Personal use only.", "Female. Not tested on a device.");
        add("en-reza-ibrahim", "Reza Ibrahim (Persian and English)", "en", "Piper VITS", VITS, "vits-piper-fa_en-rezahedayatfar-ibrahimwalk-medium.tar.bz2", 64,
                "Licence not declared (community Piper voice). Personal use only.", "A bilingual Persian/English voice. Not tested on a device.");
        add("en-matcha", "LJSpeech (Matcha-TTS + HiFi-GAN)", "en", "Matcha-TTS", MATCHA, "matcha-icefall-en_US-ljspeech.tar.bz2", 76,
                "LJ Speech: public domain; Matcha-TTS MIT; HiFi-GAN MIT", "Different engine from Piper.");
        Voice m = ALL.get(ALL.size() - 1);
        m.vocoder = true;
        add("en-mms", "MMS English (Meta)", "en", "MMS-TTS (VITS)", VITS, "vits-mms-eng.tar.bz2", 102,
                "CC BY-NC 4.0 (non-commercial)", "Meta Massively Multilingual Speech. Robotic but clear.");

        // Pre-rendered sample audio, verified reachable over HTTPS. Piper samples come from the
        // official rhasspy/piper-voices repo on Hugging Face (per-voice samples/speaker_0.mp3,
        // same dataset license as the voice itself). Kokoro, Matcha and MMS samples are the
        // sherpa-onnx project's published doc samples for these exact models.
        String P = "https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/";
        find("ar-kareem-medium").sample = P + "ar/ar_JO/kareem/medium/samples/speaker_0.mp3";
        find("ar-kareem-low").sample = P + "ar/ar_JO/kareem/low/samples/speaker_0.mp3";
        find("en-amy").sample = P + "en/en_US/amy/medium/samples/speaker_0.mp3";
        find("en-amy-low").sample = P + "en/en_US/amy/low/samples/speaker_0.mp3";
        find("en-lessac").sample = P + "en/en_US/lessac/medium/samples/speaker_0.mp3";
        find("en-ryan").sample = P + "en/en_US/ryan/medium/samples/speaker_0.mp3";
        find("en-joe").sample = P + "en/en_US/joe/medium/samples/speaker_0.mp3";
        find("en-hfc-f").sample = P + "en/en_US/hfc_female/medium/samples/speaker_0.mp3";
        find("en-hfc-m").sample = P + "en/en_US/hfc_male/medium/samples/speaker_0.mp3";
        find("en-ljspeech").sample = P + "en/en_US/ljspeech/medium/samples/speaker_0.mp3";
        find("en-libritts").sample = P + "en/en_US/libritts_r/medium/samples/speaker_0.mp3";
        find("en-alba").sample = P + "en/en_GB/alba/medium/samples/speaker_0.mp3";
        find("en-jenny").sample = P + "en/en_GB/jenny_dioco/medium/samples/speaker_0.mp3";
        find("en-vctk").sample = P + "en/en_GB/vctk/medium/samples/speaker_0.mp3";
        find("en-kristin").sample = P + "en/en_US/kristin/medium/samples/speaker_0.mp3";
        find("en-norman").sample = P + "en/en_US/norman/medium/samples/speaker_0.mp3";
        find("en-john").sample = P + "en/en_US/john/medium/samples/speaker_0.mp3";
        find("en-bryce").sample = P + "en/en_US/bryce/medium/samples/speaker_0.mp3";
        find("en-kathleen").sample = P + "en/en_US/kathleen/low/samples/speaker_0.mp3";
        find("en-sam").sample = P + "en/en_US/sam/medium/samples/speaker_0.mp3";
        find("en-cori").sample = P + "en/en_GB/cori/medium/samples/speaker_0.mp3";
        find("en-cori-high").sample = P + "en/en_GB/cori/high/samples/speaker_0.mp3";
        find("en-aru").sample = P + "en/en_GB/aru/medium/samples/speaker_0.mp3";
        find("en-nem").sample = P + "en/en_GB/northern_english_male/medium/samples/speaker_0.mp3";
        find("en-reza").sample = P + "en/en_US/reza_ibrahim/medium/samples/speaker_0.mp3";
        find("en-southern-female").sample = P + "en/en_GB/southern_english_female/low/samples/speaker_0.mp3";
        find("en-ljspeech-high").sample = P + "en/en_US/ljspeech/high/samples/speaker_0.mp3";
        find("en-libritts-high").sample = P + "en/en_US/libritts/high/samples/speaker_0.mp3";
        find("en-arctic").sample = P + "en/en_US/arctic/medium/samples/speaker_0.mp3";
        find("en-lessac-high").sample = P + "en/en_US/lessac/high/samples/speaker_0.mp3";
        find("en-ryan-high").sample = P + "en/en_US/ryan/high/samples/speaker_0.mp3";
        find("en-l2arctic").sample = P + "en/en_US/l2arctic/medium/samples/speaker_0.mp3";
        find("en-semaine").sample = P + "en/en_GB/semaine/medium/samples/speaker_0.mp3";
        find("en-alan").sample = P + "en/en_GB/alan/medium/samples/speaker_0.mp3";
        find("en-alan-low").sample = P + "en/en_GB/alan/low/samples/speaker_0.mp3";
        find("en-danny").sample = P + "en/en_US/danny/low/samples/speaker_0.mp3";
        find("en-kusal").sample = P + "en/en_US/kusal/medium/samples/speaker_0.mp3";
        find("en-kokoro").sample = "https://k2-fsa.github.io/sherpa/_static/kokoro-en-v0_19/sid/0-af.wav";
        find("en-kokoro-multi").speakers = 103;
        find("en-matcha").sample = "https://k2-fsa.github.io/sherpa/_static/matcha-icefall-en_US-ljspeech/matcha-ljspeech-0.wav";
        find("en-mms").sample = "https://k2-fsa.github.io/sherpa/_static/mms/mms-eng.wav";
        // Samples the sherpa-onnx project itself publishes for these exact models, in its per-model
        // pages (k2-fsa.github.io/sherpa). Each link was fetched here and is real, playable audio.
        String K = "https://k2-fsa.github.io/sherpa/";
        find("ar-dii").sample = K + "onnx/tts/all/piper/mp3/ar_JO/vits-piper-ar_JO-SA_dii-high/0.mp3";
        find("ar-miro").sample = K + "onnx/tts/all/piper/mp3/ar_JO/vits-piper-ar_JO-SA_miro-high/0.mp3";
        find("ar-miro2").sample = K + "onnx/tts/all/piper/mp3/ar_JO/vits-piper-ar_JO-SA_miro_V2-high/0.mp3";
        find("ar-nabra").sample = K + "onnx/tts/all/kokoro/nabra/mp3/0.mp3";
        find("en-glados").sample = K + "onnx/tts/all/piper/mp3/en_US/vits-piper-en_US-glados-high/0.mp3";
        find("en-southern").sample = K + "onnx/tts/all/piper/mp3/en_GB/vits-piper-en_GB-southern_english_female-medium/0.mp3";
        find("en-kitten").sample = K + "onnx/tts/all/kitten/nano-v0_8-int8/mp3/0-expr-voice-2-m.mp3";
        find("en-kitten-micro").sample = K + "onnx/tts/all/kitten/micro-v0_8/mp3/0-expr-voice-2-m.mp3";
        find("en-kitten-mini").sample = K + "onnx/tts/all/kitten/mini-v0_8/mp3/0-expr-voice-2-m.mp3";
        find("vits-ljs").sample = K + "_static/vits-ljs/armstrong.wav";
        find("vits-vctk").sample = K + "_static/vits-vctk/kennedy-0.wav";
        find("supertonic-ar").sample = K + "onnx/tts/all/supertonic/v3/mp3/ar/sid-0-ar-0.mp3";
        find("supertonic-en").sample = K + "onnx/tts/all/supertonic/v3/mp3/en/sid-0-en-0.mp3";
        // Piper publishes a sample for the Persian-and-English voice on its own model page.
        find("en-reza-ibrahim").sample = P + "fa/fa_IR/reza_ibrahim/medium/samples/speaker_0.mp3";
        // The OpenTTS sample gallery publishes recordings made with the exact Coqui models we ship
        // (coqui-tts en_ljspeech and en_vctk). The "neon" build is the same LJSpeech model in Coqui's
        // later release, so it uses the same clip.
        String O = "https://synesthesiam.github.io/opentts/samples/coqui-tts/en/";
        find("coqui-ljs").sample = O + "en_ljspeech/sample_1.wav";
        find("coqui-ljs-neon").sample = O + "en_ljspeech/sample_1.wav";
        find("coqui-vctk").sample = O + "en_vctk/sample_1.wav";
        // MeloTTS: the publisher's own English demo clip, kept inside the app because MyShell's download
        // host no longer serves it.
        find("melo-en").sample = "asset:melo/sample.wav";
        // Kokoro's Maple voice (speaker 0 of the 103-speaker model): English clips recorded with that exact
        // voice, from the Ditto voice gallery.
        find("en-kokoro-multi").sample = "https://ditto.audio/v1/models/kokoro-af-maple/samples/intro.wav";
        // The Emirati voice: clips generated from this exact model file (arabic-emirati-female-model.onnx)
        // in the Piper sample set the Piper Hub publishes.
        find("cs-emirati").sample = "https://huggingface.co/datasets/fox3000foxy/piper-samples/resolve/main/"
                + "vadimbelsky--arabic-emirati-female-piper__arabic-emirati-female-model__sp0__0.wav";
        // No published sample exists for the rest, so each clip below was generated with that voice
        // itself and kept inside the app: MMS Arabic, PocketTTS and the two built-in eSpeak voices.
        find("mms-ar").sample = "asset:samples/mms-arabic.wav";
        find("pocket-en").sample = "asset:samples/pockettts-english.wav";
        find("espeak-ar").sample = "asset:samples/espeak-arabic.wav";
        find("espeak-en").sample = "asset:samples/espeak-english.wav";
        // en-sweetbbak-amy is left without one: the model is a clone of the commercial IVONA Amy voice
        // and its project declares no licence, so its audio is not redistributed here.
    }

    /** File name of the Cadence demonstration clip that belongs to this voice id. */
    private static String cadenceSample(String id) {
        if (id.endsWith("tariq")) return "Tariq.mp3";
        if (id.endsWith("layla")) return "Layla.mp3";
        if (id.endsWith("daniel-legacy")) return "Daniel-Legacy.mp3";
        if (id.endsWith("claire-legacy")) return "Claire-Legacy.mp3";
        if (id.endsWith("daniel")) return "Daniel.mp3";
        return "Claire.mp3";
    }

    public static String providerOf(Voice v) {
        if (v.type == TINYVOCA) return "Tiny Voca";
        if (v.type == PHONON) return "Phonon";
        if (v.type == FNEURAL) return "Fasih Neural";
        if (v.type == CADENCE) return "Cadence";
        if (v.type == MMSAR) return "MMS";
        if (v.type == SUPERT) return "Supertonic";
        if (v.type == POCKET) return "PocketTTS";
        if (v.type == RHVOICE) {
            if (v.id != null && v.id.contains("cadence")) return "Cadence";
            // the upstream RHVoice voices the Fasih catalogue also lists (BDL, SLT, Alan, Jenny and the rest)
            return "rhvoice".equals(v.pack) ? "RH Voice" : "Fasih";
        }
        if (v.type == ESPEAK) return "eSpeak";
        if (v.id.startsWith("cs-")) return "Clarity Synth";
        if (v.id.startsWith("vits-")) return "VITS";
        if (v.id.startsWith("coqui-")) return "Coqui";
        if (v.id.startsWith("melo-")) return "Melo TTS";
        if (v.id.equals("ar-nabra")) return "Nabra";
        if (v.type == KOKORO) return "Kokoro";
        if (v.type == KITTEN) return "Kitten";
        if (v.type == MATCHA) return "Matcha";
        if (v.id.equals("en-mms")) return "MMS";
        return "Piper";
    }

    public static boolean multiSpeaker(Voice v) {
        return v.speakers > 1 || v.id.equals("en-kokoro") || v.id.equals("en-kitten") || v.id.equals("en-libritts") || v.id.equals("en-vctk");
    }

    /** Display name of a language code in the current UI language. */
    public static String langName(android.content.Context ctx, String code) {
        if (code.equals("ar")) return ctx.getString(R.string.rp_tag_ar);
        if (code.equals("en")) return ctx.getString(R.string.rp_tag_en);
        String ui = Base.resolveLang(ctx);
        java.util.Locale loc = new java.util.Locale(code);
        String n = loc.getDisplayLanguage(new java.util.Locale(ui));
        return (n == null || n.isEmpty() || n.equalsIgnoreCase(code)) ? code : n;
    }

    /** Language codes of the given voices: the UI language first, then the other of Arabic and English, then the rest by name. */
    public static java.util.List<String> langOrder(final android.content.Context ctx, java.util.Collection<Voice> vs) {
        java.util.Set<String> set = new java.util.LinkedHashSet<>();
        for (Voice v : vs) set.add(v.lang);
        final String ui = Base.resolveLang(ctx);
        java.util.List<String> out = new java.util.ArrayList<>(set);
        java.util.Collections.sort(out, (a, b) -> {
            int ra = a.equals("ar") ? 0 : a.equals("en") ? 1 : 2;
            int rb = b.equals("ar") ? 0 : b.equals("en") ? 1 : 2;
            if (ra != rb) return ra - rb;
            return langName(ctx, a).compareToIgnoreCase(langName(ctx, b));
        });
        return out;
    }

    public static Voice find(String id) {
        for (Voice v : ALL) if (v.id.equals(id)) return v;
        return null;
    }


    // ---------- live additions from the sherpa-onnx "tts-models" release (Piper Arabic/English, KittenTTS) ----------
    private static final String RELEASE_API = "https://api.github.com/repos/k2-fsa/sherpa-onnx/releases/tags/tts-models";
    private static boolean autoLoaded = false;

    private static String httpText(String url, int max) throws java.io.IOException {
        java.net.HttpURLConnection c = (java.net.HttpURLConnection) new java.net.URL(url).openConnection();
        c.setConnectTimeout(15000); c.setReadTimeout(25000); c.setInstanceFollowRedirects(true);
        c.setRequestProperty("User-Agent", "AF-TTS");
        if (c.getResponseCode() != 200) throw new java.io.IOException("HTTP " + c.getResponseCode());
        java.io.InputStream in = c.getInputStream();
        java.io.ByteArrayOutputStream bos = new java.io.ByteArrayOutputStream();
        byte[] buf = new byte[16384]; int n;
        while ((n = in.read(buf)) != -1) { bos.write(buf, 0, n); if (bos.size() > max) break; }
        in.close(); c.disconnect();
        return bos.toString("UTF-8");
    }

    /** Licences the app accepts for voices that appear on their own (no non-commercial or unknown terms). */
    static boolean licenceOk(String lic) {
        String l = lic.toLowerCase(java.util.Locale.US);
        if (l.contains("-nc") || l.contains(" nc") || l.contains("nd") && l.contains("by-nd") || l.contains("see") || l.contains("non-commercial")) return false;
        return l.contains("public domain") || l.contains("cc0") || l.contains("by/4.0") || l.contains("by-sa") || l.contains("cc by") || l.contains("cc-by") || l.contains("apache") || l.matches(".*\\bmit\\b.*");
    }

    private static void addAuto(org.json.JSONObject o) {
        String id = o.optString("id");
        if (find(id) != null) return;
        Voice v = new Voice();
        v.id = id; v.name = o.optString("name"); v.lang = o.optString("lang"); v.engine = o.optString("engine");
        v.type = o.optInt("type"); v.archive = o.optString("archive"); v.mb = o.optInt("mb"); v.license = o.optString("license");
        v.note = o.optString("note"); v.speakers = o.optInt("speakers", 1);
        String smp = o.optString("sample", ""); v.sample = smp.isEmpty() ? null : smp;
        v.vocoder = o.optBoolean("vocoder", false);
        ALL.add(v);
    }

    public static synchronized void ensureAuto(android.content.Context ctx) {
        if (autoLoaded) return;
        autoLoaded = true;
        try {
            java.io.File f = new java.io.File(ctx.getFilesDir(), "auto-voices.json");
            if (!f.isFile()) return;
            org.json.JSONArray a = new org.json.JSONArray(readText(f));
            for (int i = 0; i < a.length(); i++) addAuto(a.getJSONObject(i));
        } catch (Throwable ignore) {}
    }

    /** Looks at the live release list for Piper (Arabic, English), KittenTTS, Kokoro, Matcha, MMS and VITS voices that are not in the app yet, including newer versions of them. True when new voices were added. */
    public static synchronized boolean refreshAuto(android.content.Context ctx) {
        try {
            ensureAuto(ctx);
            org.json.JSONArray assets = new org.json.JSONObject(httpText(RELEASE_API, 8 * 1024 * 1024)).getJSONArray("assets");
            java.io.File f = new java.io.File(ctx.getFilesDir(), "auto-voices.json");
            org.json.JSONArray keep = f.isFile() ? new org.json.JSONArray(readText(f)) : new org.json.JSONArray();
            java.util.Set<String> have = new java.util.HashSet<>();
            for (Voice v : ALL) have.add(v.archive);
            java.util.regex.Pattern pp = java.util.regex.Pattern.compile("^vits-piper-((?:en|ar)_[A-Z]{2})-([a-z0-9_]+)-(x_low|low|medium|high)-int8\\.tar\\.bz2$");
            java.util.regex.Pattern pk = java.util.regex.Pattern.compile("^(kitten-(?:nano|micro|mini)-en-v[0-9_]+)(-int8)?\\.tar\\.bz2$");
            java.util.regex.Pattern pf = java.util.regex.Pattern.compile("^(kokoro|matcha|vits-mms|vits-ljs|vits-vctk)-[a-z0-9_.-]+\\.tar\\.bz2$");
            boolean changed = false; int budget = 12;
            for (int i = 0; i < assets.length() && budget > 0; i++) {
                org.json.JSONObject as = assets.getJSONObject(i);
                String nm = as.optString("name");
                if (have.contains(nm)) continue;
                int mb = (int) (as.optLong("size") / 1048576);
                org.json.JSONObject o = null;
                java.util.regex.Matcher m = pp.matcher(nm);
                if (m.matches()) {
                    budget--;
                    String loc = m.group(1), name = m.group(2), q = m.group(3);
                    String lang = loc.substring(0, 2);
                    String path = lang + "/" + loc + "/" + name + "/" + q;
                    String base = "https://huggingface.co/rhasspy/piper-voices/resolve/v1.0.0/" + path;
                    String card;
                    try { card = httpText(base + "/MODEL_CARD", 20000); } catch (Throwable t) { continue; }
                    String lic = "";
                    for (String line : card.split("\n")) if (line.toLowerCase(java.util.Locale.US).contains("license")) { lic = line.replaceAll("^[\\s*#-]*[Ll]icen[sc]e:?\\s*", "").trim(); break; }
                    boolean okLic = !lic.isEmpty() && licenceOk(lic);
                    if (!okLic) lic = lic.isEmpty() ? "Licence not declared on the Piper model card (personal use only)" : lic + " (not clearly permissive or non-commercial: personal use only)";
                    int spk = 1; try { spk = new org.json.JSONObject(httpText(base + "/" + loc + "-" + name + "-" + q + ".onnx.json", 400000)).optInt("num_speakers", 1); } catch (Throwable ignore) {}
                    o = new org.json.JSONObject();
                    o.put("id", "auto-" + loc + "-" + name + "-" + q); o.put("name", name.replace('_', ' ') + " (" + loc.substring(3) + ", " + q + ")");
                    o.put("lang", lang); o.put("engine", "Piper VITS"); o.put("type", VITS); o.put("archive", nm); o.put("mb", mb);
                    o.put("license", lic + " (new voice, found automatically)"); o.put("note", spk > 1 ? "Many speakers: speaker numbers 0 to " + (spk - 1) + "." : "New voice added automatically.");
                    o.put("speakers", spk); o.put("sample", base + "/samples/speaker_0.mp3");
                } else {
                    java.util.regex.Matcher k = pk.matcher(nm);
                    if (k.matches() && (k.group(2) != null || !have.contains(k.group(1) + "-int8.tar.bz2"))) {
                        o = new org.json.JSONObject();
                        o.put("id", "auto-" + k.group(1)); o.put("name", k.group(1).replace('-', ' ')); o.put("lang", "en"); o.put("engine", "KittenTTS");
                        o.put("type", KITTEN); o.put("archive", nm); o.put("mb", mb); o.put("license", "Apache 2.0 (new voice, found automatically)");
                        o.put("note", "New voice added automatically. Speaker number 0 to 7."); o.put("speakers", 8); o.put("sample", "");
                    } else {
                        java.util.regex.Matcher fm = pf.matcher(nm);
                        if (fm.matches()) {
                            String fam = fm.group(1);
                            String tid = fam.equals("kokoro") ? "en-kokoro" : fam.equals("matcha") ? "en-matcha"
                                    : fam.equals("vits-mms") ? "en-mms" : fam.equals("vits-vctk") ? "vits-vctk" : "vits-ljs";
                            Voice t = find(tid);
                            if (t != null) {
                                o = new org.json.JSONObject();
                                o.put("id", "auto-" + nm.substring(0, nm.length() - ".tar.bz2".length()));
                                o.put("name", t.name + " (new version)");
                                o.put("lang", t.lang); o.put("engine", t.engine); o.put("type", t.type);
                                o.put("archive", nm); o.put("mb", mb);
                                o.put("license", t.license + " (new version, found automatically)");
                                o.put("note", "A newer version of this voice was published by its publisher and added automatically.");
                                o.put("speakers", t.speakers); o.put("sample", "");
                                if (t.vocoder) o.put("vocoder", true);
                            }
                        }
                    }
                }
                if (o != null) { keep.put(o); addAuto(o); have.add(nm); changed = true; }
            }
            if (changed) { java.io.FileOutputStream os = new java.io.FileOutputStream(f); os.write(keep.toString().getBytes("UTF-8")); os.close(); }
            return changed;
        } catch (Throwable t) { return false; }
    }

    // ---------- Fasih voices (RHVoice), loaded at runtime from the Fasih-Android GitHub catalog ----------
    public static final String FASIH_URL = "https://raw.githubusercontent.com/PlanetBlindTech/Fasih-Android/main/catalog/voices.json";
    private static final String FASIH_DESKTOP_URL="https://raw.githubusercontent.com/riadassoum/Fasih/main/tools/voices_catalogue.json";
    private static boolean fasihLoaded = false;
    private static List<FasihFeed.Entry> desktopVoices=java.util.Collections.emptyList();
    private static List<FasihFeed.Entry> androidVoices=java.util.Collections.emptyList();

    /** Load last-good metadata first, falling back to the release snapshot when offline. */
    public static synchronized void ensureFasih(android.content.Context ctx) {
        ensureAuto(ctx);
        TinyVoca.catalog(ctx);
        Phonon.catalog(ctx);
        FasihNeural.catalog(ctx);
        VoiceImport.load(ctx);
        if (fasihLoaded) return;
        fasihLoaded = true;
        java.io.File cache = new java.io.File(ctx.getFilesDir(), "fasih-catalog.json");
        try (java.io.InputStream in=ctx.getAssets().open("fasih/catalog-seed.json")) { parseFasih(ctx,readFasih(in)); }
        catch (Exception ignored) {}
        try (java.io.InputStream in = new android.util.AtomicFile(cache).openRead()) { parseFasih(ctx,readFasih(in)); }
        catch (Exception ignored) {}
        warmed = true;
    }

    private static final Object FASIH_NETWORK=new Object();
    private static long fasihChecked;
    static void refreshFasihInBackground(android.content.Context c){
        final android.content.Context app=c.getApplicationContext();
        Thread t=new Thread(()->refreshFasih(app),"fasih-catalog");t.setDaemon(true);t.start();
    }

    /** Refresh only the catalog, never auto-download a voice. Cache rejected if malformed or untrusted. */
    public static boolean refreshFasih(android.content.Context ctx) {
        synchronized(FASIH_NETWORK){
        long now=android.os.SystemClock.elapsedRealtime();
        if(fasihChecked!=0&&now-fasihChecked<600000)return false;
        fasihChecked=now;
        boolean extra=TinyVoca.refresh(ctx);
        extra=Phonon.refresh(ctx)||extra;
        extra=refreshDesktop(ctx)||extra;
        java.net.HttpURLConnection c=null;
        try {
            c=(java.net.HttpURLConnection)new java.net.URL(FASIH_URL).openConnection();
            c.setConnectTimeout(10000);c.setReadTimeout(12000);c.setInstanceFollowRedirects(false);
            if(c.getResponseCode()!=200)return extra;
            String json;
            try(java.io.InputStream in=c.getInputStream()){json=readFasih(in);}
            java.io.File cache=new java.io.File(ctx.getFilesDir(),"fasih-catalog.json");
            if(cache.isFile())try(java.io.InputStream in=new java.io.FileInputStream(cache)){if(json.equals(readFasih(in)))return extra;}
            // Validate before writing. AtomicFile keeps the last usable snapshot on an interrupted refresh.
            List<FasihFeed.Entry> next=FasihFeed.voices(json);
            android.util.AtomicFile af=new android.util.AtomicFile(cache);
            java.io.FileOutputStream out=af.startWrite();
            try{out.write(json.getBytes(java.nio.charset.StandardCharsets.UTF_8));af.finishWrite(out);}
            catch(java.io.IOException e){af.failWrite(out);throw e;}
            setFasih(ctx,next);return true;
        } catch(Exception ignored){return extra;} finally {if(c!=null)c.disconnect();}
        }
    }
    private static boolean refreshDesktop(android.content.Context ctx){
        try{
            String json=externalMetadata(FASIH_DESKTOP_URL,FasihFeed.MAX_FEED);
            java.io.File cache=new java.io.File(ctx.getFilesDir(),"fasih-desktop-catalog.json");
            if(cache.isFile()&&json.equals(readText(cache)))return false;
            List<FasihFeed.Entry> rows=FasihFeed.desktop(json);
            writeExternalMetadata(cache,json,FasihFeed.MAX_FEED);setDesktop(ctx,rows);return true;
        }catch(Exception e){return false;}
    }
    static String externalMetadata(String url,int limit)throws java.io.IOException{
        java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(url).openConnection();
        c.setConnectTimeout(5500);c.setReadTimeout(6500);c.setInstanceFollowRedirects(false);
        try{if(c.getResponseCode()!=200)throw new java.io.IOException("Metadata unavailable");
            try(java.io.InputStream in=c.getInputStream()){return readExternalMetadata(in,limit);}
        }finally{c.disconnect();}
    }
    static String readExternalMetadata(java.io.InputStream in,int limit)throws java.io.IOException{
        java.io.ByteArrayOutputStream o=new java.io.ByteArrayOutputStream();byte[] b=new byte[8192];int n;
        while((n=in.read(b))!=-1){if(o.size()+n>limit)throw new java.io.IOException("Metadata too large");o.write(b,0,n);}
        return new String(o.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
    }
    static void writeExternalMetadata(java.io.File f,String text,int limit)throws java.io.IOException{
        byte[] raw=text.getBytes(java.nio.charset.StandardCharsets.UTF_8);if(raw.length>limit)throw new java.io.IOException("Metadata too large");
        android.util.AtomicFile a=new android.util.AtomicFile(f);java.io.FileOutputStream out=a.startWrite();
        try{out.write(raw);a.finishWrite(out);}catch(java.io.IOException e){a.failWrite(out);throw e;}
    }
    private static String readFasih(java.io.InputStream in)throws java.io.IOException{
        java.io.ByteArrayOutputStream out=new java.io.ByteArrayOutputStream();byte[] b=new byte[8192];int n;
        while((n=in.read(b))!=-1){if(out.size()+n>FasihFeed.MAX_FEED)throw new java.io.IOException("Fasih feed too large");out.write(b,0,n);}
        return new String(out.toByteArray(),java.nio.charset.StandardCharsets.UTF_8);
    }
    private static String readText(java.io.File f) throws java.io.IOException{
        try(java.io.InputStream in=new java.io.FileInputStream(f)){return readFasih(in);}
    }
    private static void parseFasih(android.content.Context ctx,String json)throws Exception{setFasih(ctx,FasihFeed.voices(json));}
    private static synchronized void setDesktop(android.content.Context ctx,List<FasihFeed.Entry> rows){desktopVoices=rows;rebuildFasih(ctx);}
    private static synchronized void setFasih(android.content.Context ctx,List<FasihFeed.Entry> rows){
        androidVoices=rows;rebuildFasih(ctx);
    }
    private static void rebuildFasih(android.content.Context ctx){
        java.util.Map<String,FasihFeed.Entry> byId=new java.util.LinkedHashMap<>();
        for(FasihFeed.Entry row:androidVoices)byId.put(row.id.toLowerCase(java.util.Locale.ROOT),row);
        for(FasihFeed.Entry row:desktopVoices){
            String id=row.id.toLowerCase(java.util.Locale.ROOT);
            FasihFeed.Entry old=byId.putIfAbsent(id,row);
            if(old!=null&&old.data.equals(row.data)&&old.bytes==row.bytes&&old.sha.isEmpty()){
                // The official catalogs identify the same publisher archive and byte count.
                // Use the full SHA-256 from the desktop feed without swapping Android-specific archives.
                FasihFeed.Entry copy=FasihFeed.mergeDigest(old,row);byId.put(id,copy);
            }
        }
        // The Fasih desktop catalogue publishes a pre-rendered sample for almost every voice, on the
        // publisher's own release page. The Android catalogue carries none, and when both list the same
        // voice the Android row wins the merge above, so the samples are collected here by voice id.
        java.util.Map<String,String> fasihSamples=new java.util.HashMap<>();
        for(FasihFeed.Entry row:desktopVoices){
            if(row.sample!=null) fasihSamples.put(row.id.toLowerCase(java.util.Locale.ROOT),row.sample);
        }
        List<Voice> fresh=new ArrayList<>();
        for(FasihFeed.Entry e:byId.values()){
            Voice v=new Voice();v.id="fasih-"+e.id.toLowerCase(java.util.Locale.ROOT);v.name=e.name+(e.ar.isEmpty()||e.name.equals(e.ar)?"":" ("+e.ar+")");
            v.engineName=e.id;v.lang=e.lang;v.engine="RHVoice (Fasih)";v.type=RHVOICE;v.archive=e.data;v.mb=(int)((e.bytes+1048575)/1048576);
            v.downloadBytes=e.bytes;v.version=e.version;v.pack=e.format;v.sha256=e.sha;v.md5=e.md5;String sampleId=e.id.toLowerCase(java.util.Locale.ROOT);v.sample=fasihSamples.containsKey(sampleId)?fasihSamples.get(sampleId):e.sample; // both catalogues publish samples; every link was fetched and answers with real audio
            v.bilingual=e.bilingual;v.requiresLanguage=e.needs;
            v.note=(e.bilingual?"Arabic + English. ":"")+(e.architecture.isEmpty()?"":"Engine type: "+e.architecture+". ");
            String id=e.id.toLowerCase(java.util.Locale.ROOT);
            v.license=e.nonCommercial||id.startsWith("ahmed")||id.startsWith("evan")||id.startsWith("bassam")||id.startsWith("nabil")||id.startsWith("adam")||id.startsWith("amy")
                ? "Personal, non-commercial use only; see the voice publisher’s notice."
                : "Downloaded from its publisher. See the voice’s own license; not bundled with AF TTS.";
            fresh.add(v);
        }
        java.util.Map<String,Voice> newById=new java.util.LinkedHashMap<>();
        for(Voice v:fresh)newById.put(v.id,v);
        for(Voice old:ALL)if((old.type==RHVOICE)&&ModelStore.installed(ctx,old.id))newById.putIfAbsent(old.id,old);
        for(Voice old:ALL)if(old.type==RHVOICE){
            Voice next=newById.remove(old.id);int idx=ALL.indexOf(old);
            if(next==null)ALL.remove(old);else if(next!=old&&idx>=0)ALL.set(idx,next);
        }
        ALL.addAll(newById.values());
    }

    // ---------- background warm-up ----------
    // Parsing the catalogs and checking which voices are installed takes long enough to be seen as a
    // pause when a page opens. Every page is therefore drawn at once with the voices known so far and
    // refilled by onCatalogReady() when this finishes.
    private static final Object WARM = new Object();
    private static boolean warming;
    private static volatile boolean warmed;
    private static final java.util.List<Runnable> READY = new java.util.concurrent.CopyOnWriteArrayList<>();

    /** True once the full catalog (built in, Fasih, Tiny-voca, Phonon, imported) has been loaded. */
    public static boolean warmed() { return warmed; }

    public static void addReadyListener(Runnable r) { if (r != null && !READY.contains(r)) READY.add(r); }

    public static void removeReadyListener(Runnable r) { READY.remove(r); }

    /** Loads the catalog off the UI thread, once per process, then tells the open pages to refill. */
    public static void warmAsync(android.content.Context ctx) {
        if (warmed) return;
        synchronized (WARM) {
            if (warming || warmed) return;
            warming = true;
        }
        final android.content.Context app = ctx.getApplicationContext();
        Thread t = new Thread(() -> {
            try { ensureFasih(app); } catch (Throwable ignore) {}
            warmed = true;
            synchronized (WARM) { warming = false; }
            final android.os.Handler h = new android.os.Handler(android.os.Looper.getMainLooper());
            for (final Runnable r : READY) h.post(() -> { try { r.run(); } catch (Throwable ignore) {} });
        }, "catalog-warm");
        t.setDaemon(true);
        t.start();
    }

}
