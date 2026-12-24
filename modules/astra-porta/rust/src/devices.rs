//! The Core, the controller and the tablet: each opens the gate window, and every press is checked again here.

use super::*;
use crate::screen::{self, Action, Click, Entry, Source, View};

const BOOK: &str = "astraporta_book";
const KEYS: &str = "astraporta_keys";
/// Names a tablet remembers at most.
const PAGES: usize = 16;
const OFF_HAND: u32 = 40;

fn locked(state: &Mutex<State>) -> std::sync::MutexGuard<'_, State> {
    state.lock().unwrap_or_else(std::sync::PoisonError::into_inner)
}

fn player_of(host: &mut dyn ServerHost, who: u128) -> Option<PlayerRef> {
    host.players().server_players().into_iter().find(|p| p.uuid() == who)
}

fn level_of(host: &dyn ServerHost, player: PlayerRef) -> Option<String> {
    player.entity().level(host).map(|level| level.dimension_id().to_string())
}

pub(crate) fn say(host: &mut dyn ServerHost, player: PlayerRef, line: &str) {
    if let Err(error) = player.action_bar(host, Text::literal(line)) {
        warn(host, &format!("An answer was not sent: {error:?}"));
    }
}

/// The slot of the hand that holds a tablet, and the tablet.
fn tablet(host: &dyn ServerHost, player: PlayerRef) -> Option<(u32, ItemStack)> {
    let item = named(host, "portal_tablet")?;
    let main = player.selected_slot(host)? as u32;
    let mut slots = player.inventory_slots(host)?;
    slots.retain(|(slot, stack)| (*slot == main || *slot == OFF_HAND) && stack.item() == item);
    slots.sort_by_key(|(slot, _)| *slot);
    slots.into_iter().next()
}

fn remembered(stack: &ItemStack, key: &str) -> Vec<(String, String)> {
    let Some(Tag::Compound(entries)) = custom(stack, key) else { return Vec::new() };
    entries
        .iter()
        .filter_map(|(name, value)| match value {
            Tag::String(value) => Some((name.to_string_lossy().to_string(), value.to_string_lossy().to_string())),
            _ => None,
        })
        .collect()
}

/// Changes what the tablet in hand remembers; false where it could not.
fn remember(host: &mut dyn ServerHost, player: PlayerRef, key: &str, name: &str, value: Option<&str>) -> bool {
    let Some((slot, mut stack)) = tablet(host, player) else { return false };
    let mut entries: std::collections::BTreeMap<String, String> = remembered(&stack, key).into_iter().collect();
    match value {
        Some(value) if entries.len() < PAGES || entries.contains_key(name) => {
            entries.insert(name.to_string(), value.to_string());
        }
        Some(_) => return false,
        None => {
            entries.remove(name);
        }
    }
    let mut patch = stack.components().map(|c| c.as_nbt().clone()).unwrap_or_default();
    let mut data = match patch.get(&"minecraft:custom_data".into()) {
        Some(Tag::Compound(data)) => data.clone(),
        _ => Compound::default(),
    };
    let entries = entries.into_iter().map(|(name, value)| (name.as_str().into(), Tag::String(value.as_str().into())));
    data.insert(key.into(), Tag::Compound(entries.collect()));
    patch.insert("minecraft:custom_data".into(), Tag::Compound(data));
    if stack.set_components(patch).is_err() {
        return false;
    }
    player.set_inventory_slot(host, slot, Some(stack)).is_ok()
}

