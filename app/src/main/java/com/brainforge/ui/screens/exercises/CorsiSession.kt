package com.brainforge.ui.screens.exercises

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.brainforge.domain.engines.CorsiEngine
import com.brainforge.domain.engines.CorsiStaircase
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SessionRecord
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class CorsiPhase { SHOW, RECALL, CHECK }

private const val CORSI_ON_MS = 600L
private const val CORSI_OFF_MS = 250L
private const val CORSI_CHECK_MS = 900L

/**
 * Corsi block span: watch squares light in sequence (600ms on / 250ms off),
 * then tap them back — forward or reversed. Feedback is block-end: the true
 * path flashes teal for 900ms. The staircase lengthens after 2 of 3 at a span.
 */
@Composable
fun CorsiSession(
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
    var initialSpan by remember { mutableIntStateOf(4) }
    var staircase by remember { mutableStateOf<CorsiStaircase?>(null) }
    var sequence by remember { mutableStateOf<List<Int>>(emptyList()) }
    var recallTarget by remember { mutableStateOf<List<Int>>(emptyList()) }
    var phase by remember { mutableStateOf(CorsiPhase.SHOW) }
    var showPos by remember { mutableIntStateOf(0) }
    var cellOn by remember { mutableStateOf(false) }
    var picked by remember { mutableStateOf<List<Int>>(emptyList()) }
    var nextAtMs by remember { mutableLongStateOf(0L) }
    var lastOk by remember { mutableStateOf(false) }
    var trialsCorrect by remember { mutableIntStateOf(0) }
    var trialsTotal by remember { mutableIntStateOf(0) }
    var startedAtMs by remember { mutableLongStateOf(0L) }

    fun startTrial(now: Long) {
        val stair = staircase ?: return
        val seq = CorsiEngine.sequence(stair.span, random)
        sequence = seq
        recallTarget = if (backward) CorsiEngine.backwardOf(seq) else seq
        picked = emptyList()
        showPos = 0
        cellOn = true
        phase = CorsiPhase.SHOW
        nextAtMs = now + CORSI_ON_MS
    }

    fun finishSession() {
        if (finished) return
        val stair = staircase ?: return
        finished = true
        val record = SessionRecord(
            exercise = ExerciseId.CORSI,
            startedAtMs = startedAtMs,
            durationSec = (clock.freeze() / 1000.0).roundToInt(),
            level = stair.bestSpan,
            accuracy = if (trialsTotal > 0) {
                trialsCorrect.toFloat() / trialsTotal
            } else {
                0f
            },
            correct = trialsCorrect,
            total = trialsTotal,
            primaryMetricLabel = "Best span",
            primaryMetricValue = stair.bestSpan.toDouble()
        )
        scope.launch { saveRecord(repository, record, onFinished) }
    }

    fun enterCheck() {
        lastOk = picked == recallTarget
        phase = CorsiPhase.CHECK
        nextAtMs = System.currentTimeMillis() + CORSI_CHECK_MS
        haptics(HapticFeedbackType.LongPress)
    }

    fun handleDeadline(now: Long) {
        when (phase) {
            CorsiPhase.SHOW -> {
                if (cellOn) {
                    cellOn = false
                    nextAtMs = now + CORSI_OFF_MS
                } else if (showPos + 1 < sequence.size) {
                    showPos++
                    cellOn = true
                    nextAtMs = now + CORSI_ON_MS
                } else {
                    phase = CorsiPhase.RECALL
                    picked = emptyList()
                }
            }
            CorsiPhase.CHECK -> {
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
            CorsiPhase.RECALL -> Unit
        }
    }

    fun onCellTap(cell: Int) {
        if (phase != CorsiPhase.RECALL || clock.paused) return
        if (cell in picked) return
        picked = picked + cell
        haptics(HapticFeedbackType.TextHandleMove)
        if (picked.size == recallTarget.size) enterCheck()
    }

    LaunchedEffect(Unit) {
        initialSpan = repository.latestLevel(ExerciseId.CORSI).coerceIn(2, 9)
    }

    LaunchedEffect(started) {
        if (!started) return@LaunchedEffect
        while (!finished) {
            if (!clock.paused && phase != CorsiPhase.RECALL) {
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
            exercise = ExerciseId.CORSI,
            howText = if (backward) {
                "Watch squares light up in order, then tap them back in reverse order. " +
                    "Sequences get longer as you succeed — three tries per length."
            } else {
                "Watch squares light up in order, then tap them back in the same order. " +
                    "Sequences get longer as you succeed — three tries per length."
            },
            honestyText = "Trains visuospatial sequence span. It may transfer to similar span " +
                "tasks; broader memory claims are not established. Evidence C+.",
            extra = {
                ForwardBackwardToggle(
                    backward = backward,
                    onBackwardChange = { backward = it }
                )
            },
            onStart = {
                startedAtMs = System.currentTimeMillis()
                clock.start(startedAtMs)
                staircase = CorsiStaircase(initialSpan)
                started = true
                startTrial(startedAtMs)
            },
            onQuit = onQuit,
            modifier = modifier
        )
        return
    }

    val stair = staircase
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SessionHeader(
                label = ExerciseId.CORSI.shortLabel,
                progressText = "Span ${stair?.span ?: initialSpan} · " +
                    if (backward) "Backward" else "Forward",
                onPause = { clock.pause() },
                onQuitRequest = { showQuit = true }
            )

            Text(
                text = when (phase) {
                    CorsiPhase.SHOW -> "Watch the squares"
                    CorsiPhase.RECALL -> "Your turn — tap the squares"
                    CorsiPhase.CHECK -> if (lastOk) {
                        "Correct ✓"
                    } else {
                        "Not quite — follow the teal path"
                    }
                },
                style = MaterialTheme.typography.titleLarge,
                color = if (phase == CorsiPhase.CHECK && lastOk) {
                    MaterialTheme.colorScheme.secondary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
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
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CorsiBoard(
                        highlightedCell = if (phase == CorsiPhase.SHOW && cellOn) {
                            sequence.getOrNull(showPos)
                        } else {
                            null
                        },
                        pickedOrder = if (phase == CorsiPhase.RECALL) picked else emptyList(),
                        checkOrder = if (phase == CorsiPhase.CHECK) recallTarget else null,
                        interactive = phase == CorsiPhase.RECALL && !clock.paused,
                        onCellTap = { onCellTap(it) }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = { if (picked.isNotEmpty()) picked = picked.dropLast(1) },
                    enabled = phase == CorsiPhase.RECALL && picked.isNotEmpty(),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .semantics { contentDescription = "Undo last square" }
                ) {
                    Text(text = "Undo", style = MaterialTheme.typography.labelLarge)
                }
                Text(
                    text = "${picked.size} of ${recallTarget.size} tapped",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.End
                )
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

@Composable
private fun CorsiBoard(
    highlightedCell: Int?,
    pickedOrder: List<Int>,
    checkOrder: List<Int>?,
    interactive: Boolean,
    onCellTap: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
    ) {
        CorsiEngine.GRID.forEachIndexed { index, cellPoint ->
            val isHighlighted = index == highlightedCell
            val pickedPos = pickedOrder.indexOf(index)
            val checkPos = checkOrder?.indexOf(index) ?: -1
            val isPathCell = checkOrder != null && checkPos >= 0
            val background = when {
                isPathCell -> MaterialTheme.colorScheme.secondary
                isHighlighted || pickedPos >= 0 -> MaterialTheme.colorScheme.primary
                else -> MaterialTheme.colorScheme.surfaceVariant
            }
            val numberLabel = when {
                isPathCell -> (checkPos + 1).toString()
                pickedPos >= 0 -> (pickedPos + 1).toString()
                else -> ""
            }
            val cellModifier = Modifier
                .offset(
                    x = maxWidth * cellPoint.first - 28.dp,
                    y = maxHeight * cellPoint.second - 28.dp
                )
                .size(56.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(background)
                .then(
                    if (interactive && pickedPos < 0) {
                        Modifier.clickable { onCellTap(index) }
                    } else {
                        Modifier
                    }
                )
                .semantics(mergeDescendants = true) {
                    contentDescription = "Square ${index + 1}"
                }
            Box(modifier = cellModifier, contentAlignment = Alignment.Center) {
                if (numberLabel.isNotEmpty()) {
                    Text(
                        text = numberLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = if (isPathCell) {
                            MaterialTheme.colorScheme.onSecondary
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    )
                }
            }
        }
    }
}
