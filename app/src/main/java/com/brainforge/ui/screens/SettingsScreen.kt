package com.brainforge.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.brainforge.data.ThemeMode
import com.brainforge.data.UiSettings
import com.brainforge.ui.components.PrimaryCta
import com.brainforge.ui.components.SectionLabel
import java.util.Locale
import kotlinx.coroutines.launch

private val ReminderHours = listOf(6, 7, 8, 12, 18, 19, 20, 21)
private val DailyMinuteChoices = listOf(3, 5, 10)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: UiSettings,
    onDailyMinutes: (Int) -> Unit = {},
    onWeeklyGoal: (Int) -> Unit = {},
    onReminderTime: (Int, Int) -> Unit = { _, _ -> },
    onRemindersToggle: (Boolean) -> Unit = {},
    onThemeMode: (ThemeMode) -> Unit = {},
    onHaptics: (Boolean) -> Unit = {},
    onSound: (Boolean) -> Unit = {},
    onReduceMotion: (Boolean) -> Unit = {},
    // Suspend: export/import hit the repository. Deviates from a plain
    // () -> String / (String) -> Unit shorthand so the screen can await
    // the real result instead of reporting a fake success.
    onExport: suspend () -> String = { "" },
    onImport: suspend (String) -> Result<Int> = { Result.success(0) },
    onShowHonest: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var importText by remember { mutableStateOf("") }
    var dataStatus by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )

        SettingsCard {
            SectionLabel(text = "Theme")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeMode.entries.forEach { mode ->
                    FilterChip(
                        selected = settings.themeMode == mode,
                        onClick = { onThemeMode(mode) },
                        label = {
                            Text(
                                text = when (mode) {
                                    ThemeMode.SYSTEM -> "System"
                                    ThemeMode.LIGHT -> "Light"
                                    ThemeMode.DARK -> "Dark"
                                },
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .semantics {
                                contentDescription = "Theme ${mode.name.lowercase(Locale.getDefault())}"
                            }
                    )
                }
            }
        }

        SettingsCard {
            SectionLabel(text = "Feedback")
            SettingToggleRow(
                label = "Haptics",
                description = "Vibrate on feedback.",
                checked = settings.haptics,
                onCheckedChange = onHaptics
            )
            SettingToggleRow(
                label = "Sound",
                description = "Play feedback sounds.",
                checked = settings.sound,
                onCheckedChange = onSound
            )
            SettingToggleRow(
                label = "Reduce motion",
                description = "Crossfade instead of animation.",
                checked = settings.reduceMotion,
                onCheckedChange = onReduceMotion
            )
        }

        SettingsCard {
            SectionLabel(text = "Daily plan")
            Text(
                text = "Daily minutes",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DailyMinuteChoices.forEach { minutes ->
                    FilterChip(
                        selected = settings.dailyMinutes == minutes,
                        onClick = { onDailyMinutes(minutes) },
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
            if (settings.dailyMinutes !in DailyMinuteChoices) {
                Text(
                    text = "Current: ${settings.dailyMinutes} min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "Weekly goal",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                OutlinedButton(
                    onClick = { onWeeklyGoal(settings.weeklyGoalDays - 1) },
                    enabled = settings.weeklyGoalDays > 1,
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
                    text = "${settings.weeklyGoalDays} days a week",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .weight(1f)
                        .semantics {
                            contentDescription = "Weekly goal ${settings.weeklyGoalDays} days"
                        },
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                OutlinedButton(
                    onClick = { onWeeklyGoal(settings.weeklyGoalDays + 1) },
                    enabled = settings.weeklyGoalDays < 7,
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
        }

        SettingsCard {
            SectionLabel(text = "Reminder")
            SettingToggleRow(
                label = "Reminders",
                description = "Daily cue at your chosen time.",
                checked = settings.remindersEnabled,
                onCheckedChange = onRemindersToggle
            )
            Text(
                text = "Time",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            val hours = (ReminderHours + settings.reminderHour).distinct().sorted()
            hours.chunked(4).forEach { rowHours ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowHours.forEach { hour ->
                        FilterChip(
                            selected = settings.reminderHour == hour,
                            onClick = { onReminderTime(hour, settings.reminderMinute) },
                            label = {
                                Text(
                                    text = String.format(Locale.getDefault(), "%02d", hour),
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .semantics { contentDescription = "Reminder hour $hour" }
                        )
                    }
                    repeat(4 - rowHours.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0, 30).forEach { minute ->
                    FilterChip(
                        selected = settings.reminderMinute == minute,
                        onClick = { onReminderTime(settings.reminderHour, minute) },
                        label = {
                            Text(
                                text = String.format(Locale.getDefault(), "%02d", minute),
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .semantics { contentDescription = "Reminder minute $minute" }
                    )
                }
                Spacer(modifier = Modifier.weight(2f))
            }
            Text(
                text = "Reminder at " + String.format(Locale.US, "%02d:%02d", settings.reminderHour, settings.reminderMinute),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "On Realme UI also enable Autostart + unrestricted battery for BrainForge in system Settings, or reminders may be delayed.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (!settings.remindersEnabled) {
                Text(
                    text = "Notification permission is asked in context. You can turn this on and allow notifications later.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        SettingsCard {
            SectionLabel(text = "Your data")
            Text(
                text = "Export copies a JSON backup of everything to the clipboard. Import replaces your data with a pasted backup.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PrimaryCta(
                text = "Export backup",
                onClick = {
                    scope.launch {
                        dataStatus = runCatching { onExport() }.fold(
                            onSuccess = { json ->
                                clipboard.setText(AnnotatedString(json))
                                "Backup copied to clipboard (${json.length} characters)."
                            },
                            onFailure = { error ->
                                "Export failed: ${error.message ?: "unknown error"}"
                            }
                        )
                    }
                }
            )
            OutlinedTextField(
                value = importText,
                onValueChange = { importText = it },
                label = { Text(text = "Paste backup JSON") },
                placeholder = { Text(text = "{ ... }") },
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 6
            )
            PrimaryCta(
                text = "Import backup",
                onClick = {
                    val json = importText
                    scope.launch {
                        dataStatus = onImport(json).fold(
                            onSuccess = { count ->
                                "Imported $count records."
                            },
                            onFailure = { error ->
                                "Import failed: ${error.message ?: "unknown error"}"
                            }
                        )
                    }
                },
                enabled = importText.isNotBlank()
            )
            val status = dataStatus
            if (status != null) {
                Text(
                    text = status,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.semantics { contentDescription = status }
                )
            }
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 72.dp)
                .clickable { onShowHonest() }
                .semantics { contentDescription = "Open the honest part" },
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SectionLabel(text = "Evidence")
                Text(
                    text = "The honest part",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "What these exercises do and don't claim.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SettingsCard(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    Card(
        modifier = modifier.fillMaxWidth(),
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
            content()
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = label }
        )
    }
}
