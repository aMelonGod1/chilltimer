use crate::ir::{push_bits_msb, CARRIER_38KHZ};
use crate::models::{AcCommand, AcMode, FanSpeed, IrSignal};

const HDR_MARK_US: u32 = 8_400;
const HDR_SPACE_US: u32 = 4_200;
const BIT_MARK_US: u32 = 550;
const ONE_SPACE_US: u32 = 1_600;
const ZERO_SPACE_US: u32 = 550;

/// Standard LG AC 28-bit power-off code: `0x88C0051` (checksum = (0xC + 0 + 0 + 5) & 0xF = 1).
const LG_OFF_CODE: u32 = 0x088C_0051;

fn encode_word(code28: u32) -> IrSignal {
    let mut pattern_us = Vec::with_capacity(60);
    pattern_us.push(HDR_MARK_US);
    pattern_us.push(HDR_SPACE_US);
    push_bits_msb(&mut pattern_us, code28, 28, BIT_MARK_US, ONE_SPACE_US, ZERO_SPACE_US);
    pattern_us.push(BIT_MARK_US);

    IrSignal {
        frequency_hz: CARRIER_38KHZ,
        pattern_us,
    }
}

pub fn encode_off() -> IrSignal {
    encode_word(LG_OFF_CODE)
}

/// LG 28-bit MSB-first AC protocol with 4-bit nibble-sum checksum.
pub fn encode_command(cmd: &AcCommand) -> IrSignal {
    if !cmd.power {
        return encode_off();
    }

    let n4: u32 = 0x0; // Turn-on / state packet
    let mode_nibble: u32 = match cmd.mode {
        AcMode::Cool => 0x0,
        AcMode::Dry => 0x1,
        AcMode::Fan => 0x2,
        AcMode::Auto => 0x3,
        AcMode::Heat => 0x4,
    };
    // Bit 3 of nibble 3 indicates power-on command (0x8 + mode)
    let n3: u32 = 0x8 | mode_nibble;
    let n2: u32 = (cmd.temp_c.clamp(18, 30) - 15) as u32;
    let n1: u32 = match cmd.fan {
        FanSpeed::Low => 0x0,
        FanSpeed::Med => 0x2,
        FanSpeed::High => 0x4,
        FanSpeed::Auto => 0x5,
    };
    let checksum: u32 = (n4 + n3 + n2 + n1) & 0x0F;

    let code28 = (0x88u32 << 20) | (n4 << 16) | (n3 << 12) | (n2 << 8) | (n1 << 4) | checksum;
    encode_word(code28)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn lg_off_code_has_valid_checksum_and_28_bits() {
        let sig = encode_off();
        // 2 header + 28*2 bits + 1 trailing mark = 59
        assert_eq!(sig.pattern_us.len(), 59);
        assert_eq!((0xC + 0x0 + 0x0 + 0x5) & 0xF, LG_OFF_CODE & 0xF);
    }
}
