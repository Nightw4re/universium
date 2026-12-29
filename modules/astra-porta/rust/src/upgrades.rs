//! What can be put into a Core; the same names and values as on NeoForge.

/// Upgrades one Core holds.
pub const SLOTS: usize = 8;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Upgrade {
    CapacitorBasic,
    CapacitorAdvanced,
    CapacitorElite,
    CapacitorUltimate,
    CapacitorSingular,
    Input,
    Efficiency,
    ShieldModule,
    ShieldCapacitor,
    Scanner,
    Security,
    Range,
    Wireless,
    Automation,
    Memory,
}

impl Upgrade {
    pub const ALL: [Upgrade; 15] = [
        Upgrade::CapacitorBasic,
        Upgrade::CapacitorAdvanced,
        Upgrade::CapacitorElite,
        Upgrade::CapacitorUltimate,
        Upgrade::CapacitorSingular,
        Upgrade::Input,
        Upgrade::Efficiency,
        Upgrade::ShieldModule,
        Upgrade::ShieldCapacitor,
        Upgrade::Scanner,
        Upgrade::Security,
        Upgrade::Range,
        Upgrade::Wireless,
        Upgrade::Automation,
        Upgrade::Memory,
    ];

    /// The name of its item in the `astraporta` namespace.
    pub fn id(self) -> &'static str {
        match self {
            Upgrade::CapacitorBasic => "capacitor_basic",
            Upgrade::CapacitorAdvanced => "capacitor_advanced",
            Upgrade::CapacitorElite => "capacitor_elite",
            Upgrade::CapacitorUltimate => "capacitor_ultimate",
            Upgrade::CapacitorSingular => "capacitor_singular",
            Upgrade::Input => "input_upgrade",
            Upgrade::Efficiency => "efficiency_upgrade",
            Upgrade::ShieldModule => "shield_module",
            Upgrade::ShieldCapacitor => "shield_capacitor",
            Upgrade::Scanner => "destination_scanner",
            Upgrade::Security => "security_module",
            Upgrade::Range => "range_upgrade",
            Upgrade::Wireless => "wireless_module",
            Upgrade::Automation => "automation_module",
            Upgrade::Memory => "memory_module",
        }
    }

    pub fn by_id(id: &str) -> Option<Upgrade> {
        Upgrade::ALL.into_iter().find(|upgrade| upgrade.id() == id)
    }

    /// Energy a capacitor adds to the Core.
    pub fn capacity(self) -> i64 {
        match self {
            Upgrade::CapacitorBasic => 100_000_000,
            Upgrade::CapacitorAdvanced => 1_000_000_000,
            Upgrade::CapacitorElite => 10_000_000_000,
            Upgrade::CapacitorUltimate => 100_000_000_000,
            Upgrade::CapacitorSingular => 1_000_000_000_000,
            _ => 0,
        }
    }
}
