pub mod daikin;
pub mod fujitsu;
pub mod gree;
pub mod haier;
pub mod lg;
pub mod midea;
pub mod mitsubishi;
pub mod mitsubishi_112;
pub mod mitsubishi_heavy;
pub mod panasonic;
pub mod parser;
pub mod samsung;
pub mod toshiba;

use crate::models::{AcCommand, BrandInfo, IrSignal};

pub const CARRIER_38KHZ: u32 = 38_000;
pub const MIN_CARRIER_HZ: u32 = 20_000;
pub const MAX_CARRIER_HZ: u32 = 60_000;

/// Pushes a single byte MSB-first into `pattern` using pulse-distance modulation.
pub fn push_byte_msb(
    pattern: &mut Vec<u32>,
    byte: u8,
    bit_mark_us: u32,
    one_space_us: u32,
    zero_space_us: u32,
) {
    for bit in (0..8).rev() {
        pattern.push(bit_mark_us);
        if (byte >> bit) & 1 == 1 {
            pattern.push(one_space_us);
        } else {
            pattern.push(zero_space_us);
        }
    }
}

/// Pushes a single byte LSB-first into `pattern` using pulse-distance modulation.
pub fn push_byte_lsb(
    pattern: &mut Vec<u32>,
    byte: u8,
    bit_mark_us: u32,
    one_space_us: u32,
    zero_space_us: u32,
) {
    for bit in 0..8 {
        pattern.push(bit_mark_us);
        if (byte >> bit) & 1 == 1 {
            pattern.push(one_space_us);
        } else {
            pattern.push(zero_space_us);
        }
    }
}

/// Pushes `count` lowest bits of `value` MSB-first into `pattern`.
pub fn push_bits_msb(
    pattern: &mut Vec<u32>,
    value: u32,
    count: u8,
    bit_mark_us: u32,
    one_space_us: u32,
    zero_space_us: u32,
) {
    for bit in (0..count).rev() {
        pattern.push(bit_mark_us);
        if (value >> bit) & 1 == 1 {
            pattern.push(one_space_us);
        } else {
            pattern.push(zero_space_us);
        }
    }
}

/// Pushes `count` lowest bits of `value` LSB-first into `pattern`.
pub fn push_bits_lsb(
    pattern: &mut Vec<u32>,
    value: u32,
    count: u8,
    bit_mark_us: u32,
    one_space_us: u32,
    zero_space_us: u32,
) {
    for bit in 0..count {
        pattern.push(bit_mark_us);
        if (value >> bit) & 1 == 1 {
            pattern.push(one_space_us);
        } else {
            pattern.push(zero_space_us);
        }
    }
}

/// Validates carrier frequency (20kHz..=60kHz) and non-empty positive microsecond timings.
pub fn validate_signal(frequency_hz: u32, pattern_us: &[u32]) -> Result<(), String> {
    if !(MIN_CARRIER_HZ..=MAX_CARRIER_HZ).contains(&frequency_hz) {
        return Err(format!(
            "Carrier frequency {} Hz out of supported range ({}..={} Hz)",
            frequency_hz, MIN_CARRIER_HZ, MAX_CARRIER_HZ
        ));
    }
    if pattern_us.is_empty() {
        return Err("IR pattern cannot be empty".to_string());
    }
    if pattern_us.iter().any(|&d| d == 0) {
        return Err("IR pattern contains zero-microsecond duration".to_string());
    }
    Ok(())
}

