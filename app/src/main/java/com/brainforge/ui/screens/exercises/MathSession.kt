package com.brainforge.ui.screens.exercises

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.brainforge.data.BrainForgeRepository
import com.brainforge.data.UiSettings
import com.brainforge.domain.engines.MathEngine
import com.brainforge.domain.engines.MathMastery
import com.brainforge.domain.engines.MathProblem
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SessionRecord
import com.brainforge.ui.components.PrimaryCta
import com.brainforge.ui.theme.tabularNumbers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class MathFeedback { NONE, CORRECT, WRONG }

private const val MATH_BLOCK_SIZE = 12

/**
 * Mental Math: 12 problems, typed in on the forge numpad. Correct answers
 * flash teal and advance; misses show the strategy hint and the correct
 * answer, then wait for a Next tap (errors teach, never punish).
 */
@Composable
fun MathSession(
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
    val mastery = remember { MathMastery() }

    var started by remember { mutableStateOf(false) }
    var showQuit by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var tier by remember { mutableIntStateOf(1) }
    var problemIndex by remember { mutableIntStateOf(0) }
    var correctCount by remember { mutableIntStateOf(0) }
    var problem by remember { mutableStateOf<MathProblem?>(null) }
    var input by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf(MathFeedback.NONE) }
    var problemShownAtMs by remember { mutableLongStateOf(0L) }
    var startedAtMs by remember { mutableLongStateOf(0L) }

    fun nextProblem() {
        val family = MathEngine.pickFamily(
            mastery = mastery,
            random = random,
            interleaved = problemIndex >= 3
        )
        problem = MathEngine.generate(family, tier, random)
        input = ""
        feedback = MathFeedback.NONE
        problemShownAtMs = System.currentTimeMillis()
    }

    fun finishSession() {
        if (finished) return
        finished = true
        val activeMs = clock.freeze()
        val record = SessionRecord(
            exercise = ExerciseId.MATH,
            startedAtMs = startedAtMs,
            durationSec = (activeMs / 1000.0).roundToInt(),
            level = tier,
            accuracy = correctCount / MATH_BLOCK_SIZE.toFloat(),
            correct = correctCount,
            total = MATH_BLOCK_SIZE,
            primaryMetricLabel = "Correct / min",
            primaryMetricValue = if (activeMs > 0) {
                correctCount * 60_000.0 / activeMs.toDouble()
            } else {
                0.0
            }
        )
        scope.launch { saveRecord(repository, record, onFinished) }
    }

    fun advanceAfterAnswer() {
        if (problemIndex >= MATH_BLOCK_SIZE - 1) {
            finishSession()
        } else {
            problemIndex++
            nextProblem()
        }
    }

    fun submit() {
        val current = problem ?: return
        if (feedback != MathFeedback.NONE) return
        val answer = input.toIntOrNull() ?: return
        val latencyMs = (System.currentTimeMillis() - problemShownAtMs).coerceAtLeast(0L)
        val isCorrect = answer == current.answer
        mastery.record(current.family, isCorrect, latencyMs)
        haptics(HapticFeedbackType.TextHandleMove)
        if (isCorrect) {
            correctCount++
            feedback = MathFeedback.CORRECT
            scope.launch {
                delay(500)
                while (clock.paused && isActive) delay(50)
                if (!finished) advanceAfterAnswer()
            }
        } else {
            feedback = MathFeedback.WRONG
        }
    }

    LaunchedEffect(Unit) {
        tier = repository.latestLevel(ExerciseId.MATH).coerceIn(1, 3)
    }

    LaunchedEffect(started) {
        if (started) nextProblem()
    }

    BackHandler(enabled = started && !finished) { showQuit = true }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        if (clock.isRunning) clock.pause()
    }

    if (!started) {
        SessionIntro(
            exercise = ExerciseId.MATH,
            howText = "Solve each problem, type your answer with the pad, then tap Submit. " +
                "Mixed operations join after the first few problems. After a miss you get a " +
                "hint and the correct answer — no lives lost, just tap Next.",
            honestyText = "Trains mental arithmetic on these problem types. Evidence A for the " +
                "practised skill; it makes no IQ claim.",
            onStart = {
                startedAtMs = System.currentTimeMillis()
                clock.start(startedAtMs)
                started = true
            },
            onQuit = onQuit,
            modifier = modifier
        )
        return
    }

    val currentProblem = problem
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SessionHeader(
                label = ExerciseId.MATH.shortLabel,
                progressText = "Problem ${problemIndex + 1} of $MATH_BLOCK_SIZE · $correctCount correct",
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
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = currentProblem?.text ?: "…",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Box(
                            modifier = Modifier.heightIn(min = 36.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = input.ifEmpty { "?" },
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFeatureSettings = tabularNumbers
                                ),
                                color = if (input.isEmpty()) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                },
                                textAlign = TextAlign.Center,
                                modifier = Modifier.semantics {
                                    contentDescription =
                                        if (input.isEmpty()) "No answer typed yet" else "Your answer is $input"
                                }
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.heightIn(min = 52.dp), contentAlignment = Alignment.Center) {
                when (feedback) {
                    MathFeedback.CORRECT -> Text(
                        text = "✓ Correct",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    MathFeedback.WRONG -> Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Answer was ${currentProblem?.answer ?: "—"}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = currentProblem?.hint ?: "",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                    MathFeedback.NONE -> Text(
                        text = "Type your answer, then Submit.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ForgeNumpad(
                onDigit = { digit ->
                    if (feedback == MathFeedback.NONE && input.length < 6) {
                        input += digit.toString()
                    }
                },
                onBackspace = {
                    if (feedback == MathFeedback.NONE) {
                        input = input.dropLast(1).let { if (it == "-") "" else it }
                    }
                },
                onNegate = {
                    if (feedback == MathFeedback.NONE) {
                        input = if (input.startsWith("-")) input.drop(1) else "-$input"
                    }
                },
                enabled = feedback == MathFeedback.NONE
            )

            if (feedback == MathFeedback.WRONG) {
                PrimaryCta(text = "Next", onClick = { advanceAfterAnswer() })
            } else {
                PrimaryCta(
                    text = "Submit",
                    onClick = { submit() },
                    enabled = feedback == MathFeedback.NONE && input.toIntOrNull() != null
                )
            }
        }

        if (clock.paused && !finished) {
            PauseOverlay(onResume = {
                val shift = clock.resume()
                if (shift > 0) problemShownAtMs += shift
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
