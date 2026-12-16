package com.brainforge.ui.screens.exercises

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.brainforge.data.BrainForgeRepository
import com.brainforge.data.UiSettings
import com.brainforge.domain.engines.DigitSpanEngine
import com.brainforge.domain.engines.DigitSpanStaircase
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SessionRecord
import com.brainforge.ui.theme.tabularNumbers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class DigitSpanPhase { SHOW, RECALL, CHECK }

private const val DIGIT_ON_MS = 800L
private const val DIGIT_OFF_MS = 300L
private const val DIGIT_CHECK_MS = 1400L

/**
 * Digit Span: digits appear one at a time (800ms on / 300ms off), then the
 * player types them back — forward, or reversed in Backward mode, checked
 * against the target with the correct sequence shown after a miss.
 */
@Composable
fun DigitSpanSession(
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
    val random = remember { Random(System.nanoTime()) }

    var started by remember { mutableStateOf(false) }
    var showQuit by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var backward by remember { mutableStateOf(false) }
    var loadedLevel by remember { mutableIntStateOf(4) }
    var staircase by remember { mutableStateOf<DigitSpanStaircase?>(null) }
    var sequence by remember { mutableStateOf<List<Int>>(emptyList()) }
    var recallTarget by remember { mutableStateOf<List<Int>>(emptyList()) }
    var phase by remember { mutableStateOf(DigitSpanPhase.SHOW) }
    var showPos by remember { mutableIntStateOf(0) }
    var digitOn by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<List<Int>>(emptyList()) }
    var nextAtMs by remember { mutableLongStateOf(0L) }
    var lastOk by remember { mutableStateOf(false) }
    var trialsCorrect by remember { mutableIntStateOf(0) }
    var trialsTotal by remember { mutableIntStateOf(0) }
    var startedAtMs by remember { mutableLongStateOf(0L) }

    fun startTrial(now: Long) {
        val stair = staircase ?: return
        val seq = DigitSpanEngine.sequence(stair.length, random)
        sequence = seq
        recallTarget = if (backward) DigitSpanEngine.backwardOf(seq) else seq
        picked = emptyList()
        showPos = 0
        digitOn = true
        phase = DigitSpanPhase.SHOW
        nextAtMs = now + DIGIT_ON_MS
    }

    fun finishSession() {
        if (finished) return
        val stair = staircase ?: return
        finished = true
        val record = SessionRecord(
            exercise = ExerciseId.DIGIT_SPAN,
            startedAtMs = startedAtMs,
            durationSec = (clock.freeze() / 1000.0).roundToInt(),
            level = stair.best,
            accuracy = if (trialsTotal > 0) {
                trialsCorrect.toFloat() / trialsTotal
            } else {
                0f
            },
            correct = trialsCorrect,
            total = trialsTotal,
            primaryMetricLabel = if (backward) "Backward span" else "Forward span",
            primaryMetricValue = stair.best.toDouble()
        )
        scope.launch { saveRecord(repository, record, onFinished) }
    }

    fun enterCheck() {
        if (phase != DigitSpanPhase.RECALL) return
        lastOk = picked == recallTarget
        phase = DigitSpanPhase.CHECK
        nextAtMs = System.currentTimeMillis() + DIGIT_CHECK_MS
        haptics(
            if (lastOk) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
        )
    }

    fun handleDeadline(now: Long) {
        when (phase) {
            DigitSpanPhase.SHOW -> {
                if (digitOn) {
                    digitOn = false
                    nextAtMs = now + DIGIT_OFF_MS
                } else if (showPos + 1 < sequence.size) {
                    showPos++
                    digitOn = true
                    nextAtMs = now + DIGIT_ON_MS
                } else {
                    phase = DigitSpanPhase.RECALL
                    picked = emptyList()
                }
            }
            DigitSpanPhase.CHECK -> {
                val stair = staircase ?: return
                trialsTotal++
                if (lastOk) trialsCorrect++
                stair.record(lastOk)
                if (stair.finished) {
                    finishSession()
                } else {
                    startTrial(now)
                }
            }
            DigitSpanPhase.RECALL -> Unit
        }
    }

    LaunchedEffect(Unit) {
        loadedLevel = repository.latestLevel(ExerciseId.DIGIT_SPAN)
    }

    LaunchedEffect(started) {
        if (!started) return@LaunchedEffect
        while (!finished) {
            if (!clock.paused && phase != DigitSpanPhase.RECALL) {
                val now = System.currentTimeMillis()
                if (nextAtMs > 0L && now >= nextAtMs) handleDeadline(now)
            }
            delay(30)
        }
    }

    BackHandler(enabled = started && !finished) { showQuit = true }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        if (clock.isRunning) clock.pause()
    }

    if (!started) {
        SessionIntro(
            exercise = ExerciseId.DIGIT_SPAN,
            howText = if (backward) {
                "Digits appear one at a time. Type them back in reverse order. " +
                    "Lengths grow while you're getting them right — two tries per length."
            } else {
                "Digits appear one at a time. Type them back in the same order. " +
                    "Lengths grow while you're getting them right — two tries per length."
            },
            honestyText = "Short-term span only — forward and backward. No IQ claim. " +
                "Evidence C+.",
            extra = {
                ForwardBackwardToggle(
                    backward = backward,
                    onBackwardChange = { backward = it }
                )
            },
            onStart = {
                startedAtMs = System.currentTimeMillis()
                clock.start(startedAtMs)
                staircase = DigitSpanStaircase(
                    if (backward) {
                        (loadedLevel - 1).coerceIn(2, 10)
                    } else {
                        loadedLevel.coerceIn(3, 10)
                    }
                )
                started = true
                startTrial(startedAtMs)
            },
            onQuit = onQuit,
            modifier = modifier
        )
        return
    }

    val stair = staircase
    val currentDigit = if (phase == DigitSpanPhase.SHOW && digitOn) {
        sequence.getOrNull(showPos)
    } else {
        null
    }
    val inputDisplay = (picked.map { it.toString() } +
        List(recallTarget.size - picked.size) { "_" }).joinToString(" ")

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SessionHeader(
                label = ExerciseId.DIGIT_SPAN.shortLabel,
                progressText = "Length ${stair?.length ?: loadedLevel} · " +
                    if (backward) "Backward" else "Forward",
                onPause = { clock.pause() },
                onQuitRequest = { showQuit = true }
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    when (phase) {
                        DigitSpanPhase.SHOW -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier.height(84.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = currentDigit?.toString() ?: "·",
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontSize = 72.sp,
                                        lineHeight = 76.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.semantics {
                                        contentDescription = currentDigit?.let {
                                            "Digit $it"
                                        } ?: "Digit hidden"
                                    }
                                )
                            }
                            Text(
                                text = "Hold it in mind…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        DigitSpanPhase.RECALL -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (backward) {
                                    "Type it backwards"
                                } else {
                                    "Type it back"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = inputDisplay,
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFeatureSettings = tabularNumbers
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.semantics {
                                    contentDescription = "You have entered ${picked.size} of " +
                                        "${recallTarget.size} digits"
                                }
                            )
                        }
                        DigitSpanPhase.CHECK -> Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = if (lastOk) "✓ Correct" else "Not quite",
                                style = MaterialTheme.typography.titleLarge,
                                color = if (lastOk) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                            Text(
                                text = "Target was ${recallTarget.joinToString("-")}",
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontFeatureSettings = tabularNumbers
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                textAlign = TextAlign.Center
                            )
                            if (!lastOk) {
                                Text(
                                    text = "You typed ${picked.joinToString("-")}",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontFeatureSettings = tabularNumbers
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            if (phase == DigitSpanPhase.RECALL) {
                ForgeNumpad(
                    onDigit = { digit ->
                        if (picked.size < recallTarget.size) {
                            picked = picked + digit
                            haptics(HapticFeedbackType.TextHandleMove)
                        }
                    },
                    onBackspace = {
                        if (picked.isNotEmpty()) picked = picked.dropLast(1)
                    },
                    enabled = !clock.paused
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (picked.isNotEmpty()) picked = picked.dropLast(1)
                        },
                        enabled = picked.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .height(60.dp)
                            .semantics { contentDescription = "Undo last digit" },
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(text = "Undo", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = { enterCheck() },
                        enabled = picked.size == recallTarget.size,
                        modifier = Modifier
                            .weight(1.4f)
                            .height(60.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(text = "Check", style = MaterialTheme.typography.labelLarge)
                    }
                }
            } else {
                Box(modifier = Modifier.heightIn(min = 48.dp))
            }
        }

        if (clock.paused && !finished) {
            PauseOverlay(onResume = {
                val shift = clock.resume()
                if (shift > 0) nextAtMs += shift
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
