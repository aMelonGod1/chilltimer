package com.chilltimer.core

import org.json.JSONArray
import org.json.JSONObject

data class BrandInfo(
    val id: String,
    val name: String,
    val notes: String,
)

data class IrSignal(
    val frequencyHz: Int,
    val patternUs: IntArray,
    val name: String = "",
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("frequency_hz", frequencyHz)
        put("pattern_us", JSONArray().apply {
            patternUs.forEach { put(it) }
        })
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is IrSignal) return false
        return frequencyHz == other.frequencyHz &&
            name == other.name &&
            patternUs.contentEquals(other.patternUs)
    }

    override fun hashCode(): Int {
        var result = frequencyHz
        result = 31 * result + patternUs.contentHashCode()
        result = 31 * result + name.hashCode()
        return result
    }

    companion object {
        fun fromJson(obj: JSONObject): IrSignal {
            val arr = obj.getJSONArray("pattern_us")
            val pattern = IntArray(arr.length()) { idx -> arr.getInt(idx) }
            return IrSignal(
                frequencyHz = obj.getInt("frequency_hz"),
                patternUs = pattern,
                name = obj.optString("name", ""),
            )
        }
    }
}

enum class AcMode(val wireValue: String, val displayName: String) {
    COOL("cool", "Cool"),
    DRY("dry", "Dry"),
    FAN("fan", "Fan"),
    HEAT("heat", "Heat"),
    AUTO("auto", "Auto");

    companion object {
        fun fromWire(value: String?): AcMode =
            entries.firstOrNull { it.wireValue.equals(value, ignoreCase = true) } ?: COOL
    }
}

enum class AcFanSpeed(val wireValue: String, val displayName: String) {
    AUTO("auto", "Auto"),
    LOW("low", "Low"),
    MEDIUM("med", "Med"),
    HIGH("high", "High");

    companion object {
        fun fromWire(value: String?): AcFanSpeed = when (value?.lowercase()) {
            "low" -> LOW
            "med", "medium" -> MEDIUM
            "high" -> HIGH
            else -> AUTO
        }
    }
}

data class AcCommand(
    val power: Boolean = true,
    val tempC: Int = 24,
    val mode: AcMode = AcMode.COOL,
    val fan: AcFanSpeed = AcFanSpeed.AUTO,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("power", power)
        put("temp_c", tempC.coerceIn(16, 30))
        put("mode", mode.wireValue)
        put("fan", fan.wireValue)
    }

    companion object {
        fun fromJson(obj: JSONObject): AcCommand = AcCommand(
            power = obj.optBoolean("power", false),
            tempC = obj.optInt("temp_c", 24).coerceIn(16, 30),
            mode = AcMode.fromWire(obj.optString("mode", "cool")),
            fan = AcFanSpeed.fromWire(obj.optString("fan", "auto")),
        )
    }
}

sealed class ScheduleAction {
    data object PowerOff : ScheduleAction()
    data class ApplyState(val command: AcCommand) : ScheduleAction()

    fun toJson(): JSONObject = when (this) {
        is PowerOff -> JSONObject().apply {
            put("type", "power_off")
        }
        is ApplyState -> JSONObject().apply {
            put("type", "apply_state")
            put("command", command.toJson())
        }
    }

    companion object {
        fun fromJson(obj: JSONObject?): ScheduleAction {
            if (obj == null) return PowerOff
            return when (obj.optString("type", "power_off")) {
                "apply_state" -> ApplyState(
                    command = AcCommand.fromJson(obj.optJSONObject("command") ?: JSONObject())
                )
                else -> PowerOff
            }
        }
    }
}

data class AcSchedule(
    val id: String,
    val label: String,
    val hour: Int,
    val minute: Int,
    val repeatDays: List<String>,
    val action: ScheduleAction,
    val enabled: Boolean = true,
    val preFireReminderMins: Int? = 2,
    val repeatBurstCount: Int = 3,
    val burstGapMs: Long = 1000L,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("label", label)
        put("hour", hour.coerceIn(0, 23))
        put("minute", minute.coerceIn(0, 59))
        put("repeat_days", JSONArray().apply {
            repeatDays.forEach { put(it) }
        })
        put("action", action.toJson())
        put("enabled", enabled)
        if (preFireReminderMins != null && preFireReminderMins > 0) {
            put("pre_fire_reminder_mins", preFireReminderMins)
        } else {
            put("pre_fire_reminder_mins", JSONObject.NULL)
        }
        put("repeat_burst_count", repeatBurstCount.coerceIn(1, 5))
        put("burst_gap_ms", burstGapMs.coerceIn(250L, 5000L))
    }

    companion object {
        val ALL_DAYS = listOf("mon", "tue", "wed", "thu", "fri", "sat", "sun")

        fun fromJson(obj: JSONObject): AcSchedule {
            val daysArr = obj.optJSONArray("repeat_days")
            val days = buildList {
                if (daysArr != null) {
                    for (i in 0 until daysArr.length()) {
                        add(daysArr.getString(i))
                    }
                }
            }
            val reminder = if (obj.isNull("pre_fire_reminder_mins")) {
                null
            } else {
                obj.optInt("pre_fire_reminder_mins", 2).takeIf { it > 0 }
            }
            return AcSchedule(
                id = obj.getString("id"),
                label = obj.optString("label", "AC Schedule"),
                hour = obj.optInt("hour", 17).coerceIn(0, 23),
                minute = obj.optInt("minute", 0).coerceIn(0, 59),
                repeatDays = days,
                action = ScheduleAction.fromJson(obj.optJSONObject("action")),
                enabled = obj.optBoolean("enabled", true),
                preFireReminderMins = reminder,
                repeatBurstCount = obj.optInt("repeat_burst_count", 3).coerceIn(1, 5),
                burstGapMs = obj.optLong("burst_gap_ms", 1000L).coerceIn(250L, 5000L),
            )
        }
    }
}

