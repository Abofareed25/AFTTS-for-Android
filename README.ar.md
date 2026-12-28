# AFTTS، أفضل محرك نطق مفتوح المصدر

[English](README.md) | **العربية**

AF TTS محرك تحويل نص إلى كلام لأندرويد، بالعربية والإنجليزية. مش تجربة ولا تطبيق بصوت واحد: بيتركّب كمحرك نطق حقيقي داخل أندرويد، فأي تطبيق بيحكي بيستخدمه، وبيشيل 19 محرك و244 صوت من عنده.

من صنع **أبو فريد**.

- الحزمة `com.af.tts` · الإصدار v100 (versionCode 110) · أندرويد 7.0 وما فوق
- العربية والإنجليزية، مع صوت أونلاين اختياري (Gemini) إذا حطّيت مفتاحك
- كل صوت أوفلاين بينزل من جوّا التطبيق، صوت صوت، من الناشر اللي عمله

## لمين هذا التطبيق

**صوت يومي لمستخدم قارئ الشاشة.** التطبيق كله مبني لـ TalkBack. قوائم الأصوات سطر واحد لكل صوت: الاسم والحجم كزر بيفتح صفحة الصوت، والإجراءات جنبه. العناوين بس لعناوين اللغة. كل عنصر معلَّم، والأهداف كبيرة كفاية، والصفحة اللي إنت فيها هي اللي بتسمعها.

**أي تطبيق بيحكي.** لأنه محرك نطق حقيقي، بيخدم تطبيقات القراءة والمتصفحات والملاحة والمراسلة وأي شي بيستخدم صوت النظام. بتظبطه مرة من إعدادات النطق في أندرويد وكل التطبيقات بتتبع.

**قراءة عربية صح.** التطبيق بيشيل قواعد قراءته بدل ما يرمي النص الخام للصوت: الأرقام والتواريخ والتاريخ الهجري والأوقات والأسعار والعملات وأرقام الهواتف والأكواد والاختصارات والنص القرآني. التشكيل اختياري وبيتطبّق بس لما تطلبه.

**صوت لكل أذن ولكل جهاز.** تسعتاشر عائلة، من الصغير السريع للكبير الطبيعي، عربي وإنجليزي، مع كذا لهجة عربية وعشرات المتحدثين الإنجليز. الصوت اللي ما بيعجبك بيكلّفك تنزيل واحد لتجربته، وكبسة وحدة لحذفه.

**أوفلاين بالأساس.** بعد ما ينزل الصوت بيشتغل بدون شبكة أبداً. ولا شي بينبعت لحاله إلا إذا اخترت الصوت الأونلاين وحطّيت مفتاحك.

## أربع طرق للنطق

- **19 محرك مدمج** و244 صوت، بتنزل من جوّا التطبيق من ناشرها وبتشتغل أوفلاين.
- **محركات جهازك.** AF TTS بيعرض محركات النطق التانية المركّبة على الجهاز وبيحكي من خلالها كمان، فالصوت اللي مجهّزه أو دافع ثمنه بيضل متاح من هون.
- **الدمج بينها.** في تفضيلات القراءة بتقدر تعطي الرموز التعبيرية والأرقام وعلامات الترقيم صوت خاص، من أي محرك، مدمج أو من الجهاز، والنص الأساسي بيضل بصوت تاني. الجملة الوحدة ممكن ينطقها محركين.
- **الوضع الأونلاين.** حط مفتاح Gemini الخاص فيك والصوت الأونلاين بيحكي فيه. ما في أي مفتاح مضمّن، ولا حاجة لأي مفتاح للأصوات الأوفلاين.

## صفحات الأصوات

اكبس على اسم الصوت بتطلع صفحته: الحجم واللغة والمحرك والرخصة وأي ملاحظة من الناشر، وهل هو منزَّل وأي إصدار، ورقم المتحدث إذا الصوت فيه كذا متحدث، وحقل تغيير الاسم، والأزرار اللي بتعمل عليه. بالقائمة بتشوف بس اللي بتحتاجه للاختيار: الاسم والحجم وزر التنزيل وزر سماع العينة إذا الصوت ناشر عينة.

## المحركات ومصدر كل واحد

