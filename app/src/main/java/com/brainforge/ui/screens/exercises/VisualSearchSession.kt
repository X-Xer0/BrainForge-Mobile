package com.brainforge.ui.screens.exercises

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.brainforge.data.BrainForgeRepository
import com.brainforge.data.UiSettings
import com.brainforge.domain.engines.SearchStaircase
import com.brainforge.domain.engines.SearchTrial
import com.brainforge.domain.engines.VisualSearchEngine
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SessionRecord
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.random.Random

private enum class VisualSearchPhase { SHOW, ASK_SHAPE, ASK_QUADRANT, FEEDBACK }

private const val SEARCH_TRIALS = 26
private const val SEARCH_FEEDBACK_MS = 700L

private val SearchShapeNames = listOf("Circle", "Square", "Triangle", "Diamond")
private val SearchQuadrantNames = listOf("Top left", "Top right", "Bottom left", "Bottom right")

/**
 * Visual Search (UFOV-style): an ember shape flashes in the centre with a teal
 * dot in one quadrant, for a staircase-controlled duration. Then two answers:
 * which shape, and where the dot was. Both right steps the flash shorter.
 */
@Composable
fun VisualSearchSession(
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
    var staircase by remember { mutableStateOf<SearchStaircase?>(null) }
    var trial by remember { mutableStateOf<SearchTrial?>(null) }
    var phase by remember { mutableStateOf(VisualSearchPhase.SHOW) }
    var pickedShape by remember { mutableStateOf<Int?>(null) }
    var pickedQuadrant by remember { mutableStateOf<Int?>(null) }
    var nextAtMs by remember { mutableLongStateOf(0L) }
    var lastShapeOk by remember { mutableStateOf(false) }
    var lastQuadrantOk by remember { mutableStateOf(false) }
    var lastBothOk by remember { mutableStateOf(false) }
    var bothCorrectCount by remember { mutableIntStateOf(0) }
    var startedAtMs by remember { mutableLongStateOf(0L) }

    fun startTrial(now: Long) {
        val stair = staircase ?: return
        trial = VisualSearchEngine.nextTrial(random)
        pickedShape = null
        pickedQuadrant = null
        phase = VisualSearchPhase.SHOW
        nextAtMs = now + stair.displayMs.toLong()
    }

    fun finishSession() {
        if (finished) return
        val stair = staircase ?: return
        finished = true
        val record = SessionRecord(
            exercise = ExerciseId.VISUAL_SEARCH,
            startedAtMs = startedAtMs,
            durationSec = (clock.freeze() / 1000.0).roundToInt(),
            level = 1,
            accuracy = bothCorrectCount / SEARCH_TRIALS.toFloat(),
            correct = bothCorrectCount,
            total = SEARCH_TRIALS,
            primaryMetricLabel = "Threshold ms",
            primaryMetricValue = stair.thresholdMs
        )
        scope.launch { saveRecord(repository, record, onFinished) }
    }

    fun enterFeedback() {
        val current = trial ?: return
        lastShapeOk = pickedShape == current.centerShape
        lastQuadrantOk = pickedQuadrant == current.quadrant
        lastBothOk = lastShapeOk && lastQuadrantOk
        if (lastBothOk) bothCorrectCount++
        phase = VisualSearchPhase.FEEDBACK
        nextAtMs = System.currentTimeMillis() + SEARCH_FEEDBACK_MS
        haptics(
            if (lastBothOk) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
        )
    }

    fun handleDeadline(now: Long) {
        when (phase) {
            VisualSearchPhase.SHOW -> phase = VisualSearchPhase.ASK_SHAPE
            VisualSearchPhase.FEEDBACK -> {
                val stair = staircase ?: return
                stair.record(lastBothOk)
                if (stair.finished) {
                    finishSession()
                } else {
                    startTrial(now)
                }
            }
            VisualSearchPhase.ASK_SHAPE, VisualSearchPhase.ASK_QUADRANT -> Unit
        }
    }

    fun chooseShape(shape: Int) {
        if (phase != VisualSearchPhase.ASK_SHAPE || clock.paused) return
        pickedShape = shape
        phase = VisualSearchPhase.ASK_QUADRANT
        haptics(HapticFeedbackType.TextHandleMove)
    }

    fun chooseQuadrant(quadrant: Int) {
        if (phase != VisualSearchPhase.ASK_QUADRANT || clock.paused) return
        pickedQuadrant = quadrant
        enterFeedback()
    }

    LaunchedEffect(started) {
        if (!started) return@LaunchedEffect
        while (!finished) {
            if (!clock.paused) {
                val now = System.currentTimeMillis()
                if (nextAtMs > 0L && now >= nextAtMs &&
                    (phase == VisualSearchPhase.SHOW || phase == VisualSearchPhase.FEEDBACK)
                ) {
                    handleDeadline(now)
                }
            }
            delay(25)
        }
    }

    BackHandler(enabled = started && !finished) { showQuit = true }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        if (clock.isRunning) clock.pause()
    }

    if (!started) {
        SessionIntro(
            exercise = ExerciseId.VISUAL_SEARCH,
            howText = "A shape flashes in the centre with a dot in one corner — just a " +
                "glance. Then say which shape it was, and tap where the dot was. Flashes " +
                "get shorter as you succeed. 26 rounds.",
            honestyText = "Threshold and accuracy are reported separately. No claim about " +
                "driving or everyday vision. Evidence B−/C.",
            onStart = {
                startedAtMs = System.currentTimeMillis()
                clock.start(startedAtMs)
                staircase = SearchStaircase()
                started = true
                startTrial(startedAtMs)
            },
            onQuit = onQuit,
            modifier = modifier
        )
        return
    }

    val stair = staircase
    val currentTrial = trial
    val promptText = when (phase) {
        VisualSearchPhase.SHOW -> "Watch carefully…"
        VisualSearchPhase.ASK_SHAPE -> "Which shape?"
        VisualSearchPhase.ASK_QUADRANT -> "Where was the dot?"
        VisualSearchPhase.FEEDBACK -> when {
            lastBothOk -> "✓ Correct — shape and spot"
            lastShapeOk -> "Shape ✓ · Spot ✗"
            lastQuadrantOk -> "Shape ✗ · Spot ✓"
            else -> "Shape ✗ · Spot ✗"
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SessionHeader(
                label = ExerciseId.VISUAL_SEARCH.shortLabel,
                progressText = "Trial ${((stair?.trialCount ?: 0) + 1).coerceAtMost(SEARCH_TRIALS)}" +
                    " of $SEARCH_TRIALS · ${stair?.displayMs ?: 650} ms flash",
                onPause = { clock.pause() },
                onQuitRequest = { showQuit = true }
            )

            Text(
                text = promptText,
                style = MaterialTheme.typography.titleLarge,
                color = if (phase == VisualSearchPhase.FEEDBACK && lastBothOk) {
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
                    SearchStage(
                        trial = currentTrial,
                        mode = phase,
                        placeholderText = when (phase) {
                            VisualSearchPhase.FEEDBACK -> if (lastBothOk) "✓" else "✗"
                            else -> "?"
                        },
                        onQuadrant = { chooseQuadrant(it) }
                    )
                }
            }

            when (phase) {
                VisualSearchPhase.ASK_SHAPE -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShapeChoiceButton(
                                shape = 0,
                                name = SearchShapeNames[0],
                                modifier = Modifier.weight(1f)
                            ) { chooseShape(0) }
                            ShapeChoiceButton(
                                shape = 1,
                                name = SearchShapeNames[1],
                                modifier = Modifier.weight(1f)
                            ) { chooseShape(1) }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ShapeChoiceButton(
                                shape = 2,
                                name = SearchShapeNames[2],
                                modifier = Modifier.weight(1f)
                            ) { chooseShape(2) }
                            ShapeChoiceButton(
                                shape = 3,
                                name = SearchShapeNames[3],
                                modifier = Modifier.weight(1f)
                            ) { chooseShape(3) }
                        }
                    }
                }
                VisualSearchPhase.ASK_QUADRANT -> Text(
                    text = "Tap the corner where the dot was.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                else -> Box(modifier = Modifier.height(48.dp))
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
private fun SearchStage(
    trial: SearchTrial?,
    mode: VisualSearchPhase,
    placeholderText: String,
    onQuadrant: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        val showStimulus = mode == VisualSearchPhase.SHOW && trial != null
        when {
            showStimulus -> {
                val current = trial ?: return@BoxWithConstraints
                val centerX = maxWidth * 0.5f
                val centerY = maxHeight * 0.5f
                val dotRight = current.quadrant == 1 || current.quadrant == 3
                val dotBottom = current.quadrant >= 2
                val dotX = centerX + if (dotRight) 110.dp else (-110).dp
                val dotY = centerY + if (dotBottom) 110.dp else (-110).dp
                Box(
                    modifier = Modifier
                        .offset(x = dotX - 7.dp, y = dotY - 7.dp)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondary)
                        .semantics { contentDescription = "Dot" }
                )
                ForgeShape(
                    shape = current.centerShape,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .offset(x = centerX - 28.dp, y = centerY - 28.dp)
                        .size(56.dp)
                )
            }
            mode == VisualSearchPhase.ASK_QUADRANT -> {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        QuadrantZone(
                            index = 0,
                            label = SearchQuadrantNames[0],
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { onQuadrant(0) }
                        )
                        QuadrantZone(
                            index = 1,
                            label = SearchQuadrantNames[1],
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { onQuadrant(1) }
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        QuadrantZone(
                            index = 2,
                            label = SearchQuadrantNames[2],
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { onQuadrant(2) }
                        )
                        QuadrantZone(
                            index = 3,
                            label = SearchQuadrantNames[3],
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            onClick = { onQuadrant(3) }
                        )
                    }
                }
            }
            else -> {
                Text(
                    text = placeholderText,
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center)
                )
            }
        }
    }
}

