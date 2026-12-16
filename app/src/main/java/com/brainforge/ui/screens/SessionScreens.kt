package com.brainforge.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.brainforge.domain.model.ExerciseId
import com.brainforge.domain.model.SessionRecord
import com.brainforge.ui.components.EmptyState
import com.brainforge.ui.components.PrimaryCta
import com.brainforge.ui.components.SectionLabel
import com.brainforge.ui.components.StatPair
import com.brainforge.ui.components.formatAccuracy
import com.brainforge.ui.components.formatDurationSec
import com.brainforge.ui.components.formatMetricValue

/**
 * Integration point for the real exercise runners (parent replaces this stub).
 * [onFinished] receives the finished session id, or -1 from this placeholder.
 */
@Composable
fun SessionRoutePlaceholder(
    exerciseId: ExerciseId,
    onFinished: (sessionId: Long) -> Unit,
    onQuit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SectionLabel(text = "Session")
        Text(
            text = exerciseId.label,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = exerciseId.tagline,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Text(
                text = "Session runner integration point. The exercise engine for ${exerciseId.shortLabel} will be wired here — it will report accuracy, level and its primary metric separately when it finishes.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
        }
        PrimaryCta(
            text = "Finish (placeholder)",
            onClick = { onFinished(-1L) }
        )
        OutlinedButton(
            onClick = onQuit,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(text = "Quit session", style = MaterialTheme.typography.labelLarge)
        }
    }
}

@Composable
fun SummaryScreen(
    record: SessionRecord?,
    onDone: () -> Unit,
    onOpenProgress: () -> Unit,
    modifier: Modifier = Modifier,
    tomorrowDrills: List<ExerciseId> = emptyList()
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (record == null) {
            Text(
                text = "Summary",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            EmptyState(
                title = "No session to show",
                body = "This summary needs a finished session. Start today's session from Today and the result will land here."
            )
            PrimaryCta(text = "Back to today", onClick = onDone)
            OutlinedButton(
                onClick = onOpenProgress,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text(text = "View progress", style = MaterialTheme.typography.labelLarge)
            }
            return@Column
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondary),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "✓",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSecondary
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                SectionLabel(text = "Session complete")
                Text(
                    text = record.exercise.label,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SectionLabel(text = record.primaryMetricLabel)
                Text(
                    text = formatMetricValue(record.primaryMetricValue),
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = record.primaryMetricLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StatPair(
                label = "Accuracy",
                value = formatAccuracy(record.accuracy),
                sub = "${record.correct} of ${record.total} correct",
                modifier = Modifier.weight(1f)
            )
            StatPair(
                label = "Level",
                value = record.level.toString(),
                sub = "Duration ${formatDurationSec(record.durationSec)}",
                modifier = Modifier.weight(1f)
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SectionLabel(text = "Tomorrow")
                Text(
                    text = if (tomorrowDrills.isEmpty()) {
                        "Tomorrow: due recalls only — planned rest for rotating drills."
                    } else {
                        "Tomorrow: ${tomorrowDrills.joinToString(", ") { it.shortLabel }} + due recalls."
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        PrimaryCta(text = "Done", onClick = onDone)
        OutlinedButton(
            onClick = onOpenProgress,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(text = "View progress", style = MaterialTheme.typography.labelLarge)
        }
    }
}
