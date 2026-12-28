# AF TTS، أفضل محرك نطق مفتوح المصدر

[English](README.md) | **العربية**

AF TTS محرك تحويل نص إلى كلام لأندرويد، بالعربية والإنجليزية. مش تجربة ولا تطبيق بصوت واحد: بيتركّب كمحرك نطق حقيقي داخل أندرويد، فأي تطبيق بيحكي بيستخدمه، وبيشيل المحركات مفتوحة المصدر وأصواتها مع بعض.

**هدف التطبيق أن يجمع المحركات مفتوحة المصدر في مكان واحد.** بدل ما تركّب تطبيق مختلف لكل محرك ولكل صوت، بتلاقيها كلها خلف محرك واحد: قائمة أصوات وحدة، وأدوات تحكم وحدة، وقواعد قراءة عربية وحدة، ومحركات جهازك نفسه متاحة من نفس الشاشة.

من صنع **أبو فريد**.

- الحزمة `com.af.tts` · أندرويد 7.0 وما فوق
- العربية والإنجليزية، مع صوت أونلاين اختياري ([Gemini](https://ai.google.dev/gemini-api/docs/speech-generation)) إذا حطّيت مفتاحك
- كل صوت أوفلاين بينزل من جوّا التطبيق، صوت صوت، من الناشر اللي عمله

## لمين هذا التطبيق

**صوت يومي لمستخدم قارئ الشاشة.** التطبيق كله مبني لـ TalkBack. قوائم الأصوات سطر واحد لكل صوت: الاسم والحجم كزر بيفتح صفحة الصوت، والإجراءات جنبه. العناوين بس لعناوين اللغة. كل عنصر معلَّم، والأهداف كبيرة كفاية، والصفحة اللي إنت فيها هي اللي بتسمعها.

**أدوات تحكم ملموسة.** السرعة والنغمة ومستوى الصوت على مقياس الـ 50 هو الطبيعي: زر فوق وزر تحت للدرجة الوحدة، والسحبة بخمس درجات، وزر إعادة تعيين، ونقرة حسّية مع كل تغيير. وكل خيار في الإعدادات بيبيّن قيمته الحالية وهو مسكّر.

**تجربة بتسمعها.** الصندوق في الشاشة الرئيسية بيبدأ بسطر إنجليزي وسطر عربي، فكبسة وحدة على "انطق" بتجرب صوت إنجليزي وصوت عربي بنفس الطلب.

**أي تطبيق بيحكي.** لأنه محرك نطق حقيقي، بيخدم تطبيقات القراءة والمتصفحات والملاحة والمراسلة وأي شي بيستخدم صوت النظام. بتظبطه مرة من إعدادات النطق في أندرويد وكل التطبيقات بتتبع.

**قراءة عربية صح.** التطبيق بيشيل قواعد قراءته بدل ما يرمي النص الخام للصوت: الأرقام والتواريخ والتاريخ الهجري والأوقات والأسعار والعملات وأرقام الهواتف والأكواد والاختصارات والنص القرآني. التشكيل اختياري وبيتطبّق بس لما تطلبه.

**صوت لكل أذن ولكل جهاز.** من الصغير السريع للكبير الطبيعي، عربي وإنجليزي، مع كذا لهجة عربية وعشرات المتحدثين الإنجليز. الصوت اللي ما بيعجبك بيكلّفك تنزيل واحد لتجربته، وكبسة وحدة لحذفه.

**أوفلاين بالأساس.** بعد ما ينزل الصوت بيشتغل بدون شبكة أبداً. ولا شي بينبعت لحاله إلا إذا اخترت الصوت الأونلاين وحطّيت مفتاحك.

## أربع طرق للنطق

- **المحركات المدمجة** وأصواتها، بتنزل من جوّا التطبيق من ناشرها وبتشتغل أوفلاين.
- **محركات جهازك.** AF TTS بيعرض محركات النطق التانية المركّبة على الجهاز وبيحكي من خلالها كمان، فالصوت اللي مجهّزه أو دافع ثمنه بيضل متاح من هون.
- **الدمج بينها.** في تفضيلات القراءة بتقدر تعطي الرموز التعبيرية والأرقام وعلامات الترقيم صوت خاص، من أي محرك، مدمج أو من الجهاز، والنص الأساسي بيضل بصوت تاني. الجملة الوحدة ممكن ينطقها محركين.
- **الوضع الأونلاين.** حط مفتاح [Gemini](https://ai.google.dev/gemini-api/docs/speech-generation) الخاص فيك والصوت الأونلاين بيحكي فيه. وإذا وصل نموذج نطق من Gemini لحدّه اليومي المجاني، التطبيق بينتقل لحاله للنموذج اللي بعده وبيرجع للأفضل لما يرجع الحد. ما في أي مفتاح مضمّن، ولا حاجة لأي مفتاح للأصوات الأوفلاين.

## صفحات الأصوات

اكبس على اسم الصوت بتطلع صفحته: الحجم واللغة والمحرك والرخصة وأي ملاحظة من الناشر، وهل هو منزَّل وأي إصدار، ورقم المتحدث إذا الصوت فيه كذا متحدث، وحقل تغيير الاسم، والأزرار اللي بتعمل عليه. بالقائمة بتشوف بس اللي بتحتاجه للاختيار: الاسم والحجم وزر التنزيل وزر سماع العينة إذا الصوت ناشر عينة.

## المحركات ومصدر كل واحد

| المحرك | اللغات | المصدر |
| --- | --- | --- |
| [Cadence](https://github.com/notex29/cadence-pulse-android-sdk) | عربي، إنجليزي | [notex29/cadence-pulse-android-sdk](https://github.com/notex29/cadence-pulse-android-sdk) |
| [Clarity Synth](https://github.com/riadassoum/ClaritySynth) | عربي | [riadassoum/ClaritySynth](https://github.com/riadassoum/ClaritySynth) |
| [Coqui](https://github.com/coqui-ai/TTS) | إنجليزي | [coqui-ai/TTS](https://github.com/coqui-ai/TTS) |
| [eSpeak NG](https://github.com/espeak-ng/espeak-ng) | عربي، إنجليزي | [espeak-ng/espeak-ng](https://github.com/espeak-ng/espeak-ng) |
| [Fasih](https://github.com/PlanetBlindTech/Fasih-Android) | عربي، إنجليزي | 63 | [PlanetBlindTech/Fasih-Android](https://github.com/PlanetBlindTech/Fasih-Android) على [RHVoice](https://github.com/RHVoice/RHVoice) |
| [Fasih Neural](https://github.com/PlanetBlindTech/Fasih-Android) | عربي | [PlanetBlindTech/Fasih-Android](https://github.com/PlanetBlindTech/Fasih-Android) |
| [Kitten](https://github.com/KittenML/KittenTTS) | إنجليزي | [KittenML/KittenTTS](https://github.com/KittenML/KittenTTS) |
| [Kokoro](https://huggingface.co/hexgrad/Kokoro-82M) | إنجليزي | [hexgrad/Kokoro-82M](https://huggingface.co/hexgrad/Kokoro-82M) |
| [Matcha](https://github.com/shivammehta25/Matcha-TTS) | إنجليزي | [shivammehta25/Matcha-TTS](https://github.com/shivammehta25/Matcha-TTS) |
| [Melo TTS](https://github.com/myshell-ai/MeloTTS) | إنجليزي | [myshell-ai/MeloTTS](https://github.com/myshell-ai/MeloTTS) |
| [MMS](https://huggingface.co/facebook/mms-tts-ara) | عربي، إنجليزي | [facebook/mms-tts-ara](https://huggingface.co/facebook/mms-tts-ara) |
| [Nabra](https://huggingface.co/oddadmix/Nabra-82M-v0.1) | عربي | [oddadmix/Nabra-82M-v0.1](https://huggingface.co/oddadmix/Nabra-82M-v0.1) |
| [Phonon](https://huggingface.co/gradium/phonon-40m-multilingual) | عربي، إنجليزي | [gradium/phonon-40m-multilingual](https://huggingface.co/gradium/phonon-40m-multilingual) |
| [Piper](https://huggingface.co/rhasspy/piper-voices) | عربي، إنجليزي | [rhasspy/piper-voices](https://huggingface.co/rhasspy/piper-voices) |
| [PocketTTS](https://github.com/k2-fsa/sherpa-onnx) | إنجليزي | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |
| [RH Voice](https://github.com/RHVoice/RHVoice) | إنجليزي | [RHVoice/RHVoice](https://github.com/RHVoice/RHVoice) |
| [Supertonic](https://huggingface.co/Supertone/supertonic-3) | عربي، إنجليزي | [Supertone/supertonic-3](https://huggingface.co/Supertone/supertonic-3) |
| [Tiny Voca](https://huggingface.co/n4ze3m/tiny-voca) | عربي، إنجليزي | [n4ze3m/tiny-voca](https://huggingface.co/n4ze3m/tiny-voca) |
| [VITS](https://github.com/k2-fsa/sherpa-onnx) | إنجليزي | [k2-fsa/sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) |

محركات ONNX بتشتغل على [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx) (Apache-2.0) و[ONNX Runtime](https://github.com/microsoft/onnxruntime) (MIT).

## لغات المشروع

- **العربية** و**الإنجليزية** لكل ما يقوله التطبيق ويعرضه، مع مبدّل لغة جوّا التطبيق.
- **الكوتلن** لكود التطبيق نفسه: الشاشات والإعدادات ومحرك النطق ومعالجة النص.
- **الجافا** محفوظة للمحركات والمكتبات اللي جاءت منها، لأنها اللغة اللي انكتبت فيها هالمحركات.
- يُبنى بأدوات سطر الأوامر في Android SDK؛ بدون مشروع Gradle.

## الكود

الكود بهذا المستودع: [`app/src`](app/src) كود التطبيق نفسه، كوتلن وجافا مع بعض، و[`app/res`](app/res) الموارد والنصوص باللغتين، و[`app/AndroidManifest.xml`](app/AndroidManifest.xml) المانيفست، و[`app/compile-only.sh`](app/compile-only.sh) سكربت البناء، و[`LICENSES`](LICENSES) كل رخصة وإشعار بيشيله التطبيق.

## البناء

```
cd app
BT= AJ=<android.jar> bash compile-only.sh
```

بيطلع APK غير موقّع؛ وقّعه بمفتاحك. الـ APK في الإصدار موقّع بمفتاح الناشر، فالتحديث فوق نسخة قديمة بيحتاج نفس المفتاح. مفتاح التوقيع مش موجود بهذا المستودع ولن يكون.

## الرخص

كل محرك وكل صوت بيحتفظ برخصة اللي عمله، والتطبيق بيعرض رخصة كل صوت في صفحته.

- [sherpa-onnx](https://github.com/k2-fsa/sherpa-onnx): Apache-2.0 · [ONNX Runtime](https://github.com/microsoft/onnxruntime): MIT · [eSpeak NG](https://github.com/espeak-ng/espeak-ng): GPL-3.0 · [RHVoice](https://github.com/RHVoice/RHVoice) و[Fasih](https://github.com/PlanetBlindTech/Fasih-Android): GPL-3.0 · [Cadence](https://github.com/notex29/cadence-pulse-android-sdk): رخصة Cadence Pulse ([Zakaria Belhadi / Notex29](https://github.com/notex29))، مستخدمة بدون تعديل
- [MMS](https://huggingface.co/facebook/mms-tts-ara) العربي **CC BY-NC 4.0**، يعني غير تجاري، ومعلَّم هيك بالتطبيق
- باقي الأصوات بتحتفظ برخصة ناشرها، وأي شي غير تجاري بيقول هيك بالتطبيق


## شكراً

شكراً لكل مشروع ولكل شخص ساهمت أصواته أو برمجته في صنع هذا التطبيق:

- [**PlanetBlindTech**](https://github.com/PlanetBlindTech) على [فصيح](https://github.com/PlanetBlindTech/Fasih-Android) وكتالوج أصواته وأصواته العصبية ومشكّل العربية [برق](https://github.com/PlanetBlindTech/barq) ونموذج الراوي، وعلى تعديلات فصيح على RHVoice.
- [**رياض عسوم**](https://github.com/riadassoum) على [كتالوج فصيح لسطح المكتب](https://github.com/riadassoum/Fasih) وعلى [ClaritySynth](https://github.com/riadassoum/ClaritySynth).
- [**مشروع RHVoice**](https://github.com/RHVoice/RHVoice) وكل اللي سجّلوا أصواتهم له، ومنهم تسجيلات CMU ARCTIC اللي جاءت منها أصواته الإنجليزية.
- [**مشروع eSpeak NG**](https://github.com/espeak-ng/espeak-ng) على المحرك الصغير السريع اللي بيشتغل في كل مكان.
- [**k2-fsa**](https://github.com/k2-fsa/sherpa-onnx) على sherpa-onnx وإصدارات أصواته، و[**مايكروسوفت**](https://github.com/microsoft/onnxruntime) على ONNX Runtime.
- [**rhasspy ومشروع Piper**](https://huggingface.co/rhasspy/piper-voices) على أصوات Piper وتسجيلاتها.
- [**hexgrad**](https://huggingface.co/hexgrad/Kokoro-82M) على Kokoro، و[**KittenML**](https://github.com/KittenML/KittenTTS) على Kitten TTS، و[**shivammehta25**](https://github.com/shivammehta25/Matcha-TTS) على Matcha TTS، و[**myshell-ai**](https://github.com/myshell-ai/MeloTTS) على Melo TTS، و[**coqui-ai**](https://github.com/coqui-ai/TTS) على Coqui TTS.
- [**ميتا**](https://huggingface.co/facebook/mms-tts-ara) على أصوات MMS، و[**Xenova**](https://huggingface.co/Xenova/mms-tts-ara) على ملفات MMS العربية المحوّلة اللي بينزّلها التطبيق.
- [**oddadmix**](https://huggingface.co/oddadmix/Nabra-82M-v0.1) على صوت نبرة، و[**n4ze3m**](https://huggingface.co/n4ze3m/tiny-voca) على Tiny Voca، و[**gradium**](https://huggingface.co/gradium/phonon-40m-multilingual) على Phonon، و[**Supertone**](https://huggingface.co/Supertone/supertonic-3) على Supertonic.
- [**Notex29 (زكريا بلهادي)**](https://github.com/notex29/cadence-pulse-android-sdk) على Cadence Pulse، وJumping Fridge على نماذج أصوات Cadence.
- [**vadimbelsky**](https://huggingface.co/vadimbelsky/arabic-emirati-female-piper) على صوت البيبر العربي الإماراتي اللي بيقدّمه ClaritySynth.
- [**جوجل**](https://ai.google.dev/gemini-api/docs/speech-generation) على خدمة النطق Gemini اللي بيستخدمها الصوت الأونلاين بمفتاحك.
- وكل ناشر صوت في [كتالوج فصيح](https://github.com/PlanetBlindTech/Fasih-Android) سجّل صوته وشاركه، واسمه معروض في صفحة صوته.

ولا شي من هون كان رح يكون موجود بدونهم.
