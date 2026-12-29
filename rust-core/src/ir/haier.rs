use crate::ir::{push_byte_msb, CARRIER_38KHZ};
use crate::models::{AcCommand, AcMode, FanSpeed, IrSignal};

const HDR_MARK_1_US: u32 = 3_000;
const HDR_SPACE_1_US: u32 = 3_000;
const HDR_MARK_2_US: u32 = 3_000;
const HDR_SPACE_2_US: u32 = 4_300;
const BIT_MARK_US: u32 = 520;
const ONE_SPACE_US: u32 = 1_650;
const ZERO_SPACE_US: u32 = 650;

pub fn encode_off() -> IrSignal {
    encode_command(&AcCommand::off())
}

/// Haier 13-byte (104-bit) MSB-first AC protocol with double-pulse header and additive checksum.
pub fn encode_command(cmd: &AcCommand) -> IrSignal {
    let mut state = [0u8; 13];
    state[0] = 0xA6; // Haier AC prefix
    state[1] = (cmd.temp_c.clamp(16, 30) - 16) << 4;
    state[2] = 0x00;
    state[3] = 0x00;
    state[4] = if cmd.power { 0x40 } else { 0x00 };

    state[5] = match cmd.fan {
        FanSpeed::High => 0x20,
        FanSpeed::Med => 0x40,
        FanSpeed::Low => 0x60,
        FanSpeed::Auto => 0xA0,
    };

    state[6] = 0x00;
    state[7] = match cmd.mode {
        AcMode::Auto => 0x00,
        AcMode::Cool => 0x20,
        AcMode::Dry => 0x40,
        AcMode::Heat => 0x80,
        AcMode::Fan => 0xC0,
    };

    state[12] = state[..12].iter().fold(0u8, |acc, &b| acc.wrapping_add(b));

    let mut pattern_us = Vec::with_capacity(215);
    pattern_us.push(HDR_MARK_1_US);
    pattern_us.push(HDR_SPACE_1_US);
    pattern_us.push(HDR_MARK_2_US);
    pattern_us.push(HDR_SPACE_2_US);

    for &b in &state {
        push_byte_msb(&mut pattern_us, b, BIT_MARK_US, ONE_SPACE_US, ZERO_SPACE_US);
    }
    pattern_us.push(BIT_MARK_US);

    IrSignal {
        frequency_hz: CARRIER_38KHZ,
        pattern_us,
    }
}
