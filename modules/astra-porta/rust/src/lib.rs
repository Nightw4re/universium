//! Astra Porta for Horizon. It adds nothing to the game yet.

use mod_api::{self, Hooks};

#[derive(Default)]
struct AstraPorta;

#[mod_api::horizon_mod]
impl Hooks for AstraPorta {}