/// Shows the window of the gate at that Core.
pub(crate) fn show(
    state: &Mutex<State>,
    host: &mut dyn ServerHost,
    player: PlayerRef,
    core: Pos,
    source: Source,
    message: String,
    settings: bool,
) {
    let who = player.uuid();
    let Some(dimension) = level_of(host, player) else { return };
    let carried = tablet(host, player);
    let names: std::collections::HashMap<u128, String> = host
        .players()
        .server_players()
        .into_iter()
        .filter_map(|p| p.name(&*host).map(|name| (p.uuid(), name)))
        .collect();
    let feet = player.entity().position(&*host).unwrap_or_default();
    let view = {
        let mut state = locked(state);
        let State { gates, ticks, random, changed, .. } = &mut *state;
        let game = Game::new(host, None);
        // A Core that was never asked about gets its address now.
        if game.cell(&dimension, core) == Cell::Core
            && gates.register(&game, &dimension, core, |most| next_random(random, *ticks, most)).is_ok()
        {
            changed.insert(dimension.clone());
        }
        let others = match source {
            Source::Tablet => gates.near(&dimension, feet, gates.settings.tablet_range, who),
            _ => Vec::new(),
        };
        let status = gates.status(&dimension, core, *ticks);
        let dangers = gates.scout(&game, &dimension, core, Some(who)).map(|d| d.into_iter().map(String::from).collect());
        let keeper = gates.permitted(&dimension, core, Some(who), Permission::Keys).is_ok();
        let configures = gates.permitted(&dimension, core, Some(who), Permission::Configure).is_ok();
        gates.permitted(&dimension, core, Some(who), Permission::Operate).map(|gate| View {
            shield_share: gate.shield_share,
            dangers,
            log: if keeper { gate.log.clone() } else { Vec::new() },
            settings: settings && configures,
            entry_side: gate.entry_side,
            exit_side: gate.exit_side,
            color: crate::colors::COLORS[gate.color].0.to_string(),
            members: {
                let mut members: Vec<u128> = gate.access.members().collect();
                members.sort_unstable();
                // One who is not here is told apart by the start of their id.
                members
                    .into_iter()
                    .map(|id| (names.get(&id).cloned().unwrap_or_else(|| format!("{:08x}", id >> 96)), id.to_string()))
                    .collect()
            },
            keys: if keeper { gate.keys.entries().map(|(name, _)| name.to_string()).collect() } else { Vec::new() },
            address: gate.address.clone(),
            core: [core.x, core.y, core.z],
            message,
            state: status,
            energy: gate.energy.amount(),
            capacity: gate.energy.capacity(),
            upgrades: gate.upgrades.iter().map(|u| u.id().to_string()).collect(),
            shield: gate.has_shield().then(|| (gate.shield_on, gate.shield.amount())),
            open_to_all: gate.access.open,
            others: others
                .into_iter()
                .filter(|(_, at)| *at != core)
                .take(PAGES)
                .map(|(address, at)| Entry { label: format!("Gate {address}"), address, core: [at.x, at.y, at.z] })
                .collect(),
            book: carried.map(|(_, stack)| remembered(&stack, BOOK)).unwrap_or_default(),
        })
    };
    match view {
        Ok(view) => {
            let dialog = screen::dialog(&view, source);
            if !player.show_dialog(host, &dialog) {
                warn(host, "The gate window was not opened");
            }
        }
        Err(refusal) => say(host, player, refusal.words()),
    }
}

/// The gate a controller is paired with, as its block remembers it.
fn paired(host: &mut dyn ServerHost, dimension: &str, at: [i32; 3]) -> Option<String> {
    let level = host.level(dimension)?;
    let entity = host.block_entity(level, at)?;
    match entity.data(&*host)?.get(&"paired".into())? {
        Tag::String(address) => Some(address.to_string_lossy().to_string()),
        _ => None,
    }
}

/// Opens the paired gate; sneaking pairs the next one in range.
pub(crate) fn open_controller(state: &Mutex<State>, host: &mut dyn ServerHost, player: PlayerRef, at: [i32; 3]) {
    let Some(dimension) = level_of(host, player) else { return };
    let sneaking = player.entity().is_shift_key_down(&*host) == Some(true);
    let held = paired(host, &dimension, at);
    let centre = at.map(|c| f64::from(c) + 0.5);
    let near = {
        let state = locked(state);
        state.gates.near(&dimension, centre, state.gates.settings.controller_range, player.uuid())
    };
    if near.is_empty() {
        say(host, player, "No gate in range");
        return;
    }
    let current = near.iter().position(|(address, _)| Some(address) == held.as_ref());
    let chosen = match current {
        Some(index) if !sneaking => &near[index],
        _ => &near[current.map_or(0, |index| (index + 1) % near.len())],
    };
    let mut message = String::new();
    if held.as_ref() != Some(&chosen.0) {
        let data: Compound = [("paired".into(), Tag::String(chosen.0.as_str().into()))].into();
        let Some(level) = host.level(&dimension) else { return };
        let Some(entity) = host.block_entity(level, at) else { return };
        if let Err(error) = entity.merge_data(host, data) {
            warn(host, &format!("The controller was not paired: {error:?}"));
            return;
        }
        message = format!("Paired with {}", chosen.0);
    }
    show(state, host, player, chosen.1, Source::Controller(at), message, false);
}

/// Opens the nearest gate the tablet reaches.
pub(crate) fn open_tablet(state: &Mutex<State>, host: &mut dyn ServerHost, player: PlayerRef) {
    let Some(dimension) = level_of(host, player) else { return };
    let feet = player.entity().position(&*host).unwrap_or_default();
    let near = {
        let state = locked(state);
        state.gates.near(&dimension, feet, state.gates.settings.tablet_range, player.uuid())
    };
    match near.first() {
        Some((_, core)) => show(state, host, player, *core, Source::Tablet, String::new(), false),
        None => say(host, player, "No gate in range"),
    }
}

