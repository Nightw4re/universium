//! One-time codes that link a player to a web account. Times are nanoseconds of any clock that only goes forward;
//! the caller makes the random codes.

use std::collections::HashMap;

const CODE_LIFETIME: i64 = 300 * 1_000_000_000;
const RETRY_LIFETIME: i64 = 300 * 1_000_000_000;
const RATE_WINDOW: i64 = 60 * 1_000_000_000;
const ATTEMPTS_PER_MINUTE: u32 = 60;

#[derive(Clone, PartialEq, Debug)]
pub struct Player {
    pub uuid: [u8; 16],
    pub name: String,
}

#[derive(PartialEq, Debug)]
pub enum Issue {
    Issued,
    Full,
    /// The code is taken; try another.
    Taken,
}

#[derive(PartialEq, Debug)]
pub enum Redemption {
    Redeemed(Player),
    InvalidCode,
    AttemptConflict,
    RateLimited,
}

struct Code {
    player: Player,
    expires_at: i64,
    attempt: Option<[u8; 16]>,
}

#[derive(Default)]
pub struct Accounts {
    codes: HashMap<String, Code>,
    pending_by_player: HashMap<[u8; 16], String>,
    receipts_by_attempt: HashMap<[u8; 16], String>,
    window_start: i64,
    attempts: u32,
}

fn expired(code: &Code, now: i64) -> bool {
    now.wrapping_sub(code.expires_at) >= 0
}

impl Accounts {
    pub fn issue(&mut self, now: i64, capacity: usize, player: Player, code: &str) -> Issue {
        self.discard_expired(now);
        let previous = self.pending_by_player.get(&player.uuid).cloned();
        if previous.is_none() && self.codes.len() >= capacity {
            return Issue::Full;
        }
        if self.codes.contains_key(code) {
            return Issue::Taken;
        }
        if let Some(previous) = previous {
            self.codes.remove(&previous);
        }
        self.pending_by_player.insert(player.uuid, code.to_owned());
        let expires_at = now.wrapping_add(CODE_LIFETIME);
        self.codes.insert(code.to_owned(), Code { player, expires_at, attempt: None });
        Issue::Issued
    }

    pub fn redeem(&mut self, now: i64, code: &str, attempt: [u8; 16]) -> Redemption {
        // The same attempt asking again gets the same answer, without spending the budget.
        if self.receipts_by_attempt.get(&attempt).is_some_and(|previous| previous == code)
            && let Some(entry) = self.codes.get(code)
            && !expired(entry, now)
        {
            return Redemption::Redeemed(entry.player.clone());
        }
        if now.wrapping_sub(self.window_start) >= RATE_WINDOW || self.attempts == 0 {
            self.window_start = now;
            self.attempts = 0;
        }
        if self.attempts >= ATTEMPTS_PER_MINUTE {
            return Redemption::RateLimited;
        }
        self.attempts += 1;

        self.discard_expired(now);
        if self.receipts_by_attempt.contains_key(&attempt) {
            return Redemption::AttemptConflict;
        }
        let Some(entry) = self.codes.get_mut(code).filter(|entry| entry.attempt.is_none()) else {
            return Redemption::InvalidCode;
        };
        entry.expires_at = now.wrapping_add(RETRY_LIFETIME);
        entry.attempt = Some(attempt);
        self.pending_by_player.remove(&entry.player.uuid);
        self.receipts_by_attempt.insert(attempt, code.to_owned());
        Redemption::Redeemed(entry.player.clone())
    }

    fn discard_expired(&mut self, now: i64) {
        let (pending, receipts) = (&mut self.pending_by_player, &mut self.receipts_by_attempt);
        self.codes.retain(|_, entry| {
            if !expired(entry, now) {
                return true;
            }
            match entry.attempt {
                None => pending.remove(&entry.player.uuid),
                Some(attempt) => receipts.remove(&attempt),
            };
            false
        });
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    fn player(n: u8) -> Player {
        Player { uuid: [n; 16], name: format!("p{n}") }
    }

    #[test]
    fn a_code_is_redeemed_once_and_expires() {
        let mut accounts = Accounts::default();
        assert_eq!(accounts.issue(0, 1, player(1), "a"), Issue::Issued);
        assert_eq!(accounts.issue(0, 1, player(2), "b"), Issue::Full);
        assert_eq!(accounts.redeem(1, "a", [7; 16]), Redemption::Redeemed(player(1)));
        assert_eq!(accounts.redeem(2, "a", [7; 16]), Redemption::Redeemed(player(1)));
        assert_eq!(accounts.redeem(2, "a", [8; 16]), Redemption::InvalidCode);
        assert_eq!(accounts.redeem(CODE_LIFETIME * 2, "a", [7; 16]), Redemption::InvalidCode);
    }
}
