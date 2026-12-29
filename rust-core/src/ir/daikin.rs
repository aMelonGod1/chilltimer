use crate::ir::{push_byte_lsb, CARRIER_38KHZ};
use crate::models::{AcCommand, AcMode, FanSpeed, IrSignal};

const HDR_MARK_US: u32 = 3_650;
const HDR_SPACE_US: u32 = 1_623;
const BIT_MARK_US: u32 = 428;
const ONE_SPACE_US: u32 = 1_280;
const ZERO_SPACE_US: u32 = 428;
const ZERO_GAP_US: u32 = 25_000;
const FRAME_GAP_US: u32 = 35_000;

fn checksum(bytes: &[u8]) -> u8 {
    bytes.iter().fold(0u8, |acc, &b| acc.wrapping_add(b))
}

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

/// Daikin ARC433 3-frame (8 + 8 + 19 bytes) AC protocol with per-frame additive checksums.
pub fn encode_command(cmd: &AcCommand) -> IrSignal {
    // Frame 1: 8-byte comfort/preamble state
    let mut f1 = [0x11, 0xDA, 0x27, 0x00, 0xC5, 0x00, 0x00, 0x00];
    f1[7] = checksum(&f1[..7]);

    // Frame 2: 8-byte clock/time frame
    let mut f2 = [0x11, 0xDA, 0x27, 0x00, 0x42, 0x00, 0x00, 0x00];
    f2[7] = checksum(&f2[..7]);

    // Frame 3: 19-byte primary AC state frame
    let mut f3 = [0u8; 19];
    f3[0] = 0x11;
    f3[1] = 0xDA;
    f3[2] = 0x27;
    f3[3] = 0x00;
    f3[4] = 0x00;

    let mode_nibble: u8 = match cmd.mode {
        AcMode::Auto => 0x0,
        AcMode::Dry => 0x2,
        AcMode::Cool => 0x3,
        AcMode::Heat => 0x4,
        AcMode::Fan => 0x6,
    };
    let power_bit: u8 = if cmd.power { 0x01 } else { 0x00 };
    f3[5] = (mode_nibble << 4) | 0x08 | power_bit;

    let temp_c = cmd.temp_c.clamp(10, 32);
    f3[6] = temp_c * 2;
    f3[7] = 0x00;

    f3[8] = match cmd.fan {
        FanSpeed::Auto => 0xA0,
        FanSpeed::Low => 0x30,
        FanSpeed::Med => 0x50,
        FanSpeed::High => 0x70,
    };
    f3[13] = 0x00;
    f3[16] = 0xC1; // Standard ARC433 constant
    f3[18] = checksum(&f3[..18]);

    let mut pattern_us = Vec::with_capacity(600);

    // 5-pulse wakeup preamble
    for _ in 0..5 {
        pattern_us.push(BIT_MARK_US);
        pattern_us.push(ZERO_SPACE_US);
    }
    pattern_us.push(BIT_MARK_US);
    pattern_us.push(ZERO_GAP_US);

    push_frame(&mut pattern_us, &f1, Some(FRAME_GAP_US));
    push_frame(&mut pattern_us, &f2, Some(FRAME_GAP_US));
    push_frame(&mut pattern_us, &f3, None);

    IrSignal {
        frequency_hz: CARRIER_38KHZ,
        pattern_us,
    }
}