/// An access card used with a tablet in the other hand: the tablet learns the key.
pub(crate) fn import(host: &mut dyn ServerHost, player: PlayerRef, card: &ItemStack) -> bool {
    let (Some(address), Some(secret)) = (text(card, "astraporta_address"), text(card, "astraporta_secret")) else {
        return false;
    };
    if !remember(host, player, KEYS, &address, Some(&secret)) {
        return false;
    }
    say(host, player, "The tablet keeps the key");
    true
}

/// Sneaking with an empty hand gives a camouflaged block its own look back; false where there was nothing to do.
pub(crate) fn strip(state: &Mutex<State>, host: &mut dyn ServerHost, who: u128, at: [i32; 3]) -> bool {
    let Some(player) = player_of(host, who) else { return false };
    let Some(dimension) = level_of(host, player) else { return false };
    if player.entity().is_shift_key_down(&*host) != Some(true) {
        return false;
    }
    let mut state = locked(state);
    let State { gates, changed, .. } = &mut *state;
    let stripped = gates.strip(&mut Game::new(host, None), &dimension, Pos::new(at[0], at[1], at[2]));
    if stripped {
        changed.insert(dimension);
    }
    stripped
}

impl AstraPorta {
    /// A full block used on a construction block lends it its look, with glowstone dust in the other hand the look
    /// of the connected gate. None where the click means something else.
    pub(crate) fn camouflage(&self, host: &mut dyn ServerHost, who: u128, at: [i32; 3], stack: &ItemStack) -> Option<Flow> {
        let block = host.item_block(stack.item())?;
        let shape = host.block_state_default(block)?;
        let states = host.block_states();
        let id = BlockMetadata::name(&states, block).ok()?.to_string();
        if id.starts_with("astraporta:") {
            return None;
        }
        if host.block_states().collision(shape) != Some(StateCollision::Fixed(vec![[0.0, 0.0, 0.0, 1.0, 1.0, 1.0]])) {
            return None;
        }
        let player = player_of(host, who)?;
        // Sneaking builds against the frame as usual.
        if player.entity().is_shift_key_down(&*host) == Some(true) {
            return None;
        }
        let dimension = level_of(host, player)?;
        let other = player.inventory_slots(&*host)?.into_iter().find(|(slot, _)| *slot == OFF_HAND).map(|(_, s)| s.item());
        let lit = other.is_some() && other == Identifier::parse("minecraft:glowstone_dust").ok().and_then(|i| host.item_key(&i));
        let mut state = locked(&self.state);
        let State { gates, changed, .. } = &mut *state;
        if !gates.dress(&Game::new(host, None), &dimension, Pos::new(at[0], at[1], at[2]), &id, lit) {
            return None;
        }
        changed.insert(dimension);
        Some(Flow::Cancel)
    }

