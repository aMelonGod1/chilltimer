use crate::ir::{push_byte_lsb, CARRIER_38KHZ};
use crate::models::{AcCommand, AcMode, FanSpeed, IrSignal};

const HDR_MARK_US: u32 = 3_456;
const HDR_SPACE_US: u32 = 1_728;
const BIT_MARK_US: u32 = 432;
const ONE_SPACE_US: u32 = 1_296;
const ZERO_SPACE_US: u32 = 432;
const FRAME_GAP_US: u32 = 10_000;

const HEADER_FRAME: [u8; 8] = [0x02, 0x20, 0xE0, 0x04, 0x00, 0x00, 0x00, 0x06];

fn push_frame(pattern: &mut Vec<u32>, frame: &[u8], trailing_gap_us: Option<u32>) {
    pattern.push(HDR_MARK_US);
    pattern.push(HDR_SPACE_US);
    for &b in frame {
        push_byte_lsb(pattern, b, BIT_MARK_US, ONE_SPACE_US, ZERO_SPACE_US);
    }
    pattern.push(BIT_MARK_US);
    if let Some(gap) = trailing_gap_us {
        pattern.push(gap);
    }
}

pub fn encode_off() -> IrSignal {
    encode_command(&AcCommand::off())
}

/// Panasonic Kaseikyo 2-frame (8 + 19 bytes) AC protocol with additive checksum.
pub fn encode_command(cmd: &AcCommand) -> IrSignal {
    let mut state = [0u8; 19];
    state[0] = 0x02;
    state[1] = 0x20;
    state[2] = 0xE0;
    state[3] = 0x04;
    state[4] = 0x00;

    let mode_nibble: u8 = match cmd.mode {
        AcMode::Auto => 0x0,
        AcMode::Dry => 0x2,
        AcMode::Cool => 0x3,
        AcMode::Heat => 0x4,
        AcMode::Fan => 0x6,
    };
    let power_bit: u8 = if cmd.power { 0x01 } else { 0x00 };
    state[5] = (mode_nibble << 4) | 0x08 | power_bit;

    state[6] = cmd.temp_c.clamp(16, 30) * 2;
    state[7] = 0x80;

    let fan_nibble: u8 = match cmd.fan {
        FanSpeed::Auto => 0xA0,
        FanSpeed::Low => 0x30,
        FanSpeed::Med => 0x50,
        FanSpeed::High => 0x70,
    };
    state[8] = fan_nibble | 0x0F; // Swing auto
    state[11] = 0x0E;
    state[12] = 0xE0;
    state[15] = 0x81;

    state[18] = state[..18].iter().fold(0u8, |acc, &b| acc.wrapping_add(b));

    let mut pattern_us = Vec::with_capacity(460);
    push_frame(&mut pattern_us, &HEADER_FRAME, Some(FRAME_GAP_US));
    push_frame(&mut pattern_us, &state, None);

    IrSignal {
        frequency_hz: CARRIER_38KHZ,
        pattern_us,
    }
}
