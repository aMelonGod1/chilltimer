use crate::ir::{push_byte_lsb, CARRIER_38KHZ};
use crate::models::{AcCommand, AcMode, FanSpeed, IrSignal};

// Mitsubishi Electric 112-bit (14-byte) AC protocol (MSZ-GE / GL / FH / EF series).
const HDR_MARK_US: u32 = 3_450;
const HDR_SPACE_US: u32 = 1_696;
const BIT_MARK_US: u32 = 450;
const ONE_SPACE_US: u32 = 1_250;
const ZERO_SPACE_US: u32 = 385;

pub fn encode_off() -> IrSignal {
    encode_command(&AcCommand::off())
}

pub fn encode_command(cmd: &AcCommand) -> IrSignal {
    let mut state = [0u8; 14];
    // Standard Mitsubishi 112-bit header
    state[0] = 0x23;
    state[1] = 0xCB;
    state[2] = 0x26;
    state[3] = 0x01;
    state[4] = 0x00;

    state[5] = if cmd.power { 0x24 } else { 0x00 };

    state[6] = match cmd.mode {
        AcMode::Heat => 0x08,
        AcMode::Dry => 0x10,
        AcMode::Cool => 0x18,
        AcMode::Auto => 0x20,
        AcMode::Fan => 0x18,
    };

    // Temp: 16..=31 -> 0..=15 in lower nibble
    state[7] = (cmd.temp_c.clamp(16, 31) - 16) & 0x0F;

    let fan_bits: u8 = match cmd.fan {
        FanSpeed::Auto => 0x00,
        FanSpeed::Low => 0x02,
        FanSpeed::Med => 0x03,
        FanSpeed::High => 0x05,
    };
    // Byte 8: SwingV auto (0x00 << 3) | Fan (bits 0..2)
    state[8] = fan_bits;
    state[12] = 0x00;

    // Additive checksum of bytes 0..13
    state[13] = state[..13].iter().fold(0u8, |acc, &b| acc.wrapping_add(b));

    let mut pattern_us = Vec::with_capacity(2 + 14 * 16 + 1);
    pattern_us.push(HDR_MARK_US);
    pattern_us.push(HDR_SPACE_US);
    for &b in &state {
        push_byte_lsb(&mut pattern_us, b, BIT_MARK_US, ONE_SPACE_US, ZERO_SPACE_US);
    }
    pattern_us.push(BIT_MARK_US);

    IrSignal {
        frequency_hz: CARRIER_38KHZ,
        pattern_us,
    }
}
