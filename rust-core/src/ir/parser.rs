use crate::ir::{validate_signal, CARRIER_38KHZ};
use crate::models::NamedIrSignal;

/// Parses custom IR signal text in `"pronto"`, `"flipper"`, `"raw"`, or `"auto"` format.
pub fn parse_custom_ir(format: &str, input: &str) -> Result<Vec<NamedIrSignal>, String> {
    let trimmed = input.trim();
    if trimmed.is_empty() {
        return Err("IR input is empty".to_string());
    }

    let fmt = format.trim().to_ascii_lowercase();
    match fmt.as_str() {
        "pronto" => parse_pronto(trimmed).map(|s| vec![s]),
        "flipper" => parse_flipper(trimmed),
        "raw" => parse_raw(trimmed).map(|s| vec![s]),
        "auto" | "" => {
            if looks_like_flipper(trimmed) {
                parse_flipper(trimmed)
            } else if looks_like_pronto(trimmed) {
                parse_pronto(trimmed).map(|s| vec![s])
            } else {
                parse_raw(trimmed).map(|s| vec![s])
            }
        }
        other => Err(format!(
            "Unsupported IR format '{}'. Expected 'auto', 'pronto', 'flipper', or 'raw'",
            other
        )),
    }
}

fn looks_like_flipper(input: &str) -> bool {
    let has_filetype = input
        .lines()
        .any(|l| l.trim().to_ascii_lowercase().starts_with("filetype: ir"));
    let has_type = input
        .lines()
        .any(|l| l.trim().to_ascii_lowercase().starts_with("type:"));
    let has_data = input
        .lines()
        .any(|l| l.trim().to_ascii_lowercase().starts_with("data:"));
    has_filetype || (has_type && has_data)
}

fn looks_like_pronto(input: &str) -> bool {
    let tokens: Vec<&str> = input.split_whitespace().collect();
    if tokens.len() < 6 {
        return false;
    }
    tokens[0].eq_ignore_ascii_case("0000")
        && tokens
            .iter()
            .all(|t| t.len() == 4 && t.chars().all(|c| c.is_ascii_hexdigit()))
}

/// Parses Pronto Hex (`0000 <freq_code> <seq1_pairs> <seq2_pairs> <bursts...>`).
pub fn parse_pronto(input: &str) -> Result<NamedIrSignal, String> {
    let words: Vec<u16> = input
        .split_whitespace()
        .map(|tok| {
            u16::from_str_radix(tok, 16)
                .map_err(|_| format!("Invalid Pronto hex word: '{}'", tok))
        })
        .collect::<Result<Vec<_>, _>>()?;

    if words.len() < 6 {
        return Err("Pronto Hex input is too short (need at least 6 hex words)".to_string());
    }
    if words[0] != 0x0000 {
        return Err(format!(
            "Unsupported Pronto format code 0x{:04X}; only raw learned format 0x0000 is supported",
            words[0]
        ));
    }

    let freq_code = words[1];
    if freq_code == 0 {
        return Err("Pronto frequency code cannot be zero".to_string());
    }

    // Pronto carrier clock unit is 0.241246 microseconds (4.145146 MHz / 1).
    let frequency_hz = (1_000_000.0 / (freq_code as f64 * 0.241_246)).round() as u32;
    let seq1_pairs = words[2] as usize;
    let seq2_pairs = words[3] as usize;
    let expected_data_words = (seq1_pairs + seq2_pairs) * 2;

    if expected_data_words == 0 {
        return Err("Pronto sequence lengths are both zero".to_string());
    }

    let available_data = words.len() - 4;
    if available_data < expected_data_words {
        return Err(format!(
            "Pronto data truncated: header specifies {} words, but only {} present",
            expected_data_words, available_data
        ));
    }

    let cycle_us = 1_000_000.0 / (frequency_hz as f64);
    let mut pattern_us = Vec::with_capacity(expected_data_words);
    for &w in &words[4..4 + expected_data_words] {
        let us = ((w as f64) * cycle_us).round() as u32;
        if us == 0 {
            return Err("Pronto burst contains zero duration".to_string());
        }
        pattern_us.push(us);
    }

    validate_signal(frequency_hz, &pattern_us)?;

    Ok(NamedIrSignal {
        name: "Pronto Signal".to_string(),
        frequency_hz,
        pattern_us,
    })
}

