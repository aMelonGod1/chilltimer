package com.chilltimer.data

import android.content.Context
import android.util.Log
import com.chilltimer.core.AcCommand
import com.chilltimer.core.AcProfile
import com.chilltimer.core.AcSchedule
import com.chilltimer.core.ActiveSleepTimer
import com.chilltimer.core.IrSignal
import com.chilltimer.core.NativeBridge
import com.chilltimer.core.NativeResult
import com.chilltimer.core.ReliabilitySettings
import com.chilltimer.core.ScheduleAction
import org.json.JSONArray
import org.json.JSONObject

class ChillTimerRepository(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun getAcProfile(): AcProfile {
        val raw = prefs.getString(KEY_AC_PROFILE, null) ?: return AcProfile()
        return try {
            AcProfile.fromJson(JSONObject(raw))
        } catch (t: Throwable) {
            Log.w(TAG, "Failed parsing saved AC profile", t)
            AcProfile()
        }
    }

    fun saveAcProfile(profile: AcProfile) {
        prefs.edit().putString(KEY_AC_PROFILE, profile.toJson().toString()).apply()
    }

    fun getActiveSleepTimer(): ActiveSleepTimer? {
        val raw = prefs.getString(KEY_SLEEP_TIMER, null) ?: return null
        return try {
            ActiveSleepTimer.fromJson(JSONObject(raw))
        } catch (t: Throwable) {
            Log.w(TAG, "Failed parsing active sleep timer", t)
            null
        }
    }

    fun saveActiveSleepTimer(timer: ActiveSleepTimer?) {
        val editor = prefs.edit()
        if (timer == null) {
            editor.remove(KEY_SLEEP_TIMER)
        } else {
            editor.putString(KEY_SLEEP_TIMER, timer.toJson().toString())
        }
        editor.apply()
    }

    fun getSchedules(): List<AcSchedule> {
        val raw = prefs.getString(KEY_SCHEDULES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    add(AcSchedule.fromJson(arr.getJSONObject(i)))
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "Failed parsing schedules", t)
            emptyList()
        }
    }

    fun saveSchedules(schedules: List<AcSchedule>) {
        val arr = JSONArray()
        schedules.forEach { arr.put(it.toJson()) }
        prefs.edit().putString(KEY_SCHEDULES, arr.toString()).apply()
    }

    fun getScheduleById(id: String): AcSchedule? = getSchedules().firstOrNull { it.id == id }

    fun upsertSchedule(schedule: AcSchedule): List<AcSchedule> {
        val current = getSchedules().toMutableList()
        val idx = current.indexOfFirst { it.id == schedule.id }
        if (idx >= 0) {
            current[idx] = schedule
        } else {
            current.add(schedule)
        }
        val sorted = current.sortedWith(compareBy<AcSchedule> { it.hour }.thenBy { it.minute })
        saveSchedules(sorted)
        return sorted
    }

    fun deleteSchedule(id: String): List<AcSchedule> {
        val updated = getSchedules().filterNot { it.id == id }
        saveSchedules(updated)
        return updated
    }

    fun getReliabilitySettings(): ReliabilitySettings {
        val raw = prefs.getString(KEY_RELIABILITY, null) ?: return ReliabilitySettings()
        return try {
            ReliabilitySettings.fromJson(JSONObject(raw))
        } catch (t: Throwable) {
            Log.w(TAG, "Failed parsing reliability settings", t)
            ReliabilitySettings()
        }
    }

    fun saveReliabilitySettings(settings: ReliabilitySettings) {
        prefs.edit().putString(KEY_RELIABILITY, settings.toJson().toString()).apply()
    }

    fun resolveOffSignal(): NativeResult<IrSignal> {
        val profile = getAcProfile()
        if (profile.useCustomOffSignal && profile.customOffSignal != null) {
            return NativeResult.Success(profile.customOffSignal)
        }
        return NativeBridge.encodeBrandOff(profile.brandId)
    }

    fun resolveCommandSignal(command: AcCommand): NativeResult<IrSignal> {
        val profile = getAcProfile()
        if (!command.power && profile.useCustomOffSignal && profile.customOffSignal != null) {
            return NativeResult.Success(profile.customOffSignal)
        }
        return NativeBridge.encodeAcCommand(profile.brandId, command)
    }

    fun resolveActionSignal(action: ScheduleAction): NativeResult<IrSignal> {
        return when (action) {
            is ScheduleAction.PowerOff -> resolveOffSignal()
            is ScheduleAction.ApplyState -> resolveCommandSignal(action.command)
        }
    }

    companion object {
        private const val TAG = "ChillTimerRepository"
        private const val PREFS_NAME = "chilltimer_prefs"
        private const val KEY_AC_PROFILE = "ac_profile"
        private const val KEY_SLEEP_TIMER = "active_sleep_timer"
        private const val KEY_SCHEDULES = "ac_schedules"
        private const val KEY_RELIABILITY = "reliability_settings"
    }
}
