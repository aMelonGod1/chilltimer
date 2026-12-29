use serde::Serialize;

use crate::ir::{self, parser};
use crate::models::{AcCommand, ClockSchedule, IrSignal, NamedIrSignal};
use crate::scheduler;

#[derive(Serialize)]
struct ErrorResponse {
    ok: bool,
    error: String,
}

#[derive(Serialize)]
struct SignalResponse {
    ok: bool,
    signal: IrSignal,
}

#[derive(Serialize)]
struct SignalsResponse {
    ok: bool,
    signals: Vec<NamedIrSignal>,
}

#[derive(Serialize)]
struct TriggerResponse {
    ok: bool,
    trigger_epoch_ms: i64,
    reminder_epoch_ms: Option<i64>,
}

fn error_json(message: impl Into<String>) -> String {
    serde_json::to_string(&ErrorResponse {
        ok: false,
        error: message.into(),
    })
    .unwrap_or_else(|_| r#"{"ok":false,"error":"serialization error"}"#.to_string())
}

pub fn list_brands_json() -> String {
    let brands = ir::list_brands();
    serde_json::to_string(&brands).unwrap_or_else(|_| "[]".to_string())
}

pub fn encode_ac_command_json(brand_id: &str, command_json: &str) -> String {
    let cmd: AcCommand = match serde_json::from_str(command_json) {
        Ok(c) => c,
        Err(e) => return error_json(format!("Invalid AC command JSON: {}", e)),
    };

    match ir::encode_brand_command(brand_id, &cmd) {
        Ok(signal) => serde_json::to_string(&SignalResponse { ok: true, signal })
            .unwrap_or_else(|e| error_json(format!("Serialization failed: {}", e))),
        Err(e) => error_json(e),
    }
}

pub fn encode_brand_off_json(brand_id: &str) -> String {
    match ir::encode_brand_off(brand_id) {
        Ok(signal) => serde_json::to_string(&SignalResponse { ok: true, signal })
            .unwrap_or_else(|e| error_json(format!("Serialization failed: {}", e))),
        Err(e) => error_json(e),
    }
}

pub fn parse_custom_ir_json(format: &str, input: &str) -> String {
    match parser::parse_custom_ir(format, input) {
        Ok(signals) => serde_json::to_string(&SignalsResponse { ok: true, signals })
            .unwrap_or_else(|e| error_json(format!("Serialization failed: {}", e))),
        Err(e) => error_json(e),
    }
}

pub fn compute_next_trigger_json(
    schedule_json: &str,
    now_epoch_ms: i64,
    tz_offset_mins: i32,
) -> String {
    let schedule: ClockSchedule = match serde_json::from_str(schedule_json) {
        Ok(s) => s,
        Err(e) => return error_json(format!("Invalid schedule JSON: {}", e)),
    };

    match scheduler::compute_next_trigger(&schedule, now_epoch_ms, tz_offset_mins) {
        Ok(plan) => serde_json::to_string(&TriggerResponse {
            ok: true,
            trigger_epoch_ms: plan.trigger_epoch_ms,
            reminder_epoch_ms: plan.reminder_epoch_ms,
        })
        .unwrap_or_else(|e| error_json(format!("Serialization failed: {}", e))),
        Err(e) => error_json(e),
    }
}

pub fn compute_sleep_timer_json(
    duration_mins: i32,
    now_epoch_ms: i64,
    pre_fire_reminder_mins: i32,
) -> String {
    if duration_mins <= 0 {
        return error_json("Sleep timer duration must be positive");
    }
    let reminder = if pre_fire_reminder_mins > 0 {
        Some(pre_fire_reminder_mins as u32)
    } else {
        None
    };

    match scheduler::compute_sleep_timer(duration_mins as u32, now_epoch_ms, reminder) {
        Ok(plan) => serde_json::to_string(&TriggerResponse {
            ok: true,
            trigger_epoch_ms: plan.trigger_epoch_ms,
            reminder_epoch_ms: plan.reminder_epoch_ms,
        })
        .unwrap_or_else(|e| error_json(format!("Serialization failed: {}", e))),
        Err(e) => error_json(e),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use serde_json::Value;

    #[test]
    fn list_brands_json_returns_all_thirteen_brands() {
        let json = list_brands_json();
        let arr: Vec<Value> = serde_json::from_str(&json).unwrap();
        assert_eq!(arr.len(), 13);
        let ids: Vec<&str> = arr.iter().map(|v| v["id"].as_str().unwrap()).collect();
        for expected in [
            "mhi_152",
            "mhi_88",
            "midea",
            "gree",
            "daikin",
            "panasonic",
            "mitsubishi",
            "mitsubishi_112",
            "lg",
            "samsung",
            "haier",
            "toshiba",
            "fujitsu",
        ] {
            assert!(ids.contains(&expected), "Missing brand {}", expected);
        }
    }

    #[test]
    fn encode_ac_command_and_off_json_roundtrip() {
        let cmd_json = r#"{"power":true,"temp_c":23,"mode":"cool","fan":"med"}"#;
        let res = encode_ac_command_json("daikin", cmd_json);
        let v: Value = serde_json::from_str(&res).unwrap();
        assert_eq!(v["ok"], true);
        assert_eq!(v["signal"]["frequency_hz"], 38000);
        assert!(!v["signal"]["pattern_us"].as_array().unwrap().is_empty());

        let off_res = encode_brand_off_json("lg");
        let off_v: Value = serde_json::from_str(&off_res).unwrap();
        assert_eq!(off_v["ok"], true);
        assert_eq!(off_v["signal"]["frequency_hz"], 38000);

        let err_res = encode_brand_off_json("nonexistent_brand");
        let err_v: Value = serde_json::from_str(&err_res).unwrap();
        assert_eq!(err_v["ok"], false);
        assert!(err_v["error"].as_str().unwrap().contains("Unknown"));
    }

    #[test]
    fn parse_custom_ir_json_roundtrip() {
        let res = parse_custom_ir_json("raw", "9000, 4500, 560, 1690, 560");
        let v: Value = serde_json::from_str(&res).unwrap();
        assert_eq!(v["ok"], true);
        let signals = v["signals"].as_array().unwrap();
        assert_eq!(signals.len(), 1);
        assert_eq!(signals[0]["frequency_hz"], 38000);
    }

    #[test]
    fn scheduler_json_roundtrips() {
        let schedule_json = r#"{
            "id": "s1",
            "label": "Night Off",
            "hour": 23,
            "minute": 30,
            "repeat_days": ["mon", "wed", "fri"],
            "action": { "type": "power_off" },
            "enabled": true,
            "pre_fire_reminder_mins": 10,
            "repeat_burst_count": 2,
            "burst_gap_ms": 300
        }"#;
        // 2026-06-15 (Mon) 22:00:00 UTC
        let now_ms = 1_781_560_800_000i64;
        let res = compute_next_trigger_json(schedule_json, now_ms, 0);
        let v: Value = serde_json::from_str(&res).unwrap();
        assert_eq!(v["ok"], true);
        assert!(v["trigger_epoch_ms"].as_i64().unwrap() > now_ms);
        assert!(v["reminder_epoch_ms"].as_i64().unwrap() > now_ms);

        let sleep_res = compute_sleep_timer_json(45, now_ms, 5);
        let sv: Value = serde_json::from_str(&sleep_res).unwrap();
        assert_eq!(sv["ok"], true);
        assert_eq!(sv["trigger_epoch_ms"].as_i64().unwrap(), now_ms + 45 * 60_000);
        assert_eq!(sv["reminder_epoch_ms"].as_i64().unwrap(), now_ms + 40 * 60_000);

        let bad_sleep = compute_sleep_timer_json(0, now_ms, 0);
        let bsv: Value = serde_json::from_str(&bad_sleep).unwrap();
        assert_eq!(bsv["ok"], false);
    }
}
