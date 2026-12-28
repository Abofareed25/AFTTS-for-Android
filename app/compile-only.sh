set -euo pipefail
# Mixed Kotlin + Java build. The app's own code is Kotlin (src/**/*.kt); the vendored engine
# wrappers and the upstream ports stay Java (src/**/*.java). kotlinc is given the Java sources as
# well, only so it can resolve them; javac then compiles the Java against the Kotlin classes.
BT=${BT:?set BT}; AJ=${AJ:?set AJ}; KOTLINC=${KOTLINC:-kotlinc}; JAVAC=${JAVAC:-javac}
cd "$(dirname "$0")"; rm -rf out; mkdir -p out/cls out/ktcls out/dex
CP=$(ls libs/*.jar | tr '\n' ':')
$BT/aapt2 compile --dir res -o out/res.zip
$BT/aapt2 link -o out/base.apk -I $AJ --manifest AndroidManifest.xml --min-sdk-version 24 --target-sdk-version 34 --version-code 112 --version-name V300 --java out/gen --extra-packages com.aftts.tts -A assets out/res.zip
$KOTLINC -no-stdlib -jvm-target 1.8 -classpath "$AJ:$CP" -d out/ktcls $(find src -name '*.kt') $(find src -name '*.java') $(find out/gen -name 'R.java') >out/kt.txt 2>&1 || { grep -v '^WARNING' out/kt.txt; exit 1; }
$JAVAC -encoding UTF-8 --release 8 -cp "$AJ:$CP:out/ktcls" -d out/cls $(find src -name '*.java') $(find out/gen -name 'R.java') >out/log.txt 2>&1 || { cat out/log.txt; exit 1; }
java -Xmx1g -cp "${R8_JAR:-$BT/lib/d8.jar}" com.android.tools.r8.D8 --min-api 24 --lib "$AJ" --output out/dex $(find out/cls -name '*.class') $(find out/ktcls -name '*.class') $(ls libs/*.jar) >out/d8.txt 2>&1 || { cat out/d8.txt; exit 1; }
mv out/base.apk out/un.apk; (cd out/dex && zip -q ../un.apk classes*.dex)
(cd . && zip -q -r out/un.apk lib)
$BT/zipalign -f -p 4 out/un.apk out/al.apk
rm out/un.apk
