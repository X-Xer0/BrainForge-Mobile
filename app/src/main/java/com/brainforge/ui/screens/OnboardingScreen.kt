package com.brainforge.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.brainforge.data.UiSettings
import com.brainforge.ui.components.PrimaryCta
import com.brainforge.ui.components.SectionLabel
import java.util.Locale

private val OnboardingMinutes = listOf(3, 5, 10)
private val OnboardingHours = listOf(6, 7, 8, 12, 18, 19, 20, 21)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    initial: UiSettings,
    onFinish: (UiSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    var step by remember { mutableIntStateOf(0) }
    var dailyMinutes by remember(initial.dailyMinutes) {
        mutableIntStateOf(if (initial.dailyMinutes in OnboardingMinutes) initial.dailyMinutes else 5)
    }
    var weeklyGoal by remember(initial.weeklyGoalDays) {
        mutableIntStateOf(initial.weeklyGoalDays.coerceIn(3, 7))
    }
    var reminderHour by remember(initial.reminderHour) {
        mutableIntStateOf(initial.reminderHour.coerceIn(0, 23))
    }
    var reminderMinute by remember(initial.reminderMinute) {
        mutableIntStateOf(if (initial.reminderMinute == 30) 30 else 0)
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SectionLabel(text = "Step ${step + 1} of 3")
            when (step) {
                0 -> {
                    Text(
                        text = "How much time\na day?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Pick a daily target. Short and done beats perfect and skipped — you can change it anytime.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OnboardingMinutes.forEach { minutes ->
                            FilterChip(
                                selected = dailyMinutes == minutes,
                                onClick = { dailyMinutes = minutes },
                                label = {
                                    Text(
                                        text = "$minutes min",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .semantics {
                                        contentDescription = "$minutes minutes per day"
                                    }
                            )
                        }
                    }
                }

                1 -> {
                    Text(
                        text = "How many days\na week?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "A weekly goal, not a brittle daily streak. Rest days are planned, and a miss does not erase your longest run.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        OutlinedButton(
                            onClick = { if (weeklyGoal > 3) weeklyGoal-- },
                            enabled = weeklyGoal > 3,
                            modifier = Modifier.size(48.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                        ) {
                            Text(
                                text = "−",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.semantics {
                                    contentDescription = "Fewer days per week"
                                }
                            )
                        }
                        Text(
                            text = "$weeklyGoal",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier
                                .weight(1f)
                                .semantics { contentDescription = "$weeklyGoal days per week" },
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                        OutlinedButton(
                            onClick = { if (weeklyGoal < 7) weeklyGoal++ },
                            enabled = weeklyGoal < 7,
                            modifier = Modifier.size(48.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(0.dp)
                        ) {
                            Text(
                                text = "+",
                                style = MaterialTheme.typography.titleLarge,
                                modifier = Modifier.semantics {
                                    contentDescription = "More days per week"
                                }
                            )
                        }
                    }
                    Text(
                        text = "days this week",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }

                else -> {
                    Text(
                        text = "When should\nwe remind you?",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Anchor it to a cue you already have — after breakfast, say. You can allow notifications later in Settings.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SectionLabel(text = "Hour")
                    val hours = (OnboardingHours + reminderHour).distinct().sorted()
                    hours.chunked(4).forEach { rowHours ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowHours.forEach { hour ->
                                FilterChip(
                                    selected = reminderHour == hour,
                                    onClick = { reminderHour = hour },
                                    label = {
                                        Text(
                                            text = String.format(Locale.getDefault(), "%02d", hour),
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .semantics {
                                            contentDescription = "Reminder hour $hour"
                                        }
                                )
                            }
                            repeat(4 - rowHours.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                    SectionLabel(text = "Minute")
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(0, 30).forEach { minute ->
                            FilterChip(
                                selected = reminderMinute == minute,
                                onClick = { reminderMinute = minute },
                                label = {
                                    Text(
                                        text = String.format(Locale.getDefault(), "%02d", minute),
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .semantics {
                                        contentDescription = "Reminder minute $minute"
                                    }
                            )
                        }
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Text(
                            text = "No notification permission is asked here. Turn reminders on and allow notifications later in Settings when the cue fits your day.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (step == 2) {
                Text(
                    text = "Reminder at " +
                        String.format(Locale.US, "%02d:%02d", reminderHour, reminderMinute),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier
                        .fillMaxWidth()
                        .semantics {
                            contentDescription =
                                "Reminder at $reminderHour" +
                                    String.format(Locale.US, ":%02d", reminderMinute)
                        },
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
            }
            if (step > 0) {
                TextButton(
                    onClick = { step-- },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text(text = "Back", style = MaterialTheme.typography.labelLarge)
                }
            }
            PrimaryCta(
                text = if (step == 2) "Start tomorrow-ready" else "Continue",
                onClick = {
                    if (step < 2) {
                        step++
                    } else {
                        onFinish(
                            initial.copy(
                                dailyMinutes = dailyMinutes,
                                weeklyGoalDays = weeklyGoal,
                                reminderHour = reminderHour,
                                reminderMinute = reminderMinute,
                                onboardingDone = true
                            )
                        )
                    }
                }
            )
        }
    }
}
