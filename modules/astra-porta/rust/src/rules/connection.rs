//! One open connection, and which gates are busy.

use std::collections::HashMap;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum State {
    Idle,
    Dialing,
    Loading,
    Validating,
    Establishing,
    Outgoing,
    Incoming,
    Closing,
    Error,
}

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum CloseReason {
    ByOrigin,
    ByDestination,
    Idle,
    MaxDuration,
    NoEnergy,
    Damaged,
    Blocked,
    Unavailable,
    ServerStopped,
    Error,
}

pub struct Link {
    opened_at: u64,
    last_transit_at: u64,
    successful_player_transit: bool,
}

impl Link {
    pub fn new(now: u64) -> Self {
        Link { opened_at: now, last_transit_at: now, successful_player_transit: false }
    }

    /// A successful teleportation. Only a real player unlocks closing from the destination.
    pub fn transit(&mut self, now: u64, real_player: bool) {
        self.last_transit_at = now;
        self.successful_player_transit |= real_player;
    }

    pub fn has_successful_player_transit(&self) -> bool {
        self.successful_player_transit
    }

    pub fn expired(&self, now: u64, idle_ticks: u64, max_ticks: u64) -> Option<CloseReason> {
        if now.saturating_sub(self.opened_at) >= max_ticks {
            Some(CloseReason::MaxDuration)
        } else {
            (now.saturating_sub(self.last_transit_at) >= idle_ticks).then_some(CloseReason::Idle)
        }
    }

    pub fn ticks_left(&self, now: u64, idle_ticks: u64, max_ticks: u64) -> u64 {
        max_ticks
            .saturating_sub(now.saturating_sub(self.opened_at))
            .min(idle_ticks.saturating_sub(now.saturating_sub(self.last_transit_at)))
    }
}

/// A dialing gate reserves itself; the destination is taken only when the address is complete.
#[derive(Default)]
pub struct Reservations {
    partner: HashMap<u128, u128>,
}

impl Reservations {
    pub fn dial(&mut self, origin: u128) -> bool {
        if self.partner.contains_key(&origin) {
            return false;
        }
        self.partner.insert(origin, origin);
        true
    }

    /// Takes the destination for a dialing origin, both or neither.
    pub fn connect(&mut self, origin: u128, destination: u128) -> bool {
        if origin == destination
            || self.partner.get(&origin) != Some(&origin)
            || self.partner.contains_key(&destination)
        {
            return false;
        }
        self.partner.insert(origin, destination);
        self.partner.insert(destination, origin);
        true
    }

    pub fn busy(&self, gate: u128) -> bool {
        self.partner.contains_key(&gate)
    }

    /// Frees the gate and, when it is connected, the other end.
    pub fn release(&mut self, gate: u128) {
        if let Some(other) = self.partner.remove(&gate) {
            self.partner.remove(&other);
        }
    }

    pub fn len(&self) -> usize {
        self.partner.len()
    }

    pub fn is_empty(&self) -> bool {
        self.partner.is_empty()
    }
}