| المحرك | اللغات | الأصوات | المصدر |
| --- | --- | --- | --- |
| Cadence | عربي، إنجليزي | 6 | [notex29/cadence-pulse-android-sdk](https://github.com/notex29/cadence-pulse-android-sdk) |
| Clarity Synth | عربي | 1 | [riadassoum/ClaritySynth](https://github.com/riadassoum/ClaritySynth) |
| Coqui | إنجليزي | 3 | [coqui-ai/TTS](https://github.com/coqui-ai/TTS) |
| eSpeak NG | عربي، إنجليزي | 2 | [espeak-ng/espeak-ng](https://github.com/espeak-ng/espeak-ng) |
| Fasih | عربي، إنجليزي | 63 | [PlanetBlindTech/Fasih-Android](https://github.com/PlanetBlindTech/Fasih-Android) على [RHVoice](https://github.com/RHVoice/RHVoice) |
| Fasih Neural | عربي | 5 | [PlanetBlindTech/Fasih-Android](https://github.com/PlanetBlindTech/Fasih-Android) |
| Kitten | إنجليزي | 3 | [KittenML/kitten-tts](https://github.com/KittenML/kitten-tts) |
| Kokoro | إنجليزي | 2 | [hexgrad/Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) |
| Matcha | إنجليزي | 1 | [shivammehta25/Matcha-TTS](https://github.com/shivammehta25/Matcha-TTS) |
| Melo TTS | إنجليزي | 1 | [myshell-ai/MeloTTS](https://github.com/myshell-ai/MeloTTS) |
| MMS | عربي، إنجليزي | 2 | [facebook/mms-tts-ara](https://huggingface.co/facebook/mms-tts-ara) |
| Nabra | عربي | 1 | [oddadmix/Nabra-82M-v0.1](https://huggingface.co/oddadmix/Nabra-82M-v0.1) |
| Phonon | عربي، إنجليزي | 48 | [gradium/phonon-40m-multilingual](https://huggingface.co/gradium/phonon-40m-multilingual) |
| Piper | عربي، إنجليزي | 44 | [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices) |
| PocketTTS | إنجليزي | 1 | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |
| RH Voice | إنجليزي | 9 | [RHVoice/RHVoice](https://github.com/RHVoice/RHVoice) |
| Supertonic | عربي، إنجليزي | 2 | [Supertone/supertonic-3](https://huggingface.co/Supertone/supertonic-3) |
| Tiny Voca | عربي، إنجليزي | 47 | [n4ze3m/tiny-voca](https://huggingface.co/n4ze3m/tiny-voca) |
| VITS | إنجليزي | 2 | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |

محركات ONNX بتشتغل على [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) (Apache-2.0) و[ONNX Runtime](https://github.com/microsoft/onnxruntime) (MIT).

## لغات المشروع

- **العربية** و**الإنجليزية** لكل ما يقوله التطبيق ويعرضه، مع مبدّل لغة جوّا التطبيق.
- **Java** للكود، يُبنى بأدوات سطر الأوامر في Android SDK؛ بدون مشروع Gradle.

## الكود

الكود بهذا المستودع: [`app/src`](app/src) كود Java (86 ملف)، و[`app/res`](app/res) الموارد والنصوص باللغتين، و[`app/AndroidManifest.xml`](app/AndroidManifest.xml) المانيفست، و[`app/compile-only.sh`](app/compile-only.sh) سكربت البناء، و[`LICENSES`](LICENSES) كل رخصة وإشعار بيشيله التطبيق.

الـ APK الموقّع مرفق في [إصدار v100](../../releases/tag/v100). ومصدر هذا البناء بالضبط هو هذا المستودع عند وسم v100، وجيت هاب بيقدّمه كأرشيف مصدر كمان.

## البناء

```
cd app
BT=<android build-tools> AJ=<android.jar> bash compile-only.sh
```

بيطلع APK غير موقّع؛ وقّعه بمفتاحك. الـ APK في الإصدار موقّع بمفتاح الناشر، فالتحديث فوق نسخة قديمة بيحتاج نفس المفتاح. مفتاح التوقيع مش موجود بهذا المستودع ولن يكون.

## الرخص

كل محرك وكل صوت بيحتفظ برخصة اللي عمله، والتطبيق بيعرض رخصة كل صوت في صفحته.

- sherpa-onnx: Apache-2.0 · ONNX Runtime: MIT · eSpeak NG: GPL-3.0 · RHVoice وFasih: GPL-3.0 · Cadence: رخصة Cadence Pulse (Zakaria Belhadi / Notex29)، مستخدمة بدون تعديل
- MMS العربي **CC BY-NC 4.0**، يعني غير تجاري، ومعلَّم هيك بالتطبيق
- باقي الأصوات بتحتفظ برخصة ناشرها، وأي شي غير تجاري بيقول هيك بالتطبيق

ما في هون أي مادة صوتية من Apple أو Nuance أو Microsoft. الأصوات المذكورة لهالمحركات هي اللي مركّبة على الجهاز أصلاً، وبتُنقرأ عن طريق واجهة النطق الخاصة بأندرويد.

## حالة صريحة

التطبيق بيترجم، وكل محرك تم تشغيل موديله على نسخة سطح مكتب من نفس المكتبات قبل ما ينضاف، بس الـ APK المنشور ما انسمع على جهاز أندرويد من صاحب هالصفحة. اعتبره نسخة للتجربة، وبلّغ شو بتسمع.
