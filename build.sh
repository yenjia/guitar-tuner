#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

# Toolchain: either a standard Android SDK (ANDROID_HOME with build-tools 35.0.0 and
# platforms/android-35) plus a JDK 17+ on PATH, or a flat TOOLCHAIN dir laid out as
# $TOOLCHAIN/{jdk,android-15,android-35}.
if [ -n "${TOOLCHAIN:-}" ]; then
  export JAVA_HOME="$TOOLCHAIN/jdk"; export PATH="$JAVA_HOME/bin:$PATH"
  BT="$TOOLCHAIN/android-15"
  ANDROID_JAR="$TOOLCHAIN/android-35/android.jar"
else
  : "${ANDROID_HOME:?set ANDROID_HOME (Android SDK) or TOOLCHAIN}"
  BT="$ANDROID_HOME/build-tools/35.0.0"
  ANDROID_JAR="$ANDROID_HOME/platforms/android-35/android.jar"
fi
KEYSTORE="${KEYSTORE:-keystore.jks}"

OUT="build"
rm -rf "$OUT"; mkdir -p "$OUT/res" "$OUT/gen" "$OUT/classes"

echo "[1/6] aapt2 compile resources"
"$BT/aapt2" compile --dir res -o "$OUT/res.zip"

echo "[2/6] aapt2 link"
"$BT/aapt2" link \
  -I "$ANDROID_JAR" \
  --manifest AndroidManifest.xml \
  --java "$OUT/gen" \
  --min-sdk-version 24 --target-sdk-version 35 \
  --version-code 3 --version-name 1.2 \
  -o "$OUT/base.apk" \
  "$OUT/res.zip"

echo "[3/6] javac"
find src "$OUT/gen" -name '*.java' > "$OUT/sources.txt"
set +e
javac -source 17 -target 17 -encoding UTF-8 -nowarn \
  -classpath "$ANDROID_JAR" \
  -d "$OUT/classes" \
  @"$OUT/sources.txt" 2> "$OUT/javac.log"
rc=$?
set -e
grep -vE 'Note:|warning' "$OUT/javac.log" || true
[ $rc -eq 0 ] || { echo "javac FAILED"; exit 1; }

echo "[4/6] d8 -> dex"
find "$OUT/classes" -name '*.class' > "$OUT/classes.txt"
"$BT/d8" --release --min-api 24 \
  --lib "$ANDROID_JAR" \
  --output "$OUT" \
  @"$OUT/classes.txt"

echo "[5/6] package + zipalign"
# add classes.dex into the linked apk
( cd "$OUT" && "$JAVA_HOME/bin/jar" uf base.apk classes.dex )
"$BT/zipalign" -f -p 4 "$OUT/base.apk" "$OUT/aligned.apk"

echo "[6/6] sign (v2/v3 only, no v1)"
if [ ! -f "$KEYSTORE" ]; then
  KS_PASS="${KS_PASS:-android}"
  echo "  no $KEYSTORE found: creating a NEW signing key (APKs signed with it cannot upgrade an install signed with another key)"
  keytool -genkeypair -keystore "$KEYSTORE" -storepass "$KS_PASS" -keypass "$KS_PASS" \
    -alias ec -keyalg EC -groupname secp256r1 -validity 10000 \
    -dname "CN=Guitar Tuner" >/dev/null 2>&1
fi
: "${KS_PASS:?set KS_PASS to the password of $KEYSTORE}"
export KS_PASS
"$BT/apksigner" sign \
  --ks "$KEYSTORE" --ks-pass env:KS_PASS --key-pass env:KS_PASS \
  --v1-signing-enabled false --v2-signing-enabled true --v3-signing-enabled true \
  --out "$OUT/guitar-tuner.apk" "$OUT/aligned.apk"

"$BT/apksigner" verify --print-certs "$OUT/guitar-tuner.apk" | head -4
echo "=== built: $OUT/guitar-tuner.apk ($(stat -c%s "$OUT/guitar-tuner.apk") bytes) ==="
