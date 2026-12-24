//! What the writings of ruins say. The first reading writes one of the reserved destinations into the item; parts of
//! one address are read together.

use crate::reserved::Definition;
use crate::rules::address;

/// The writing items, and whether each holds only a part of an address.
pub const WRITINGS: [(&str, bool); 4] =
    [("address_fragment", true), ("address_scroll", false), ("expedition_journal", false), ("data_crystal", false)];

/// What one item holds.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Part {
    pub index: usize,
    pub text: String,
}

/// A destination for a new writing; a fragment needs one whose address is cut. None where the data packs have no
/// such destination.
pub fn choose(all: &[Definition], fragment: bool, mut random: impl FnMut(usize) -> usize) -> Option<&Definition> {
    let fits: Vec<&Definition> = all.iter().filter(|d| !fragment || d.fragments > 1).collect();
    (!fits.is_empty()).then(|| fits[random(fits.len())])
}

/// One of the parts of the address.
pub fn part(definition: &Definition, address: &str, mut random: impl FnMut(usize) -> usize) -> (Part, usize) {
    let count = definition.fragments.clamp(2, address::LENGTH);
    let index = random(count);
    (Part { index, text: address::split(address, count).swap_remove(index) }, count)
}

/// The address, when the parts cover all of it.
pub fn join(parts: &[Part], count: usize) -> Option<String> {
    let mut whole = String::new();
    for index in 0..count {
        whole += &parts.iter().find(|p| p.index == index)?.text;
    }
    address::parse(&whole)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn all_parts_together_give_the_address_and_fewer_do_not() {
        let all = crate::reserved::builtin();
        let vault = choose(&all, true, |_| 0).unwrap();
        assert!(vault.fragments > 1);
        let mut parts: Vec<Part> = (0..3).map(|i| part(vault, "ABC1234", |_| i).0).collect();
        parts.reverse();
        assert_eq!(join(&parts, 3), Some("ABC1234".into()));
        assert_eq!(join(&parts[..2], 3), None);
        assert_eq!(join(&[parts[0].clone(), parts[0].clone(), parts[0].clone()], 3), None);
    }
}
