set -euo pipefail
BT=${BT:?set BT}; AJ=${AJ:?set AJ}
cd "$(dirname "$0")"; rm -rf out; mkdir -p out/cls out/dex
CP=$(ls libs/*.jar | tr '\n' ':')
aapt2() { $BT/aapt2 "$@"; }
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --min-sdk-version 24 --target-sdk-version 34 --version-code 110 --version-name v100 --java out/gen --extra-packages com.aftts.tts -A assets out/res.zip
"${JAVAC:-javac}" -encoding UTF-8 --release 8 -cp "$AJ:$CP" -d out/cls $(find src -name '*.java') $(find out/gen -name 'R.java') >out/log.txt 2>&1 || { cat out/log.txt; exit 1; }
java -Xmx1g -cp "${R8_JAR:-$BT/lib/d8.jar}" com.android.tools.r8.D8 --min-api 24 --lib "$AJ" --output out/dex $(find out/cls -name '*.class') $(ls libs/*.jar) >out/d8.txt 2>&1 || { cat out/d8.txt; exit 1; }
mv out/base.apk out/un.apk; (cd out/dex && zip -q ../un.apk classes*.dex)
(cd . && zip -q -r out/un.apk lib)
$BT/zipalign -f -p 4 out/un.apk out/al.apk
rm out/un.apk
