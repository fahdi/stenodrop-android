# StenoDrop for Android

Pick audio files or a whole folder tree, get a `.txt` transcript saved beside
each one — fully on-device, free, ~100 languages with first-class Urdu and a
one-toggle translation to English. Same promise as the [desktop app](https://github.com/fahdi/audio-transcribe),
now on Android.

Court-transcript identity, whisper.cpp running entirely on-device via JNI —
no audio ever leaves the phone.

## Features

- **Pick files or a folder** — Storage Access Framework, recursive scan,
  `.txt` written beside each source in the same folder tree.
- **Batch queue** — sequential processing with per-file status, survives the
  screen turning off (foreground service).
- **~100 languages, Urdu-first** — auto-detect or pick a language; a
  language guard forces a re-run with `-l ur` if Whisper misdetects Urdu
  speech as Hindi/Devanagari script (the #1 failure mode for this audience).
- **Translate to English** — one toggle, default on, persisted across
  restarts.
- **Fully offline after setup** — one-time ~466MB model download
  (`ggml-small`), then everything runs on-device.

## Download

Grab the latest APK from [Releases](https://github.com/fahdi/stenodrop-android/releases) —
look for `StenoDrop-<version>-android.apk`. Not on the Play Store (yet);
enable "install unknown apps" for your browser/file manager to sideload it.

## Stack

- Kotlin + Jetpack Compose, minSdk 26
- [whisper.cpp](https://github.com/ggerganov/whisper.cpp) via JNI (vendored
  as a git submodule, built with the NDK/CMake, following the upstream
  `examples/whisper.android` pattern)
- MediaExtractor + MediaCodec for decode (no ffmpeg)
- Storage Access Framework for folder/file access
- DataStore for settings persistence

See [docs/specs/2026-07-14-android-mvp-design.md](docs/specs/2026-07-14-android-mvp-design.md)
for the full design spec.

## Building from source

### Prerequisites

- JDK 17
- Android SDK with NDK 25.1.8937393 and CMake 3.22.1
- Git (for the whisper.cpp submodule)

### Setup

```bash
git clone --recurse-submodules https://github.com/fahdi/stenodrop-android.git
cd stenodrop-android

# Point Gradle at your Android SDK
echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties

export JAVA_HOME="/path/to/jdk-17"
```

If you already cloned without `--recurse-submodules`:

```bash
git submodule update --init --recursive
```

### Build & test

```bash
./gradlew test            # JVM unit tests (pure logic + JNI wrapper contract)
./gradlew assembleDebug    # debug APK, arm64-v8a + armeabi-v7a
./gradlew assembleRelease  # release APK, signed with the checked-in debug key
```

The release APK is signed with `app/debug.keystore` (checked into the repo)
so CI builds are reproducible. This app isn't on the Play Store, so a
debug-signed release build is fine for GitHub Releases distribution; revisit
before any Play Store submission.

## Project layout

```
app/       # Compose UI, pure business logic (scan, queue, guard, etc.), Android glue
whisper/   # :whisper library module — JNI bridge to whisper.cpp
third_party/whisper.cpp/  # git submodule, pinned to a release tag
docs/specs/               # design spec
```

## Testing philosophy

Pure logic (scan filtering, output naming, the Devanagari language guard,
model download validation, the queue state machine, PCM resample math, and
the whisper JNI wrapper's contract) is unit-tested on the JVM with fakes at
the JNI/Android-framework boundary — no emulator required for `./gradlew test`.
The one instrumented test that exercises the real JNI path against a bundled
audio fixture is marked `@Ignore` pending a dedicated CI-with-emulator job.

## License

No LICENSE file yet — matches the current state of the desktop
[audio-transcribe](https://github.com/fahdi/audio-transcribe) repo. Add one
before any public distribution beyond GitHub Releases.

---

Built by [@isupercoder](https://github.com/isupercoder)
