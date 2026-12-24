//! Astra Navis for Horizon: the entry of the mod, with nothing in it yet.

use mod_api::Hooks;

#[derive(Default)]
struct AstraNavis;

#[mod_api::horizon_mod]
impl Hooks for AstraNavis {}
