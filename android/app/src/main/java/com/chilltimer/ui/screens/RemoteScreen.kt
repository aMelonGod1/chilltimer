package com.chilltimer.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.chilltimer.core.AcFanSpeed
import com.chilltimer.core.AcMode
import com.chilltimer.data.ChillTimerUiState
import com.chilltimer.ui.theme.CoralDeep
import com.chilltimer.ui.theme.EmeraldDeep
import com.chilltimer.ui.theme.FrostCyan
import com.chilltimer.ui.theme.FrostDeep
import com.chilltimer.ui.theme.FrostIce
import com.chilltimer.ui.theme.FrostTeal
import com.chilltimer.ui.theme.GlassBorder
import com.chilltimer.ui.theme.HeatOrange
import com.chilltimer.ui.theme.HeroGlowBottom
import com.chilltimer.ui.theme.IndigoAccent
import com.chilltimer.ui.theme.SlateCard
import com.chilltimer.ui.theme.SlateCardElevated
import com.chilltimer.ui.theme.TextPrimary
import com.chilltimer.ui.theme.TextSecondary

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RemoteScreen(
    state: ChillTimerUiState,
    onPowerOn: () -> Unit,
    onPowerOff: () -> Unit,
    onAdjustTemp: (Int) -> Unit,
    onSelectMode: (AcMode) -> Unit,
    onSelectFan: (AcFanSpeed) -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val cmd = state.remoteCommand
    val activeBrandName = state.brands.firstOrNull { it.id == state.profile.brandId }?.name
        ?: state.profile.brandId.uppercase()

    val modeAccent: Color = when (cmd.mode) {
        AcMode.COOL -> FrostCyan
        AcMode.DRY -> FrostTeal
        AcMode.HEAT -> HeatOrange
        AcMode.FAN -> IndigoAccent
        AcMode.AUTO -> FrostIce
    }

    val modeIcon: ImageVector = when (cmd.mode) {
        AcMode.COOL -> Icons.Rounded.AcUnit
        AcMode.DRY -> Icons.Rounded.WaterDrop
        AcMode.HEAT -> Icons.Rounded.WbSunny
        AcMode.FAN -> Icons.Rounded.Air
        AcMode.AUTO -> Icons.Rounded.AutoMode
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Mi Remote-style LCD Thermostat Hero Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            border = BorderStroke(1.dp, modeAccent.copy(alpha = 0.4f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(modeAccent.copy(alpha = 0.16f), HeroGlowBottom)
                        )
                    )
                    .padding(22.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        color = modeAccent.copy(alpha = 0.15f),
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, modeAccent.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = modeIcon,
                                contentDescription = null,
                                tint = modeAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (cmd.power) {
                                    "${cmd.mode.displayName} · Fan ${cmd.fan.displayName}"
                                } else {
                                    "Power OFF"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = modeAccent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = activeBrandName,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(26.dp)
                    ) {
                        FilledIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAdjustTemp(-1)
                            },
                            enabled = !state.isTransmitting && cmd.tempC > 16,
                            modifier = Modifier.size(58.dp),
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = SlateCardElevated,
                                contentColor = FrostIce
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Decrease temperature",
                                modifier = Modifier.size(28.dp)
                            )
                        }

                        Row(verticalAlignment = Alignment.Top) {
                            Text(
                                text = "${cmd.tempC}",
                                style = MaterialTheme.typography.displayLarge.copy(
                                    fontSize = 62.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = TextPrimary
                            )
                            Text(
                                text = "°C",
                                style = MaterialTheme.typography.headlineMedium,
                                color = modeAccent,
                                modifier = Modifier.padding(top = 8.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onAdjustTemp(1)
                            },
                            enabled = !state.isTransmitting && cmd.tempC < 30,
                            modifier = Modifier.size(58.dp),
                            shape = CircleShape,
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = SlateCardElevated,
                                contentColor = FrostIce
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Increase temperature",
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPowerOn()
                            },
                            enabled = !state.isTransmitting,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = EmeraldDeep,
                                contentColor = TextPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Power ON", fontWeight = FontWeight.Bold)
                        }

                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onPowerOff()
                            },
                            enabled = !state.isTransmitting,
                            modifier = Modifier
                                .weight(1f)
                                .height(54.dp),
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CoralDeep,
                                contentColor = TextPrimary
                            )
                        ) {
                            Icon(Icons.Rounded.PowerSettingsNew, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Power OFF", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Mode Selector Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = SlateCard),
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AcUnit,
                        contentDescription = null,
                        tint = FrostCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "Mode",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AcMode.entries.forEach { mode ->
                        FilterChip(
                            selected = cmd.mode == mode,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectMode(mode)
                            },
                            enabled = !state.isTransmitting,
                            label = { Text(mode.displayName) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FrostDeep,
                                selectedLabelColor = FrostIce
                            )
                        )
                    }
                }
            }
        }

        // Fan Speed Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = SlateCard),
            border = BorderStroke(1.dp, GlassBorder)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Air,
                        contentDescription = null,
                        tint = FrostCyan,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        "Fan Speed",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = TextPrimary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AcFanSpeed.entries.forEach { fan ->
                        FilterChip(
                            selected = cmd.fan == fan,
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onSelectFan(fan)
                            },
                            enabled = !state.isTransmitting,
                            label = { Text(fan.displayName) },
                            modifier = Modifier.weight(1f),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = FrostDeep,
                                selectedLabelColor = FrostIce
                            )
                        )
                    }
                }
            }
        }

        if (state.profile.useCustomOffSignal) {
            Text(
                text = "Note: Power OFF uses your saved Custom IR signal; ON/Temp/Mode/Fan use the selected built-in brand ($activeBrandName).",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }
    }
}
