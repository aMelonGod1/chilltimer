package com.chilltimer.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import com.chilltimer.MainActivity
import com.chilltimer.core.AcSchedule
import com.chilltimer.core.ActiveSleepTimer
import com.chilltimer.core.NativeBridge
import com.chilltimer.core.NativeResult
import com.chilltimer.core.TriggerResult
import com.chilltimer.data.ChillTimerRepository
import java.util.TimeZone
import kotlin.math.abs

class ScheduleAlarmManager(context: Context) {
    private val appContext = context.applicationContext
    private val alarmManager =
        appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun scheduleSleepTimer(timer: ActiveSleepTimer) {
        cancelSleepTimer()
        val now = System.currentTimeMillis()
        if (timer.triggerEpochMs <= now) return

        val fireIntent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE_SLEEP_TIMER
            putExtra(AlarmReceiver.EXTRA_LABEL, "Sleep Timer (${timer.durationMins}m)")
            putExtra(AlarmReceiver.EXTRA_REPEAT_COUNT, timer.repeatBurstCount)
            putExtra(AlarmReceiver.EXTRA_BURST_GAP_MS, timer.burstGapMs)
        }
        val firePending = PendingIntent.getBroadcast(
            appContext,
            REQ_SLEEP_FIRE,
            fireIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmClockSafe(timer.triggerEpochMs, firePending)

        val reminderMs = timer.reminderEpochMs
        val reminderMins = timer.preFireReminderMins ?: 0
        if (reminderMs != null && reminderMs > now && reminderMins > 0) {
            val reminderIntent = Intent(appContext, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_PRE_FIRE_REMINDER
                putExtra(AlarmReceiver.EXTRA_LABEL, "Sleep Timer")
                putExtra(AlarmReceiver.EXTRA_REMINDER_MINS, reminderMins)
            }
            val reminderPending = PendingIntent.getBroadcast(
                appContext,
                REQ_SLEEP_REMINDER,
                reminderIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleExactIdleSafe(reminderMs, reminderPending)
        }
    }

    fun cancelSleepTimer() {
        val fireIntent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE_SLEEP_TIMER
        }
        PendingIntent.getBroadcast(
            appContext,
            REQ_SLEEP_FIRE,
            fireIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let {
            alarmManager.cancel(it)
            it.cancel()
        }

        val reminderIntent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_PRE_FIRE_REMINDER
        }
        PendingIntent.getBroadcast(
            appContext,
            REQ_SLEEP_REMINDER,
            reminderIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    fun scheduleAcSchedule(
        schedule: AcSchedule,
        nowEpochMs: Long = System.currentTimeMillis(),
    ): TriggerResult? {
        cancelAcSchedule(schedule.id)
        if (!schedule.enabled) return null

        val tzOffsetMins = TimeZone.getDefault().getOffset(nowEpochMs) / 60_000
        val computed = when (val res = NativeBridge.computeNextTrigger(schedule, nowEpochMs, tzOffsetMins)) {
            is NativeResult.Success -> res.value
            is NativeResult.Error -> {
                Log.w(TAG, "computeNextTrigger error for ${schedule.id}: ${res.message}")
                return null
            }
        }

        if (computed.triggerEpochMs <= nowEpochMs) return null

        val fireReqCode = scheduleFireRequestCode(schedule.id)
        val fireIntent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE_SCHEDULE
            putExtra(AlarmReceiver.EXTRA_SCHEDULE_ID, schedule.id)
            putExtra(AlarmReceiver.EXTRA_LABEL, schedule.label)
            putExtra(AlarmReceiver.EXTRA_REPEAT_COUNT, schedule.repeatBurstCount)
            putExtra(AlarmReceiver.EXTRA_BURST_GAP_MS, schedule.burstGapMs)
        }
        val firePending = PendingIntent.getBroadcast(
            appContext,
            fireReqCode,
            fireIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        scheduleAlarmClockSafe(computed.triggerEpochMs, firePending)

        val reminderMs = computed.reminderEpochMs
        val reminderMins = schedule.preFireReminderMins ?: 0
        if (reminderMs != null && reminderMs > nowEpochMs && reminderMins > 0) {
            val reminderReqCode = scheduleReminderRequestCode(schedule.id)
            val reminderIntent = Intent(appContext, AlarmReceiver::class.java).apply {
                action = AlarmReceiver.ACTION_PRE_FIRE_REMINDER
                putExtra(AlarmReceiver.EXTRA_SCHEDULE_ID, schedule.id)
                putExtra(AlarmReceiver.EXTRA_LABEL, schedule.label)
                putExtra(AlarmReceiver.EXTRA_REMINDER_MINS, reminderMins)
            }
            val reminderPending = PendingIntent.getBroadcast(
                appContext,
                reminderReqCode,
                reminderIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            scheduleExactIdleSafe(reminderMs, reminderPending)
        }

        return computed
    }

    fun cancelAcSchedule(scheduleId: String) {
        val fireIntent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_FIRE_SCHEDULE
        }
        PendingIntent.getBroadcast(
            appContext,
            scheduleFireRequestCode(scheduleId),
            fireIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let {
            alarmManager.cancel(it)
            it.cancel()
        }

        val reminderIntent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_PRE_FIRE_REMINDER
        }
        PendingIntent.getBroadcast(
            appContext,
            scheduleReminderRequestCode(scheduleId),
            reminderIntent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let {
            alarmManager.cancel(it)
            it.cancel()
        }
    }

    fun rescheduleAll(repository: ChillTimerRepository) {
        val now = System.currentTimeMillis()
        val activeTimer = repository.getActiveSleepTimer()
        if (activeTimer != null) {
            if (activeTimer.triggerEpochMs > now) {
                scheduleSleepTimer(activeTimer)
            } else {
                repository.saveActiveSleepTimer(null)
            }
        }

        for (schedule in repository.getSchedules()) {
            if (schedule.enabled) {
                scheduleAcSchedule(schedule, now)
            } else {
                cancelAcSchedule(schedule.id)
            }
        }
    }

    private fun scheduleAlarmClockSafe(triggerAtMs: Long, operation: PendingIntent) {
        val showIntent = PendingIntent.getActivity(
            appContext,
            REQ_SHOW_APP,
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            val info = AlarmManager.AlarmClockInfo(triggerAtMs, showIntent)
            alarmManager.setAlarmClock(info, operation)
        } catch (se: SecurityException) {
            Log.w(TAG, "Exact alarm permission missing; falling back to inexact idle alarm", se)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, operation)
        }
    }

    private fun scheduleExactIdleSafe(triggerAtMs: Long, operation: PendingIntent) {
        try {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, operation)
        } catch (se: SecurityException) {
            Log.w(TAG, "Exact alarm permission missing for reminder; falling back", se)
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, operation)
        }
    }

    private fun scheduleFireRequestCode(scheduleId: String): Int =
        20_000 + (abs(scheduleId.hashCode()) % 10_000)

    private fun scheduleReminderRequestCode(scheduleId: String): Int =
        30_000 + (abs(scheduleId.hashCode()) % 10_000)

    companion object {
        private const val TAG = "ScheduleAlarmManager"
        private const val REQ_SHOW_APP = 10_000
        private const val REQ_SLEEP_FIRE = 10_001
        private const val REQ_SLEEP_REMINDER = 10_002
    }
}