/// Parses Flipper Zero `.ir` files containing one or more `type: raw` signal blocks.
pub fn parse_flipper(input: &str) -> Result<Vec<NamedIrSignal>, String> {
    let mut signals = Vec::new();
    let mut skipped_parsed = 0usize;

    let mut cur_name: Option<String> = None;
    let mut cur_type: Option<String> = None;
    let mut cur_freq: Option<u32> = None;
    let mut cur_data: Option<Vec<u32>> = None;

    let flush_block = |cur_name: &mut Option<String>,
                       cur_type: &mut Option<String>,
                       cur_freq: &mut Option<u32>,
                       cur_data: &mut Option<Vec<u32>>,
                       signals: &mut Vec<NamedIrSignal>,
                       skipped_parsed: &mut usize|
     -> Result<(), String> {
        let has_any = cur_name.is_some()
            || cur_type.is_some()
            || cur_freq.is_some()
            || cur_data.is_some();
        if !has_any {
            return Ok(());
        }

        let name = cur_name
            .take()
            .unwrap_or_else(|| format!("Signal {}", signals.len() + 1));
        let sig_type = cur_type.take().unwrap_or_default().to_ascii_lowercase();
        let freq = cur_freq.take();
        let data = cur_data.take();

        if sig_type == "parsed" {
            *skipped_parsed += 1;
            return Ok(());
        }
        if sig_type != "raw" {
            return Err(format!(
                "Flipper signal '{}' has unsupported type '{}' (expected 'raw')",
                name, sig_type
            ));
        }

        let frequency_hz = freq.ok_or_else(|| {
            format!("Flipper raw signal '{}' is missing 'frequency:' field", name)
        })?;
        let pattern_us = data
            .ok_or_else(|| format!("Flipper raw signal '{}' is missing 'data:' field", name))?;

        validate_signal(frequency_hz, &pattern_us)
            .map_err(|e| format!("Flipper signal '{}': {}", name, e))?;

        signals.push(NamedIrSignal {
            name,
            frequency_hz,
            pattern_us,
        });
        Ok(())
    };

    for raw_line in input.lines() {
        let line = raw_line.trim();
        if line.is_empty() {
            continue;
        }
        if line.starts_with('#') {
            flush_block(
                &mut cur_name,
                &mut cur_type,
                &mut cur_freq,
                &mut cur_data,
                &mut signals,
                &mut skipped_parsed,
            )?;
            continue;
        }

        if let Some((k, v)) = line.split_once(':') {
            let key = k.trim().to_ascii_lowercase();
            let val = v.trim();
            match key.as_str() {
                "filetype" | "version" | "duty_cycle" | "protocol" | "address" | "command" => {}
                "name" => {
                    if cur_name.is_some() || cur_type.is_some() || cur_data.is_some() {
                        flush_block(
                            &mut cur_name,
                            &mut cur_type,
                            &mut cur_freq,
                            &mut cur_data,
                            &mut signals,
                            &mut skipped_parsed,
                        )?;
                    }
                    cur_name = Some(val.to_string());
                }
                "type" => {
                    cur_type = Some(val.to_string());
                }
                "frequency" => {
                    let parsed = val.parse::<u32>().map_err(|_| {
                        format!("Invalid Flipper frequency value: '{}'", val)
                    })?;
                    cur_freq = Some(parsed);
                }
                "data" => {
                    let mut nums = Vec::new();
                    for tok in val.split_whitespace() {
                        let d = tok.parse::<u32>().map_err(|_| {
                            format!("Invalid microsecond timing '{}' in Flipper data", tok)
                        })?;
                        nums.push(d);
                    }
                    cur_data = Some(nums);
                }
                _ => {}
            }
        }
    }

    flush_block(
        &mut cur_name,
        &mut cur_type,
        &mut cur_freq,
        &mut cur_data,
        &mut signals,
        &mut skipped_parsed,
    )?;

    if signals.is_empty() {
        if skipped_parsed > 0 {
            return Err(
                "Flipper file contains only 'type: parsed' entries; only 'type: raw' signals are supported"
                    .to_string(),
            );
        }
        return Err("No valid Flipper Zero IR signals found".to_string());
    }

    Ok(signals)
}

