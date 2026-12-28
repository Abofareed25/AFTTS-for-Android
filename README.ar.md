# AF TTS

[English](README.md) | **العربية**

AF TTS محرك تحويل نص إلى كلام للعربية والإنجليزية على أندرويد. يتركّب كمحرك نطق حقيقي داخل أندرويد، فأي تطبيق يقدر يحكي بيستخدمه، وبيقرأ لحاله كمان.

من صنع **أبو فريد**.

- الحزمة: `com.af.tts` · الإصدار v100 (versionCode 110) · أندرويد 7.0 وما فوق
- اللغات: العربية والإنجليزية، مع صوت أونلاين اختياري (Gemini) إذا حطّيت مفتاحك
- 19 محرك، 244 صوت، وكل الأصوات الأوفلاين بتنزل من جوّا التطبيق من ناشرها

## لمين هذا التطبيق

للي بدهم صوت عربي يطلع عربي فعلاً، وللي بيستخدموا قارئ الشاشة. قوائم الأصوات مبنية لـ TalkBack: سطر واحد لكل صوت فيه اسمه وحجمه، وزر بيفتح صفحة الصوت، وأزرار الإجراءات جنبه. العناوين بس لعناوين اللغة. كل شي بالتطبيق معلَّم، وقواعد القراءة بتغطي الأرقام والتواريخ والأوقات والأسعار والأكواد والاختصارات والنص القرآني، مع تشكيل اختياري للأصوات العربية.

## لغات المشروع

- **العربية** و**الإنجليزية** لكل ما يقوله التطبيق ويعرضه، مع مبدّل لغة جوّا التطبيق.
- **Java** للكود، يُبنى بأدوات سطر الأوامر في Android SDK (بدون مشروع Gradle).

## الكود

الكود موجود بهذا المستودع تحت [`app/`](app): `app/src` كود Java، و`app/res` الموارد، و`app/AndroidManifest.xml` المانيفست، و`app/compile-only.sh` سكربت البناء. الرخص والإشعارات اللي بيشيلها التطبيق في [`LICENSES/`](LICENSES).

الـ APK الموقّع وأرشيف المصدر المطابق مرفقين في [إصدار v100](../../releases/tag/v100).

## المحركات ومصدر كل واحد

| المحرك | اللغات | المصدر |
| --- | --- | --- |
| Cadence | عربي، إنجليزي | [notex29/cadence-pulse-android-sdk](https://github.com/notex29/cadence-pulse-android-sdk) |
| Clarity Synth | عربي | [riadassoum/ClaritySynth](https://github.com/riadassoum/ClaritySynth) |
| Coqui | إنجليزي | [coqui-ai/TTS](https://github.com/coqui-ai/TTS) |
| eSpeak NG | عربي، إنجليزي | [espeak-ng/espeak-ng](https://github.com/espeak-ng/espeak-ng) |
| Fasih | عربي، إنجليزي | [PlanetBlindTech/Fasih-Android](https://github.com/PlanetBlindTech/Fasih-Android) على [RHVoice](https://github.com/RHVoice/RHVoice) |
| Fasih Neural | عربي | [PlanetBlindTech/Fasih-Android](https://github.com/PlanetBlindTech/Fasih-Android) |
| Kitten | إنجليزي | [KittenML/kitten-tts](https://github.com/KittenML/kitten-tts) |
| Kokoro | إنجليزي | [hexgrad/Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) |
| Matcha | إنجليزي | [shivammehta25/Matcha-TTS](https://github.com/shivammehta25/Matcha-TTS) |
| Melo TTS | إنجليزي | [myshell-ai/MeloTTS](https://github.com/myshell-ai/MeloTTS) |
| MMS | عربي، إنجليزي | [facebook/mms-tts-ara](https://huggingface.co/facebook/mms-tts-ara) |
| Nabra | عربي | [oddadmix/Nabra-82M-v0.1](https://huggingface.co/oddadmix/Nabra-82M-v0.1) |
| Phonon | عربي، إنجليزي | [gradium/phonon-40m-multilingual](https://huggingface.co/gradium/phonon-40m-multilingual) |
| Piper | عربي، إنجليزي | [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices) |
| PocketTTS | إنجليزي | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |
| RH Voice | إنجليزي | [RHVoice/RHVoice](https://github.com/RHVoice/RHVoice) |
| Supertonic | عربي، إنجليزي | [Supertone/supertonic-3](https://huggingface.co/Supertone/supertonic-3) |
| Tiny Voca | عربي، إنجليزي | [n4ze3m/tiny-voca](https://huggingface.co/n4ze3m/tiny-voca) |
| VITS | إنجليزي | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |

محركات ONNX بتشتغل على [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) (Apache-2.0) و[ONNX Runtime](https://github.com/microsoft/onnxruntime) (MIT).

## الرخص

كل محرك وكل صوت بيحتفظ برخصة اللي عمله. التطبيق بيشيل كل رخصة وإشعار في [`LICENSES/`](LICENSES)، وبيعرض رخصة كل صوت في صفحته.

- sherpa-onnx: Apache-2.0 · ONNX Runtime: MIT · eSpeak NG: GPL-3.0 · RHVoice وFasih: GPL-3.0 · Cadence: رخصة Cadence Pulse (Zakaria Belhadi / Notex29)، مستخدمة بدون تعديل
- MMS العربي **CC BY-NC 4.0**، يعني غير تجاري، ومعلَّم هيك بالتطبيق
- الباقي بيحتفظ برخصة ناشره، وأي صوت غير تجاري بيقول هيك بالتطبيق

ما في هون أي مادة صوتية من Apple أو Nuance أو Microsoft. الأصوات المذكورة لهالمحركات هي اللي مركّبة على الجهاز أصلاً، وبتُنقرأ عن طريق واجهة النطق الخاصة بأندرويد.

## البناء

```
cd app
BT=<android build-tools> AJ=<android.jar> bash compile-only.sh
```

بيطلع APK غير موقّع؛ وقّعه بمفتاحك. الـ APK في الإصدار موقّع بمفتاح الناشر، فالتحديث فوق نسخة قديمة بيحتاج نفس المفتاح.

مفتاح التوقيع مش موجود بهذا المستودع ولن يكون.

## حالة صريحة

التطبيق بيترجم، وكل محرك تم تشغيل موديله على نسخة سطح مكتب من نفس المكتبات، بس الـ APK المنشور ما انسمع على جهاز أندرويد من صاحب هالصفحة. اعتبره نسخة للتجربة.
