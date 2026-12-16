package com.brainforge.ui.screens.exercises

import android.media.AudioManager
import android.media.ToneGenerator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.brainforge.data.BrainForgeRepository
import com.brainforge.data.UiSettings
import com.brainforge.domain.engines.NBackEngine
import com.brainforge.domain.engines.NBackScore
import com.brainforge.domain.engines.NBackScoring
import com.brainforge.domain.engines.NBackSequence
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SessionRecord
import com.brainforge.ui.components.PrimaryCta
import com.brainforge.ui.components.SectionLabel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class NBackPhase { READY, STIMULUS, ISI, INTERMISSION, DONE }

private const val NBACK_PRACTICE_TRIALS = 6
private const val NBACK_MAIN_TRIALS = 26
private const val NBACK_DISPLAY_MS = 1800L
private const val NBACK_CYCLE_MS = 2500L
private const val NBACK_READY_MS = 900L

private val NBACK_DTMF_TONES = intArrayOf(
    ToneGenerator.TONE_DTMF_1,
    ToneGenerator.TONE_DTMF_2,
    ToneGenerator.TONE_DTMF_3,
    ToneGenerator.TONE_DTMF_4,
    ToneGenerator.TONE_DTMF_5,
    ToneGenerator.TONE_DTMF_6,
    ToneGenerator.TONE_DTMF_7,
    ToneGenerator.TONE_DTMF_8,
    ToneGenerator.TONE_DTMF_9
)

/**
 * Dual N-Back. A 6-trial 1-back practice with per-trial truth feedback,
 * then the main [n]-back block. Timing is deadline-driven (stimulus 1800ms,
 * ISI 700ms, 2500ms cycle) so pauses shift cleanly; block-end feedback only
 * in the main round. Optional position tone via [ToneGenerator].
 */
