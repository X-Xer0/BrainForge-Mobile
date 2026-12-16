package com.brainforge.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.brainforge.domain.model.DailyLog
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale

/** Epoch day of the Monday of the week containing [epochDay] (local dates). */
fun mondayOfWeek(epochDay: Long): Long =
    LocalDate.ofEpochDay(epochDay)
        .with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        .toEpochDay()

/** Honest primary-metric formatting: integers stay integers, else 1 decimal place. */
fun formatMetricValue(value: Double): String =
    if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", value)
    }

/** Accuracy (0..1) as a whole-percent string, e.g. "85%". */
fun formatAccuracy(accuracy: Float): String =
    "${Math.round(accuracy.coerceIn(0f, 1f) * 100f)}%"

/** Duration seconds as "12s" or "1m 05s". */
fun formatDurationSec(durationSec: Int): String {
    val safe = durationSec.coerceAtLeast(0)
    return if (safe < 60) {
        "${safe}s"
    } else {
        "${safe / 60}m ${String.format(Locale.US, "%02d", safe % 60)}s"
    }
}

@Composable
fun PrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .height(60.dp),
        shape = RoundedCornerShape(16.dp)
    ) {
        Text(text = text, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier
    )
}

@Composable
fun EmptyState(
    title: String,
    body: String,
    ctaText: String? = null,
    onCta: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (ctaText != null && onCta != null) {
                TextButton(
                    onClick = onCta,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(text = ctaText, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
fun StatPair(
    label: String,
    value: String,
    sub: String? = null,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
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
            SectionLabel(text = label)
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (sub != null) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun WeekGoalRing(
    fraction: Float,
    goalText: String,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val ringColor = MaterialTheme.colorScheme.primary
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier = modifier
            .size(112.dp)
            .semantics { contentDescription = goalText },
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(112.dp)) {
            val strokeWidth = 10.dp.toPx()
            val inset = strokeWidth / 2f
            val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            if (clamped > 0f) {
                drawArc(
                    color = ringColor,
                    startAngle = -90f,
                    sweepAngle = 360f * clamped,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }
        }
        Text(
            text = goalText,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 16.dp)
        )
    }
}

private val WeekDayLetters = listOf("M", "T", "W", "T", "F", "S", "S")
private val WeekDayNames = listOf(
    "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"
)

/**
 * Mon..Sun dots for the week starting at [weekStart] (epoch day of Monday).
 * Filled = completed, teal outline = counted via a freeze, empty = not done.
 */
@Composable
fun HeatmapWeek(
    logs: List<DailyLog>,
    weekStart: Long,
    modifier: Modifier = Modifier
) {
    val byDay = logs.associateBy { it.dateEpochDay }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WeekDayLetters.forEachIndexed { index, letter ->
            val log = byDay[weekStart + index]
            val isFreeze = log?.freezeUsed == true
            val isDone = log?.completed == true && !isFreeze
            val dayName = WeekDayNames[index]
            val stateText = when {
                isFreeze -> "$dayName, counted via a freeze"
                isDone -> "$dayName, completed"
                else -> "$dayName, not completed"
            }
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val fillColor = when {
                    isDone -> MaterialTheme.colorScheme.primary
                    isFreeze -> MaterialTheme.colorScheme.surface
                    else -> MaterialTheme.colorScheme.surfaceVariant
                }
                val dotModifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(fillColor)
                    .then(
                        if (isFreeze) {
                            Modifier.border(
                                width = 2.dp,
                                color = MaterialTheme.colorScheme.secondary,
                                shape = CircleShape
                            )
                        } else {
                            Modifier
                        }
                    )
                    .semantics { contentDescription = stateText }
                Box(modifier = dotModifier)
                Text(
                    text = letter,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
