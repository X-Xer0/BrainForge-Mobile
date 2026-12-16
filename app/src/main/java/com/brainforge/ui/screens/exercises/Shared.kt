package com.brainforge.ui.screens.exercises

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.brainforge.data.BrainForgeRepository
import com.brainforge.data.UiSettings
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SessionRecord
import com.brainforge.ui.components.PrimaryCta
import com.brainforge.ui.components.SectionLabel
import com.brainforge.ui.theme.tabularNumbers
import java.time.LocalDate

/** Default quit-dialog copy (Retrieval overrides it: graded items are already saved). */
internal const val DefaultQuitMessage =
    "Block progress isn't saved until the block finishes, so quitting now loses this block's progress."

/**
 * Wall-clock helper for pause-correct session timing.
 *
 * Pattern used by every exercise screen:
 * ```
 * val clock = remember { ActiveClock() }
 * LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { if (clock.isRunning) clock.pause() }
 * // tick loops: if (!clock.paused && now >= deadlineMs) advance()
 * PauseOverlay(onResume = {
 *     val shift = clock.resume()
 *     deadlineMs += shift       // shift every active deadline...
 *     trialStartMs += shift     // ...and every trial-start / shown-at timestamp
 * })
 * ```
 * [activeMs] excludes paused spans; use it for `durationSec` so a
 * backgrounded phone never inflates a session's measured time.
 */
class ActiveClock {
    var paused by mutableStateOf(false)
        private set

    private var running: Boolean = false
    private var segmentStartMs: Long = 0L
    private var accumulatedMs: Long = 0L
    private var pausedAtMs: Long = 0L

    val isRunning: Boolean get() = running

    fun start(nowMs: Long = System.currentTimeMillis()) {
        running = true
        paused = false
        segmentStartMs = nowMs
        accumulatedMs = 0L
        pausedAtMs = 0L
    }

    fun pause(nowMs: Long = System.currentTimeMillis()) {
        if (!running || paused) return
        accumulatedMs += (nowMs - segmentStartMs).coerceAtLeast(0L)
        pausedAtMs = nowMs
        paused = true
    }

    /**
     * Ends the pause. Returns the paused span in ms — callers add it to every
     * active wall-clock deadline and trial-start timestamp so the paused
     * span is invisible to the exercise timing.
     */
    fun resume(nowMs: Long = System.currentTimeMillis()): Long {
        if (!paused) return 0L
        val shiftMs = (nowMs - pausedAtMs).coerceAtLeast(0L)
        segmentStartMs = nowMs
        paused = false
        pausedAtMs = 0L
        return shiftMs
    }

    fun activeMs(nowMs: Long = System.currentTimeMillis()): Long =
        if (!running || paused) {
            accumulatedMs
        } else {
            accumulatedMs + (nowMs - segmentStartMs).coerceAtLeast(0L)
        }

    /** Stops the clock and returns total active ms. Call when the block ends. */
    fun freeze(nowMs: Long = System.currentTimeMillis()): Long {
        val totalMs = activeMs(nowMs)
        accumulatedMs = totalMs
        running = false
        segmentStartMs = 0L
        return totalMs
    }
}

@Composable
fun rememberActiveClock(): ActiveClock = remember { ActiveClock() }

/**
 * Saves [record], marks today completed, then reports the new session id
 * (or -1 if persistence failed, which the summary screen handles as
 * "no session to show"). Call from a coroutine scope:
 * `scope.launch { saveRecord(repo, record, onFinished) }`.
 */
internal suspend fun saveRecord(
    repo: BrainForgeRepository,
    record: SessionRecord,
    onFinished: (Long) -> Unit
) {
    val id = try {
        val savedId = repo.saveSession(record)
        repo.markDay(LocalDate.now().toEpochDay(), completed = true, freezeUsed = false)
        savedId
    } catch (e: Exception) {
        -1L
    }
    onFinished(id)
}

