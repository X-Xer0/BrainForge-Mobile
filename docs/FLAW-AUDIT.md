# BrainForge flaw audit — what was wrong with BrainGym and BrainScale

Forensic read of both predecessor projects (Dec 2026), distilled. Every flaw maps to a
BrainForge fix (right column of the design doc). File evidence in the originals:
BrainGym (`/home/xer0/BrainGym`), BrainScale (`/home/xer0/brainscale`).

## 0. What you actually asked for (the union aim)

From BrainGym's `CHARTER.md`: a measured, evidence-graded daily system for training
*specific* cognitive capacities — progressive overload, spacing, recovery, honest
transfer claims ("train capacities, not the brain"), open → practise → see exactly
what improved. BrainScale's `AGENTS.md` narrowed that to "exact replica of
BrainScale.net". The dissatisfaction is understandable: neither delivered the daily
practise loop the charter describes.

## 1. BrainGym flaws (science succeeded, product failed)

**Product/UX**
- ~10 taps before the first trial: onboarding → readiness sliders → session list →
  start block → undismissable modal → intro → start → 3×700 ms countdown → trials.
- Onboarding lies: promises a 12-minute baseline next; actually lands on Today.
  Hero claim "test a task you did not practise" is false as built.
- No daily loop worth returning to: no reminders, no resume/autosave, no catch-up
  (miss Monday and the calendar just moves on), no 5-minute mode.
- Phone-hostile: 28 px difficulty buttons, 11 filter chips, mobile keyboards
  mid-test, colour-only encoding, no vibration, tones die without AudioContext.resume.
- Sessions lost on reload/call/screen-lock (saved only at final "Save session");
  quit discards completed sets; `setTimeout` throttling corrupts reaction times.

**Science (implementation contradicts its own charter)**
- Assessment reuses *trained* tasks as the primary outcome — violating its own
  battery spec ("primary test is never the training task"). No parallel forms,
  no RCI/MDC; raw ±points shown green/red.
- Invented, undisclosed psychometrics: readiness weights 45/30/25, per-engine
  score recipes (PVT 65/35…) shown as a bare number.
- Cross-exercise averaging of incompatible scales into one "Average score";
  personal bests compared across levels.
- Evidence grades in-app carry no claim IDs/DOIs; library cherry-picks 3 rows/module.
- Paired Associates tests *immediately* — no delay, no spacing engine anywhere,
  despite spacing being its #1 A-grade lever. The curriculum's Tier-1 levers
  (sleep, aerobic exercise, spaced vocabulary, mnemonics) have no app exercises.

**Technical / content**
- Broken engines: Anagram empty word pool at Lv7–10 (bank maxes at 6 letters);
  Digit Span stop-rule unreachable (resets every trial); PVT anticipation unpenalised.
- Tiny memorisable pools: Remote Associates 21 items, Anagram 65 words, Paired
  Associates 56 nouns with a duplicated word (prompt can equal answer).
- 5 of 16 exercises never in the program; track/goal selection is theatre
  (stored, never read); 19-week plan is one template repeated; "Complete" phase unreachable.
- localStorage-only; check-ins silently excluded from export/import backups.
- 12 Radix packages + Recharts (387 KB chunk) + Zod for a single-user local app.
  13 of 16 engines have zero component tests; e2e plays no set to completion.
- Research:playable ratio ≈ 10,300 : 3,960 lines. Blueprint deferred, then app
  shipped 48 h after the charter anyway — pilot phase skipped. `.github/workflows/` empty.

## 2. BrainScale flaws (playable prototype, verification theatre)

**Broken mechanics (verified by reading)**
- Dual N-Back/PASAT: stimulus timer *resets on every input* and replays audio —
  pressing a match grants a fresh full window (effect deps include pressed state).
- N-Back "Next Round" uses stale N (closure over old level).
- CWM adaptation computed but never applied; single-set rule can never fire.
- Memory Span failures never recorded (accuracy always 100 in stats).
- Mental Math records stale counters; displayed score ≠ recorded score.
- Corsi/Memory Span intervals leak on unmount (refs never assigned).
- Dead voice-rate setting; difficulty initialised from *highest* level (practise
  settings discarded); PASAT keyboard can't enter sums ≥10; voice-off +
  audio-only makes stimuli invisible/unjudgeable.

**Fabricated metrics**
- Durations invented per view (`span×6`s…); Corsi accuracy = span/9;
  Cryptogram accuracy always 100; sessions seeded at Level 2–3 before any play.
- No README/LICENSE/attribution; `make setup` copies `node_modules` from a
  hardcoded sibling path instead of installing from the lockfile.

**Science validity**
- N-Back accuracy = hits/targets only (correct rejections ignored, ~70% of trials);
  thresholds swing on ~6 events; no d′, no RT.
- N-Back generator exploitable: non-matches are deterministically `prev+1`;
  position leaked acoustically via pitch.
- PASAT shows the digit visually (defeats auditory construct) + 17-button visual
  search inside the pace window; non-responses scored at full ISI.
- CWM: untimed processing allows rehearsal, dual-coded storage, immediate tones,
  12-item bank reused. Corsi lenient 1-of-2 staircase inflates span.
- Math auto-submits by input length; Level 5 ignores chosen operation.

**UX / motivation / technical**
- 28–36 px touch targets; header overflows at 360 px; clickable divs (no buttons);
  zero `aria-*`; no pause/`visibilitychange` anywhere; no onboarding (tutorials
  for only 2 of 7); almost no game feel (tones + scale-95 only).
- No progression system, no charts (recharts installed, unused), streak by **UTC
  date**, silently resets, no freezes/reminders/recovery path.
- Verification theatre: `drive.mjs` never launches the app (`perf` returns a
  hardcoded number); `make verify-full` cannot pass (no Playwright config/specs);
  recon docs claim features that don't exist. Domain purity kept generators pure
  but exiled every timer/state machine into untested views.
- No PWA/manifest/ServiceWorker despite "local-first" branding; export without import.

## 3. Shared failure pattern

1. **Scope inverted**: research apparatus / replica fidelity first, daily-practise
   loop never. 9 pages of gym bureaucracy (BrainGym) or a card grid with no
   reason to return tomorrow (BrainScale).
2. **Score theatre**: opaque composites, fabricated durations, best-level-as-difficulty.
3. **No spacing engine** in either — the single most robust learning principle unused.
4. **Web apps on a phone requirement**: throttled timers, tiny targets, no haptics,
   no notifications, fragile persistence — wrong medium for timed cognitive tasks.
5. **Verification that certifies mocks** instead of playing the product.

## 4. What BrainForge salvages

- BrainGym: honesty-card pattern per exercise, claim-ledger discipline (only for
  claims the app makes), criterion progression, deload idea, battery *principles*.
- BrainScale: Corsi staircase shape, CWM generators, cryptogram excluded (memorisation
  ceiling), span transforms, profile math shape — all rebuilt on tested state machines.
- Cut: 16-exercise breadth, 19-week static plan, track theatre, composite scores,
  streak-zero-reset, PASAT-as-core, mock drivers, multi-package purity rules.
