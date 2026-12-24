//! The server configuration; the same names and defaults as on the Java loaders.

use crate::gates::{CAPACITY, IDLE_TICKS, INPUT, MAX_TICKS, SHIELD_CAPACITY, SHIELD_IMPACT, SHIELD_UPKEEP, TRANSFER};
use crate::rules::address;
use crate::rules::energy::Costs;
use crate::rules::geometry::Limits;
use crate::upgrades::SLOTS;

#[derive(Clone, Copy)]
pub struct Settings {
    pub limits: Limits,
    pub idle_ticks: u64,
    pub max_ticks: u64,
    pub ticks_per_character: u64,
    pub transfer: i64,
    pub costs: Costs,
    pub capacity: i64,
    pub input: i64,
    pub slots: usize,
    pub shield_capacity: i64,
    pub shield_upkeep: i64,
    pub shield_impact: i64,
    /// Strength of the push back off a raised shield.
    pub repel_strength: f64,
    /// From a console to its Core, and from a player with a tablet to one.
    pub console_range: i32,
    pub tablet_range: i32,
    /// Destinations a Core with a memory module offers again.
    pub recent_destinations: usize,
}

impl Default for Settings {
    fn default() -> Self {
        Settings {
            limits: Limits { span: 32, area: 1024, blocks: 256 },
            idle_ticks: IDLE_TICKS,
            max_ticks: MAX_TICKS,
            ticks_per_character: 40,
            transfer: TRANSFER,
            costs: Costs::default(),
            capacity: CAPACITY,
            input: INPUT,
            slots: SLOTS,
            shield_capacity: SHIELD_CAPACITY,
            shield_upkeep: SHIELD_UPKEEP,
            shield_impact: SHIELD_IMPACT,
            repel_strength: 0.8,
            console_range: 16,
            tablet_range: 32,
            recent_destinations: 3,
        }
    }
}

/// Written to the config folder when the file is missing.
pub const DEFAULT_TEXT: &str = "# Astra Porta on this server.

[gates]
# Widest opening in blocks, largest opening, most construction blocks
maxSpan = 32
maxArea = 1024
maxBlocks = 256

[connections]
idleSeconds = 60
maxSeconds = 300
# Time the gate takes for one character of an address, 20 ticks are a second
ticksPerCharacter = 40

[energy]
transferPercent = 50
baseCost = 2000000
costPerBlock = 100
costPerDimensionUnit = 1000000
costBetweenGalaxies = 1000000000
sizeWeight = 0.02
upkeepSeconds = 20
baseCapacity = 50000000
baseInput = 1000000
upgradeSlots = 8

[shield]
capacity = 10000000
maintenancePerSecond = 100000
impactCost = 50000
repelStrength = 0.8

[wireless]
# From a console to its Core, and from a player with a tablet
consoleRange = 16
tabletRange = 32
# Destinations a Core with a memory module offers again
recentDestinations = 3
";

impl Settings {
    /// How long dialing a whole address takes.
    pub fn dial_ticks(&self) -> u64 {
        address::LENGTH as u64 * self.ticks_per_character
    }

    /// Reads the file over the defaults and names the lines it could not use.
    pub fn parse(text: &str) -> (Settings, Vec<String>) {
        let mut settings = Settings::default();
        let mut refused = Vec::new();
        for line in text.lines().map(str::trim) {
            if line.is_empty() || line.starts_with('#') || line.starts_with('[') {
                continue;
            }
            if settings.set(line).is_none() {
                refused.push(line.to_string());
            }
        }
        (settings, refused)
    }

    fn set(&mut self, line: &str) -> Option<()> {
        let (key, value) = line.split_once('=')?;
        let (key, value) = (key.trim(), value.split('#').next()?.trim());
        if key == "sizeWeight" {
            self.costs.size_weight = value.parse().ok().filter(|v| (0.0..=10.0).contains(v))?;
            return Some(());
        }
        if key == "repelStrength" {
            self.repel_strength = value.parse().ok().filter(|v| (0.0..=5.0).contains(v))?;
            return Some(());
        }
        let value: i64 = value.replace('_', "").parse().ok()?;
        let within = |min: i64, max: i64| (min..=max).contains(&value).then_some(value);
        let amount = || within(0, i64::MAX);
        match key {
            "consoleRange" => self.console_range = within(1, 512)? as _,
            "tabletRange" => self.tablet_range = within(1, 512)? as _,
            "recentDestinations" => self.recent_destinations = within(1, 8)? as _,
            "maxSpan" => self.limits.span = within(3, 512)? as _,
            "maxArea" => self.limits.area = within(1, 262_144)? as _,
            "maxBlocks" => self.limits.blocks = within(9, 16_384)? as _,
            "idleSeconds" => self.idle_ticks = within(1, 86_400)? as u64 * 20,
            "maxSeconds" => self.max_ticks = within(1, 86_400)? as u64 * 20,
            "ticksPerCharacter" => self.ticks_per_character = within(0, 1200)? as u64,
            "transferPercent" => self.transfer = within(0, 100)?,
            "baseCost" => self.costs.base = amount()?,
            "costPerBlock" => self.costs.per_block = amount()?,
            "costPerDimensionUnit" => self.costs.per_dimension_unit = amount()?,
            "costBetweenGalaxies" => self.costs.between_galaxies = amount()?,
            "upkeepSeconds" => self.costs.upkeep_seconds = within(1, 100_000)?,
            "baseCapacity" => self.capacity = amount()?,
            "baseInput" => self.input = amount()?,
            "upgradeSlots" => self.slots = within(0, 18)? as usize,
            "capacity" => self.shield_capacity = amount()?,
            "maintenancePerSecond" => self.shield_upkeep = amount()?,
            "impactCost" => self.shield_impact = amount()?,
            _ => return None,
        }
        Some(())
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_written_file_says_the_defaults() {
        let (read, refused) = Settings::parse(DEFAULT_TEXT);
        let default = Settings::default();
        assert!(refused.is_empty(), "{refused:?}");
        assert_eq!((read.capacity, read.input, read.slots, read.dial_ticks()), (default.capacity, default.input, 8, 280));
        assert_eq!((read.limits.span, read.limits.area, read.limits.blocks), (32, 1024, 256));
        assert_eq!((read.idle_ticks, read.max_ticks, read.transfer), (IDLE_TICKS, MAX_TICKS, TRANSFER));
    }

    #[test]
    fn a_wrong_line_is_named_and_the_rest_read() {
        let (read, refused) = Settings::parse("baseInput = 5 # slow\ntransferPercent = 200\nnothing = 1\n");
        assert_eq!((read.input, read.transfer), (5, TRANSFER));
        assert_eq!(refused, ["transferPercent = 200", "nothing = 1"]);
    }
}
