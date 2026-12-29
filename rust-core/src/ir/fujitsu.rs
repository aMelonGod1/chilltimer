use crate::ir::{push_byte_lsb, CARRIER_38KHZ};
use crate::models::{AcCommand, AcMode, FanSpeed, IrSignal};

// Fujitsu General AC protocol (AR-RAH2E / AR-RY4):
// Short 7-byte frame for OFF, 16-byte frame for ON/state updates.
const HDR_MARK_US: u32 = 3_324;
const HDR_SPACE_US: u32 = 1_574;
const BIT_MARK_US: u32 = 448;
const ONE_SPACE_US: u32 = 1_182;
const ZERO_SPACE_US: u32 = 390;

pub fn encode_off() -> IrSignal {
    let short_off: [u8; 7] = [0x14, 0x63, 0x00, 0x10, 0x10, 0x02, 0xFD];
    encode_bytes(&short_off)
}

pub fn encode_command(cmd: &AcCommand) -> IrSignal {
    if !cmd.power {
        return encode_off();
    }

    let mut state = [0u8; 16];
    state[0] = 0x14;
    state[1] = 0x63;
    state[2] = 0x00;
    state[3] = 0x10;
    state[4] = 0x10;
    state[5] = 0xFE;
    state[6] = 0x09;
    state[7] = 0x30;

    // Byte 8: Temp (16..=30 -> 0..=14) in upper nibble | Power-on bit (0x01)
    let temp = (cmd.temp_c.clamp(16, 30) - 16) & 0x0F;
    state[8] = (temp << 4) | 0x01;

    // Byte 9: Mode in lower nibble
    state[9] = match cmd.mode {
        AcMode::Auto => 0x00,
        AcMode::Cool => 0x01,
        AcMode::Dry => 0x02,
        AcMode::Fan => 0x03,
        AcMode::Heat => 0x04,
    };

    // Byte 10: Fan speed in lower nibble
    state[10] = match cmd.fan {
        FanSpeed::Auto => 0x00,
        FanSpeed::High => 0x01,
        FanSpeed::Med => 0x02,
        FanSpeed::Low => 0x03,
    };

    state[14] = 0x20;

    // Checksum: two's complement of sum of bytes 7..15
    let sum: u8 = state[7..15].iter().fold(0u8, |acc, &b| acc.wrapping_add(b));
    state[15] = 0u8.wrapping_sub(sum);

    encode_bytes(&state)
}

fn encode_bytes(bytes: &[u8]) -> IrSignal {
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
