# StenoDrop Android — MVP Design Spec

Date: 2026-07-14 · Status: Approved (customer-driven: "Android per download ka
option nahi hai") · Process: full SDLC + TDD

## Product

Same promise as desktop: pick audio files or a whole folder tree, every file
becomes a `.txt` transcript saved beside it (same SAF directory), fully
on-device, free, ~100 languages with first-class Urdu and one-toggle
translation to English. **Never render Urdu speech as Hindi/Devanagari** (see
Language guard below).

## Stack (decided)

- **Kotlin + Jetpack Compose**, minSdk 26, target latest stable.
- **whisper.cpp via JNI** (pattern from upstream `examples/whisper.android`),
  built with NDK; `ggml-small` model (~466 MB) downloaded on first run to app
  external files dir with progress + HTTP-status/size validation.
- Decode: **MediaExtractor + MediaCodec** → PCM 16 kHz mono float (resample
  in native or Kotlin) — no ffmpeg.
- Storage: **Storage Access Framework** — folder picked via
  `ACTION_OPEN_DOCUMENT_TREE`, persisted permission, recursive scan, `.txt`
  written into the same tree beside each source.
- Long work: **foreground service** with notification progress (required for
  multi-file batches; doze-safe).
- Distribution: **APK on GitHub Releases first** (immediate), Play Store
  listing later (review latency is external).

## Brand

Court-transcript identity: paper #FAF7F0 / sheet #FFFEFA / ink #17150F /
red #B3261E / dim #6E675C; Besley for display, Courier Prime-style mono
(bundled) for transcript text; numbered-line motifs; day/night themes
(follow system). Launcher icon: face-and-scribble mark (icon assets provided
in `brand/` — adaptive icon with #17150F background layer).

## Screens

1. **Setup** — model missing: explanation + Download button with progress
   (same validation rules as desktop: HTTP 200 + >400 MB).
2. **Home/Queue** — pick files / pick folder buttons, job list with per-row
   status (Queued → Transcribing → Done/Failed + saved filename), language
   picker (same 19 + auto), Translate-to-English toggle (default ON),
   settings persisted (DataStore).
3. **Transcript view** — tap a done row: full text, Copy, Share.

## Language guard (hard requirement)

When language = auto and translate = off, if a chunk's output is
majority-Devanagari (U+0900–U+097F), re-run that file with `-l ur` forced.
Unit-test the detector. (Whisper misdetecting Urdu as Hindi is the #1
user-facing failure for our audience.)

## TDD contract (tests first, all pure logic unit-tested on JVM)

- `ScanKtTest` — extension filter (21 ext), recursion over a fake
  DocumentFile tree, hidden skip, dedupe, sort
- `OutputNameTest` — txt-beside-source naming, `a.wav.txt` collision
  fallback, unicode (Urdu filename)
- `DevanagariGuardTest` — script-ratio detector thresholds
- `ModelValidationTest` — status/size rules
- `QueueReducerTest` — job state machine: sequential, failure continues,
  cancel clears queued only
- Instrumented (deferred to CI-with-emulator issue, not MVP gate):
  JNI transcribe of bundled jfk fixture

## Acceptance criteria (MVP = v0.1.0-android)

1. `./gradlew test` green on JVM; `./gradlew assembleRelease` produces a
   signed-with-debug-key APK in CI on every tag; APK attached to Release.
2. Fresh install → Setup screen → model downloads with visible progress →
   survives app background.
3. Pick a folder containing wav+mp3+m4a+junk → junk skipped, each audio file
   transcribed sequentially, `.txt` appears beside each source in the same
   folder, notification shows batch progress.
4. Urdu clip with translate ON → English text; translate OFF → Urdu script,
   never Devanagari (guard fires).
5. Language + translate settings persist across restarts.
6. Batch of 10 files completes with screen off (foreground service).

## Out of scope (MVP)

Play Store submission, recording/live mode, diarization, iOS (separate repo,
after Android ships), model size options.