/// Parses raw microsecond timings separated by commas, semicolons, or whitespace.
/// Optionally accepts a leading `freq=38000` or `frequency: 38000` directive.
pub fn parse_raw(input: &str) -> Result<NamedIrSignal, String> {
    let mut frequency_hz = CARRIER_38KHZ;
    let mut pattern_us = Vec::new();

    for line in input.lines() {
        let trimmed = line.trim();
        if trimmed.is_empty() || trimmed.starts_with('#') {
            continue;
        }

        let lower = trimmed.to_ascii_lowercase();
        if let Some(rest) = lower
            .strip_prefix("freq:")
            .or_else(|| lower.strip_prefix("freq="))
            .or_else(|| lower.strip_prefix("frequency:"))
            .or_else(|| lower.strip_prefix("frequency="))
        {
            frequency_hz = rest
                .trim()
                .parse::<u32>()
                .map_err(|_| format!("Invalid carrier frequency '{}'", rest.trim()))?;
            continue;
        }

        for tok in trimmed.split(|c: char| c == ',' || c == ';' || c.is_whitespace()) {
            if tok.is_empty() {
                continue;
            }
            let val = tok
                .parse::<u32>()
                .map_err(|_| format!("Invalid microsecond timing: '{}'", tok))?;
            pattern_us.push(val);
        }
    }

    validate_signal(frequency_hz, &pattern_us)?;

    Ok(NamedIrSignal {
        name: "Raw Signal".to_string(),
        frequency_hz,
        pattern_us,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_pronto_hex_and_auto_detects() {
        // 0x006D => ~38029 Hz, 2 pairs in seq1, 0 in seq2
        let pronto = "0000 006D 0002 0000 0156 00AB 0016 0016";
        let sigs = parse_custom_ir("auto", pronto).unwrap();
        assert_eq!(sigs.len(), 1);
        assert!((sigs[0].frequency_hz as i32 - 38_029).abs() <= 50);
        assert_eq!(sigs[0].pattern_us.len(), 4);
        assert!(sigs[0].pattern_us[0] > 8500 && sigs[0].pattern_us[0] < 9500);
    }

    #[test]
    fn rejects_invalid_pronto_inputs() {
        // Wrong format header
        assert!(parse_custom_ir("pronto", "0100 006D 0001 0000 0016 0016").is_err());
        // Truncated data
        assert!(parse_custom_ir("pronto", "0000 006D 0004 0000 0016 0016").is_err());
        // Out of range carrier frequency (0x0001 => ~4.14 MHz)
        assert!(parse_custom_ir("pronto", "0000 0001 0001 0000 0016 0016").is_err());
    }

    #[test]
    fn parses_flipper_ir_multi_signal_file() {
        let flipper = r#"
Filetype: IR signals file
Version: 1
#
name: Power_Off
type: raw
frequency: 38000
duty_cycle: 0.330000
data: 4400 4400 540 1620 540 540 540
#
name: Cool_24
type: raw
frequency: 38000
duty_cycle: 0.330000
data: 4400 4400 540 540 540 1620 540
"#;
        let sigs = parse_custom_ir("auto", flipper).unwrap();
        assert_eq!(sigs.len(), 2);
        assert_eq!(sigs[0].name, "Power_Off");
        assert_eq!(sigs[1].name, "Cool_24");
        assert_eq!(sigs[0].frequency_hz, 38_000);
        assert_eq!(sigs[0].pattern_us, vec![4400, 4400, 540, 1620, 540, 540, 540]);
    }

    #[test]
    fn flipper_rejects_only_parsed_and_bad_freq() {
        let only_parsed = r#"
Filetype: IR signals file
Version: 1
#
name: Power
type: parsed
protocol: NEC
address: 04 00 00 00
command: 08 00 00 00
"#;
        assert!(parse_custom_ir("flipper", only_parsed).is_err());

        let bad_freq = "name: Bad\ntype: raw\nfrequency: 10000\ndata: 500 500 500";
        assert!(parse_custom_ir("flipper", bad_freq).is_err());
    }

    #[test]
    fn parses_raw_csv_and_whitespace_and_validates() {
        let sigs = parse_custom_ir("auto", "9000, 4500, 560, 1690, 560").unwrap();
        assert_eq!(sigs.len(), 1);
        assert_eq!(sigs[0].frequency_hz, 38_000);
        assert_eq!(sigs[0].pattern_us, vec![9000, 4500, 560, 1690, 560]);

        let with_freq = parse_custom_ir("raw", "freq=40000\n2400 600 1200 600 600").unwrap();
        assert_eq!(with_freq[0].frequency_hz, 40_000);

        // Zero timing rejected
        assert!(parse_custom_ir("raw", "9000, 0, 560").is_err());
        // Empty rejected
        assert!(parse_custom_ir("auto", "   ").is_err());
        // Unknown format rejected
        assert!(parse_custom_ir("unknown", "9000 4500").is_err());
    }
}