pub fn list_brands() -> Vec<BrandInfo> {
    vec![
        BrandInfo {
            id: "mhi_152".to_string(),
            name: "Mitsubishi Heavy Industries (152-bit / ZM-S)".to_string(),
            notes: "MHI SRK-ZM/ZMXA / RLA502A700B 152-bit inverted-pair protocol (try first for MHI)"
                .to_string(),
        },
        BrandInfo {
            id: "mhi_88".to_string(),
            name: "Mitsubishi Heavy Industries (88-bit / ZJ-S)".to_string(),
            notes: "MHI SRK-ZJ / RKX502A001C 88-bit inverted-pair protocol (older MHI units)"
                .to_string(),
        },
        BrandInfo {
            id: "midea".to_string(),
            name: "Midea / Coolix".to_string(),
            notes: "48-bit complemented dual-frame protocol (also Carrier, Toshiba, Comfee OEMs)"
                .to_string(),
        },
        BrandInfo {
            id: "gree".to_string(),
            name: "Gree".to_string(),
            notes: "64-bit YAW1F/YB1F2 protocol with 4-bit checksum (also Cooper&Hunter, Tosot)"
                .to_string(),
        },
        BrandInfo {
            id: "daikin".to_string(),
            name: "Daikin".to_string(),
            notes: "ARC433 3-frame (8+8+19 byte) protocol with per-frame additive checksums"
                .to_string(),
        },
        BrandInfo {
            id: "panasonic".to_string(),
            name: "Panasonic".to_string(),
            notes: "Kaseikyo 2-frame (8+19 byte) AC protocol with additive checksum".to_string(),
        },
        BrandInfo {
            id: "mitsubishi".to_string(),
            name: "Mitsubishi Electric (144-bit)".to_string(),
            notes: "144-bit (18-byte) repeated frame protocol with additive checksum".to_string(),
        },
        BrandInfo {
            id: "mitsubishi_112".to_string(),
            name: "Mitsubishi Electric (112-bit)".to_string(),
            notes: "112-bit (14-byte) MSZ-GE/GL/FH/EF protocol with additive checksum".to_string(),
        },
        BrandInfo {
            id: "lg".to_string(),
            name: "LG".to_string(),
            notes: "28-bit MSB-first AC protocol with 4-bit nibble-sum checksum".to_string(),
        },
        BrandInfo {
            id: "samsung".to_string(),
            name: "Samsung".to_string(),
            notes: "2-frame (14-byte) AC protocol with bit-count checksums".to_string(),
        },
        BrandInfo {
            id: "haier".to_string(),
            name: "Haier".to_string(),
            notes: "13-byte (104-bit) AC protocol with double-pulse header and additive checksum"
                .to_string(),
        },
        BrandInfo {
            id: "toshiba".to_string(),
            name: "Toshiba".to_string(),
            notes: "72-bit (9-byte) RAS repeated-frame protocol with XOR checksum".to_string(),
        },
        BrandInfo {
            id: "fujitsu".to_string(),
            name: "Fujitsu General".to_string(),
            notes: "AR-RAH2E / AR-RY4 7-byte OFF & 16-byte state protocol".to_string(),
        },
    ]
}

pub fn encode_brand_command(brand_id: &str, cmd: &AcCommand) -> Result<IrSignal, String> {
    let id = brand_id.trim().to_ascii_lowercase();
    let signal = match id.as_str() {
        "mhi_152" | "mitsubishi_heavy" | "mitsubishi_heavy_152" => {
            mitsubishi_heavy::encode_152_command(cmd)
        }
        "mhi_88" | "mitsubishi_heavy_88" => mitsubishi_heavy::encode_88_command(cmd),
        "midea" => midea::encode_command(cmd),
        "gree" => gree::encode_command(cmd),
        "daikin" => daikin::encode_command(cmd),
        "panasonic" => panasonic::encode_command(cmd),
        "mitsubishi" => mitsubishi::encode_command(cmd),
        "mitsubishi_112" => mitsubishi_112::encode_command(cmd),
        "lg" => lg::encode_command(cmd),
        "samsung" => samsung::encode_command(cmd),
        "haier" => haier::encode_command(cmd),
        "toshiba" => toshiba::encode_command(cmd),
        "fujitsu" => fujitsu::encode_command(cmd),
        _ => return Err(format!("Unknown AC brand ID: '{}'", brand_id)),
    };
    validate_signal(signal.frequency_hz, &signal.pattern_us)?;
    Ok(signal)
}

