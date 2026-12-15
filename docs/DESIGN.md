# BrainForge — design

**One line:** an evidence-honest daily skill-practice app for one Android 11 phone —
open, practise 5 minutes of specific measurable skills, close, see exactly what improved.

Successor to BrainGym (science, failed product) and BrainScale (playable, broken
engineering). Flaw-by-flaw rationale: `FLAW-AUDIT.md`. Stack rationale: native
Kotlin + Jetpack Compose (smallest APK, precise timers, real haptics/notifications
on the Realme 5 Pro; Flutter/Capacitor engine/WebView tax buys nothing for a
single-device sideload).

## Platform & distribution

- Kotlin + Jetpack Compose (Material 3), single module, layered packages
  (`domain` pure Kotlin → `data` Room/DataStore → `ui` Compose). No Hilt/Koin:
  a manual `AppContainer` (brainscale lesson: purity theatre exiles risk to views).
- `minSdk 30` (Android 11 — the target phone), `targetSdk/compileSdk 35`,
  signed universal **APK** (AABs aren't sideloadable), R8 + resource shrink,
  no `INTERNET` permission, no native libs. Expected ≤ ~6 MB.
- Offline-first: Room (sessions, SRS items) + DataStore (settings). Versioned
  schema; signing key preserved across updates (keystore kept outside the repo).

## Exercises (6 core — breadth was BrainGym's failure)

Each: honest label, evidence grade, what it does *not* claim (BrainGym honesty-card
pattern, salvaged). Accuracy, speed and level always reported **separately**;
no composite score, no "brain age", no percentiles.

| # | Exercise | Honest claim | Grade | Adaptation |
|---|----------|--------------|-------|------------|
| 1 | Mental Math | Faster, more accurate mental arithmetic incl. untrained items of same types | A (skill) | Per-family mastery; promote ≥90% + latency target; interleaved ops after intro (Rohrer & Taylor) |
| 2 | Spaced Retrieval | Retain the words/facts you practise; learn list strategies | A (retention) | Expanding intervals 0→1→3→7→16→35 d; fail → relearn sooner; recall before reveal |
| 3 | Dual N-Back | Improve at N-back-like updating tasks. IQ/everyday claims: **not established** | C+ | ≥85% & FA≤15% → N+1, <70% → N−1 (cap 4); d′ + hits/FA/CR + RT scored separately |
| 4 | Corsi Span | Reproduce visuospatial sequences; may transfer to similar span tasks | C+ | Start 4; 3 trials/span; advance 2/3; stop 0/3; forward/backward separate |
| 5 | Visual Search (UFOV-style) | Locate/identify targets under time pressure | B−/C | 2-down/1-up staircase on display duration (80–900 ms); report threshold + accuracy |
| 6 | Digit Span | Auditory/visual short-term span, forward & backward | C+ | Start fwd 4 / bwd 3; 2 trials/length; advance ≥1/2; discontinue 0/2 |

Explicitly **not** included: PASAT as core (punishing, construct invalid on a phone —
see audit), Cryptogram (12-quote memorisation ceiling), Stroop/PVT/Tower/Sudoku/
anagram/RAT (binary/guessing or pool ceilings), any composite "Brain Score".

## Session & timing architecture (brainscale lesson, applied)

- Every exercise engine is a **pure Kotlin state machine** in `domain/`:
  `reduce(state, event)` with an injected seeded `Random` and explicit clock events.
  Generators, scoring, adaptation all unit-tested on the JVM.
- UI drives one frame loop (`LaunchedEffect` + `withFrameNanos`); engines never
  own timers. Pause on `ON_STOP`: deadlines shift by paused duration, partial
  block results saved immediately (no BrainGym-style end-only save).
- Block-end feedback for memory tasks (N-back/Corsi/Span/search); immediate
  feedback for Math/SRS (prevents error rehearsal). Errors trigger hints/relearning,
  never lost lives.

## Daily loop (the product BrainGym never built)

- **Onboarding (≤1 min):** pick daily minutes (3/5/10), weekly goal (default 5 of 7),
  reminder time anchored to a cue ("after breakfast"). First session produces a real
  win in <30 s, then calibrates silently; first 3 sessions labelled *familiarisation*,
  not baseline.
- **Today:** one full-width thumb-zone Start button → due SRS queue first (0–90 s),
  then today's two rotating drills (each skill ~2–3×/week, spaced not massed).
  Weekly-goal progress + "tomorrow's queue" preview. One tap to resume.
- **Habit rules (evidence-based, anti-Duolingo-shame):** weekly goal not brittle daily
  streak; 2 automatic freezes/week; longest run never erased; "never miss twice"
  recovery copy; planned rest counts. Streak day = **local** date.
- **Reminder:** WorkManager periodic + boot reschedule; in-context permission only;
  Realme autostart/battery guidance screen (the #1 real-world failure on this phone).
- **Summary (peak-end):** what improved at *fixed* level (median of last 3), retention
  % after 7 days for SRS, tomorrow's queue. Deliberately one orchestrated celebration.

## Progress & honesty

- Per-skill trends at fixed difficulty + retention view; "few sessions yet" until n≥3.
- "The honest part" screen: per-exercise card (trains / doesn't train / evidence /
  caveat) with DOI-linked claims — only claims this app makes, graded A–D.
- Monthly probe: novel-item Math set + fixed-level N-back/Corsi/Span, labelled
  "performance on this exercise", never a health measure. No percentiles, no brain age.

## UI/UX rules (mobile skills applied)

- Material 3, 3-tab bottom nav (Today / Progress / Settings); primary CTA ≥56 dp in
  the thumb zone; every target ≥48 dp; `sp` type with 200%-scale safety; tabular
  numbers for timers/scores; never colour-only correct/wrong (icon+text+haptic).
- Distinctive identity ("forge" = heat + calibration, not acid-green SaaS):
  ink `#0F1419`, surface `#171E26`, ember amber primary `#F5A524`, signal teal
  `#2DD4BF` (success only), danger `#F87171`, text `#E8EEF2` / muted `#93A5B5`.
  Manrope variable font (display + numbers), system sans body. Dark-first static
  schemes (dynamic colour needs API 31+; phone is Android 11) + Light/Dark/System setting.
- Motion: one success animation; honour reduced-motion (animator scale 0 + in-app
  toggle → crossfade). Haptics pooled from `LocalHapticFeedback`, throttled, off-switch.
  No blur/shadow stacks (Adreno 616 frame budget). Edge-to-edge via window insets.
- Accessibility: content descriptions, merged card semantics, live regions for
  goal/timer, ≥4.5:1 contrast, TalkBack labels on scores.

## Data & safety

- Tables: `sessions` (per-block: exercise, level, accuracy, primary metric+label,
  correct/total, duration, timestamp — real measured duration, never fabricated),
  `srs_items` (front/back, interval box, dueAt, lapses, lastResult),
  `daily_log` (local date, completed, freeze used).
- JSON export/import (validated, includes *everything* — BrainGym dropped check-ins),
  user-triggered only. No accounts, no network, uploaded nothing, retained nothing.
- Not medical advice; no disease/IQ claims anywhere in UI (FTC/Lumosity lesson).

## Verification (real, not drive.mjs theatre)

- JVM unit tests for every engine + SRS scheduler + goal/streak logic (local dates).
- `lint`, debug + release builds; install and drive on API 30 (Android 11) and
  API 35 emulators; screenshot review of every screen; release APK signed and
  attached to a private GitHub release for sideloading.

## Out of scope v1

Accounts/sync, social/leaderboards, PASAT/Cryptogram, widgets, iOS, Play Store.
