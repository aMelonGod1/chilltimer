package com.chilltimer.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.chilltimer.core.NativeResult
import com.chilltimer.data.ChillTimerRepository

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        val label = intent.getStringExtra(EXTRA_LABEL) ?: "AC Timer"

        when (action) {
            ACTION_PRE_FIRE_REMINDER -> {
                val mins = intent.getIntExtra(EXTRA_REMINDER_MINS, 2)
                NotificationHelper.notifyPreFireReminder(context, label, mins)
            }

            ACTION_FIRE_SLEEP_TIMER -> {
                val repository = ChillTimerRepository(context)
                val repeatCount = intent.getIntExtra(EXTRA_REPEAT_COUNT, 3)
                val burstGapMs = intent.getLongExtra(EXTRA_BURST_GAP_MS, 1000L)

                when (val signalRes = repository.resolveOffSignal()) {
                    is NativeResult.Success -> {
                        IrTransmitService.start(
                            context = context,
                            signal = signalRes.value,
                            label = label,
                            repeatCount = repeatCount,
                            burstGapMs = burstGapMs,
                            isSleepTimer = true,
                        )
                    }
                    is NativeResult.Error -> {
                        repository.saveActiveSleepTimer(null)
                        NotificationHelper.notifyTransmitResult(
                            context = context,
                            label = label,
                            success = false,
                            detail = signalRes.message,
                        )
                    }
                }
            }

            ACTION_FIRE_SCHEDULE -> {
                val scheduleId = intent.getStringExtra(EXTRA_SCHEDULE_ID) ?: return
                val repository = ChillTimerRepository(context)
                val schedule = repository.getScheduleById(scheduleId) ?: return

                when (val signalRes = repository.resolveActionSignal(schedule.action)) {
                    is NativeResult.Success -> {
                        IrTransmitService.start(
                            context = context,
                            signal = signalRes.value,
                            label = schedule.label,
                            repeatCount = schedule.repeatBurstCount,
                            burstGapMs = schedule.burstGapMs,
                            isSleepTimer = false,
                        )
                    }
                    is NativeResult.Error -> {
                        NotificationHelper.notifyTransmitResult(
                            context = context,
                            label = schedule.label,
                            success = false,
                            detail = signalRes.message,
                        )
                    }
                }

                val alarmManager = ScheduleAlarmManager(context)
                if (schedule.repeatDays.isNotEmpty() && schedule.enabled) {
                    // Advance reference clock slightly past fire time so next occurrence is computed
                    alarmManager.scheduleAcSchedule(
                        schedule = schedule,
                        nowEpochMs = System.currentTimeMillis() + 65_000L
                    )
                } else {
                    repository.upsertSchedule(schedule.copy(enabled = false))
                }
            }
        }
    }

    companion object {
        const val ACTION_PRE_FIRE_REMINDER = "com.chilltimer.action.PRE_FIRE_REMINDER"
        const val ACTION_FIRE_SLEEP_TIMER = "com.chilltimer.action.FIRE_SLEEP_TIMER"
        const val ACTION_FIRE_SCHEDULE = "com.chilltimer.action.FIRE_SCHEDULE"

        const val EXTRA_SCHEDULE_ID = "extra_schedule_id"
        const val EXTRA_LABEL = "extra_label"
        const val EXTRA_REMINDER_MINS = "extra_reminder_mins"
        const val EXTRA_REPEAT_COUNT = "extra_repeat_count"
        const val EXTRA_BURST_GAP_MS = "extra_burst_gap_ms"
    }
}
