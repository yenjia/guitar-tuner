#!/usr/bin/env bash
# Runs the pure-Java tests (pitch detection, noise rejection, translations) on a desktop JVM.
set -euo pipefail
cd "$(dirname "$0")"
[ -n "${TOOLCHAIN:-}" ] && export PATH="$TOOLCHAIN/jdk/bin:$PATH"
OUT=build/test; rm -rf "$OUT"; mkdir -p "$OUT"
javac -encoding UTF-8 -d "$OUT" src/com/meda/tuner/{PitchDetector,NoteTracker,I18n}.java test/*.java
for t in PitchTest NoiseTest I18nTest; do echo "== $t"; java -cp "$OUT" "$t"; done