    /// A button of the window. The client writes what it sends, so reach and permission are asked again.
    pub(crate) fn press(&self, host: &mut dyn ServerHost, who: u128, payload: &Tag) {
        let Some(Click { core, source, mut settings, action }) = screen::click(payload) else { return };
        let Some(player) = player_of(host, who) else { return };
        let Some(dimension) = level_of(host, player) else { return };
        let core = Pos::new(core[0], core[1], core[2]);
        let Some(feet) = player.entity().position(&*host) else { return };
        let holds = tablet(host, player);
        let held = match source {
            Source::Controller(at) => paired(host, &dimension, at),
            _ => None,
        };
        let reaches = {
            let mut state = locked(&self.state);
            let settings = state.gates.settings;
            let address = state.gates.permitted(&dimension, core, Some(who), Permission::Operate).map(|g| g.address.clone());
            let paired = address.is_ok_and(|address| held == Some(address));
            screen::reaches(&settings, source, [core.x, core.y, core.z], feet, paired, holds.is_some())
        };
        if !reaches {
            say(host, player, "Out of reach");
            return;
        }
        let tickets = self.tickets.get().copied();
        let message = match action {
            Action::Save { name, address } => {
                match (name.is_empty(), crate::rules::address::parse(&address)) {
                    (false, Some(address)) if remember(host, player, BOOK, &name, Some(&address)) => {
                        format!("Saved {name}")
                    }
                    _ => "A name and an address of seven characters are needed".into(),
                }
            }
            Action::Forget(name) => {
                remember(host, player, BOOK, &name, None);
                format!("Forgot {name}")
            }
            Action::Refresh => String::new(),
            Action::Page(second) => {
                settings = second;
                String::new()
            }
            Action::NewKey(name) => self.new_key(host, player, &dimension, core, &name),
            Action::Remove(id) => match Upgrade::by_id(&id) {
                Some(upgrade) => self.take_out(host, &dimension, core, Some(who), upgrade),
                None => return,
            },
            action => {
                let guest = match &action {
                    Action::Allow(name) | Action::Deny(name) => host
                        .players()
                        .server_players()
                        .into_iter()
                        .find(|p| p.name(&*host).is_some_and(|n| n.eq_ignore_ascii_case(name)))
                        .map(|p| p.uuid()),
                    _ => None,
                };
                // What a tablet knows is tried where nothing was typed.
                let keys = holds.map(|(_, stack)| remembered(&stack, KEYS)).unwrap_or_default();
                let mut state = locked(&self.state);
                let State { gates, ticks, changed, .. } = &mut *state;
                changed.insert(dimension.clone());
                let actor = Some(who);
                let mut game = Game::new(host, tickets);
                let done = match action {
                    Action::Dial(address) => gates
                        .dial(&mut game, &dimension, core, &address, actor, *ticks)
                        .map(|()| format!("Dialing {address}")),
                    Action::Close => gates.close(&mut game, &dimension, core, actor).map(|()| "Closed".into()),
                    Action::Unlock(typed) => {
                        let secret = if typed.is_empty() {
                            let to = gates.destination(&dimension, core);
                            keys.iter().find(|(a, _)| Some(a) == to.as_ref()).map(|k| k.1.clone()).unwrap_or_default()
                        } else {
                            typed
                        };
                        gates.unlock(&dimension, core, &secret, who, *ticks).map(|()| "Unlocked".into())
                    }
                    Action::Shield => gates.toggle_shield(&dimension, core, actor),
                    Action::Public => gates.toggle_open(&dimension, core, actor),
                    Action::DenyId(guest) => {
                        gates.set_member(&dimension, core, actor, guest, false).map(|()| "Denied".into())
                    }
                    Action::EntrySide => gates.turn_entry(&dimension, core, actor),
                    Action::Share => gates.turn_share(&dimension, core, actor),
                    Action::Color => gates.turn_color(&dimension, core, actor),
                    Action::ExitSide => gates.turn_exit(&dimension, core, actor),
                    Action::Revoke(name) => gates.permitted(&dimension, core, actor, Permission::Keys).map(|gate| {
                        if gate.keys.revoke(&name) { "Revoked".into() } else { "No such key".into() }
                    }),
                    ref change @ (Action::Allow(_) | Action::Deny(_)) => match guest {
                        Some(guest) => {
                            let on = matches!(change, Action::Allow(_));
                            gates
                                .set_member(&dimension, core, actor, guest, on)
                                .map(|()| if on { "Allowed".into() } else { "Denied".into() })
                        }
                        None => Ok("No such player here".into()),
                    },
                    Action::Save { .. }
                    | Action::Forget(_)
                    | Action::Refresh
                    | Action::Page(_)
                    | Action::NewKey(_)
                    | Action::Remove(_) => Ok(String::new()),
                };
                done.unwrap_or_else(|refusal| {
                    if refusal == Refusal::Denied {
                        let name = player.name(game.host()).unwrap_or_default();
                        gates.note(&dimension, core, format!("refused: {name}"));
                    }
                    refusal.words().to_string()
                })
            }
        };
        show(&self.state, host, player, core, source, message, settings);
    }

    /// A new key of the gate, told once and put on a card.
    fn new_key(&self, host: &mut dyn ServerHost, player: PlayerRef, dimension: &str, core: Pos, name: &str) -> String {
        if name.is_empty() || !name.chars().all(|c| c.is_ascii_alphanumeric() || c == '-' || c == '_') {
            return "A key is named with letters, digits, - and _".into();
        }
        let made = {
            let mut state = locked(&self.state);
            let State { gates, changed, .. } = &mut *state;
            changed.insert(dimension.to_string());
            gates
                .permitted(dimension, core, Some(player.uuid()), Permission::Keys)
                .map(|gate| gate.keys.create(name, secure_random).map(|secret| (gate.address.clone(), secret)))
        };
        match made {
            Ok(Some((address, secret))) => {
                if give_card(host, player, &address, &secret) {
                    format!("Key {name} is on a new card: {secret}")
                } else {
                    format!("Key {name}: {secret}")
                }
            }
            Ok(None) => "The gate has all the keys it can hold".into(),
            Err(refusal) => refusal.words().to_string(),
        }
    }
}
