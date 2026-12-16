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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.brainforge.domain.model.ExerciseId
import com.brainforge.ui.components.SectionLabel

private data class HonestInfo(
    val exercise: ExerciseId,
    val trains: String,
    val doesntClaim: String,
    val evidenceGrade: String
)

private val HonestInfos = listOf(
    HonestInfo(
        exercise = ExerciseId.MATH,
        trains = "Faster, more accurate mental arithmetic, including untrained items of the same types.",
        doesntClaim = "Doesn't claim to raise IQ or improve everyday memory beyond arithmetic skill.",
        evidenceGrade = "Evidence A · skill"
    ),
    HonestInfo(
        exercise = ExerciseId.RETRIEVAL,
        trains = "Retain the words and facts you practise, and learn strategies for remembering lists.",
        doesntClaim = "Doesn't guarantee you'll remember things you never practise.",
        evidenceGrade = "Evidence A · retention"
    ),
    HonestInfo(
        exercise = ExerciseId.NBACK,
        trains = "Improve at N-back-like updating tasks: holding and updating information while it moves.",
        doesntClaim = "IQ or everyday-memory benefits are not established.",
        evidenceGrade = "Evidence C+"
    ),
    HonestInfo(
        exercise = ExerciseId.CORSI,
        trains = "Reproduce visuospatial sequences from memory, at increasing lengths.",
        doesntClaim = "May transfer to similar span tasks. Broader memory claims are not established.",
        evidenceGrade = "Evidence C+"
    ),
    HonestInfo(
        exercise = ExerciseId.VISUAL_SEARCH,
        trains = "Locate and identify targets under time pressure, at shorter display times.",
        doesntClaim = "Threshold and accuracy are reported separately. No claim about driving or everyday vision.",
        evidenceGrade = "Evidence B−/C"
    ),
    HonestInfo(
        exercise = ExerciseId.DIGIT_SPAN,
        trains = "Hold and reproduce digit sequences, forward and backward.",
        doesntClaim = "Short-term span only. No IQ or everyday-memory claim.",
        evidenceGrade = "Evidence C+"
    )
)

@Composable
fun HonestScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back"
                )
            }
            Text(
                text = "The honest part",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Text(
                text = "Practice improves the tasks you practise. Far transfer (IQ, everyday memory, disease prevention) is not established — anyone claiming otherwise is selling something.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(16.dp)
            )
        }

        HonestInfos.forEach { info ->
            val exercise = info.exercise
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
                        Text(
                            text = exercise.label,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = info.evidenceGrade,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SectionLabel(text = "Trains")
                        Text(
                            text = info.trains,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        SectionLabel(text = "Doesn't claim")
                        Text(
                            text = info.doesntClaim,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        Text(
            text = "Grades describe evidence for the practised task itself, not a promise of broader benefit. Accuracy, speed and level are always reported separately — there is no composite brain score here.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
    }
}
