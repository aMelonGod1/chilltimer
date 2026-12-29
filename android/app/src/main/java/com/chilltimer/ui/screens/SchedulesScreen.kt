package com.chilltimer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chilltimer.core.AcCommand
import com.chilltimer.core.AcFanSpeed
import com.chilltimer.core.AcMode
import com.chilltimer.core.AcSchedule
import com.chilltimer.core.ScheduleAction
import com.chilltimer.data.ChillTimerUiState
import com.chilltimer.ui.theme.CoralDanger
import com.chilltimer.ui.theme.FrostCyan
import com.chilltimer.ui.theme.FrostDeep
import com.chilltimer.ui.theme.FrostIce
import com.chilltimer.ui.theme.SlateBorder
import com.chilltimer.ui.theme.SlateCard
import com.chilltimer.ui.theme.SlateSurface
import com.chilltimer.ui.theme.TextPrimary
import com.chilltimer.ui.theme.TextSecondary
import java.util.Locale
import java.util.UUID

@Composable
fun SchedulesScreen(
    state: ChillTimerUiState,
    onSaveSchedule: (AcSchedule) -> Unit,
    onToggleSchedule: (String, Boolean) -> Unit,
    onDeleteSchedule: (String) -> Unit,
) {
    var editingSchedule by remember { mutableStateOf<AcSchedule?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        if (state.schedules.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = FrostCyan,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "No Clock Schedules Yet",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Create recurring shutoffs like \"5:00 PM Daily\" or overnight cool schedules.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(20.dp))
                Button(
                    onClick = { showCreateDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = FrostCyan)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Text(" Add Schedule", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(state.schedules, key = { it.id }) { schedule ->
                    ScheduleCard(
                        schedule = schedule,
                        onClick = { editingSchedule = schedule },
                        onToggle = { enabled -> onToggleSchedule(schedule.id, enabled) },
                        onDelete = { onDeleteSchedule(schedule.id) },
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = FrostCyan,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "Add schedule")
        }
    }

    if (showCreateDialog) {
        val defaultReminder = if (state.reliability.preFireReminderEnabled) {
            state.reliability.defaultPreFireReminderMins
        } else {
            null
        }
        ScheduleEditorDialog(
            initial = AcSchedule(
                id = UUID.randomUUID().toString(),
                label = "Afternoon AC Shutoff",
                hour = 17,
                minute = 0,
                repeatDays = AcSchedule.ALL_DAYS,
                action = ScheduleAction.PowerOff,
                enabled = true,
                preFireReminderMins = defaultReminder,
                repeatBurstCount = state.reliability.defaultRepeatBurstCount,
                burstGapMs = state.reliability.defaultBurstGapMs,
            ),
            isNew = true,
            onDismiss = { showCreateDialog = false },
            onSave = { schedule ->
                onSaveSchedule(schedule)
                showCreateDialog = false
            }
        )
    }

    editingSchedule?.let { existing ->
        ScheduleEditorDialog(
            initial = existing,
            isNew = false,
            onDismiss = { editingSchedule = null },
            onSave = { updated ->
                onSaveSchedule(updated)
                editingSchedule = null
            }
        )
    }
}

@Composable
private fun ScheduleCard(
    schedule: AcSchedule,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = SlateCard),
        border = BorderStroke(
            1.dp,
            if (schedule.enabled) FrostCyan.copy(alpha = 0.35f) else SlateBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formatTime12h(schedule.hour, schedule.minute),
                    style = MaterialTheme.typography.headlineMedium,
                    color = if (schedule.enabled) TextPrimary else TextSecondary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = schedule.label,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (schedule.enabled) FrostIce else TextSecondary
                )
                Spacer(modifier = Modifier.height(4.dp))
                val actionSummary = when (val act = schedule.action) {
                    is ScheduleAction.PowerOff -> "Power OFF"
                    is ScheduleAction.ApplyState ->
                        "${act.command.mode.displayName} ${act.command.tempC}°C"
                }
                val daysSummary = formatRepeatDays(schedule.repeatDays)
                val extras = buildList {
                    add("${schedule.repeatBurstCount}x burst")
                    if (schedule.preFireReminderMins != null) {
                        add("${schedule.preFireReminderMins}m reminder")
                    }
                }.joinToString(" · ")

                Text(
                    text = "$daysSummary · $actionSummary",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Text(
                    text = extras,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary.copy(alpha = 0.8f)
                )
            }

            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.Delete,
                    contentDescription = "Delete schedule",
                    tint = CoralDanger.copy(alpha = 0.85f)
                )
            }

            Switch(
                checked = schedule.enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                    checkedTrackColor = FrostCyan,
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun ScheduleEditorDialog(
    initial: AcSchedule,
    isNew: Boolean,
    onDismiss: () -> Unit,
    onSave: (AcSchedule) -> Unit,
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initial.hour,
        initialMinute = initial.minute,
        is24Hour = false
    )
    var label by remember { mutableStateOf(initial.label) }
    var selectedDays by remember { mutableStateOf(initial.repeatDays.toSet()) }
    var isPowerOff by remember { mutableStateOf(initial.action is ScheduleAction.PowerOff) }
    var coolTemp by remember {
        mutableIntStateOf((initial.action as? ScheduleAction.ApplyState)?.command?.tempC ?: 25)
    }
    var use3xBurst by remember { mutableStateOf(initial.repeatBurstCount >= 3) }
    var useReminder by remember { mutableStateOf(initial.preFireReminderMins != null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SlateSurface,
        title = {
            Text(
                text = if (isNew) "New AC Schedule" else "Edit Schedule",
                color = TextPrimary
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                TimePicker(
                    state = timePickerState,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = SlateCard,
                        selectorColor = FrostCyan,
                        periodSelectorSelectedContainerColor = FrostDeep,
                        timeSelectorSelectedContainerColor = FrostDeep,
                        timeSelectorUnselectedContainerColor = SlateCard,
                        timeSelectorSelectedContentColor = FrostIce,
                        timeSelectorUnselectedContentColor = TextPrimary,
                    )
                )

                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp)
                )

                Text("Repeat Days", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val dayLabels = listOf(
                        "mon" to "Mon",
                        "tue" to "Tue",
                        "wed" to "Wed",
                        "thu" to "Thu",
                        "fri" to "Fri",
                        "sat" to "Sat",
                        "sun" to "Sun",
                    )
                    dayLabels.forEach { (key, title) ->
                        val selected = selectedDays.contains(key)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                selectedDays = if (selected) {
                                    selectedDays - key
                                } else {
                                    selectedDays + key
                                }
                            },
                            label = { Text(title) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FrostDeep,
                                selectedLabelColor = FrostIce
                            )
                        )
                    }
                }

                Text("Action", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isPowerOff,
                        onClick = { isPowerOff = true },
                        label = { Text("Power OFF") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FrostDeep,
                            selectedLabelColor = FrostIce
                        )
                    )
                    FilterChip(
                        selected = !isPowerOff,
                        onClick = { isPowerOff = false },
                        label = { Text("Cool Temp") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = FrostDeep,
                            selectedLabelColor = FrostIce
                        )
                    )
                }

                if (!isPowerOff) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Target Cool Temp", color = TextSecondary)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TextButton(onClick = { coolTemp = (coolTemp - 1).coerceAtLeast(16) }) {
                                Text("−", color = FrostCyan)
                            }
                            Text(
                                text = "${coolTemp}°C",
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            TextButton(onClick = { coolTemp = (coolTemp + 1).coerceAtMost(30) }) {
                                Text("+", color = FrostCyan)
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("3x Repeat IR Burst", color = TextPrimary)
                        Text(
                            "Fires 3 times (1s apart) for reliability",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = use3xBurst,
                        onCheckedChange = { use3xBurst = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = FrostCyan)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("2-min Pre-fire Reminder", color = TextPrimary)
                        Text(
                            "Alerts you to aim phone at AC",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = useReminder,
                        onCheckedChange = { useReminder = it },
                        colors = SwitchDefaults.colors(checkedTrackColor = FrostCyan)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val orderedDays = AcSchedule.ALL_DAYS.filter { selectedDays.contains(it) }
                    val action = if (isPowerOff) {
                        ScheduleAction.PowerOff
                    } else {
                        ScheduleAction.ApplyState(
                            AcCommand(
                                power = true,
                                tempC = coolTemp,
                                mode = AcMode.COOL,
                                fan = AcFanSpeed.AUTO,
                            )
                        )
                    }
                    onSave(
                        initial.copy(
                            label = label.trim().ifBlank { "AC Schedule" },
                            hour = timePickerState.hour,
                            minute = timePickerState.minute,
                            repeatDays = orderedDays,
                            action = action,
                            repeatBurstCount = if (use3xBurst) 3 else 1,
                            burstGapMs = 1000L,
                            preFireReminderMins = if (useReminder) 2 else null,
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = FrostCyan)
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

private fun formatTime12h(hour: Int, minute: Int): String {
    val amPm = if (hour < 12) "AM" else "PM"
    val h = when {
        hour == 0 -> 12
        hour > 12 -> hour - 12
        else -> hour
    }
    return String.format(Locale.US, "%d:%02d %s", h, minute, amPm)
}

private fun formatRepeatDays(days: List<String>): String {
    if (days.isEmpty()) return "Once"
    if (days.size == 7) return "Daily"
    val set = days.toSet()
    if (set == setOf("mon", "tue", "wed", "thu", "fri")) return "Weekdays"
    if (set == setOf("sat", "sun")) return "Weekends"
    return days.joinToString(", ") { it.replaceFirstChar { c -> c.uppercase() } }
}
