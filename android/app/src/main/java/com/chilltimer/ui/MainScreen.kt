package com.chilltimer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.chilltimer.data.ChillTimerUiState
import com.chilltimer.data.ChillTimerViewModel
import com.chilltimer.ui.screens.RemoteScreen
import com.chilltimer.ui.screens.SchedulesScreen
import com.chilltimer.ui.screens.SetupScreen
import com.chilltimer.ui.screens.SleepScreen
import com.chilltimer.ui.theme.AmberContainer
import com.chilltimer.ui.theme.AmberWarn
import com.chilltimer.ui.theme.EmeraldOk
import com.chilltimer.ui.theme.FrostCyan
import com.chilltimer.ui.theme.FrostDeep
import com.chilltimer.ui.theme.FrostIce
import com.chilltimer.ui.theme.MidnightBg
import com.chilltimer.ui.theme.SlateSurface
import com.chilltimer.ui.theme.TextPrimary
import com.chilltimer.ui.theme.TextSecondary

private enum class ChillTab(val label: String, val icon: ImageVector) {
    SLEEP("Sleep", Icons.Rounded.Bedtime),
    SCHEDULES("Schedules", Icons.Rounded.Schedule),
    REMOTE("Remote", Icons.Rounded.SettingsRemote),
    SETUP("Setup", Icons.Rounded.Tune),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    state: ChillTimerUiState,
    viewModel: ChillTimerViewModel,
    onRequestNotificationPermission: () -> Unit,
) {
    var currentTab by rememberSaveable { mutableStateOf(ChillTab.SLEEP) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val activeProfileLabel = if (state.profile.useCustomOffSignal && state.profile.customOffSignal != null) {
        "Custom IR"
    } else {
        state.brands.firstOrNull { it.id == state.profile.brandId }?.name
            ?: state.profile.brandId.replaceFirstChar { it.uppercase() }
    }

    Scaffold(
        containerColor = MidnightBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MidnightBg,
                    titleContentColor = TextPrimary,
                ),
                title = {
                    Column {
                        Text(
                            text = "ChillTimer",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = TextPrimary
                        )
                        Text(
                            text = "$activeProfileLabel · Tap to pair",
                            style = MaterialTheme.typography.bodySmall,
                            color = FrostIce,
                            modifier = Modifier.clickable { currentTab = ChillTab.SETUP }
                        )
                    }
                },
                actions = {
                    Surface(
                        color = if (state.hasIrEmitter) {
                            EmeraldOk.copy(alpha = 0.14f)
                        } else {
                            AmberContainer
                        },
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(
                            1.dp,
                            if (state.hasIrEmitter) EmeraldOk.copy(alpha = 0.45f) else AmberWarn.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .background(
                                        color = if (state.isTransmitting) FrostCyan else if (state.hasIrEmitter) EmeraldOk else AmberWarn,
                                        shape = CircleShape
                                    )
                            )
                            Text(
                                text = if (state.isTransmitting) "Sending IR" else if (state.hasIrEmitter) "IR Ready" else "No IR",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.isTransmitting) FrostCyan else if (state.hasIrEmitter) EmeraldOk else AmberWarn,
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = SlateSurface,
                contentColor = TextPrimary
            ) {
                ChillTab.entries.forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(imageVector = tab.icon, contentDescription = tab.label)
                        },
                        label = { Text(tab.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = FrostCyan,
                            selectedTextColor = FrostCyan,
                            indicatorColor = FrostDeep.copy(alpha = 0.65f),
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (!state.hasIrEmitter) {
                WarningBanner(
                    text = "No built-in IR blaster detected. You can configure schedules and preview UI, but IR transmission requires a phone with an IR emitter (e.g. Xiaomi/Redmi/POCO)."
                )
            } else if (!state.isNativeLoaded) {
                WarningBanner(
                    text = "Native IR engine (libchilltimer_core.so) is not packaged in this build yet."
                )
            }

            when (currentTab) {
                ChillTab.SLEEP -> SleepScreen(
                    state = state,
                    onStartTimer = viewModel::startSleepTimer,
                    onExtendTimer = viewModel::extendSleepTimer,
                    onCancelTimer = viewModel::cancelSleepTimer,
                    onTurnAcOffNow = viewModel::turnAcOffNow,
                )

                ChillTab.SCHEDULES -> SchedulesScreen(
                    state = state,
                    onSaveSchedule = viewModel::saveSchedule,
                    onToggleSchedule = viewModel::toggleSchedule,
                    onDeleteSchedule = viewModel::deleteSchedule,
                )

                ChillTab.REMOTE -> RemoteScreen(
                    state = state,
                    onPowerOn = { viewModel.sendRemotePower(true) },
                    onPowerOff = { viewModel.sendRemotePower(false) },
                    onAdjustTemp = viewModel::adjustRemoteTemp,
                    onSelectMode = viewModel::setRemoteMode,
                    onSelectFan = viewModel::setRemoteFan,
                )

                ChillTab.SETUP -> SetupScreen(
                    state = state,
                    onSelectBrand = viewModel::selectBuiltInBrand,
                    onTestBrandOff = viewModel::testBrandOff,
                    onTestBrandCommand = viewModel::testBrandCommand,
                    onParseAndTestCustomIr = viewModel::parseAndTestCustomIr,
                    onTestCustomSignal = viewModel::testCustomSignal,
                    onSaveCustomOffSignal = viewModel::saveCustomOffSignal,
                    onUpdateReliability = viewModel::updateReliabilitySettings,
                    onRequestNotificationPermission = onRequestNotificationPermission,
                )
            }
        }
    }
}

@Composable
private fun WarningBanner(text: String) {
    Surface(
        color = AmberContainer,
        border = BorderStroke(1.dp, AmberWarn.copy(alpha = 0.45f)),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Warning,
                contentDescription = null,
                tint = AmberWarn,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = TextPrimary
            )
        }
    }
}
