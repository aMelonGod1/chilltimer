use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum AcMode {
    Auto,
    Cool,
    Dry,
    Fan,
    Heat,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum FanSpeed {
    Auto,
    Low,
    Med,
    High,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct AcCommand {
    pub power: bool,
    pub temp_c: u8,
    pub mode: AcMode,
    pub fan: FanSpeed,
}

impl AcCommand {
    pub fn off() -> Self {
        Self {
            power: false,
            temp_c: 24,
            mode: AcMode::Cool,
            fan: FanSpeed::Auto,
        }
    }
}

impl Default for AcCommand {
    fn default() -> Self {
        Self {
            power: true,
            temp_c: 24,
            mode: AcMode::Cool,
            fan: FanSpeed::Auto,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct IrSignal {
    pub frequency_hz: u32,
    pub pattern_us: Vec<u32>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct NamedIrSignal {
    pub name: String,
    pub frequency_hz: u32,
    pub pattern_us: Vec<u32>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct BrandInfo {
    pub id: String,
    pub name: String,
    pub notes: String,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Hash, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum Weekday {
    Mon,
    Tue,
    Wed,
    Thu,
    Fri,
    Sat,
    Sun,
}

impl Weekday {
    /// Converts 0-based Monday=0 .. Sunday=6 into `Weekday`.
    pub fn from_mon0(idx: u8) -> Option<Self> {
        match idx {
            0 => Some(Self::Mon),
            1 => Some(Self::Tue),
            2 => Some(Self::Wed),
            3 => Some(Self::Thu),
            4 => Some(Self::Fri),
            5 => Some(Self::Sat),
            6 => Some(Self::Sun),
            _ => None,
        }
    }
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(tag = "type", rename_all = "snake_case")]
pub enum ScheduleAction {
    PowerOff,
    ApplyState { command: AcCommand },
}

fn default_true() -> bool {
    true
}

fn default_burst_count() -> u8 {
    1
}

fn default_burst_gap_ms() -> u32 {
    250
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ClockSchedule {
    pub id: String,
    pub label: String,
    pub hour: u8,
    pub minute: u8,
    #[serde(default)]
    pub repeat_days: Vec<Weekday>,
    pub action: ScheduleAction,
    #[serde(default = "default_true")]
    pub enabled: bool,
    #[serde(default)]
    pub pre_fire_reminder_mins: Option<u32>,
    #[serde(default = "default_burst_count")]
    pub repeat_burst_count: u8,
    #[serde(default = "default_burst_gap_ms")]
    pub burst_gap_ms: u32,
}
