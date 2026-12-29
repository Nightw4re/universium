//! Who may do what with a gate, its keys, and how often a player may ask.

use std::collections::{BTreeMap, HashMap, HashSet};

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub enum Permission {
    Operate,
    Dial,
    Close,
    Configure,
    Keys,
    Shield,
    Scout,
}

impl Permission {
    fn visitor(self) -> bool {
        matches!(self, Permission::Operate | Permission::Dial | Permission::Close | Permission::Scout)
    }
}

/// A gate without an owner, such as a found one, can be used by anyone.
#[derive(Default)]
pub struct Access {
    pub owner: Option<u128>,
    /// Whether strangers may use the gate.
    pub open: bool,
    members: HashMap<u128, HashSet<Permission>>,
}

impl Access {
    pub fn may(&self, player: u128, permission: Permission) -> bool {
        self.owner == Some(player)
            || self.members.get(&player).is_some_and(|granted| granted.contains(&permission))
            || (self.open || self.owner.is_none()) && permission.visitor()
    }

    pub fn members(&self) -> impl Iterator<Item = u128> + '_ {
        self.members.keys().copied()
    }

    pub fn grant(&mut self, player: u128, permissions: HashSet<Permission>) {
        if permissions.is_empty() {
            self.members.remove(&player);
        } else {
            self.members.insert(player, permissions);
        }
    }
}

const SYMBOLS: &[u8] = b"ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

/// The security keys of a gate, each with a name under which it can be revoked.
#[derive(Default)]
pub struct KeyRing {
    keys: BTreeMap<String, String>,
}

impl KeyRing {
    pub const MOST: usize = 32;

    /// A new secret under that name, or none when the ring is full. `random` gives a number below its argument and
    /// must be a secure source.
    pub fn create(&mut self, name: &str, mut random: impl FnMut(usize) -> usize) -> Option<String> {
        if self.keys.len() >= Self::MOST && !self.keys.contains_key(name) {
            return None;
        }
        let secret: String = (0..24).map(|_| SYMBOLS[random(SYMBOLS.len())] as char).collect();
        self.keys.insert(name.to_string(), secret.clone());
        Some(secret)
    }

    pub fn entries(&self) -> impl Iterator<Item = (&str, &str)> {
        self.keys.iter().map(|(name, secret)| (name.as_str(), secret.as_str()))
    }

    /// Puts back a saved key.
    pub fn restore(&mut self, name: &str, secret: &str) {
        self.keys.insert(name.to_string(), secret.to_string());
    }

    pub fn revoke(&mut self, name: &str) -> bool {
        self.keys.remove(name).is_some()
    }

    /// Takes as long for a near miss as for a far one.
    pub fn matches(&self, secret: &str) -> bool {
        let mut found = false;
        for key in self.keys.values() {
            let mut difference = key.len() ^ secret.len();
            for (a, b) in key.bytes().zip(secret.bytes().chain(std::iter::repeat(0))) {
                difference |= usize::from(a ^ b);
            }
            found |= std::hint::black_box(difference) == 0;
        }
        found
    }
}

/// At most so many requests of one player within a window of ticks.
pub struct RateLimit {
    most: u32,
    ticks: u64,
    windows: HashMap<u128, (u64, u32)>,
}

impl RateLimit {
    pub fn new(most: u32, ticks: u64) -> Self {
        RateLimit { most, ticks, windows: HashMap::new() }
    }

    pub fn allow(&mut self, player: u128, now: u64) -> bool {
        match self.windows.get_mut(&player) {
            Some((start, used)) if now >= *start && now - *start < self.ticks => {
                if *used >= self.most {
                    return false;
                }
                *used += 1;
            }
            _ => {
                self.windows.insert(player, (now, 1));
            }
        }
        true
    }
}
