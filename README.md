# BrainForge

An evidence-honest daily brain-gym for Android — built for a Realme 5 Pro
(Android 11, Snapdragon 712), installable as a single sideloaded APK, fully
offline, no account, no ads, no network permission.

> Practice improves the tasks you practise. BrainForge trains six specific,
> measurable skills and shows you exactly what changed — it does **not** claim
> to raise IQ, prevent dementia, or give you a "brain age". See
> [`docs/DESIGN.md`](docs/DESIGN.md) and the in-app *Honest part* screen.

## The six drills

| Drill | What it practises | Honest evidence |
|---|---|---|
| Mental Math | Arithmetic fluency & strategies | Strong for the skill itself |
| Spaced Retrieval | Retaining words/facts over days | Strong (spacing + retrieval practice) |
| Dual N-Back | Working-memory updating, N-back-like tasks | Contested beyond the task itself |
| Corsi Span | Visuospatial sequence memory | Task-specific |
| Visual Search | Spotting targets under time pressure | Task-specific, older-adult evidence |
| Digit Span | Forward/backward number span | Task-specific |

Daily loop: open → due recalls + two rotating drills (≈5 min) → close.
Weekly goal (default 5 of 7 days) with automatic freezes — never a brittle
streak reset to zero.

## Install on the phone

1. Download `brainforge-release.apk` from the GitHub release (or build it below).
2. On the phone: allow *Install via unknown apps* for your browser/files app.
3. Open the APK → Install.
4. In system Settings → Apps → BrainForge, enable **Autostart** and set battery
   to **Unrestricted** (Realme UI kills background apps otherwise, which would
   break the daily reminder).

Your data stays on the phone. Settings → Export backup saves everything to a
JSON file you can re-import on a new phone.

## Build from source

Requirements: JDK 17, Android SDK platform 35 + build-tools 35.

```bash
export JAVA_HOME=/usr/lib/jvm/java-17-openjdk
export ANDROID_HOME=$HOME/Android/sdk   # adjust to your SDK
echo "sdk.dir=$ANDROID_HOME" > local.properties

./gradlew testDebugUnitTest      # domain engine tests
./gradlew :app:assembleRelease   # signed release APK (needs signing config, see below)
./gradlew :app:assembleDebug     # unsigned debug APK
```

Release signing is configured via `local.properties` keys
(`signing.storeFile`, `signing.storePassword`, `signing.keyAlias`,
`signing.keyPassword`) — that file is git-ignored. **Keep the release keystore
backed up**: updates must be signed with the same key or Android forces an
uninstall (losing local data).

## Project layout

```
app/src/main/java/com/brainforge/
  domain/   pure-Kotlin engines: math, n-back, corsi, digit span,
            visual search, spaced-retrieval scheduler, goal math + tests
  data/     Room (sessions, SRS items, daily log), DataStore settings,
            JSON backup, WorkManager daily reminder
  ui/       Material 3 / Jetpack Compose screens + theme
docs/       FLAW-AUDIT.md (what was wrong with the two predecessor projects),
            DESIGN.md (spec, evidence grades, non-goals)
```

## Background

BrainForge replaces two earlier attempts at the same idea — *BrainGym*
(excellent evidence research, friction-heavy web product) and *BrainScale*
(playable web replica, broken timers and fabricated stats). The forensic audit
of both, and what was salvaged, is in [`docs/FLAW-AUDIT.md`](docs/FLAW-AUDIT.md).

Not medical advice. If you have concerns about memory or cognition, see a clinician.
