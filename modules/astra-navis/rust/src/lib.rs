//! Astra Navis for Horizon. There is nothing to do in the game yet: the ship rules in `ship` are not
//! connected to it.

// Not called from the game yet.
#[allow(dead_code, unused_imports)]
mod ship;

use mod_api::Hooks;

#[derive(Default)]
struct AstraNavis;

#[mod_api::horizon_mod]
impl Hooks for AstraNavis {}
