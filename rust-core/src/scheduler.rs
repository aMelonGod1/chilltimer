use crate::models::{ClockSchedule, Weekday};

const MS_PER_MIN: i64 = 60_000;
const MS_PER_HOUR: i64 = 3_600_000;
const MS_PER_DAY: i64 = 86_400_000;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub struct TriggerPlan {
    pub trigger_epoch_ms: i64,
    pub reminder_epoch_ms: Option<i64>,
}

/// Howard Hinnant's civil-to-days algorithm.
/// Returns days since 1970-01-01 (can be negative for dates before 1970).
pub fn days_from_civil(year: i64, month: u32, day: u32) -> i64 {
    let y = if month <= 2 { year - 1 } else { year };
    let era = y.div_euclid(400);
    let yoe = y.rem_euclid(400) as u64; // [0, 399]
    let m = month as u64;
    let d = day as u64;
    let doy = (153 * (if m > 2 { m - 3 } else { m + 9 }) + 2) / 5 + d - 1; // [0, 365]
    let doe = yoe * 365 + yoe / 4 - yoe / 100 + doy; // [0, 146096]
    era * 146_097 + (doe as i64) - 719_468
}

/// Howard Hinnant's days-to-civil algorithm.
/// Converts days since 1970-01-01 into `(year, month 1..=12, day 1..=31)`.
pub fn civil_from_days(days_since_epoch: i64) -> (i64, u32, u32) {
    let z = days_since_epoch + 719_468;
    let era = z.div_euclid(146_097);
    let doe = z.rem_euclid(146_097) as u64; // [0, 146096]
    let yoe = (doe - doe / 1460 + doe / 36524 - doe / 146_096) / 365; // [0, 399]
    let y = (yoe as i64) + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100); // [0, 365]
    let mp = (5 * doy + 2) / 153; // [0, 11]
    let d = doy - (153 * mp + 2) / 5 + 1; // [1, 31]
    let m = if mp < 10 { mp + 3 } else { mp - 9 }; // [1, 12]
    let year = if m <= 2 { y + 1 } else { y };
    (year, m as u32, d as u32)
}

/// Returns the `Weekday` for `days_since_epoch` (1970-01-01 was Thursday).
pub fn weekday_from_days(days_since_epoch: i64) -> Weekday {
    let mon0 = (days_since_epoch + 3).rem_euclid(7) as u8;
    Weekday::from_mon0(mon0).expect("rem_euclid(7) is always in 0..7")
}

fn compute_reminder(
    trigger_epoch_ms: i64,
    now_epoch_ms: i64,
    pre_fire_reminder_mins: Option<u32>,
) -> Option<i64> {
    let mins = pre_fire_reminder_mins?;
    if mins == 0 {
        return None;
    }
    let rem_ms = trigger_epoch_ms.checked_sub((mins as i64).checked_mul(MS_PER_MIN)?)?;
    if rem_ms > now_epoch_ms {
        Some(rem_ms)
    } else {
        None
    }
}

/// Computes the next trigger timestamp (in UTC epoch milliseconds) for a `ClockSchedule`.
///
/// `tz_offset_mins` is the local UTC offset in minutes (e.g. UTC+8 = +480, UTC-5 = -300).
pub fn compute_next_trigger(
    schedule: &ClockSchedule,
    now_epoch_ms: i64,
    tz_offset_mins: i32,
) -> Result<TriggerPlan, String> {
    if !schedule.enabled {
        return Err("Schedule is disabled".to_string());
    }
    if schedule.hour > 23 {
        return Err(format!("Invalid schedule hour: {}", schedule.hour));
    }
    if schedule.minute > 59 {
        return Err(format!("Invalid schedule minute: {}", schedule.minute));
    }
    if !(-840..=840).contains(&tz_offset_mins) {
        return Err(format!(
            "Timezone offset out of range (-840..=840): {}",
            tz_offset_mins
        ));
    }

    let tz_offset_ms = (tz_offset_mins as i64) * MS_PER_MIN;
    let local_now_ms = now_epoch_ms
        .checked_add(tz_offset_ms)
        .ok_or_else(|| "Timestamp overflow applying timezone offset".to_string())?;

    let local_day = local_now_ms.div_euclid(MS_PER_DAY);
    let target_tod_ms = (schedule.hour as i64) * MS_PER_HOUR + (schedule.minute as i64) * MS_PER_MIN;

    let cand_local_ms = if schedule.repeat_days.is_empty() {
        let today_ms = local_day * MS_PER_DAY + target_tod_ms;
        if today_ms > local_now_ms {
            today_ms
        } else {
            (local_day + 1) * MS_PER_DAY + target_tod_ms
        }
    } else {
        let mut found = None;
        for offset in 0..=7i64 {
            let cand_day = local_day + offset;
            let dow = weekday_from_days(cand_day);
            if schedule.repeat_days.contains(&dow) {
                let candidate = cand_day * MS_PER_DAY + target_tod_ms;
                if candidate > local_now_ms {
                    found = Some(candidate);
                    break;
                }
            }
        }
        found.ok_or_else(|| "No matching repeat weekday found".to_string())?
    };

    let trigger_epoch_ms = cand_local_ms
        .checked_sub(tz_offset_ms)
        .ok_or_else(|| "Timestamp overflow converting back to UTC".to_string())?;

    let reminder_epoch_ms = compute_reminder(
        trigger_epoch_ms,
        now_epoch_ms,
        schedule.pre_fire_reminder_mins,
    );

    Ok(TriggerPlan {
        trigger_epoch_ms,
        reminder_epoch_ms,
    })
}

