package com.brainforge.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SessionRecord
import com.brainforge.ui.components.EmptyState
import com.brainforge.ui.components.HeatmapWeek
import com.brainforge.ui.components.SectionLabel
import com.brainforge.ui.components.StatPair
import com.brainforge.ui.components.formatAccuracy
import com.brainforge.ui.components.formatMetricValue
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(
    state: ProgressUiState,
    modifier: Modifier = Modifier
) {
    if (state.loading) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.semantics { contentDescription = "Loading progress" }
            )
            Text(
                text = "Loading progress…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Progress",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        val goal = state.goalStatus
        if (goal != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SectionLabel(text = "Weekly goal")
                    if (goal.currentRun == 0 && goal.longestRun > 0) {
                        Text(
                            text = "Never miss twice",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "The current run has ended. Your longest run still stands at ${goal.longestRun} — starting again today is the whole move.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = if (goal.currentRun == 1) {
                                "1-day run"
                            } else {
                                "${goal.currentRun}-day run"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatPair(
                            label = "Current run",
                            value = goal.currentRun.toString(),
                            sub = "days",
                            modifier = Modifier.weight(1f)
                        )
                        StatPair(
                            label = "Longest run",
                            value = goal.longestRun.toString(),
                            sub = "days",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Text(
                        text = "${goal.completedThisWeek} of ${goal.goalDays} days this week · " +
                            "${goal.freezesLeftThisWeek} " +
                            if (goal.freezesLeftThisWeek == 1) "freeze" else "freezes" + " left",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    HeatmapWeek(logs = state.logs, weekStart = state.weekStartEpochDay)
                }
            }
        }

        val totalSessions = state.sessionsByExercise.values.sumOf { it.size }
        if (totalSessions == 0) {
            EmptyState(
                title = "Few sessions yet",
                body = "Finish a drill from Today and its recent results will appear here, at fixed level. No composite score, ever."
            )
        }

        SectionLabel(text = "By exercise")
        ExerciseId.entries.forEach { exercise ->
            val sessions = state.sessionsFor(exercise)
            ExerciseRow(exercise = exercise, sessions = sessions)
        }

        SectionLabel(text = "Retention")
        val retrievalSessions = state.sessionsFor(ExerciseId.RETRIEVAL)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Spaced Retrieval",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (retrievalSessions.isEmpty()) {
                    Text(
                        text = "No retrieval sessions yet. Due recalls build retention over time — recent accuracy and, after a week, 7-day retention will appear here.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val latest = retrievalSessions.first()
                    Text(
                        text = "${retrievalSessions.size} retrieval ${if (retrievalSessions.size == 1) "session" else "sessions"} · latest accuracy ${formatAccuracy(latest.accuracy)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "7-day retention appears after a week of due reviews at expanding intervals.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ExerciseRow(
    exercise: ExerciseId,
    sessions: List<SessionRecord>
) {
    val latestThree = sessions.take(3)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = "${exercise.label}, ${sessions.size} sessions"
            },
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = exercise.shortLabel.take(2),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = exercise.label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = exercise.tagline,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text = sessions.size.toString(),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.semantics {
                        contentDescription = "${sessions.size} sessions"
                    }
                )
            }

            if (sessions.isEmpty()) {
                Text(
                    text = "No sessions yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                val metricLabel = latestThree.first().primaryMetricLabel
                Text(
                    text = "Recent $metricLabel",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    latestThree.forEach { session ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.semantics {
                                contentDescription =
                                    "${session.primaryMetricLabel} ${formatMetricValue(session.primaryMetricValue)}"
                            }
                        ) {
                            Text(
                                text = formatMetricValue(session.primaryMetricValue),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }
                }
                val latest = sessions.first()
                Text(
                    text = "Latest: ${formatAccuracy(latest.accuracy)} · Level ${latest.level}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = accuracyTrendText(sessions),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (sessions.size < 3) {
                    Text(
                        text = "Few sessions yet — a trend needs at least 3.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

private fun accuracyTrendText(sessions: List<SessionRecord>): String {
    if (sessions.size < 2) return "One session so far."
    val latest = sessions.first().accuracy
    val oldestOfRecent = sessions.take(3).last().accuracy
    val deltaPoints = ((latest - oldestOfRecent) * 100f).roundToInt()
    return when {
        deltaPoints > 0 -> String.format(Locale.getDefault(), "Accuracy trend: up %d points over recent sessions.", deltaPoints)
        deltaPoints < 0 -> String.format(Locale.getDefault(), "Accuracy trend: down %d points over recent sessions.", kotlin.math.abs(deltaPoints))
        else -> "Accuracy trend: steady over recent sessions."
    }
}
