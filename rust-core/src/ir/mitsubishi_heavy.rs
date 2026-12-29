use crate::ir::{push_byte_lsb, CARRIER_38KHZ};
use crate::models::{AcCommand, AcMode, FanSpeed, IrSignal};

// Verified against IRremoteESP8266 ir_MitsubishiHeavy.cpp / ir_MitsubishiHeavy.h.
// Note: Mitsubishi Heavy uses a SHORT space (420 us) for bit 1 and a LONG space (1220 us) for bit 0.
const HDR_MARK_US: u32 = 3_140;
const HDR_SPACE_US: u32 = 1_630;
const BIT_MARK_US: u32 = 370;
const ONE_SPACE_US: u32 = 420;
const ZERO_SPACE_US: u32 = 1_220;

const ZMS_152_SIG: [u8; 5] = [0xAD, 0x51, 0x3C, 0xE5, 0x1A];
const ZJS_88_SIG: [u8; 5] = [0xAD, 0x51, 0x3C, 0xD9, 0x26];

const MIN_TEMP_C: u8 = 17;
const MAX_TEMP_C: u8 = 31;

fn encode_mode(mode: AcMode) -> u8 {
    match mode {
        AcMode::Auto => 0,
        AcMode::Cool => 1,
        AcMode::Dry => 2,
        AcMode::Fan => 3,
        AcMode::Heat => 4,
    }
}

fn encode_frame(bytes: &[u8]) -> IrSignal {
    let mut pattern_us = Vec::with_capacity(2 + bytes.len() * 16 + 1);
    pattern_us.push(HDR_MARK_US);
    pattern_us.push(HDR_SPACE_US);
    for &b in bytes {
        push_byte_lsb(&mut pattern_us, b, BIT_MARK_US, ONE_SPACE_US, ZERO_SPACE_US);
    }
    pattern_us.push(BIT_MARK_US);
    IrSignal {
        frequency_hz: CARRIER_38KHZ,
        pattern_us,
    }
}

/// Fill inverted byte-pair checksums starting at `start_idx`: `state[i + 1] = !state[i]`.
fn apply_inverted_byte_pairs(state: &mut [u8], start_idx: usize) {
    let mut i = start_idx;
    while i + 1 < state.len() {
        state[i + 1] = !state[i];
        i += 2;
    }
}

pub fn build_152_state(cmd: &AcCommand) -> [u8; 19] {
    let mut state = [0u8; 19];
    state[..5].copy_from_slice(&ZMS_152_SIG);

    let mode = encode_mode(cmd.mode);
    let power = if cmd.power { 1u8 } else { 0u8 };
    // Byte 5: bits 0..2 = Mode, bit 3 = Power
    state[5] = (mode & 0x07) | ((power & 0x01) << 3);

    // Byte 7: bits 0..3 = Temp (17..=31 -> 0..=14)
    state[7] = (cmd.temp_c.clamp(MIN_TEMP_C, MAX_TEMP_C) - MIN_TEMP_C) & 0x0F;

    // Byte 9: bits 0..3 = Fan (Auto=0, Low=1, Med=2, High=3)
    state[9] = match cmd.fan {
        FanSpeed::Auto => 0x00,
        FanSpeed::Low => 0x01,
        FanSpeed::Med => 0x02,
        FanSpeed::High => 0x03,
    };

    // Bytes 11, 13, 15 = 0x00 (default auto swing / normal mode)
    // Byte 17 = 0x80 per IRMitsubishiHeavy152Ac::stateReset()
    state[17] = 0x80;

    apply_inverted_byte_pairs(&mut state, 5);
    state
}

pub fn build_88_state(cmd: &AcCommand) -> [u8; 11] {
    let mut state = [0u8; 11];
    state[..5].copy_from_slice(&ZJS_88_SIG);

    // Byte 5 = 0x00 (default swing/clean)
    // Byte 7: bits 5..7 = Fan (Auto=0, Low=2, Med=3, High=4)
    let fan: u8 = match cmd.fan {
        FanSpeed::Auto => 0,
        FanSpeed::Low => 2,
        FanSpeed::Med => 3,
        FanSpeed::High => 4,
    };
    state[7] = (fan & 0x07) << 5;

    // Byte 9: bits 0..2 = Mode, bit 3 = Power, bits 4..7 = Temp (17..=31 -> 0..=14)
    let mode = encode_mode(cmd.mode);
    let power = if cmd.power { 1u8 } else { 0u8 };
    let temp = (cmd.temp_c.clamp(MIN_TEMP_C, MAX_TEMP_C) - MIN_TEMP_C) & 0x0F;
    state[9] = (mode & 0x07) | ((power & 0x01) << 3) | (temp << 4);

    apply_inverted_byte_pairs(&mut state, 5);
    state
}

/// Mitsubishi Heavy Industries 152-bit (19-byte, ZM-S / RLA502A700B) protocol.
pub fn encode_152_off() -> IrSignal {
    encode_152_command(&AcCommand::off())
}

pub fn encode_152_command(cmd: &AcCommand) -> IrSignal {
    let state = build_152_state(cmd);
    encode_frame(&state)
}

/// Mitsubishi Heavy Industries 88-bit (11-byte, ZJ-S / RKX502A001C) protocol.
pub fn encode_88_off() -> IrSignal {
    encode_88_command(&AcCommand::off())
}

pub fn encode_88_command(cmd: &AcCommand) -> IrSignal {
    let state = build_88_state(cmd);
    encode_frame(&state)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn mhi_152_inverted_byte_pairs_and_signature_are_valid() {
        let on = build_152_state(&AcCommand {
            power: true,
            temp_c: 24,
            mode: AcMode::Cool,
            fan: FanSpeed::Med,
        });
        assert_eq!(&on[..5], &ZMS_152_SIG);
        assert_eq!(on[5], 0x01 | 0x08); // Cool + Power ON
        assert_eq!(on[7], 24 - 17);
        assert_eq!(on[9], 0x02); // Med
        assert_eq!(on[17], 0x80);
        assert_eq!(on[18], 0x7F);
        for i in (3..19).step_by(2) {
            assert_eq!(on[i] ^ on[i + 1], 0xFF, "byte pair {}..{} not inverted", i, i + 1);
        }

        let off = build_152_state(&AcCommand::off());
        assert_eq!(off[5] & 0x08, 0);
        assert_eq!(off[5] ^ off[6], 0xFF);
    }

    #[test]
    fn mhi_88_inverted_byte_pairs_and_signature_are_valid() {
        let on = build_88_state(&AcCommand {
            power: true,
            temp_c: 25,
            mode: AcMode::Cool,
            fan: FanSpeed::High,
        });
        assert_eq!(&on[..5], &ZJS_88_SIG);
        assert_eq!(on[7], 4 << 5); // High fan
        assert_eq!(on[9], 0x01 | 0x08 | ((25 - 17) << 4));
        for i in (3..11).step_by(2) {
            assert_eq!(on[i] ^ on[i + 1], 0xFF, "byte pair {}..{} not inverted", i, i + 1);
        }

        let off = build_88_state(&AcCommand::off());
        assert_eq!(off[9] & 0x08, 0);
        assert_eq!(off[9] ^ off[10], 0xFF);
    }
}
