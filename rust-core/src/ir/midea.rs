use crate::ir::{push_byte_msb, CARRIER_38KHZ};
use crate::models::{AcCommand, AcMode, FanSpeed, IrSignal};

const HDR_MARK_US: u32 = 4_400;
const HDR_SPACE_US: u32 = 4_400;
const BIT_MARK_US: u32 = 540;
const ONE_SPACE_US: u32 = 1_620;
const ZERO_SPACE_US: u32 = 540;
const FRAME_GAP_US: u32 = 5_220;

/// Coolix/Midea 4-bit temperature lookup table for 17°C..=30°C.
const TEMP_TABLE: [u8; 14] = [
    0x0, // 17
    0x1, // 18
    0x3, // 19
    0x2, // 20
    0x6, // 21
    0x7, // 22
    0x5, // 23
    0x4, // 24
    0xC, // 25
    0xD, // 26
    0x9, // 27
    0x8, // 28
    0xA, // 29
    0xB, // 30
];

fn encode_frame(bytes3: [u8; 3]) -> IrSignal {
    // 48-bit complemented frame: [B0, ~B0, B1, ~B1, B2, ~B2], sent twice.
    let frame6 = [
        bytes3[0],
        !bytes3[0],
        bytes3[1],
        !bytes3[1],
        bytes3[2],
        !bytes3[2],
    ];

    let mut pattern_us = Vec::with_capacity(204);
    for repeat in 0..2 {
        pattern_us.push(HDR_MARK_US);
        pattern_us.push(HDR_SPACE_US);
        for &b in &frame6 {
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

/// Standard Midea/Coolix power-off command (`0xB2, 0x7B, 0xE0`).
pub fn encode_off() -> IrSignal {
    encode_frame([0xB2, 0x7B, 0xE0])
}

pub fn encode_command(cmd: &AcCommand) -> IrSignal {
    if !cmd.power {
        return encode_off();
    }

    let b0: u8 = 0xB2;

    let fan_bits: u8 = match cmd.fan {
        FanSpeed::Auto => 0xBF,
        FanSpeed::Low => 0x9F,
        FanSpeed::Med => 0x5F,
        FanSpeed::High => 0x3F,
    };

    let b1: u8 = match cmd.mode {
        AcMode::Auto | AcMode::Dry => 0x1F, // Coolix uses fixed fan byte 0x1F in Auto/Dry
        _ => fan_bits,
    };

    let temp_idx = (cmd.temp_c.clamp(17, 30) - 17) as usize;
    let temp_nibble = match cmd.mode {
        AcMode::Fan => 0xE, // Coolix Fan-only uses special temp nibble 0xE
        _ => TEMP_TABLE[temp_idx],
    };

    let mode_nibble: u8 = match cmd.mode {
        AcMode::Cool => 0x0,
        AcMode::Dry | AcMode::Fan => 0x4,
        AcMode::Auto => 0x8,
        AcMode::Heat => 0xC,
    };

    let b2 = (temp_nibble << 4) | mode_nibble;
    encode_frame([b0, b1, b2])
}
