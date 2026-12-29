use crate::ir::{push_byte_lsb, CARRIER_38KHZ};
use crate::models::{AcCommand, AcMode, FanSpeed, IrSignal};

const HDR_MARK_US: u32 = 3_400;
const HDR_SPACE_US: u32 = 1_750;
const BIT_MARK_US: u32 = 450;
const ONE_SPACE_US: u32 = 1_300;
const ZERO_SPACE_US: u32 = 420;
const FRAME_GAP_US: u32 = 17_100;

pub fn encode_off() -> IrSignal {
    encode_command(&AcCommand::off())
}

/// Mitsubishi Electric 144-bit (18-byte) repeated-frame AC protocol with additive checksum.
pub fn encode_command(cmd: &AcCommand) -> IrSignal {
    let mut state = [0u8; 18];
    // Standard Mitsubishi Electric AC header
    state[0] = 0x23;
    state[1] = 0xCB;
    state[2] = 0x26;
    state[3] = 0x01;
    state[4] = 0x00;

    state[5] = if cmd.power { 0x20 } else { 0x00 };

    state[6] = match cmd.mode {
        AcMode::Heat => 0x08,
        AcMode::Dry => 0x10,
        AcMode::Cool => 0x18,
        AcMode::Auto => 0x20,
        AcMode::Fan => 0x38,
    };

    state[7] = cmd.temp_c.clamp(16, 31) - 16;

    // Mode sub-byte (matches standard Mitsubishi remote framing)
    state[8] = match cmd.mode {
        AcMode::Cool => 0x36,
        AcMode::Dry => 0x32,
        AcMode::Heat => 0x30,
        AcMode::Auto => 0x30,
        AcMode::Fan => 0x30,
    };

    let fan_bits: u8 = match cmd.fan {
        FanSpeed::Auto => 0x00,
        FanSpeed::Low => 0x01,
        FanSpeed::Med => 0x02,
        FanSpeed::High => 0x03,
    };
    state[9] = 0x40 | fan_bits; // Vane auto + fan speed

    state[17] = state[..17].iter().fold(0u8, |acc, &b| acc.wrapping_add(b));

    let mut pattern_us = Vec::with_capacity(590);
    for repeat in 0..2 {
        pattern_us.push(HDR_MARK_US);
        pattern_us.push(HDR_SPACE_US);
        for &b in &state {
            push_byte_lsb(&mut pattern_us, b, BIT_MARK_US, ONE_SPACE_US, ZERO_SPACE_US);
        }
        pattern_us.push(BIT_MARK_US);
        if repeat == 0 {
            pattern_us.push(FRAME_GAP_US);
        }
    }

    IrSignal {
        frequency_hz: CARRIER_38KHZ,
        pattern_us,
    }
}
