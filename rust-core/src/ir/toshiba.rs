use crate::ir::{push_byte_msb, CARRIER_38KHZ};
use crate::models::{AcCommand, AcMode, FanSpeed, IrSignal};

// Toshiba 72-bit (9-byte) repeated-frame AC protocol (RAS series).
const HDR_MARK_US: u32 = 4_400;
const HDR_SPACE_US: u32 = 4_300;
const BIT_MARK_US: u32 = 543;
const ONE_SPACE_US: u32 = 1_623;
const ZERO_SPACE_US: u32 = 472;
const FRAME_GAP_US: u32 = 7_048;

pub fn encode_off() -> IrSignal {
    encode_command(&AcCommand::off())
}

pub fn encode_command(cmd: &AcCommand) -> IrSignal {
    let mut state = [0u8; 9];
    state[0] = 0xF2;
    state[1] = !state[0]; // 0x0D
    state[2] = 0x03;
    state[3] = !state[2]; // 0xFC
    state[4] = 0x01;

    // Byte 5: Temp in upper nibble (17..=30 -> 0..=13)
    let temp = (cmd.temp_c.clamp(17, 30) - 17) & 0x0F;
    state[5] = temp << 4;

    // Byte 6: Fan in upper 3 bits, Mode in lower 3 bits (7 = OFF)
    let fan: u8 = match cmd.fan {
        FanSpeed::Auto => 0x00,
        FanSpeed::Low => 0x02,
        FanSpeed::Med => 0x04,
        FanSpeed::High => 0x06,
    };
    let mode: u8 = if !cmd.power {
        0x07 // Toshiba OFF mode code
    } else {
        match cmd.mode {
            AcMode::Auto => 0x00,
            AcMode::Cool => 0x01,
            AcMode::Dry => 0x02,
            AcMode::Heat => 0x03,
            AcMode::Fan => 0x04,
        }
    };
    state[6] = (fan << 5) | (mode & 0x07);
    state[7] = 0x00;

    // XOR checksum of bytes 0..8
    state[8] = state[..8].iter().fold(0u8, |acc, &b| acc ^ b);

    let mut pattern_us = Vec::with_capacity(2 * (2 + 9 * 16 + 2));
    for repeat in 0..2 {
        pattern_us.push(HDR_MARK_US);
        pattern_us.push(HDR_SPACE_US);
        for &b in &state {
            push_byte_msb(&mut pattern_us, b, BIT_MARK_US, ONE_SPACE_US, ZERO_SPACE_US);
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
