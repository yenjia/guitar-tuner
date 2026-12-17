# Guitar Tuner

A lightweight, minimal Android guitar tuner aimed at beginners. Pluck a string and it shows **which tuning peg on the headstock to turn**, and whether to tighten or loosen it.

![Screenshots](docs/screenshots.png)

**Download:** [`release/GuitarTuner-v1.2.apk`](release/GuitarTuner-v1.2.apk) (≈33 KB, Android 7.0+), also attached to the [v1.2 release](../../releases/tag/v1.2).

## Features

- **Automatic string detection (AUTO):** pluck any open string (standard E A D G B E) and the matching peg on a 3+3 headstock lights up.
- **Clear direction:** a needle in cents plus a plain hint such as "Too low ↑ Tighten the A peg"; green when within ±10 cents. Strings you've tuned get a ✓.
- **Manual mode:** tap a peg to lock the tuner to that string.
- **Noise rejection:** a note must be clearly louder than the room, steady in pitch for ~0.2 s, and near a guitar string. Sounds that never fade (fans, hum) are ignored, so speech and background noise rarely move the needle.
- **11 languages, switchable in-app:** English, 繁體中文, 简体中文, 日本語, 한국어, Español, Français, Deutsch, Português, Italiano, Русский.
- **Tiny and dependency-free:** plain Android framework (no AndroidX, no Gradle); the whole UI is drawn on one Canvas.

The app only needs the microphone permission, which it requests at runtime. Audio never leaves the phone.

## How it works

| File | Role |
|---|---|
| `PitchDetector.java` | YIN pitch detection with parabolic interpolation (44.1 kHz, 4096-sample window) |
| `NoteTracker.java` | Adaptive noise floor, note confirmation, string selection, smoothing, in-tune hysteresis |
| `TunerView.java` | Gauge, status line and headstock, drawn on a Canvas |
| `MainActivity.java` | Permission flow, `AudioRecord` thread, guarded startup |
| `I18n.java` | In-app strings for all languages |

It uses the stock `Theme.Material.NoActionBar` theme, which every Android device has (vendor `DeviceDefault` themes can crash on some phones), and `onCreate` falls back to an error view instead of crashing.

## Build

Requirements: JDK 17+, Android SDK **build-tools 35.0.0** and **platforms/android-35**.

```sh
export ANDROID_HOME=~/Android/Sdk          # or: export TOOLCHAIN=/path/with/{jdk,android-15,android-35}
./build.sh                                  # -> build/guitar-tuner.apk
./test.sh                                   # pitch / noise-rejection / translation tests on the JVM
```

`build.sh` signs with `keystore.jks` (password from `KS_PASS`). If there is no keystore it creates a new key, so your builds won't upgrade over the published APK; uninstall it first.

## 中文簡介

給初學者的輕量吉他調音器：撥弦後自動辨識是哪一根弦，在琴頭圖上標出要轉的旋鈕，並提示「轉緊／放鬆」。±10 音分內顯示綠色「準了」。App 內可切換 11 種語言。
