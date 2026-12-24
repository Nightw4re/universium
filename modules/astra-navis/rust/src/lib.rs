//! Astra Navis for Horizon: so far only the physics prototype, run once when a server starts ticking.

mod physics;

use std::sync::atomic::{AtomicBool, Ordering};

use mod_api::{ConsoleLevel, Hooks, ServerHost, ServerTickEvent};

#[derive(Default)]
struct AstraNavis {
    reported: AtomicBool,
}

#[mod_api::horizon_mod]
impl Hooks for AstraNavis {
    fn server_tick(&self, host: &mut dyn ServerHost, _: &mut ServerTickEvent<'_>) {
        if self.reported.swap(true, Ordering::Relaxed) {
            return;
        }
        let state = physics::drop_body(&[[0, 0, 0], [1, 0, 0]], 10.0, 200);
        let line = format!("physics prototype: position {:?}, velocity {:?}", state.position, state.velocity);
        // The `log` crate of a native mod goes nowhere; this is the game's console.
        let _ = host.messages().console_log("astranavis", ConsoleLevel::Warn, &line);
    }
}
