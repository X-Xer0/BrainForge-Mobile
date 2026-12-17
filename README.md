<h1 align="center">BrainForge-Mobile</h1>

<p align="center">An offline Android app with six short daily drills for practising specific memory and maths skills.</p>

---

[Quick start](#quick-start) · [What it does](#what-it-does) · [Project layout](#project-layout)

---

BrainForge is a daily "brain gym" for Android phones that runs fully offline:
no account, no ads, and no network permission, with all data kept on the
phone. It is for people who want a short daily practice routine and an honest
record of what changed in those specific tasks. It does not claim to raise IQ
or prevent dementia; see [docs/DESIGN.md](docs/DESIGN.md) for what it does and
does not claim.

## Quick start

Requires JDK 17 and the Android SDK (platform 35), for example via Android
Studio. Point Gradle at your SDK in `local.properties`, then build a debug APK
and run the unit tests:

```bash
echo "sdk.dir=$HOME/Android/sdk" > local.properties
./gradlew :app:assembleDebug
./gradlew testDebugUnitTest
```

The debug APK is produced by `:app:assembleDebug` under `app/build/outputs/`;
install it on a phone or emulator running Android 11 (API 30) or newer.

Gotcha: a signed release build (`:app:assembleRelease`) additionally needs
the signing keys (`signing.storeFile`, `signing.storePassword`,
`signing.keyAlias`, `signing.keyPassword`) in the git-ignored
`local.properties` file.

## What it does

Six drills, in a daily loop of due recalls plus two rotating drills (about
5 minutes), with a weekly goal of 5 of 7 days by default:

| Drill | What it practises |
|---|---|
| Mental Math | Arithmetic fluency and strategies |
| Spaced Retrieval | Retaining words and facts over days |
| Dual N-Back | Working-memory updating |
| Corsi Span | Visuospatial sequence memory |
| Visual Search | Spotting targets under time pressure |
| Digit Span | Forward and backward number span |

Data stays on the phone (Room database and DataStore settings), and Settings
can export a JSON backup that can be re-imported on a new phone. See
[docs/FLAW-AUDIT.md](docs/FLAW-AUDIT.md) for an audit of earlier attempts at
this idea.

## Project layout

```
BrainForge-Mobile/
├── app/src/main/java/com/brainforge/domain/  # drill engines and tests
├── app/src/main/java/com/brainforge/data/    # Room, DataStore, backup, reminders
├── app/src/main/java/com/brainforge/ui/      # Compose screens and theme
├── docs/          # design notes and audit
└── gradle/        # Gradle wrapper and version catalog
```