@Composable
fun NBackSession(
    repository: BrainForgeRepository,
    settings: UiSettings,
    onFinished: (Long) -> Unit,
    onQuit: () -> Unit,
    modifier: Modifier = Modifier
) {
    rememberKeepScreenOn()
    val scope = rememberCoroutineScope()
    val clock = rememberActiveClock()
    val haptics = rememberHaptics(settings.haptics)
    val settingsNow by rememberUpdatedState(settings)
    val random = remember { Random(System.nanoTime()) }

    val toneGenerator = remember {
        try {
            ToneGenerator(AudioManager.STREAM_MUSIC, 50)
        } catch (e: Exception) {
            null
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            try {
                toneGenerator?.release()
            } catch (e: Exception) {
                // Releasing an already-dead generator is harmless; ignore.
            }
        }
    }

    var started by remember { mutableStateOf(false) }
    var showQuit by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var n by remember { mutableIntStateOf(2) }
    var seq by remember { mutableStateOf<NBackSequence?>(null) }
    var isPractice by remember { mutableStateOf(true) }
    var phase by remember { mutableStateOf(NBackPhase.READY) }
    var trialIndex by remember { mutableIntStateOf(0) }
    var trialStartMs by remember { mutableLongStateOf(0L) }
    var nextAtMs by remember { mutableLongStateOf(0L) }
    var stimulusVisible by remember { mutableStateOf(false) }
    var positionPresses by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var soundPresses by remember { mutableStateOf<Set<Int>>(emptySet()) }
    var rtByIndex by remember { mutableStateOf<Map<Int, Long>>(emptyMap()) }
    var practiceFlash by remember { mutableStateOf<String?>(null) }
    var doneScore by remember { mutableStateOf<NBackScore?>(null) }
    var doneNextN by remember { mutableIntStateOf(2) }
    var startedAtMs by remember { mutableLongStateOf(0L) }

    fun playTone(position: Int) {
        if (!settingsNow.sound) return
        try {
            toneGenerator?.startTone(
                NBACK_DTMF_TONES[position.coerceIn(0, 8)],
                120
            )
        } catch (e: Exception) {
            // No audio output available; the visual grid still carries the task.
        }
    }

    fun practiceFeedbackText(index: Int): String {
        val current = seq ?: return ""
        val posTarget = index in current.positionTargets
        val sndTarget = index in current.soundTargets
        val posPressed = index in positionPresses
        val sndPressed = index in soundPresses
        val posText = when {
            posTarget && posPressed -> "Position ✓ — you got it"
            posTarget -> "Position was a match — missed"
            posPressed -> "Position wasn't a match — extra press"
            else -> "Position — no match"
        }
        val sndText = when {
            sndTarget && sndPressed -> "Letter ✓ — you got it"
            sndTarget -> "Letter was a match — missed"
            sndPressed -> "Letter wasn't a match — extra press"
            else -> "Letter — no match"
        }
        return "$posText\n$sndText"
    }

    fun enterDone() {
        val current = seq ?: return
        val score = NBackScoring.score(current, positionPresses, soundPresses, rtByIndex)
        doneScore = score
        doneNextN = NBackScoring.nextN(n, score)
        phase = NBackPhase.DONE
        stimulusVisible = false
        clock.freeze()
    }

    fun beginTrial(index: Int, now: Long) {
        val current = seq ?: return
        trialIndex = index
        trialStartMs = now
        phase = NBackPhase.STIMULUS
        stimulusVisible = true
        practiceFlash = null
        nextAtMs = now + NBACK_DISPLAY_MS
        current.trials.getOrNull(index)?.let { playTone(it.position) }
    }

    fun closeTrialWindow(now: Long) {
        val current = seq ?: return
        if (isPractice) {
            practiceFlash = practiceFeedbackText(trialIndex)
        }
        if (trialIndex + 1 < current.trials.size) {
            beginTrial(trialIndex + 1, now)
        } else if (isPractice) {
            phase = NBackPhase.INTERMISSION
            stimulusVisible = false
        } else {
            enterDone()
        }
    }

    fun handleDeadline(now: Long) {
        when (phase) {
            NBackPhase.READY -> beginTrial(trialIndex, now)
            NBackPhase.STIMULUS -> {
                stimulusVisible = false
                phase = NBackPhase.ISI
                nextAtMs = trialStartMs + NBACK_CYCLE_MS
            }
            NBackPhase.ISI -> closeTrialWindow(now)
            NBackPhase.INTERMISSION, NBackPhase.DONE -> Unit
        }
    }

    fun pressPosition() {
        if (phase != NBackPhase.STIMULUS && phase != NBackPhase.ISI) return
        if (clock.paused) return
        val index = trialIndex
        if (index < 0 || index in positionPresses) return
        positionPresses = positionPresses + index
        if (index !in rtByIndex) {
            rtByIndex = rtByIndex + (index to
                (System.currentTimeMillis() - trialStartMs).coerceAtLeast(0L))
        }
        haptics(HapticFeedbackType.TextHandleMove)
    }

    fun pressLetter() {
        if (phase != NBackPhase.STIMULUS && phase != NBackPhase.ISI) return
        if (clock.paused) return
        val index = trialIndex
        if (index < 0 || index in soundPresses) return
        soundPresses = soundPresses + index
        if (index !in rtByIndex) {
            rtByIndex = rtByIndex + (index to
                (System.currentTimeMillis() - trialStartMs).coerceAtLeast(0L))
        }
        haptics(HapticFeedbackType.TextHandleMove)
    }

    fun startMainRound() {
        val now = System.currentTimeMillis()
        seq = NBackEngine.generate(n, NBACK_MAIN_TRIALS, random)
        isPractice = false
        positionPresses = emptySet()
        soundPresses = emptySet()
        rtByIndex = emptyMap()
        practiceFlash = null
        trialIndex = 0
        phase = NBackPhase.READY
        stimulusVisible = false
        nextAtMs = now + NBACK_READY_MS
        haptics(HapticFeedbackType.TextHandleMove)
    }

    fun saveDoneSession() {
        if (finished) return
        val score = doneScore ?: return
        finished = true
        val hits = score.position.hits + score.sound.hits
        val targets = score.position.hits + score.position.misses +
            score.sound.hits + score.sound.misses
        val record = SessionRecord(
            exercise = ExerciseId.NBACK,
            startedAtMs = startedAtMs,
            durationSec = (clock.activeMs() / 1000.0).roundToInt(),
            level = n,
            accuracy = score.overallAccuracy,
            correct = hits,
            total = targets,
            primaryMetricLabel = "Overall accuracy",
            primaryMetricValue = score.overallAccuracy.toDouble() * 100.0
        )
        scope.launch { saveRecord(repository, record, onFinished) }
    }

    LaunchedEffect(Unit) {
        n = repository.latestLevel(ExerciseId.NBACK).coerceIn(1, 4)
    }

    LaunchedEffect(started) {
        if (!started) return@LaunchedEffect
        while (!finished) {
            if (!clock.paused) {
                val now = System.currentTimeMillis()
                if (phase != NBackPhase.INTERMISSION &&
                    phase != NBackPhase.DONE &&
                    nextAtMs > 0L && now >= nextAtMs
                ) {
                    handleDeadline(now)
                }
            }
            delay(35)
        }
    }

    BackHandler(enabled = started && !finished) { showQuit = true }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        if (clock.isRunning) clock.pause()
    }

    if (!started) {
        SessionIntro(
            exercise = ExerciseId.NBACK,
            howText = "A square jumps and a letter appears on every beat. Was the square in the " +
                "same place n steps ago? Was the letter the same n steps ago? Press Position " +
                "and/or Letter only for matches — both at once is fine. Six practice beats " +
                "come first, with feedback after each one.",
            honestyText = "Improves performance on N-back-like updating tasks. IQ or " +
                "everyday-memory benefits are not established. Evidence C+.",
            onStart = {
                startedAtMs = System.currentTimeMillis()
                clock.start(startedAtMs)
                seq = NBackEngine.generate(1, NBACK_PRACTICE_TRIALS, random)
                isPractice = true
                trialIndex = 0
                phase = NBackPhase.READY
                stimulusVisible = false
                nextAtMs = startedAtMs + NBACK_READY_MS
                started = true
            },
            onQuit = onQuit,
            modifier = modifier
        )
        return
    }

    val currentSeq = seq
    val currentTrial = currentSeq?.trials?.getOrNull(trialIndex)
    val totalTrials = currentSeq?.trials?.size ?: 0
    val windowOpen = (phase == NBackPhase.STIMULUS || phase == NBackPhase.ISI) && !clock.paused

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SessionHeader(
                label = ExerciseId.NBACK.shortLabel,
                progressText = when (phase) {
                    NBackPhase.INTERMISSION -> "Practice complete"
                    NBackPhase.DONE -> "Round complete"
                    else -> if (isPractice) {
                        "Practice · trial ${trialIndex + 1} of $totalTrials"
                    } else {
                        "N=$n · trial ${trialIndex + 1} of $totalTrials"
                    }
                },
                onPause = { clock.pause() },
                onQuitRequest = { showQuit = true }
            )

            when (phase) {
                NBackPhase.INTERMISSION -> {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            SectionLabel(text = "Practice done")
                            Text(
                                text = "In the main round, matches count $n steps back.",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Press only for a real match. No feedback until the " +
                                    "block ends — trust your first read.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    PrimaryCta(text = "Start main round", onClick = { startMainRound() })
                }

                NBackPhase.DONE -> {
                    val score = doneScore
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            SectionLabel(text = "Main round complete")
                            if (score != null) {
                                val hits = score.position.hits + score.sound.hits
                                val targets = score.position.hits + score.position.misses +
                                    score.sound.hits + score.sound.misses
                                Text(
                                    text = "${Math.round(score.overallAccuracy * 100f)}% overall",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = "$hits of $targets matches caught · " +
                                        "${score.totalFalseAlarms} false alarms",
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                score.meanHitRtMs?.let { meanRt ->
                                    Text(
                                        text = "Mean hit response $meanRt ms",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            Text(
                                text = when {
                                    doneNextN > n -> "Next session steps up to N=$doneNextN."
                                    doneNextN < n -> "Next session steps back to N=$doneNextN."
                                    else -> "Next session stays at N=$n."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    PrimaryCta(text = "See results", onClick = { saveDoneSession() })
                }

                else -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            NBackGrid(
                                highlightPosition = if (stimulusVisible) {
                                    currentTrial?.position
                                } else {
                                    null
                                }
                            )
                            Box(
                                modifier = Modifier.height(32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (stimulusVisible) {
                                        currentTrial?.letter?.toString() ?: ""
                                    } else {
                                        "·"
                                    },
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isPractice) {
                            Text(
                                text = practiceFlash ?: if (phase == NBackPhase.READY) {
                                    "Get ready…"
                                } else {
                                    ""
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.secondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NBackPressButton(
                            text = "Position",
                            pressed = trialIndex in positionPresses,
                            enabled = windowOpen && trialIndex !in positionPresses,
                            modifier = Modifier.weight(1f),
                            onClick = { pressPosition() }
                        )
                        NBackPressButton(
                            text = "Letter",
                            pressed = trialIndex in soundPresses,
                            enabled = windowOpen && trialIndex !in soundPresses,
                            modifier = Modifier.weight(1f),
                            onClick = { pressLetter() }
                        )
                    }
                }
            }
        }

        if (clock.paused && !finished) {
            PauseOverlay(onResume = {
                val shift = clock.resume()
                if (shift > 0) {
                    nextAtMs += shift
                    trialStartMs += shift
                }
            })
        }
        if (showQuit) {
            QuitConfirmDialog(
                message = DefaultQuitMessage,
                onDismiss = { showQuit = false },
                onConfirm = {
                    showQuit = false
                    onQuit()
                }
            )
        }
    }
}

@Composable
private fun NBackGrid(
    highlightPosition: Int?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        for (row in 0..2) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (col in 0..2) {
                    val index = row * 3 + col
                    val highlighted = index == highlightPosition
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (highlighted) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                }
                            )
                            .semantics {
                                contentDescription = if (highlighted) {
                                    "Highlighted square"
                                } else {
                                    "Square ${index + 1}"
                                }
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun NBackPressButton(
    text: String,
    pressed: Boolean,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .height(64.dp)
            .semantics {
                contentDescription = if (pressed) {
                    "$text already pressed"
                } else {
                    "Press $text if it matches"
                }
            },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            disabledContainerColor = if (pressed) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f)
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            },
            disabledContentColor = if (pressed) {
                MaterialTheme.colorScheme.onSecondary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    ) {
        Text(
            text = if (pressed) "✓ $text" else text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}
