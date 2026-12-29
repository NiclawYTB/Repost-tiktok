#!/bin/sh
# Builds the APK without Gradle or Google's servers.
# Needs: kotlinc, aapt, dalvik-exchange, zipalign, apksigner, and android.jar (github.com/Reginer/aosp-android-jar).
# RES_JAR is an older android.jar (34 or 33): this aapt cannot read the resources of API 35.
# Usage: ANDROID_JAR=... RES_JAR=... KEYSTORE=... PASS_FILE=... light/build.sh output.apk
set -eu
cd "$(dirname "$0")/.."
KOTLINC=${KOTLINC:-kotlinc}
STDLIB=${STDLIB:-$(dirname "$(command -v "$KOTLINC")")/../lib/kotlin-stdlib.jar}
W=$(mktemp -d); trap 'rm -rf "$W"' EXIT
# dx does not read recent bytecode, so lambdas become classes and strings use StringBuilder.
"$KOTLINC" -no-stdlib -no-reflect -no-jdk -jvm-target 1.8 -Xlambdas=class -Xsam-conversions=class -Xstring-concat=inline \
  -cp "$ANDROID_JAR:$STDLIB" -d "$W/app.jar" light/src overlay/src/main/kotlin \
  modules/url-validator/src/main modules/media-policy/src/main modules/link-resolver/src/main
mkdir "$W/std"; (cd "$W/std" && unzip -q "$STDLIB" 'kotlin/*' && find . -name module-info.class -delete)
dalvik-exchange --dex --min-sdk-version=26 --output="$W/classes.dex" "$W/app.jar" "$W/std"
aapt package -f -M light/AndroidManifest.xml -S light/res -I "$RES_JAR" -F "$W/raw.apk"
(cd "$W" && aapt add raw.apk classes.dex > /dev/null)
zipalign -f 4 "$W/raw.apk" "$W/aligned.apk"
apksigner sign --ks "$KEYSTORE" --ks-key-alias repost-tiktok --ks-pass "file:$PASS_FILE" --out "$1" "$W/aligned.apk"
rm -f "$1.idsig"
