#!/bin/bash
set -e
cd "$(dirname "$0")"
TOOLS=~/workspace/eng-grammar-shift-apk/tools
export JAVA_HOME=$TOOLS/jdk-17.0.21.1+2
export PATH=$JAVA_HOME/bin:$PATH
BT=$TOOLS/sdk/build-tools/34.0.0
AJAR=$TOOLS/sdk/platforms/android-34/android.jar
rm -rf app/build && mkdir -p app/build/classes app/build/gen
$BT/aapt2 compile --dir app/res -o app/build/res.zip
$BT/aapt2 link -o app/build/unsigned.apk -I $AJAR --manifest app/AndroidManifest.xml --java app/build/gen app/build/res.zip
find app/src app/build/gen -name "*.java" > app/build/sources.txt
javac -encoding UTF-8 -source 8 -target 8 -bootclasspath $AJAR -d app/build/classes @app/build/sources.txt 2>&1 | grep -v "bootstrap\|warning" || true
$BT/d8 --min-api 23 --output app/build $(find app/build/classes -name "*.class")
cd app/build && zip -q unsigned.apk classes.dex && cd ../..
$BT/zipalign -f 4 app/build/unsigned.apk app/build/aligned.apk
if [ ! -f app/debug.keystore ]; then
  keytool -genkeypair -keystore app/debug.keystore -storepass android -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=YogaNotes,O=Home,C=HK"
fi
$BT/apksigner sign --ks app/debug.keystore --ks-pass pass:android --key-pass pass:android --out YogaNotes-v4.9.apk app/build/aligned.apk
$BT/apksigner verify --print-certs YogaNotes-v4.9.apk | head -3
$BT/aapt dump badging YogaNotes-v4.9.apk | head -8
ls -lh YogaNotes-v4.9.apk
