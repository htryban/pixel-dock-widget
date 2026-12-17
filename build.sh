#!/bin/sh
# Builds and signs the LSPosed module APK (build/PixelDockWidget.apk). No Gradle.
set -eu
cd "$(dirname "$0")"

ANDROID_JAR=${ANDROID_JAR:-/opt/android-sdk/android-37.2/android.jar}
AAPT_JAR=${AAPT_JAR:-/opt/android-sdk/android-11/android.jar}
D8_JAR=${D8_JAR:-/opt/android-sdk/r8.jar}
KEYSTORE=${KEYSTORE:-$HOME/.android/pixeldockwidget.jks}

OUT=build
rm -rf "$OUT"
mkdir -p "$OUT/stubs" "$OUT/classes" "$OUT/dex"

if [ ! -f "$KEYSTORE" ]; then
    mkdir -p "$(dirname "$KEYSTORE")"
    keytool -genkeypair -keystore "$KEYSTORE" -storepass android -keypass android -alias key \
        -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Pixel Dock Widget" >/dev/null 2>&1
fi

# stubs/libxposed are compile-only, provided at runtime.
javac -nowarn --release 17 -cp "$ANDROID_JAR" -d "$OUT/stubs" $(find app/stubs app/libxposed-api -name '*.java')
javac -Xlint:-options --release 17 -cp "$ANDROID_JAR:$OUT/stubs" -d "$OUT/classes" $(find app/src -name '*.java')
java -cp "$D8_JAR" com.android.tools.r8.D8 --release --min-api 34 --lib "$ANDROID_JAR" --classpath "$OUT/stubs" \
    --output "$OUT/dex" $(find "$OUT/classes" -name '*.class')
aapt package -f -M app/AndroidManifest.xml -S app/res -I "$AAPT_JAR" -F "$OUT/app.apk"
(cd "$OUT/dex" && zip -q ../app.apk classes.dex)
(cd app/meta && zip -qr ../../"$OUT"/app.apk META-INF)
zipalign -f -p 4 "$OUT/app.apk" "$OUT/app.aligned.apk"
apksigner sign --ks "$KEYSTORE" --ks-pass pass:android --ks-key-alias key \
    --v4-signing-enabled false --out "$OUT/PixelDockWidget.apk" "$OUT/app.aligned.apk"
echo "Built $OUT/PixelDockWidget.apk"
