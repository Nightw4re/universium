//! What is wrong with a ship as it was put together, to be told to whoever assembled it.

use super::Report;

pub const NO_POWER: u32 = 1;
/// The reactors give less than hovering and driving at once ask for.
pub const WEAK_POWER: u32 = 1 << 1;
/// It lives on what its ports hold, and they are empty.
pub const NO_CHARGE: u32 = 1 << 2;
pub const NO_UPRIGHT: u32 = 1 << 3;
pub const UPRIGHT_ONE_SIDED: u32 = 1 << 4;
pub const TOO_HEAVY: u32 = 1 << 5;
pub const NO_DRIVE: u32 = 1 << 6;
pub const DRIVE_ONE_SIDED: u32 = 1 << 7;
pub const OVERPOWERED: u32 = 1 << 8;

/// The weight is told against that on a planet, wherever the ship is. `ports` says whether energy comes in from
/// outside, `empty` whether those ports hold nothing.
pub fn of(report: &Report, ports: bool, empty: bool) -> u32 {
    let mut found = 0;
    if report.storage == 0.0 {
        found |= NO_POWER;
    } else if !ports {
        if report.supply < report.need {
            found |= WEAK_POWER;
        }
    } else if report.supply == 0.0 && report.energy == 0.0 && empty {
        found |= NO_CHARGE;
    }
    if report.upright == 0.0 {
        found |= NO_UPRIGHT;
    } else if report.upright_one_sided {
        found |= UPRIGHT_ONE_SIDED;
    } else if report.lift < report.mass * 9.81 {
        found |= TOO_HEAVY;
    }
    if report.drive == 0.0 && !report.drive_one_sided {
        found |= NO_DRIVE;
    } else if report.drive_one_sided {
        found |= DRIVE_ONE_SIDED;
    }
    if report.drive > report.mass * 15.0 * 3.0 {
        found |= OVERPOWERED;
    }
    found
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn says_what_a_bare_hull_lacks() {
        let bare = Report { mass: 10.0, ..Report::default() };
        assert_eq!(of(&bare, false, false), NO_POWER | NO_UPRIGHT | NO_DRIVE);
    }

    #[test]
    fn empty_ports_and_too_little_lift() {
        let report = Report { mass: 10.0, storage: 100.0, upright: 50.0, lift: 50.0, drive: 20.0, ..Report::default() };
        assert_eq!(of(&report, true, true), NO_CHARGE | TOO_HEAVY);
    }
}
