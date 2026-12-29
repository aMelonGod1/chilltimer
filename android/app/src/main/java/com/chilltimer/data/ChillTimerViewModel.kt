package com.chilltimer.data

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.chilltimer.alarm.MiuiSetupHelper
import com.chilltimer.alarm.ScheduleAlarmManager
import com.chilltimer.core.AcCommand
import com.chilltimer.core.AcFanSpeed
import com.chilltimer.core.AcMode
import com.chilltimer.core.AcProfile
import com.chilltimer.core.AcSchedule
import com.chilltimer.core.ActiveSleepTimer
import com.chilltimer.core.BrandInfo
import com.chilltimer.core.IrSignal
import com.chilltimer.core.NativeBridge
import com.chilltimer.core.NativeResult
import com.chilltimer.core.ReliabilitySettings
import com.chilltimer.ir.IrBlasterController
import com.chilltimer.ir.TransmitResult
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ChillTimerUiState(
    val brands: List<BrandInfo> = emptyList(),
    val profile: AcProfile = AcProfile(),
    val activeSleepTimer: ActiveSleepTimer? = null,
    val nowEpochMs: Long = System.currentTimeMillis(),
    val schedules: List<AcSchedule> = emptyList(),
    val reliability: ReliabilitySettings = ReliabilitySettings(),
    val remoteCommand: AcCommand = AcCommand(power = true, tempC = 24, mode = AcMode.COOL, fan = AcFanSpeed.AUTO),
    val hasIrEmitter: Boolean = false,
    val isNativeLoaded: Boolean = false,
    val isXiaomiDevice: Boolean = false,
    val canScheduleExactAlarms: Boolean = true,
    val isIgnoringBatteryOptimizations: Boolean = false,
    val hasNotificationPermission: Boolean = true,
    val isTransmitting: Boolean = false,
    val parsedCustomSignals: List<IrSignal> = emptyList(),
    val customParseError: String? = null,
    val statusMessage: String? = null,
)

class ChillTimerViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = ChillTimerRepository(application)
    private val irController = IrBlasterController(application)
    private val alarmManager = ScheduleAlarmManager(application)

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<ChillTimerUiState> = _uiState.asStateFlow()

    init {
        startCountdownTicker()
    }

    private fun loadInitialState(): ChillTimerUiState {
        val app = getApplication<Application>()
        val now = System.currentTimeMillis()
        val savedTimer = repository.getActiveSleepTimer()?.takeIf { it.triggerEpochMs > now }
        if (savedTimer == null) {
            repository.saveActiveSleepTimer(null)
        }
        return ChillTimerUiState(
            brands = NativeBridge.listBrands(),
            profile = repository.getAcProfile(),
            activeSleepTimer = savedTimer,
            nowEpochMs = now,
            schedules = repository.getSchedules(),
            reliability = repository.getReliabilitySettings(),
            hasIrEmitter = irController.hasIrEmitter(),
            isNativeLoaded = NativeBridge.isNativeLoaded,
            isXiaomiDevice = MiuiSetupHelper.isXiaomiDevice(),
            canScheduleExactAlarms = MiuiSetupHelper.canScheduleExactAlarms(app),
            isIgnoringBatteryOptimizations = MiuiSetupHelper.isIgnoringBatteryOptimizations(app),
            hasNotificationPermission = MiuiSetupHelper.hasNotificationPermission(app),
        )
    }

    private fun startCountdownTicker() {
        viewModelScope.launch {
            while (true) {
                delay(1000L)
                val now = System.currentTimeMillis()
                val persistedTimer = repository.getActiveSleepTimer()
                val active = persistedTimer?.takeIf { it.triggerEpochMs > now }
                if (persistedTimer != null && active == null) {
                    repository.saveActiveSleepTimer(null)
                }
                _uiState.update { state ->
                    state.copy(
                        activeSleepTimer = active,
                        nowEpochMs = now,
                    )
                }
            }
        }
    }

    fun refreshSystemState() {
        val app = getApplication<Application>()
        val now = System.currentTimeMillis()
        val savedTimer = repository.getActiveSleepTimer()?.takeIf { it.triggerEpochMs > now }
        _uiState.update { state ->
            state.copy(
                activeSleepTimer = savedTimer,
                nowEpochMs = now,
                schedules = repository.getSchedules(),
                hasIrEmitter = irController.hasIrEmitter(),
                canScheduleExactAlarms = MiuiSetupHelper.canScheduleExactAlarms(app),
                isIgnoringBatteryOptimizations = MiuiSetupHelper.isIgnoringBatteryOptimizations(app),
                hasNotificationPermission = MiuiSetupHelper.hasNotificationPermission(app),
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    // --- Sleep Timer ---

    fun startSleepTimer(durationMins: Int) {
        val safeMins = durationMins.coerceIn(1, 720)
        val now = System.currentTimeMillis()
        val settings = _uiState.value.reliability
        val reminderMins = if (settings.preFireReminderEnabled) settings.defaultPreFireReminderMins else 0

        when (val result = NativeBridge.computeSleepTimer(safeMins, now, reminderMins)) {
            is NativeResult.Success -> {
                val timer = ActiveSleepTimer(
                    durationMins = safeMins,
                    startedAtEpochMs = now,
                    triggerEpochMs = result.value.triggerEpochMs,
                    reminderEpochMs = result.value.reminderEpochMs,
                    repeatBurstCount = settings.defaultRepeatBurstCount,
                    burstGapMs = settings.defaultBurstGapMs,
                    preFireReminderMins = reminderMins.takeIf { it > 0 },
                )
                repository.saveActiveSleepTimer(timer)
                alarmManager.scheduleSleepTimer(timer)
                _uiState.update {
                    it.copy(
                        activeSleepTimer = timer,
                        nowEpochMs = now,
                        statusMessage = "AC shutoff scheduled in $safeMins min."
                    )
                }
            }
            is NativeResult.Error -> {
                _uiState.update { it.copy(statusMessage = result.message) }
            }
        }
    }

    fun extendSleepTimer(extraMins: Int = 15) {
        val current = _uiState.value.activeSleepTimer ?: return
        val now = System.currentTimeMillis()
        val remainingMs = (current.triggerEpochMs - now).coerceAtLeast(0L)
        val remainingMins = ((remainingMs + 59_999L) / 60_000L).toInt()
        startSleepTimer(remainingMins + extraMins)
    }

    fun cancelSleepTimer() {
        alarmManager.cancelSleepTimer()
        repository.saveActiveSleepTimer(null)
        _uiState.update {
            it.copy(
                activeSleepTimer = null,
                statusMessage = "Sleep timer cancelled."
            )
        }
    }

    fun turnAcOffNow() {
        viewModelScope.launch {
            _uiState.update { it.copy(isTransmitting = true) }
            val signalRes = repository.resolveOffSignal()
            val message = when (signalRes) {
                is NativeResult.Success -> {
                    val settings = _uiState.value.reliability
                    when (val tx = irController.transmitBurst(
                        signal = signalRes.value,
                        repeatCount = settings.defaultRepeatBurstCount,
                        gapMs = settings.defaultBurstGapMs,
                    )) {
                        is TransmitResult.Success ->
                            "Sent ${tx.burstsSent}x AC OFF burst (${tx.frequencyHz / 1000} kHz)."
                        is TransmitResult.Error -> tx.message
                    }
                }
                is NativeResult.Error -> signalRes.message
            }
            _uiState.update { it.copy(isTransmitting = false, statusMessage = message) }
        }
    }

    // --- Clock Schedules ---

    fun saveSchedule(schedule: AcSchedule) {
        val updated = repository.upsertSchedule(schedule)
        if (schedule.enabled) {
            alarmManager.scheduleAcSchedule(schedule)
        } else {
            alarmManager.cancelAcSchedule(schedule.id)
        }
        _uiState.update {
            it.copy(
                schedules = updated,
                statusMessage = "Saved schedule \"${schedule.label}\"."
            )
        }
    }

    fun toggleSchedule(scheduleId: String, enabled: Boolean) {
        val existing = repository.getScheduleById(scheduleId) ?: return
        val updatedSchedule = existing.copy(enabled = enabled)
        val updatedList = repository.upsertSchedule(updatedSchedule)
        if (enabled) {
            alarmManager.scheduleAcSchedule(updatedSchedule)
        } else {
            alarmManager.cancelAcSchedule(scheduleId)
        }
        _uiState.update {
            it.copy(
                schedules = updatedList,
                statusMessage = if (enabled) {
                    "Enabled \"${existing.label}\"."
                } else {
                    "Paused \"${existing.label}\"."
                }
            )
        }
    }

    fun deleteSchedule(scheduleId: String) {
        alarmManager.cancelAcSchedule(scheduleId)
        val updated = repository.deleteSchedule(scheduleId)
        _uiState.update {
            it.copy(
                schedules = updated,
                statusMessage = "Deleted schedule."
            )
        }
    }

    // --- AC Remote ---

    fun sendRemotePower(powerOn: Boolean) {
        val next = _uiState.value.remoteCommand.copy(power = powerOn)
        _uiState.update { it.copy(remoteCommand = next) }
        transmitRemoteCommand(next)
    }

    fun adjustRemoteTemp(delta: Int) {
        val next = _uiState.value.remoteCommand.copy(
            power = true,
            tempC = (_uiState.value.remoteCommand.tempC + delta).coerceIn(16, 30)
        )
        _uiState.update { it.copy(remoteCommand = next) }
        transmitRemoteCommand(next)
    }

    fun setRemoteMode(mode: AcMode) {
        val next = _uiState.value.remoteCommand.copy(power = true, mode = mode)
        _uiState.update { it.copy(remoteCommand = next) }
        transmitRemoteCommand(next)
    }

    fun setRemoteFan(fan: AcFanSpeed) {
        val next = _uiState.value.remoteCommand.copy(power = true, fan = fan)
        _uiState.update { it.copy(remoteCommand = next) }
        transmitRemoteCommand(next)
    }

    private fun transmitRemoteCommand(command: AcCommand) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTransmitting = true) }
            val signalRes = repository.resolveCommandSignal(command)
            val message = when (signalRes) {
                is NativeResult.Success -> {
                    when (val tx = irController.transmitOnce(signalRes.value)) {
                        is TransmitResult.Success -> {
                            if (command.power) {
                                "Sent ${command.mode.displayName} ${command.tempC}°C · Fan ${command.fan.displayName}."
                            } else {
                                "Sent AC Power OFF."
                            }
                        }
                        is TransmitResult.Error -> tx.message
                    }
                }
                is NativeResult.Error -> signalRes.message
            }
            _uiState.update { it.copy(isTransmitting = false, statusMessage = message) }
        }
    }

    // --- Setup & Pairing ---

    fun selectBuiltInBrand(brandId: String) {
        val updated = _uiState.value.profile.copy(
            brandId = brandId,
            useCustomOffSignal = false,
        )
        repository.saveAcProfile(updated)
        val brandName = _uiState.value.brands.firstOrNull { it.id == brandId }?.name ?: brandId
        _uiState.update {
            it.copy(
                profile = updated,
                statusMessage = "Active AC brand set to $brandName."
            )
        }
    }

    fun testBrandOff(brandId: String) {
        testBrandCommand(brandId, AcCommand(power = false, tempC = 24, mode = AcMode.COOL, fan = AcFanSpeed.AUTO), "Power OFF")
    }

    fun testBrandCommand(brandId: String, command: AcCommand, label: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTransmitting = true) }
            val encoded = if (!command.power) {
                NativeBridge.encodeBrandOff(brandId)
            } else {
                NativeBridge.encodeAcCommand(brandId, command)
            }
            val brandName = _uiState.value.brands.firstOrNull { it.id == brandId }?.name ?: brandId
            val message = when (encoded) {
                is NativeResult.Success -> {
                    when (val tx = irController.transmitOnce(encoded.value)) {
                        is TransmitResult.Success ->
                            "Sent $label ($brandName · ${tx.frequencyHz / 1000} kHz). Did your AC beep?"
                        is TransmitResult.Error -> tx.message
                    }
                }
                is NativeResult.Error -> encoded.message
            }
            _uiState.update { it.copy(isTransmitting = false, statusMessage = message) }
        }
    }

    fun parseAndTestCustomIr(format: String, rawInput: String) {
        if (rawInput.isBlank()) {
            _uiState.update { it.copy(customParseError = "Paste Pronto Hex, Flipper .ir, or raw timings first.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isTransmitting = true, customParseError = null) }
            when (val parsed = NativeBridge.parseCustomIr(format, rawInput.trim())) {
                is NativeResult.Success -> {
                    val signals = parsed.value
                    val first = signals.first()
                    val txMessage = when (val tx = irController.transmitOnce(first)) {
                        is TransmitResult.Success ->
                            "Parsed ${signals.size} signal(s) & tested \"${first.name.ifBlank { "Signal 1" }}\" (${tx.frequencyHz / 1000} kHz)."
                        is TransmitResult.Error ->
                            "Parsed ${signals.size} signal(s), but transmit failed: ${tx.message}"
                    }
                    _uiState.update {
                        it.copy(
                            isTransmitting = false,
                            parsedCustomSignals = signals,
                            customParseError = null,
                            statusMessage = txMessage,
                        )
                    }
                }
                is NativeResult.Error -> {
                    _uiState.update {
                        it.copy(
                            isTransmitting = false,
                            parsedCustomSignals = emptyList(),
                            customParseError = parsed.message,
                        )
                    }
                }
            }
        }
    }

    fun testCustomSignal(signal: IrSignal) {
        viewModelScope.launch {
            _uiState.update { it.copy(isTransmitting = true) }
            val message = when (val tx = irController.transmitOnce(signal)) {
                is TransmitResult.Success ->
                    "Tested \"${signal.name.ifBlank { "Custom Signal" }}\" (${tx.frequencyHz / 1000} kHz)."
                is TransmitResult.Error -> tx.message
            }
            _uiState.update { it.copy(isTransmitting = false, statusMessage = message) }
        }
    }

    fun saveCustomOffSignal(signal: IrSignal) {
        val updated = _uiState.value.profile.copy(
            useCustomOffSignal = true,
            customOffSignal = signal,
        )
        repository.saveAcProfile(updated)
        _uiState.update {
            it.copy(
                profile = updated,
                statusMessage = "Saved \"${signal.name.ifBlank { "Custom OFF" }}\" as active OFF signal."
            )
        }
    }

    fun updateReliabilitySettings(settings: ReliabilitySettings) {
        repository.saveReliabilitySettings(settings)
        _uiState.update {
            it.copy(
                reliability = settings,
                statusMessage = "Updated reliability defaults."
            )
        }
    }
}
