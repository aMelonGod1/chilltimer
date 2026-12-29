use crate::ir::{push_bits_lsb, push_byte_lsb, CARRIER_38KHZ};
use crate::models::{AcCommand, AcMode, FanSpeed, IrSignal};

const HDR_MARK_US: u32 = 9_000;
const HDR_SPACE_US: u32 = 4_500;
const BIT_MARK_US: u32 = 620;
const ONE_SPACE_US: u32 = 1_660;
const ZERO_SPACE_US: u32 = 540;
const MSG_SPACE_US: u32 = 20_000;

fn build_state(cmd: &AcCommand) -> [u8; 8] {
    let mut state = [0u8; 8];

    let mode_bits: u8 = match cmd.mode {
        AcMode::Auto => 0,
        AcMode::Cool => 1,
        AcMode::Dry => 2,
        AcMode::Fan => 3,
        AcMode::Heat => 4,
    };
    let power_bit: u8 = if cmd.power { 0x08 } else { 0x00 };
    let fan_bits: u8 = match cmd.fan {
        FanSpeed::Auto => 0,
        FanSpeed::Low => 1,
        FanSpeed::Med => 2,
        FanSpeed::High => 3,
    } << 4;

    state[0] = mode_bits | power_bit | fan_bits;
    state[1] = cmd.temp_c.clamp(16, 30) - 16;
    state[2] = 0x60; // Light off, standard flags
    state[3] = 0x50; // Fixed Gree YAW1F nibble
    state[4] = 0x00;
    state[5] = 0x20;
    state[6] = 0x00;

    // Standard Gree 4-bit checksum in upper nibble of byte 7
    let checksum = ((state[0] & 0x0F)
        .wrapping_add(state[1] & 0x0F)
        .wrapping_add(state[2] & 0x0F)
        .wrapping_add(state[3] & 0x0F)
        .wrapping_add((state[4] & 0xF0) >> 4)
        .wrapping_add((state[5] & 0xF0) >> 4)
        .wrapping_add((state[6] & 0xF0) >> 4)
        .wrapping_add(10))
        & 0x0F;
    state[7] = checksum << 4;

    state
}

pub fn encode_off() -> IrSignal {
    encode_command(&AcCommand::off())
}

pub fn encode_command(cmd: &AcCommand) -> IrSignal {
    let state = build_state(cmd);
    let mut pattern_us = Vec::with_capacity(140);

    pattern_us.push(HDR_MARK_US);
    pattern_us.push(HDR_SPACE_US);

    for &b in &state[0..4] {
        push_byte_lsb(&mut pattern_us, b, BIT_MARK_US, ONE_SPACE_US, ZERO_SPACE_US);
    }
    // 3-bit Gree inter-block footer (binary 010 LSB-first)
    push_bits_lsb(&mut pattern_us, 0b010, 3, BIT_MARK_US, ONE_SPACE_US, ZERO_SPACE_US);
    pattern_us.push(BIT_MARK_US);
    pattern_us.push(MSG_SPACE_US);

    for &b in &state[4..8] {
        push_byte_lsb(&mut pattern_us, b, BIT_MARK_US, ONE_SPACE_US, ZERO_SPACE_US);
    }
    pattern_us.push(BIT_MARK_US);

    IrSignal {
        frequency_hz: CARRIER_38KHZ,
        pattern_us,
    }
}