pub fn encode_brand_off(brand_id: &str) -> Result<IrSignal, String> {
    let id = brand_id.trim().to_ascii_lowercase();
    let signal = match id.as_str() {
        "mhi_152" | "mitsubishi_heavy" | "mitsubishi_heavy_152" => {
            mitsubishi_heavy::encode_152_off()
        }
        "mhi_88" | "mitsubishi_heavy_88" => mitsubishi_heavy::encode_88_off(),
        "midea" => midea::encode_off(),
        "gree" => gree::encode_off(),
        "daikin" => daikin::encode_off(),
        "panasonic" => panasonic::encode_off(),
        "mitsubishi" => mitsubishi::encode_off(),
        "mitsubishi_112" => mitsubishi_112::encode_off(),
        "lg" => lg::encode_off(),
        "samsung" => samsung::encode_off(),
        "haier" => haier::encode_off(),
        "toshiba" => toshiba::encode_off(),
        "fujitsu" => fujitsu::encode_off(),
        _ => return Err(format!("Unknown AC brand ID: '{}'", brand_id)),
    };
    validate_signal(signal.frequency_hz, &signal.pattern_us)?;
    Ok(signal)
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::models::{AcMode, FanSpeed};

    const ALL_BRANDS: [&str; 13] = [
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
    ];

    #[test]
    fn all_eight_brands_encode_off_and_all_modes_cleanly() {
        let modes = [
            AcMode::Auto,
            AcMode::Cool,
            AcMode::Dry,
            AcMode::Fan,
            AcMode::Heat,
        ];
        let fans = [
            FanSpeed::Auto,
            FanSpeed::Low,
            FanSpeed::Med,
            FanSpeed::High,
        ];

        for brand in ALL_BRANDS {
            let off_sig = encode_brand_off(brand).unwrap_or_else(|e| {
                panic!("Brand {} encode_off failed: {}", brand, e);
            });
            assert_eq!(off_sig.frequency_hz, CARRIER_38KHZ);
            assert!(off_sig.pattern_us.len() >= 50, "Brand {} off too short", brand);
            assert!(off_sig.pattern_us.iter().all(|&d| d > 0));
            // Must end on a mark (odd number of durations: mark, space, ..., mark)
            assert_eq!(
                off_sig.pattern_us.len() % 2,
                1,
                "Brand {} off pattern should end on a mark",
                brand
            );

            let on_sig = encode_brand_command(
                brand,
                &AcCommand {
                    power: true,
                    temp_c: 24,
                    mode: AcMode::Cool,
                    fan: FanSpeed::Med,
                },
            )
            .unwrap();
            assert_ne!(
                off_sig.pattern_us, on_sig.pattern_us,
                "Brand {} ON and OFF patterns must differ",
                brand
            );

            // Different temperatures must produce different patterns (checksum + payload change)
            let warm_sig = encode_brand_command(
                brand,
                &AcCommand {
                    power: true,
                    temp_c: 28,
                    mode: AcMode::Cool,
                    fan: FanSpeed::Med,
                },
            )
            .unwrap();
            assert_ne!(
                on_sig.pattern_us, warm_sig.pattern_us,
                "Brand {} temp 24 vs 28 must differ",
                brand
            );

            for &mode in &modes {
                for &fan in &fans {
                    let sig = encode_brand_command(
                        brand,
                        &AcCommand {
                            power: true,
                            temp_c: 22,
                            mode,
                            fan,
                        },
                    )
                    .unwrap();
                    assert_eq!(sig.frequency_hz, CARRIER_38KHZ);
                    assert!(sig.pattern_us.iter().all(|&d| d > 0));
                }
            }
        }
    }

    #[test]
    fn brand_lookup_is_case_insensitive_and_rejects_unknown() {
        assert!(encode_brand_off("  DAIKIN ").is_ok());
        assert!(encode_brand_off("unknown_ac").is_err());
    }
}
