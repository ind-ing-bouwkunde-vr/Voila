#!/bin/bash
# Bouwt voila-widget.apk. Nodig: java 9+, en op Ubuntu: apt install aapt zipalign apksigner dalvik-exchange
# Gebruik: ANDROID_JAR=... KEYSTORE=... KEYSTORE_PASS=... ./build.sh uitvoer.apk
# ANDROID_JAR mag android.jar (API 34) uit de SDK zijn, of org.robolectric:android-all:14-robolectric-10818077 van Maven Central.
# KEYSTORE staat bewust niet op GitHub. Met een andere sleutel kan een update niet over de vorige versie geïnstalleerd worden.
set -e
cd "$(dirname "$0")"; UIT=$(realpath -m "$1"); W=$(mktemp -d); trap 'rm -rf "$W"' EXIT
aapt2 compile --dir res -o "$W/res.zip"
aapt2 link -I "$ANDROID_JAR" --manifest AndroidManifest.xml -A assets --java "$W/gen" --auto-add-overlay -o "$W/a.apk" "$W/res.zip"
javac -nowarn --release 8 -encoding UTF-8 -cp "$ANDROID_JAR" -d "$W/cls" $(find src "$W/gen" -name '*.java') 2>&1 | grep -v 'warning' || true
[ -f "$W/cls/be/voila/widget/VoilaWidget.class" ]
dalvik-exchange --dex --min-sdk-version=26 --output="$W/classes.dex" "$W/cls"
(cd "$W" && zip -q a.apk classes.dex)
zipalign -f -p 4 "$W/a.apk" "$W/b.apk"
apksigner sign --ks "$KEYSTORE" --ks-pass env:KEYSTORE_PASS --min-sdk-version 31 --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true --out "$UIT" "$W/b.apk"
apksigner verify --min-sdk-version 31 --print-certs "$UIT" | head -2