/** Keeps the screen on while the session composable is in the tree. */
@Composable
fun rememberKeepScreenOn() {
    val context = LocalContext.current
    DisposableEffect(Unit) {
        val window = findActivity(context)?.window
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
}

private tailrec fun findActivity(context: Context): Activity? = when (context) {
    is Activity -> context
    is ContextWrapper -> findActivity(context.baseContext)
    else -> null
}

/** Haptic tap helper, gated by the user's haptics setting. */
@Composable
fun rememberHaptics(enabled: Boolean): (HapticFeedbackType) -> Unit {
    val hapticFeedback = LocalHapticFeedback.current
    val enabledNow by rememberUpdatedState(enabled)
    return remember(hapticFeedback) {
        { type: HapticFeedbackType ->
            if (enabledNow) hapticFeedback.performHapticFeedback(type)
        }
    }
}

/** Routes [exerciseId] to its session screen. */
@Composable
fun ExerciseSessionRoute(
    exerciseId: ExerciseId,
    repository: BrainForgeRepository,
    settings: UiSettings,
    onFinished: (Long) -> Unit,
    onQuit: () -> Unit,
    modifier: Modifier = Modifier
) {
    when (exerciseId) {
        ExerciseId.MATH -> MathSession(repository, settings, onFinished, onQuit, modifier)
        ExerciseId.RETRIEVAL -> RetrievalSession(repository, settings, onFinished, onQuit, modifier)
        ExerciseId.NBACK -> NBackSession(repository, settings, onFinished, onQuit, modifier)
        ExerciseId.CORSI -> CorsiSession(repository, settings, onFinished, onQuit, modifier)
        ExerciseId.VISUAL_SEARCH -> VisualSearchSession(repository, settings, onFinished, onQuit, modifier)
        ExerciseId.DIGIT_SPAN -> DigitSpanSession(repository, settings, onFinished, onQuit, modifier)
    }
}

/**
 * First screen of every exercise: label, title, how-to card, honesty line,
 * an optional [extra] slot (mode toggles) and the full-width 60dp Start CTA
 * pinned in the thumb zone. One tap on Start begins trial 1 — no extra
 * countdown modals.
 */
@Composable
fun SessionIntro(
    exercise: ExerciseId,
    howText: String,
    honestyText: String,
    extra: @Composable () -> Unit = {},
    onStart: () -> Unit,
    onQuit: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel(text = exercise.shortLabel)
                Text(
                    text = exercise.label,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = exercise.tagline,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SectionLabel(text = "How it works")
                    Text(
                        text = howText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            extra()
            Text(
                text = honestyText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        PrimaryCta(text = "Start", onClick = onStart)
        if (onQuit != null) {
            TextButton(
                onClick = onQuit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Quit without starting" }
            ) {
                Text(text = "Quit", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Top bar of a playing session: exercise label, tabular progress, Pause / Quit. */
@Composable
fun SessionHeader(
    label: String,
    progressText: String,
    onPause: () -> Unit,
    onQuitRequest: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            SectionLabel(text = label)
            Text(
                text = progressText,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFeatureSettings = tabularNumbers
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        TextButton(
            onClick = onPause,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .semantics { contentDescription = "Pause session" }
        ) {
            Text(text = "Pause", style = MaterialTheme.typography.labelLarge)
        }
        TextButton(
            onClick = onQuitRequest,
            modifier = Modifier
                .heightIn(min = 48.dp)
                .semantics { contentDescription = "Quit session" }
        ) {
            Text(text = "Quit", style = MaterialTheme.typography.labelLarge)
        }
    }
}

/** Full-screen dim shown while paused; Resume shifts deadlines (see [ActiveClock]). */
@Composable
fun PauseOverlay(
    onResume: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f)),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = "Paused",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Your place is kept. Resume when ready.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            PrimaryCta(text = "Resume", onClick = onResume)
        }
    }
}

/** Confirmation shown when the user tries to leave mid-block. */
@Composable
fun QuitConfirmDialog(
    message: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = "Quit this session?") },
        text = { Text(text = message) },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Quit session now" }
            ) {
                Text(text = "Quit session", style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .semantics { contentDescription = "Keep practising" }
            ) {
                Text(text = "Keep practising", style = MaterialTheme.typography.labelLarge)
            }
        }
    )
}

/**
 * Finger-sized pad: rows 1–9, then either − / 0 / ⌫ (when [onNegate] is
 * given) or a wide 0 spanning two columns plus ⌫. Every key is ≥56dp tall.
 */
@Composable
fun ForgeNumpad(
    onDigit: (Int) -> Unit,
    onBackspace: () -> Unit,
    onNegate: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for (rowStart in listOf(1, 4, 7)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (digit in rowStart until rowStart + 3) {
                    NumpadButton(
                        text = digit.toString(),
                        description = "Digit $digit",
                        enabled = enabled,
                        modifier = Modifier.weight(1f)
                    ) { onDigit(digit) }
                }
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (onNegate != null) {
                NumpadButton(
                    text = "−",
                    description = "Negate",
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    onClick = onNegate
                )
                NumpadButton(
                    text = "0",
                    description = "Digit 0",
                    enabled = enabled,
                    modifier = Modifier.weight(1f)
                ) { onDigit(0) }
                NumpadButton(
                    text = "⌫",
                    description = "Delete digit",
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    onClick = onBackspace
                )
            } else {
                NumpadButton(
                    text = "0",
                    description = "Digit 0",
                    enabled = enabled,
                    modifier = Modifier.weight(2f)
                ) { onDigit(0) }
                NumpadButton(
                    text = "⌫",
                    description = "Delete digit",
                    enabled = enabled,
                    modifier = Modifier.weight(1f),
                    onClick = onBackspace
                )
            }
        }
    }
}

@Composable
private fun NumpadButton(
    text: String,
    description: String,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .height(56.dp)
            .semantics { contentDescription = description },
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 0.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.titleLarge)
    }
}

/** Forward / Backward mode choice used by the span exercises. */
@Composable
fun ForwardBackwardToggle(
    backward: Boolean,
    onBackwardChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionLabel(text = "Direction")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModeChoiceButton(
                text = "Forward",
                selected = !backward,
                modifier = Modifier.weight(1f)
            ) { onBackwardChange(false) }
            ModeChoiceButton(
                text = "Backward",
                selected = backward,
                modifier = Modifier.weight(1f)
            ) { onBackwardChange(true) }
        }
        Text(
            text = if (backward) {
                "Reproduce the sequence in reverse order."
            } else {
                "Reproduce the sequence in the order shown."
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ModeChoiceButton(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val buttonModifier = modifier
        .height(56.dp)
        .semantics {
            contentDescription = if (selected) "$text mode, selected" else "$text mode"
        }
    if (selected) {
        Button(
            onClick = onClick,
            modifier = buttonModifier,
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(text = "✓ $text", style = MaterialTheme.typography.labelLarge)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            modifier = buttonModifier,
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(text = text, style = MaterialTheme.typography.labelLarge)
        }
    }
}