@Composable
private fun QuadrantZone(
    index: Int,
    label: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .clickable { onClick() }
            .semantics(mergeDescendants = true) {
                contentDescription = "Dot was in the $label corner"
            }
            .padding(12.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(
                when (index) {
                    0 -> Alignment.TopStart
                    1 -> Alignment.TopEnd
                    2 -> Alignment.BottomStart
                    else -> Alignment.BottomEnd
                }
            )
        )
    }
}

/** Circle / square / triangle / diamond drawn with Canvas primitives. */
@Composable
private fun ForgeShape(
    shape: Int,
    color: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val centerX = size.width * 0.5f
        val centerY = size.height * 0.5f
        val halfW = size.width * 0.35f
        val halfH = size.height * 0.35f
        when (shape) {
            0 -> drawCircle(
                color = color,
                radius = minOf(size.width, size.height) * 0.35f,
                center = Offset(centerX, centerY)
            )
            1 -> {
                val side = minOf(size.width, size.height) * 0.7f
                drawRect(
                    color = color,
                    topLeft = Offset(centerX - side * 0.5f, centerY - side * 0.5f),
                    size = Size(side, side)
                )
            }
            2 -> {
                val path = Path().apply {
                    moveTo(centerX, centerY - halfH)
                    lineTo(centerX - halfW, centerY + halfH)
                    lineTo(centerX + halfW, centerY + halfH)
                    close()
                }
                drawPath(path, color)
            }
            else -> {
                val path = Path().apply {
                    moveTo(centerX, centerY - halfH)
                    lineTo(centerX + halfW, centerY)
                    lineTo(centerX, centerY + halfH)
                    lineTo(centerX - halfW, centerY)
                    close()
                }
                drawPath(path, color)
            }
        }
    }
}

@Composable
private fun ShapeChoiceButton(
    shape: Int,
    name: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = modifier
            .height(64.dp)
            .semantics { contentDescription = "Shape: $name" },
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            contentColor = MaterialTheme.colorScheme.onSurfaceVariant
        )
    ) {
        ForgeShape(
            shape = shape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(text = name, style = MaterialTheme.typography.labelLarge)
    }
}
