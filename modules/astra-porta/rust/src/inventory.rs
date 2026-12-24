//! The modules of a Core as a chest window of the game. A click in it moves nothing by itself, so what a click does is
//! decided here and done by the server: a click on a module takes it out, a click on a module the player carries puts
//! it in. A module keeps its slot, so that a second quick click does not reach another one.

use crate::upgrades::Upgrade;

/// Two rows of slots for modules.
pub const MODULES: usize = 18;
pub const ROWS: u8 = 3;
/// Slots of the window itself; the player's inventory follows.
pub const SIZE: usize = 27;
/// Opens the window with everything else about the gate.
pub const SETTINGS_AT: usize = 22;

pub type Shown = [Option<Upgrade>; MODULES];

/// What the slots show for the modules a gate has now: each stays where it was, a new one takes the first free slot.
pub fn arrange(shown: &Shown, upgrades: &[Upgrade]) -> Shown {
    let mut left = upgrades.to_vec();
    let mut next: Shown = [None; MODULES];
    for (slot, upgrade) in shown.iter().enumerate() {
        if let Some(at) = upgrade.and_then(|u| left.iter().position(|other| *other == u)) {
            next[slot] = Some(left.remove(at));
        }
    }
    let mut left = left.into_iter();
    for slot in next.iter_mut().filter(|slot| slot.is_none()) {
        *slot = left.next();
    }
    next
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Press {
    Take(usize),
    /// A slot of the player's inventory, by the window's numbers.
    Put(usize),
    Settings,
    Nothing,
}

/// A plain or a shift click acts; dragging, throwing, swapping with a number key and the rest do nothing.
pub fn press(slot: i32, mode: i32) -> Press {
    let Ok(slot) = usize::try_from(slot) else { return Press::Nothing };
    if mode != 0 && mode != 1 {
        return Press::Nothing;
    }
    match slot {
        _ if slot < MODULES => Press::Take(slot),
        SETTINGS_AT => Press::Settings,
        _ if slot >= SIZE && slot < SIZE + 36 => Press::Put(slot),
        _ => Press::Nothing,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_module_keeps_its_slot() {
        use Upgrade::{CapacitorBasic as Capacitor, Memory, ShieldModule as Shield};
        let first = arrange(&[None; MODULES], &[Capacitor, Shield, Capacitor]);
        assert_eq!(&first[..4], [Some(Capacitor), Some(Shield), Some(Capacitor), None]);
        let taken = arrange(&first, &[Capacitor, Capacitor]);
        assert_eq!(&taken[..4], [Some(Capacitor), None, Some(Capacitor), None]);
        let added = arrange(&taken, &[Capacitor, Capacitor, Memory]);
        assert_eq!(&added[..4], [Some(Capacitor), Some(Memory), Some(Capacitor), None]);
    }

    #[test]
    fn the_slot_that_was_clicked_is_the_one_that_empties() {
        use Upgrade::{CapacitorBasic as Capacitor, ShieldModule as Shield};
        let mut shown = arrange(&[None; MODULES], &[Capacitor, Shield, Capacitor]);
        // As the server does once the gate gave the module up.
        shown[0] = None;
        let next = arrange(&shown, &[Shield, Capacitor]);
        assert_eq!(&next[..3], [None, Some(Shield), Some(Capacitor)]);
        // Nothing left the gate: nothing moves.
        assert_eq!(arrange(&next, &[Shield, Capacitor]), next);
    }

    #[test]
    fn only_plain_and_shift_clicks_act() {
        assert_eq!(press(0, 0), Press::Take(0));
        assert_eq!(press(17, 1), Press::Take(17));
        assert_eq!(press(SETTINGS_AT as i32, 0), Press::Settings);
        assert_eq!(press(27, 0), Press::Put(27));
        assert_eq!(press(62, 1), Press::Put(62));
        for (slot, mode) in [(-999, 0), (18, 0), (63, 0), (0, 2), (0, 4), (0, 5), (30, 6)] {
            assert_eq!(press(slot, mode), Press::Nothing, "{slot} {mode}");
        }
    }
}
