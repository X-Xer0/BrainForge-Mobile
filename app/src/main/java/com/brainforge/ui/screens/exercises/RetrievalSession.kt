package com.brainforge.ui.screens.exercises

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import com.brainforge.domain.engines.SrsScheduler
import com.brainforge.domain.engines.StarterDeck
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SessionRecord
import com.brainforge.domain.model.SrsItem
import com.brainforge.ui.components.PrimaryCta
import com.brainforge.ui.components.SectionLabel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Spaced Retrieval: work the due queue, recalling before each reveal.
 * Every grade is saved to the scheduler immediately; a miss re-queues the
 * item at the end of this session (first-try stats only count first goes).
 */
@Composable
fun RetrievalSession(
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

    var started by remember { mutableStateOf(false) }
    var showQuit by remember { mutableStateOf(false) }
    var finished by remember { mutableStateOf(false) }
    var loaded by remember { mutableStateOf(false) }
    var queue by remember { mutableStateOf<List<SrsItem>>(emptyList()) }
    var flipped by remember { mutableStateOf(false) }
    var requeuedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var firstTryCorrect by remember { mutableIntStateOf(0) }
    var firstTryTotal by remember { mutableIntStateOf(0) }
    var newFront by remember { mutableStateOf("") }
    var newBack by remember { mutableStateOf("") }
    var startedAtMs by remember { mutableLongStateOf(0L) }

    LaunchedEffect(Unit) {
        val now = System.currentTimeMillis()
        var due = repository.observeDueSrs(now).first()
        if (due.isEmpty() && repository.srsCount() == 0) {
            repository.addSrsItems(
                StarterDeck.items.map { pair ->
                    SrsItem(
                        front = pair.first,
                        back = pair.second,
                        box = 0,
                        dueAtMs = now,
                        createdAtMs = now
                    )
                }
            )
            due = repository.observeDueSrs(now).first()
        }
        queue = due
        loaded = true
    }

    fun grade(success: Boolean) {
        val item = queue.firstOrNull() ?: return
        if (!flipped) return
        val now = System.currentTimeMillis()
        val isRequeued = item.id in requeuedIds
        if (!isRequeued) {
            firstTryTotal++
            if (success) firstTryCorrect++
        }
        haptics(HapticFeedbackType.TextHandleMove)
        scope.launch { repository.updateSrs(SrsScheduler.apply(item, success, now)) }
        var nextQueue = queue.drop(1)
        if (!success && !isRequeued) {
            requeuedIds = requeuedIds + item.id
            nextQueue = nextQueue + item
        }
        queue = nextQueue
        flipped = false
    }

    fun finishSession() {
        if (finished) return
        finished = true
        val total = firstTryTotal
        val record = SessionRecord(
            exercise = ExerciseId.RETRIEVAL,
            startedAtMs = startedAtMs,
            durationSec = (clock.freeze() / 1000.0).roundToInt(),
            level = 1,
            accuracy = if (total > 0) firstTryCorrect.toFloat() / total else 1f,
            correct = firstTryCorrect,
            total = total,
            primaryMetricLabel = "Items recalled",
            primaryMetricValue = firstTryCorrect.toDouble()
        )
        scope.launch { saveRecord(repository, record, onFinished) }
    }

    fun addItem() {
        val front = newFront.trim()
        val back = newBack.trim()
        if (front.isEmpty() || back.isEmpty()) return
        val now = System.currentTimeMillis()
        val item = SrsItem(
            front = front,
            back = back,
            box = 0,
            dueAtMs = now,
            createdAtMs = now
        )
        newFront = ""
        newBack = ""
        haptics(HapticFeedbackType.TextHandleMove)
        scope.launch {
            repository.addSrsItems(listOf(item))
            val saved = repository.observeAllSrs().first().lastOrNull { saved ->
                saved.front == front && saved.back == back && saved.createdAtMs == now
            } ?: item
            queue = queue + saved
            flipped = false
        }
    }

    BackHandler(enabled = started && !finished) { showQuit = true }

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        if (clock.isRunning) clock.pause()
    }

    if (!started) {
        SessionIntro(
            exercise = ExerciseId.RETRIEVAL,
            howText = "Say the answer in your head before you reveal it, then grade yourself " +
                "honestly: Got it spaces the item further out; Again brings it back sooner — " +
                "and again at the end of this session.",
            honestyText = "Trains retention of the words and facts you practise. Evidence A for " +
                "retention; it won't memorise things you never review.",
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

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SessionHeader(
                label = ExerciseId.RETRIEVAL.shortLabel,
                progressText = if (queue.isEmpty()) {
                    "Queue clear · $firstTryCorrect of $firstTryTotal first try"
                } else {
                    "${queue.size} to go · $firstTryCorrect of $firstTryTotal first try"
                },
                onPause = { clock.pause() },
                onQuitRequest = { showQuit = true }
            )

            val current = queue.firstOrNull()
            if (current == null) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when {
                        !loaded -> Text(
                            text = "Loading your queue…",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        firstTryTotal == 0 -> {
                            Text(
                                text = "Nothing due right now.",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Everything due has been reviewed. Add an item of your " +
                                    "own below and it joins the queue straight away.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        else -> {
                            Text(
                                text = "Queue clear — nice work.",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "You recalled $firstTryCorrect of $firstTryTotal first try. " +
                                    "Misses come back sooner; hits space further out.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    AddSrsItemForm(
                        front = newFront,
                        back = newBack,
                        onFrontChange = { newFront = it },
                        onBackChange = { newBack = it },
                        onAdd = { addItem() }
                    )
                }
                if (firstTryTotal == 0) {
                    PrimaryCta(text = "Back to today", onClick = onQuit)
                } else {
                    PrimaryCta(text = "Finish", onClick = { finishSession() })
                }
            } else {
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
                        SectionLabel(
                            text = if (current.id in requeuedIds) "Again — second try" else "Recall"
                        )
                        Text(
                            text = current.front,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        if (flipped) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 16.dp)
                                    .height(1.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant)
                            )
                            Text(
                                text = current.back,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.secondary,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                if (!flipped) {
                    PrimaryCta(
                        text = "Show answer",
                        onClick = {
                            flipped = true
                            haptics(HapticFeedbackType.TextHandleMove)
                        }
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { grade(false) },
                            modifier = Modifier
                                .weight(1f)
                                .height(60.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error,
                                contentColor = MaterialTheme.colorScheme.onError
                            )
                        ) {
                            Text(text = "Again", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = { grade(true) },
                            modifier = Modifier
                                .weight(1f)
                                .height(60.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary
                            )
                        ) {
                            Text(text = "Got it", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        if (clock.paused && !finished) {
            // No wall-clock deadlines in Retrieval; resume just restarts the clock.
            PauseOverlay(onResume = { clock.resume() })
        }
        if (showQuit) {
            QuitConfirmDialog(
                message = "Items you've already graded are saved. Anything left in today's " +
                    "queue will wait for tomorrow.",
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
private fun AddSrsItemForm(
    front: String,
    back: String,
    onFrontChange: (String) -> Unit,
    onBackChange: (String) -> Unit,
    onAdd: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionLabel(text = "Add your own")
        OutlinedTextField(
            value = front,
            onValueChange = onFrontChange,
            label = { Text(text = "Front — word or question") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedTextField(
            value = back,
            onValueChange = onBackChange,
            label = { Text(text = "Back — answer or meaning") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )
        OutlinedButton(
            onClick = onAdd,
            enabled = front.isNotBlank() && back.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .semantics { contentDescription = "Add this item to the queue" },
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(text = "Add item", style = MaterialTheme.typography.labelLarge)
        }
    }
}
