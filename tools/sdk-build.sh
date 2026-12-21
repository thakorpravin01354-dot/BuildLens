#!/usr/bin/env bash
set -euo pipefail
if [[ ! -f "$ANDROID_HOME/platforms/android-35/android.jar" || ! -x "$ANDROID_HOME/build-tools/35.0.0/apksigner" ]]; then
  "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" "platforms;android-35" "build-tools;35.0.0"
fi
export PATH="$ANDROID_HOME/build-tools/35.0.0:$PATH"
platform="$ANDROID_HOME/platforms/android-35/android.jar"
if [[ -e out ]]; then echo "Use a clean checkout without an out directory."; exit 1; fi
mkdir -p out/classes out/dex
python3 - <<'PY'
import xml.etree.ElementTree as ET
android = '{http://schemas.android.com/apk/res/android}'
ET.register_namespace('android', android[1:-1])
doc = ET.parse('app/src/main/AndroidManifest.xml')
root = doc.getroot()
root.set('package', 'dev.buildlens.offline')

root.find('application/activity').set(android+'name', 'dev.buildlens.offline.MainActivity')
doc.write('out/AndroidManifest.xml',encoding='utf-8',xml_declaration=True)
PY
aapt2 compile --dir app/src/main/res -o out/res.zip
aapt2 link -o out/unsigned.apk -I "$platform" --manifest out/AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 35 --version-code 3 --version-name 0.3.0 out/res.zip
javac -encoding UTF-8 --release 8 -classpath "$platform" -d out/classes app/src/main/java/dev/buildlens/offline/*.java
jar cf out/classes.jar -C out/classes .
d8 --release --min-api 26 --lib "$platform" --output out/dex out/classes.jar
zip -q -j out/unsigned.apk out/dex/classes.dex
mv out/unsigned.apk BuildLens-0.3.0-unsigned.apk
aapt2 link -o out/test.apk -I "$platform" --manifest out/AndroidManifest.xml --rename-manifest-package dev.buildlens.offline.test030 --min-sdk-version 26 --target-sdk-version 35 --version-code 3 --version-name 0.3.0 out/res.zip
zip -q -j out/test.apk out/dex/classes.dex
