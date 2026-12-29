use crate::ir::{push_byte_lsb, CARRIER_38KHZ};
use crate::models::{AcCommand, AcMode, FanSpeed, IrSignal};

const HDR_MARK_US: u32 = 3_000;
const HDR_SPACE_US: u32 = 9_000;
const SECTION_MARK_US: u32 = 500;
const SECTION_SPACE_US: u32 = 500;
const BIT_MARK_US: u32 = 500;
const ONE_SPACE_US: u32 = 1_500;
const ZERO_SPACE_US: u32 = 500;
const FRAME_GAP_US: u32 = 3_000;

/// Computes Samsung AC inverted 1-bit count checksum for a 7-byte section.
fn samsung_section_checksum(section: &mut [u8; 7]) {
    // Count set bits across bytes 2..7 plus upper nibble of byte 1 (excluding checksum nibbles)
    let mut ones: u32 = 0;
    ones += (section[0] & 0x0F).count_ones();
    for &b in &section[2..7] {
        ones += b.count_ones();
    }
    let chk = (28u32.wrapping_sub(ones)) & 0x0F;
    section[1] = (section[1] & 0x0F) | ((chk as u8) << 4);
}

fn push_section(pattern: &mut Vec<u32>, section: &[u8; 7], trailing_gap_us: Option<u32>) {
    pattern.push(HDR_MARK_US);
    pattern.push(HDR_SPACE_US);
    pattern.push(SECTION_MARK_US);
    pattern.push(SECTION_SPACE_US);
    for &b in section {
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

/// Samsung 2-frame (14-byte) AC protocol with per-frame bit-count checksums.
pub fn encode_command(cmd: &AcCommand) -> IrSignal {
    // Frame 1: Header / power indicator section
    let mut frame1: [u8; 7] = if cmd.power {
        [0x02, 0x92, 0x0F, 0x00, 0x00, 0x00, 0xF0]
    } else {
        [0x02, 0xB2, 0x0F, 0x00, 0x00, 0x00, 0xC0]
    };
    samsung_section_checksum(&mut frame1);

    // Frame 2: State section (temp, mode, fan, power)
    let mut frame2 = [0u8; 7];
    frame2[0] = 0x01;
    frame2[1] = 0x02; // Lower nibble fixed, upper nibble filled by checksum
    frame2[2] = 0xFE; // Swing / display flags
    frame2[3] = 0x71;
    frame2[4] = (cmd.temp_c.clamp(16, 30) - 16) << 4;

    let mode_nibble: u8 = match cmd.mode {
        AcMode::Auto => 0x0,
        AcMode::Cool => 0x1,
        AcMode::Dry => 0x2,
        AcMode::Fan => 0x3,
        AcMode::Heat => 0x4,
    };
    let fan_nibble: u8 = match cmd.fan {
        FanSpeed::Auto => 0x0,
        FanSpeed::Low => 0x2,
        FanSpeed::Med => 0x4,
        FanSpeed::High => 0x6,
    };
    frame2[5] = (mode_nibble << 4) | fan_nibble;
    frame2[6] = if cmd.power { 0xF0 } else { 0xC0 };
    samsung_section_checksum(&mut frame2);

    let mut pattern_us = Vec::with_capacity(240);
    push_section(&mut pattern_us, &frame1, Some(FRAME_GAP_US));
    push_section(&mut pattern_us, &frame2, None);

    IrSignal {
        frequency_hz: CARRIER_38KHZ,
        pattern_us,
    }
}
