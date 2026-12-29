package com.chilltimer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chilltimer.alarm.MiuiSetupHelper
import com.chilltimer.core.IrSignal
import com.chilltimer.core.ReliabilitySettings
import com.chilltimer.data.ChillTimerUiState
import com.chilltimer.ui.theme.AmberWarn
import com.chilltimer.ui.theme.CoralDanger
import com.chilltimer.ui.theme.EmeraldOk
import com.chilltimer.ui.theme.FrostCyan
import com.chilltimer.ui.theme.FrostDeep
import com.chilltimer.ui.theme.FrostIce
import com.chilltimer.ui.theme.SlateBorder
import com.chilltimer.ui.theme.SlateCard
import com.chilltimer.ui.theme.SlateCardElevated
import com.chilltimer.ui.theme.TextPrimary
import com.chilltimer.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetupScreen(
    state: ChillTimerUiState,
    onSelectBrand: (String) -> Unit,
    onTestBrandOff: (String) -> Unit,
    onParseAndTestCustomIr: (String, String) -> Unit,
    onTestCustomSignal: (IrSignal) -> Unit,
    onSaveCustomOffSignal: (IrSignal) -> Unit,
    onUpdateReliability: (ReliabilitySettings) -> Unit,
    onRequestNotificationPermission: () -> Unit,
) {
    val context = LocalContext.current
    var selectedFormat by rememberSaveable { mutableStateOf("auto") }
    var customIrInput by rememberSaveable { mutableStateOf("") }

    val selectedBrand = state.brands.firstOrNull { it.id == state.profile.brandId }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. AC Pairing Wizard Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SlateCard),
            border = BorderStroke(1.dp, SlateBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "AC Pairing Wizard",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Aim the top IR blaster at your AC, pick your brand, and tap Test OFF until your unit beeps.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    state.brands.forEach { brand ->
                        val isSelected = !state.profile.useCustomOffSignal && state.profile.brandId == brand.id
                        FilterChip(
                            selected = isSelected,
                            onClick = { onSelectBrand(brand.id) },
                            label = { Text(brand.name.substringBefore(" /")) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FrostDeep,
                                selectedLabelColor = FrostIce
                            )
                        )
                    }
                }

                if (selectedBrand != null) {
                    Text(
                        text = "${selectedBrand.name} — ${selectedBrand.notes}",
                        style = MaterialTheme.typography.bodySmall,
                        color = FrostIce
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onTestBrandOff(state.profile.brandId) },
                        enabled = !state.isTransmitting,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FrostCyan,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PowerSettingsNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test OFF", fontWeight = FontWeight.Bold)
                    }

                    if (state.profile.useCustomOffSignal) {
                        OutlinedButton(
                            onClick = { onSelectBrand(state.profile.brandId) },
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, FrostCyan.copy(alpha = 0.6f))
                        ) {
                            Text("Use Built-in", color = FrostIce)
                        }
                    }
                }
            }
        }

        // 2. Custom IR Import Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SlateCard),
            border = BorderStroke(
                1.dp,
                if (state.profile.useCustomOffSignal) FrostCyan.copy(alpha = 0.5f) else SlateBorder
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Custom IR Import",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Have an unlisted AC? Paste Pronto Hex, Flipper Zero .ir, or raw microsecond timings.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                if (state.profile.useCustomOffSignal && state.profile.customOffSignal != null) {
                    Text(
                        text = "Active OFF signal: Custom (${state.profile.customOffSignal.name.ifBlank { "Imported" }}, ${state.profile.customOffSignal.frequencyHz / 1000} kHz)",
                        style = MaterialTheme.typography.bodySmall,
                        color = EmeraldOk
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val formats = listOf(
                        "auto" to "Auto",
                        "pronto" to "Pronto Hex",
                        "flipper" to "Flipper .ir",
                        "raw" to "Raw µs",
                    )
                    formats.forEach { (key, label) ->
                        FilterChip(
                            selected = selectedFormat == key,
                            onClick = { selectedFormat = key },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FrostDeep,
                                selectedLabelColor = FrostIce
                            )
                        )
                    }
                }

                OutlinedTextField(
                    value = customIrInput,
                    onValueChange = { customIrInput = it },
                    label = { Text("Paste IR code here") },
                    placeholder = { Text("0000 006D 0022 ... or Flipper .ir file") },
                    minLines = 3,
                    maxLines = 6,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = FrostCyan,
                        unfocusedBorderColor = SlateBorder,
                        focusedTextColor = TextPrimary,
                        unfocusedTextColor = TextPrimary,
                    )
                )

                if (state.customParseError != null) {
                    Text(
                        text = state.customParseError,
                        style = MaterialTheme.typography.bodySmall,
                        color = CoralDanger
                    )
                }

                Button(
                    onClick = { onParseAndTestCustomIr(selectedFormat, customIrInput) },
                    enabled = !state.isTransmitting && customIrInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = SlateCardElevated,
                        contentColor = FrostIce
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Parse & Test", fontWeight = FontWeight.SemiBold)
                }

                if (state.parsedCustomSignals.isNotEmpty()) {
                    HorizontalDivider(color = SlateBorder)
                    state.parsedCustomSignals.forEachIndexed { idx, signal ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = signal.name.ifBlank { "Signal ${idx + 1}" },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = TextPrimary
                                )
                                Text(
                                    text = "${signal.frequencyHz / 1000} kHz · ${signal.patternUs.size} pulses",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            OutlinedButton(
                                onClick = { onTestCustomSignal(signal) },
                                enabled = !state.isTransmitting,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Text("Test", color = FrostIce)
                            }
                            FilledTonalButton(
                                onClick = { onSaveCustomOffSignal(signal) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.filledTonalButtonColors(
                                    containerColor = FrostDeep,
                                    contentColor = FrostIce
                                )
                            ) {
                                Text("Save OFF")
                            }
                        }
                    }
                }
            }
        }

        // 3. Xiaomi / MIUI / HyperOS Reliability Checklist Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = SlateCard),
            border = BorderStroke(1.dp, SlateBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (state.isXiaomiDevice) {
                        "Xiaomi / MIUI / HyperOS Reliability"
                    } else {
                        "Background Alarm Reliability"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Enable these so scheduled AC shutoffs fire on time even when your screen is off overnight.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )

                ChecklistRow(
                    title = "Exact Alarms",
                    subtitle = if (state.canScheduleExactAlarms) "Allowed" else "Required for exact shutoff timing",
                    isOk = state.canScheduleExactAlarms,
                    actionLabel = "Grant",
                    onAction = { MiuiSetupHelper.openExactAlarmSettings(context) }
                )

                ChecklistRow(
                    title = "Battery Optimization",
                    subtitle = if (state.isIgnoringBatteryOptimizations) {
                        "Unrestricted (recommended)"
                    } else {
                        "Set to No Restrictions to prevent Doze kills"
                    },
                    isOk = state.isIgnoringBatteryOptimizations,
                    actionLabel = "Fix",
                    onAction = { MiuiSetupHelper.requestIgnoreBatteryOptimizations(context) }
                )

                ChecklistRow(
                    title = "Notifications",
                    subtitle = if (state.hasNotificationPermission) {
                        "Allowed for 2-min aim reminders"
                    } else {
                        "Allow pre-fire aim reminders & results"
                    },
                    isOk = state.hasNotificationPermission,
                    actionLabel = "Allow",
                    onAction = { onRequestNotificationPermission() }
                )

                ChecklistRow(
                    title = "MIUI / HyperOS Autostart",
                    subtitle = "Enable Autostart so alarms survive reboots",
                    isOk = false,
                    neutralStatus = true,
                    actionLabel = "Open",
                    onAction = { MiuiSetupHelper.openMiuiAutostartSettings(context) }
                )

                HorizontalDivider(color = SlateBorder)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Default 3x Repeat IR Burst", color = TextPrimary)
                        Text(
                            "Transmits 3 times (1s gap) on scheduled shutoff",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = state.reliability.defaultRepeatBurstCount >= 3,
                        onCheckedChange = { enabled ->
                            onUpdateReliability(
                                state.reliability.copy(
                                    defaultRepeatBurstCount = if (enabled) 3 else 1
                                )
                            )
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = FrostCyan)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Default 2-min Aim Reminder", color = TextPrimary)
                        Text(
                            "Notifies 2 min before sleep timer fires",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Switch(
                        checked = state.reliability.preFireReminderEnabled,
                        onCheckedChange = { enabled ->
                            onUpdateReliability(
                                state.reliability.copy(preFireReminderEnabled = enabled)
                            )
                        },
                        colors = SwitchDefaults.colors(checkedTrackColor = FrostCyan)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ChecklistRow(
    title: String,
    subtitle: String,
    isOk: Boolean,
    neutralStatus: Boolean = false,
    actionLabel: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isOk) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
            contentDescription = null,
            tint = when {
                isOk -> EmeraldOk
                neutralStatus -> FrostCyan
                else -> AmberWarn
            },
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        if (!isOk) {
            FilledTonalButton(
                onClick = onAction,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = SlateCardElevated,
                    contentColor = FrostIce
                )
            ) {
                Text(actionLabel)
            }
        }
    }
}