data class AcProfile(
    val brandId: String = "mhi_152",
    val useCustomOffSignal: Boolean = false,
    val customOffSignal: IrSignal? = null,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("brand_id", brandId)
        put("use_custom_off_signal", useCustomOffSignal)
        if (customOffSignal != null) {
            put("custom_off_signal", customOffSignal.toJson())
        } else {
            put("custom_off_signal", JSONObject.NULL)
        }
    }

    companion object {
        fun fromJson(obj: JSONObject): AcProfile = AcProfile(
            brandId = obj.optString("brand_id", "mhi_152"),
            useCustomOffSignal = obj.optBoolean("use_custom_off_signal", false),
            customOffSignal = obj.optJSONObject("custom_off_signal")?.let { IrSignal.fromJson(it) },
        )
    }
}

data class ActiveSleepTimer(
    val durationMins: Int,
    val startedAtEpochMs: Long,
    val triggerEpochMs: Long,
    val reminderEpochMs: Long?,
    val repeatBurstCount: Int = 3,
    val burstGapMs: Long = 1000L,
    val preFireReminderMins: Int? = 2,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("duration_mins", durationMins)
        put("started_at_epoch_ms", startedAtEpochMs)
        put("trigger_epoch_ms", triggerEpochMs)
        if (reminderEpochMs != null) {
            put("reminder_epoch_ms", reminderEpochMs)
        } else {
            put("reminder_epoch_ms", JSONObject.NULL)
        }
        put("repeat_burst_count", repeatBurstCount)
        put("burst_gap_ms", burstGapMs)
        if (preFireReminderMins != null) {
            put("pre_fire_reminder_mins", preFireReminderMins)
        } else {
            put("pre_fire_reminder_mins", JSONObject.NULL)
        }
    }

    companion object {
        fun fromJson(obj: JSONObject): ActiveSleepTimer = ActiveSleepTimer(
            durationMins = obj.optInt("duration_mins", 60),
            startedAtEpochMs = obj.optLong("started_at_epoch_ms", System.currentTimeMillis()),
            triggerEpochMs = obj.getLong("trigger_epoch_ms"),
            reminderEpochMs = if (obj.isNull("reminder_epoch_ms")) null else obj.optLong("reminder_epoch_ms"),
            repeatBurstCount = obj.optInt("repeat_burst_count", 3),
            burstGapMs = obj.optLong("burst_gap_ms", 1000L),
            preFireReminderMins = if (obj.isNull("pre_fire_reminder_mins")) null else obj.optInt("pre_fire_reminder_mins"),
        )
    }
}

data class ReliabilitySettings(
    val defaultRepeatBurstCount: Int = 3,
    val defaultBurstGapMs: Long = 1000L,
    val defaultPreFireReminderMins: Int = 2,
    val preFireReminderEnabled: Boolean = true,
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("default_repeat_burst_count", defaultRepeatBurstCount)
        put("default_burst_gap_ms", defaultBurstGapMs)
        put("default_pre_fire_reminder_mins", defaultPreFireReminderMins)
        put("pre_fire_reminder_enabled", preFireReminderEnabled)
    }

    companion object {
        fun fromJson(obj: JSONObject): ReliabilitySettings = ReliabilitySettings(
            defaultRepeatBurstCount = obj.optInt("default_repeat_burst_count", 3).coerceIn(1, 5),
            defaultBurstGapMs = obj.optLong("default_burst_gap_ms", 1000L).coerceIn(250L, 5000L),
            defaultPreFireReminderMins = obj.optInt("default_pre_fire_reminder_mins", 2).coerceIn(0, 15),
            preFireReminderEnabled = obj.optBoolean("pre_fire_reminder_enabled", true),
        )
    }
}

data class TriggerResult(
    val triggerEpochMs: Long,
    val reminderEpochMs: Long?,
)

sealed class NativeResult<out T> {
    data class Success<T>(val value: T) : NativeResult<T>()
    data class Error(val message: String) : NativeResult<Nothing>()
}