/// Computes the trigger and optional pre-fire reminder timestamps for a countdown sleep timer.
pub fn compute_sleep_timer(
    duration_mins: u32,
    now_epoch_ms: i64,
    pre_fire_reminder_mins: Option<u32>,
) -> Result<TriggerPlan, String> {
    if duration_mins == 0 {
        return Err("Sleep timer duration must be at least 1 minute".to_string());
    }
    if duration_mins > 10_080 {
        return Err("Sleep timer duration exceeds maximum of 10080 minutes (7 days)".to_string());
    }

    let delta_ms = (duration_mins as i64) * MS_PER_MIN;
    let trigger_epoch_ms = now_epoch_ms
        .checked_add(delta_ms)
        .ok_or_else(|| "Timestamp overflow computing sleep timer".to_string())?;

    let reminder_epoch_ms = compute_reminder(trigger_epoch_ms, now_epoch_ms, pre_fire_reminder_mins);

    Ok(TriggerPlan {
        trigger_epoch_ms,
        reminder_epoch_ms,
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::models::{AcCommand, ScheduleAction};

    fn utc_ms(year: i64, month: u32, day: u32, hour: u32, minute: u32, sec: u32) -> i64 {
        let days = days_from_civil(year, month, day);
        days * MS_PER_DAY
            + (hour as i64) * MS_PER_HOUR
            + (minute as i64) * MS_PER_MIN
            + (sec as i64) * 1000
    }

    fn base_schedule(hour: u8, minute: u8, repeat_days: Vec<Weekday>) -> ClockSchedule {
        ClockSchedule {
            id: "sched-1".to_string(),
            label: "Bedtime AC Off".to_string(),
            hour,
            minute,
            repeat_days,
            action: ScheduleAction::PowerOff,
            enabled: true,
            pre_fire_reminder_mins: None,
            repeat_burst_count: 1,
            burst_gap_ms: 250,
        }
    }

    #[test]
    fn civil_date_roundtrip_and_leap_years() {
        let dates = [
            (1970, 1, 1, Weekday::Thu),
            (2000, 2, 29, Weekday::Tue),
            (2024, 2, 29, Weekday::Thu),
            (2024, 3, 1, Weekday::Fri),
            (2025, 12, 31, Weekday::Wed),
            (2026, 1, 1, Weekday::Thu),
            (1969, 12, 31, Weekday::Wed),
        ];
        for (y, m, d, expected_dow) in dates {
            let days = days_from_civil(y, m, d);
            assert_eq!(civil_from_days(days), (y, m, d));
            assert_eq!(weekday_from_days(days), expected_dow);
        }
    }

    #[test]
    fn one_shot_fires_today_when_future() {
        // 2026-06-15 21:30 UTC, schedule 22:00 UTC
        let now = utc_ms(2026, 6, 15, 21, 30, 0);
        let sched = base_schedule(22, 0, vec![]);
        let plan = compute_next_trigger(&sched, now, 0).unwrap();
        assert_eq!(plan.trigger_epoch_ms, utc_ms(2026, 6, 15, 22, 0, 0));
        assert_eq!(plan.reminder_epoch_ms, None);
    }

    #[test]
    fn one_shot_rolls_to_tomorrow_when_past_or_equal() {
        // Exactly at 22:00:00 -> must fire tomorrow 22:00:00
        let now = utc_ms(2026, 6, 15, 22, 0, 0);
        let sched = base_schedule(22, 0, vec![]);
        let plan = compute_next_trigger(&sched, now, 0).unwrap();
        assert_eq!(plan.trigger_epoch_ms, utc_ms(2026, 6, 16, 22, 0, 0));
    }

    #[test]
    fn recurring_picks_next_matching_weekday_and_wraps_week() {
        // 2026-06-15 is Monday. Now = Mon 23:00 UTC.
        // Schedule is Mon only at 22:00 -> next Monday 2026-06-22 22:00 UTC.
        let now = utc_ms(2026, 6, 15, 23, 0, 0);
        let sched = base_schedule(22, 0, vec![Weekday::Mon]);
        let plan = compute_next_trigger(&sched, now, 0).unwrap();
        assert_eq!(plan.trigger_epoch_ms, utc_ms(2026, 6, 22, 22, 0, 0));

        // Schedule Wed + Fri at 07:00 -> Wed 2026-06-17 07:00 UTC.
        let sched2 = base_schedule(7, 0, vec![Weekday::Wed, Weekday::Fri]);
        let plan2 = compute_next_trigger(&sched2, now, 0).unwrap();
        assert_eq!(plan2.trigger_epoch_ms, utc_ms(2026, 6, 17, 7, 0, 0));
    }

    #[test]
    fn timezone_offset_handles_local_midnight_rollover() {
        // UTC 2026-06-15 16:30 -> UTC+8 (480) is 2026-06-16 00:30 (Tuesday)
        let now = utc_ms(2026, 6, 15, 16, 30, 0);
        let sched = base_schedule(1, 0, vec![Weekday::Tue]);
        let plan = compute_next_trigger(&sched, now, 480).unwrap();
        // Local Tue 01:00 -> UTC 2026-06-15 17:00
        assert_eq!(plan.trigger_epoch_ms, utc_ms(2026, 6, 15, 17, 0, 0));
    }

    #[test]
    fn reminder_omitted_when_in_past_or_zero() {
        let now = utc_ms(2026, 6, 15, 21, 50, 0);
        let mut sched = base_schedule(22, 0, vec![]);
        sched.pre_fire_reminder_mins = Some(15); // 21:45 <= 21:50 -> None
        let plan = compute_next_trigger(&sched, now, 0).unwrap();
        assert_eq!(plan.reminder_epoch_ms, None);

        sched.pre_fire_reminder_mins = Some(5); // 21:55 > 21:50 -> Some
        let plan2 = compute_next_trigger(&sched, now, 0).unwrap();
        assert_eq!(plan2.reminder_epoch_ms, Some(utc_ms(2026, 6, 15, 21, 55, 0)));
    }

    #[test]
    fn disabled_or_invalid_schedule_errors() {
        let now = utc_ms(2026, 6, 15, 21, 0, 0);
        let mut sched = base_schedule(22, 0, vec![]);
        sched.enabled = false;
        assert!(compute_next_trigger(&sched, now, 0).is_err());

        sched.enabled = true;
        sched.hour = 24;
        assert!(compute_next_trigger(&sched, now, 0).is_err());

        sched.hour = 22;
        sched.minute = 60;
        assert!(compute_next_trigger(&sched, now, 0).is_err());
    }

    #[test]
    fn sleep_timer_computes_trigger_and_reminder() {
        let now = utc_ms(2026, 6, 15, 22, 0, 0);
        let plan = compute_sleep_timer(60, now, Some(10)).unwrap();
        assert_eq!(plan.trigger_epoch_ms, utc_ms(2026, 6, 15, 23, 0, 0));
        assert_eq!(plan.reminder_epoch_ms, Some(utc_ms(2026, 6, 15, 22, 50, 0)));

        // Reminder >= duration -> None
        let plan2 = compute_sleep_timer(10, now, Some(10)).unwrap();
        assert_eq!(plan2.reminder_epoch_ms, None);

        assert!(compute_sleep_timer(0, now, None).is_err());
    }

    #[test]
    fn schedule_apply_state_action_works() {
        let now = utc_ms(2026, 6, 15, 20, 0, 0);
        let mut sched = base_schedule(21, 15, vec![]);
        sched.action = ScheduleAction::ApplyState {
            command: AcCommand::default(),
        };
        let plan = compute_next_trigger(&sched, now, 0).unwrap();
        assert_eq!(plan.trigger_epoch_ms, utc_ms(2026, 6, 15, 21, 15, 0));
    }
}
