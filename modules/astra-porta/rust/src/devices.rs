//! The Core, the console and the tablet: each opens the gate window, and every press is checked again here.

use super::*;
use crate::inventory::{self, Press, Shown};
use crate::screen::{self, Action, Click, Entry, Source, View};
use crate::words::{self, Msg, raw};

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

pub(crate) fn say(host: &mut dyn ServerHost, player: PlayerRef, line: Msg) {
    if let Err(error) = player.action_bar(host, line.text()) {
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
    message: Msg,
    // Where the gate is; empty for where the player is.
    at: &str,
    tickets: Option<TicketController>,
) {
    let who = player.uuid();
    let Some(standing) = level_of(host, player) else { return };
    let dimension = if at.is_empty() { standing.clone() } else { at.to_string() };
    // Only what differs from where the player stands goes into the window.
    let elsewhere = |dimension: &str| if dimension == standing { String::new() } else { dimension.to_string() };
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
        let mut game = Game::new(host, tickets);
        if source == Source::Tablet && game.cell(&dimension, core) == Cell::Unloaded {
            gates.wake(&mut game, &dimension, core, *ticks);
        }
        // A Core that was never asked about gets its address now.
        if game.cell(&dimension, core) == Cell::Core
            && gates.register(&game, &dimension, core, |most| next_random(random, *ticks, most)).is_ok()
        {
            changed.insert(dimension.clone());
        }
        let others = match source {
            Source::Tablet => gates.tablet_near(&standing, feet, who),
            _ => Vec::new(),
        };
        let status = gates.status(&dimension, core, *ticks);
        let dangers = gates.scout(&game, &dimension, core, Some(who)).map(|d| d.into_iter().map(String::from).collect());
        let keeper = gates.permitted(&dimension, core, Some(who), Permission::Keys).is_ok();
        gates.permitted(&dimension, core, Some(who), Permission::Operate).map(|gate| View {
            dimension: elsewhere(&dimension),
            shield_share: gate.shield_share,
            light: gate.light,
            look: gate.look,
            dangers,
            log: if keeper { gate.log.clone() } else { Vec::new() },
            entry_side: gate.entry_side,
            exit_side: gate.exit_side,
            color: gate.color,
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
                .filter(|(_, d, at)| *at != core || *d != dimension)
                .take(PAGES)
                .map(|(address, d, at)| Entry {
                    label: words::GATE_NAMED.with([raw(&address)]),
                    address,
                    dimension: elsewhere(&d),
                    core: [at.x, at.y, at.z],
                })
                .collect(),
            book: carried.map(|(_, stack)| remembered(&stack, BOOK)).unwrap_or_default(),
            recent: gate.recent.clone(),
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

/// The gate a console is paired with, as its block remembers it.
fn paired(host: &mut dyn ServerHost, dimension: &str, at: [i32; 3]) -> Option<String> {
    let level = host.level(dimension)?;
    let entity = host.block_entity(level, at)?;
    match entity.data(&*host)?.get(&"paired".into())? {
        Tag::String(address) => Some(address.to_string_lossy().to_string()),
        _ => None,
    }
}

/// Opens the paired gate; sneaking pairs the next one in range.
pub(crate) fn open_console(state: &Mutex<State>, host: &mut dyn ServerHost, player: PlayerRef, at: [i32; 3]) {
    let Some(dimension) = level_of(host, player) else { return };
    let sneaking = player.entity().is_shift_key_down(&*host) == Some(true);
    let held = paired(host, &dimension, at);
    let centre = at.map(|c| f64::from(c) + 0.5);
    let near = {
        let state = locked(state);
        state.gates.near(&dimension, centre, state.gates.settings.console_range, player.uuid())
    };
    // A console is public: whoever may not use its gate cannot pair it away, and re-pairing takes a configurer.
    if let Some(address) = &held {
        let state = locked(state);
        let gates = &state.gates;
        if gates.stands_near(&dimension, centre, gates.settings.console_range, address) {
            let mine = near.iter().find(|(known, _)| known == address);
            let refused = mine.is_none_or(|(_, core)| {
                sneaking && !gates.allows(&dimension, *core, player.uuid(), Permission::Configure)
            });
            if refused {
                drop(state);
                say(host, player, Refusal::Denied.words());
                return;
            }
        }
    }
    if near.is_empty() {
        say(host, player, words::NO_GATE.msg());
        return;
    }
    let current = near.iter().position(|(address, _)| Some(address) == held.as_ref());
    let chosen = match current {
        Some(index) if !sneaking => &near[index],
        _ => &near[current.map_or(0, |index| (index + 1) % near.len())],
    };
    let mut message = Msg::default();
    if held.as_ref() != Some(&chosen.0) {
        let data: Compound = [("paired".into(), Tag::String(chosen.0.as_str().into()))].into();
        let Some(level) = host.level(&dimension) else { return };
        let Some(entity) = host.block_entity(level, at) else { return };
        if let Err(error) = entity.merge_data(host, data) {
            warn(host, &format!("The console was not paired: {error:?}"));
            return;
        }
        message = words::PAIRED.with([raw(&chosen.0)]);
    }
    show(state, host, player, chosen.1, Source::Console(at), message, "", None);
}

/// Opens the nearest gate the tablet reaches.
pub(crate) fn open_tablet(
    state: &Mutex<State>,
    host: &mut dyn ServerHost,
    player: PlayerRef,
    tickets: Option<TicketController>,
) {
    let Some(dimension) = level_of(host, player) else { return };
    let feet = player.entity().position(&*host).unwrap_or_default();
    let near = {
        let state = locked(state);
        state.gates.tablet_near(&dimension, feet, player.uuid())
    };
    match near.first() {
        Some((_, at, core)) => show(state, host, player, *core, Source::Tablet, Msg::default(), at, tickets),
        None => say(host, player, words::NO_GATE.msg()),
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
    say(host, player, words::TABLET_KEEPS.msg());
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
        let Some(Click { core, dimension: named, source, action }) = screen::click(payload) else { return };
        let Some(player) = player_of(host, who) else { return };
        let Some(standing) = level_of(host, player) else { return };
        // Only a tablet reaches into another dimension.
        let dimension = if source == Source::Tablet && !named.is_empty() { named } else { standing.clone() };
        let core = Pos::new(core[0], core[1], core[2]);
        let Some(feet) = player.entity().position(&*host) else { return };
        let holds = tablet(host, player);
        let held = match source {
            Source::Console(at) => paired(host, &dimension, at),
            _ => None,
        };
        let reaches = {
            let mut state = locked(&self.state);
            let settings = state.gates.settings;
            let address = state.gates.permitted(&dimension, core, Some(who), Permission::Operate).map(|g| g.address.clone());
            let paired = address.is_ok_and(|address| held == Some(address));
            screen::reaches(&settings, source, [core.x, core.y, core.z], feet, paired, holds.is_some())
                && (source != Source::Tablet || state.gates.tablet_reaches(&dimension, core, &standing, feet, who))
        };
        if !reaches {
            say(host, player, words::OUT_OF_REACH.msg());
            return;
        }
        if !screen::may(source, &action) {
            return;
        }
        if action == Action::Modules {
            open_modules(&self.state, host, player, core);
            return;
        }
        let tickets = self.tickets.get().copied();
        let message = match action {
            Action::Save { name, address } => {
                match (name.is_empty(), crate::rules::address::parse(&address)) {
                    (false, Some(address)) if remember(host, player, BOOK, &name, Some(&address)) => {
                        words::SAVED.with([raw(name)])
                    }
                    _ => words::NEED_NAME.msg(),
                }
            }
            Action::Forget(name) => {
                remember(host, player, BOOK, &name, None);
                words::FORGOT.with([raw(name)])
            }
            Action::Refresh => Msg::default(),
            Action::NewKey(name) => self.new_key(host, player, &dimension, core, &name),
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
                        .map(|()| words::DIALING.with([raw(&address)])),
                    Action::Close => gates.close(&mut game, &dimension, core, actor).map(|()| words::CLOSED.msg()),
                    Action::Unlock(typed) => {
                        let secret = if typed.is_empty() {
                            let to = gates.destination(&dimension, core);
                            keys.iter().find(|(a, _)| Some(a) == to.as_ref()).map(|k| k.1.clone()).unwrap_or_default()
                        } else {
                            typed
                        };
                        gates.unlock(&dimension, core, &secret, who, *ticks).map(|()| words::UNLOCKED.msg())
                    }
                    Action::Shield => gates.toggle_shield(&dimension, core, actor),
                    Action::Public => gates.toggle_open(&dimension, core, actor),
                    Action::DenyId(guest) => {
                        gates.set_member(&dimension, core, actor, guest, false).map(|()| words::NOT_ALLOWED.msg())
                    }
                    Action::EntrySide => gates.turn_entry(&dimension, core, actor),
                    Action::Share => gates.turn_share(&dimension, core, actor),
                    Action::Light => gates.turn_light(&dimension, core, actor),
                    Action::Look(setting) => gates.turn_look(&dimension, core, actor, &setting),
                    Action::Color => gates.turn_color(&dimension, core, actor),
                    Action::ExitSide => gates.turn_exit(&dimension, core, actor),
                    Action::Revoke(name) => gates.permitted(&dimension, core, actor, Permission::Keys).map(|gate| {
                        if gate.keys.revoke(&name) { words::REVOKED.msg() } else { words::NO_KEY.msg() }
                    }),
                    ref change @ (Action::Allow(_) | Action::Deny(_)) => match guest {
                        Some(guest) => {
                            let on = matches!(change, Action::Allow(_));
                            gates
                                .set_member(&dimension, core, actor, guest, on)
                                .map(|()| if on { words::ALLOWED } else { words::NOT_ALLOWED }.msg())
                        }
                        None => Ok(words::NO_PLAYER.msg()),
                    },
                    Action::Save { .. }
                    | Action::Forget(_)
                    | Action::Refresh
                    | Action::NewKey(_)
                    | Action::Modules => Ok(Msg::default()),
                };
                done.unwrap_or_else(|refusal| {
                    if refusal == Refusal::Denied {
                        let name = player.name(game.host()).unwrap_or_default();
                        gates.note(&dimension, core, format!("refused: {name}"));
                    }
                    refusal.words()
                })
            }
        };
        show(&self.state, host, player, core, source, message, &dimension, tickets);
    }

    /// A new key of the gate, told once and put on a card.
    fn new_key(&self, host: &mut dyn ServerHost, player: PlayerRef, dimension: &str, core: Pos, name: &str) -> Msg {
        if name.is_empty() || !name.chars().all(|c| c.is_ascii_alphanumeric() || c == '-' || c == '_') {
            return words::BAD_KEY_NAME.msg();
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
                    words::KEY_ON_CARD.with([raw(name), raw(&secret)])
                } else {
                    words::KEY_IS.with([raw(name), raw(&secret)])
                }
            }
            Ok(None) => words::KEYS_FULL.msg(),
            Err(refusal) => refusal.words(),
        }
    }
}

/// A module window a player has open.
pub(crate) struct Window {
    pub window: i32,
    dimension: String,
    core: Pos,
    address: String,
    shown: Shown,
}

/// A stack of a game item under a name of ours.
fn labelled(host: &dyn ServerHost, item: &str, name: Text) -> Option<ItemStack> {
    let mut stack = ItemStack::of(host.item_key(&Identifier::parse(item).ok()?)?);
    stack.set_display(host, Some(&name), &[]).ok()?;
    Some(stack)
}

fn module_stack(host: &dyn ServerHost, upgrade: Upgrade) -> Option<ItemStack> {
    item_key(host, upgrade).map(ItemStack::of)
}

/// The slots of the window: the modules, a mark where the Core has no slot, and the way to the other settings.
fn window_items(host: &dyn ServerHost, shown: &Shown, open: usize) -> Vec<Option<ItemStack>> {
    let closed = labelled(host, "minecraft:gray_stained_glass_pane", words::SLOT_CLOSED.msg().text());
    let border = labelled(host, "minecraft:black_stained_glass_pane", Text::literal(" "));
    let settings = labelled(host, "minecraft:comparator", words::SLOT_SETTINGS.msg().text());
    (0..inventory::SIZE)
        .map(|slot| match shown.get(slot) {
            Some(Some(upgrade)) => module_stack(host, *upgrade),
            Some(None) if slot < open => None,
            Some(None) => closed.clone(),
            None if slot == inventory::SETTINGS_AT => settings.clone(),
            None => border.clone(),
        })
        .collect()
}

/// Opens the modules of a Core as a chest window.
pub(crate) fn open_modules(state: &Mutex<State>, host: &mut dyn ServerHost, player: PlayerRef, core: Pos) {
    let who = player.uuid();
    let Some(dimension) = level_of(host, player) else { return };
    let gate = {
        let mut state = locked(state);
        let State { gates, ticks, random, changed, .. } = &mut *state;
        let game = Game::new(host, None);
        // A Core that was never asked about gets its address now.
        if game.cell(&dimension, core) == Cell::Core
            && gates.register(&game, &dimension, core, |most| next_random(random, *ticks, most)).is_ok()
        {
            changed.insert(dimension.clone());
        }
        let open = gates.settings.slots.min(inventory::MODULES);
        gates.permitted(&dimension, core, Some(who), Permission::Operate)
            .map(|gate| (gate.address.clone(), inventory::arrange(&[None; inventory::MODULES], &gate.upgrades), open))
    };
    let (address, shown, open) = match gate {
        Ok(gate) => gate,
        Err(refusal) => return say(host, player, refusal.words()),
    };
    let items = window_items(host, &shown, open);
    // Not under the lock: opening closes what the player had open, which tells this mod.
    let title = words::TITLE.with([raw(&address)]).text();
    match host.open_menu(who, inventory::ROWS, title, items, MenuReplace::CloseFirst) {
        Ok(Some(window)) => {
            locked(state).windows.insert(who, Window { window, dimension, core, address, shown });
        }
        Ok(None) => {}
        Err(error) => warn(host, &format!("The modules were not shown: {error:?}")),
    }
}

/// Whether the window may stay: the same gate still stands there and its player may still use it from where they are.
fn stays(state: &Mutex<State>, host: &mut dyn ServerHost, player: PlayerRef, window: &Window) -> bool {
    let Some(feet) = player.entity().position(&*host) else { return false };
    let there = level_of(host, player).is_some_and(|level| level == window.dimension)
        && Game::new(host, None).cell(&window.dimension, window.core) == Cell::Core;
    let core = [window.core.x, window.core.y, window.core.z];
    let mut state = locked(state);
    let settings = state.gates.settings;
    there
        && screen::reaches(&settings, Source::Core, core, feet, false, false)
        && state.gates.permitted(&window.dimension, window.core, Some(player.uuid()), Permission::Operate)
            .is_ok_and(|gate| gate.address == window.address)
}

fn close(state: &Mutex<State>, host: &mut dyn ServerHost, who: u128) {
    locked(state).windows.remove(&who);
    host.close_menu(who);
}

/// Sends the window anew, which also undoes what the client guessed a click would do.
fn refill(state: &Mutex<State>, host: &mut dyn ServerHost, who: u128, only_if_changed: bool) {
    let (window, shown, open, changed) = {
        let mut state = locked(state);
        let State { gates, windows, .. } = &mut *state;
        let Some(window) = windows.get_mut(&who) else { return };
        let open = gates.settings.slots.min(inventory::MODULES);
        let Ok(gate) = gates.permitted(&window.dimension, window.core, Some(who), Permission::Operate) else { return };
        let shown = inventory::arrange(&window.shown, &gate.upgrades);
        let changed = shown != window.shown;
        window.shown = shown;
        (window.window, shown, open, changed)
    };
    if only_if_changed && !changed {
        return;
    }
    let items = window_items(host, &shown, open);
    if let Err(error) = host.menu_set_items(who, window, items) {
        warn(host, &format!("The modules were not shown anew: {error:?}"));
    }
}

/// Once in a while for the windows of a level: the gate may be gone, out of reach or changed by another.
pub(crate) fn watch(state: &Mutex<State>, host: &mut dyn ServerHost, dimension: &str) {
    let open: Vec<(u128, Window)> = locked(state)
        .windows
        .iter()
        .filter(|(_, w)| w.dimension == dimension)
        .map(|(who, w)| (*who, w.copy()))
        .collect();
    for (who, window) in open {
        match player_of(host, who) {
            Some(player) if stays(state, host, player, &window) => refill(state, host, who, true),
            _ => close(state, host, who),
        }
    }
}

impl Window {
    fn copy(&self) -> Window {
        Window { dimension: self.dimension.clone(), address: self.address.clone(), ..*self }
    }
}

impl AstraPorta {
    pub(crate) fn module_click(&self, host: &mut dyn ServerHost, who: u128, id: i32, slot: i32, mode: i32) {
        let Some(window) = locked(&self.state).windows.get(&who).filter(|w| w.window == id).map(Window::copy) else {
            return;
        };
        let Some(player) = player_of(host, who) else { return };
        if !stays(&self.state, host, player, &window) {
            return close(&self.state, host, who);
        }
        let message = match inventory::press(slot, mode) {
            Press::Take(at) => window.shown[at].map(|upgrade| {
                let before = self.fitted(&window, who, upgrade);
                let message = self.module_out(host, player, &window, upgrade);
                // Its own slot empties, not another that holds the same; a module that stayed keeps it.
                if self.fitted(&window, who, upgrade) < before
                    && let Some(open) = locked(&self.state).windows.get_mut(&who)
                {
                    open.shown[at] = None;
                }
                message
            }),
            Press::Put(at) => self.module_in(host, player, &window, at),
            Press::Settings => {
                close(&self.state, host, who);
                let tickets = self.tickets.get().copied();
                show(&self.state, host, player, window.core, Source::Core, Msg::default(), "", tickets);
                return;
            }
            Press::Nothing => None,
        };
        if let Some(message) = message {
            say(host, player, message);
        }
        refill(&self.state, host, who, false);
    }

    /// How many of that module the window's gate holds.
    fn fitted(&self, window: &Window, who: u128, upgrade: Upgrade) -> usize {
        let mut state = locked(&self.state);
        state.gates.permitted(&window.dimension, window.core, Some(who), Permission::Operate)
            .map_or(0, |gate| gate.upgrades.iter().filter(|u| **u == upgrade).count())
    }

    /// Into the player's inventory, or onto the Core where that is full.
    fn module_out(&self, host: &mut dyn ServerHost, player: PlayerRef, window: &Window, upgrade: Upgrade) -> Msg {
        let used: Vec<u32> =
            player.inventory_slots(&*host).unwrap_or_default().into_iter().map(|(slot, _)| slot).collect();
        let free = (0..36).find(|slot| !used.contains(slot));
        let (who, dimension, core) = (Some(player.uuid()), window.dimension.as_str(), window.core);
        let Some((free, stack)) = free.zip(module_stack(host, upgrade)) else {
            return self.take_out(host, dimension, core, who, upgrade);
        };
        let removed = {
            let mut state = locked(&self.state);
            let State { gates, changed, .. } = &mut *state;
            changed.insert(dimension.to_string());
            gates.permitted(dimension, core, who, Permission::Configure).map(|gate| gate.remove(upgrade))
        };
        match removed {
            Ok(true) => match player.set_inventory_slot(host, free, Some(stack)) {
                Ok(()) => words::REMOVED.with([words::upgrade(upgrade.id())]),
                Err(_) => {
                    if let Ok(gate) = locked(&self.state).gates.permitted(dimension, core, who, Permission::Configure) {
                        gate.insert(upgrade);
                    }
                    words::NOT_REMOVED.msg()
                }
            },
            Ok(false) => words::NOT_REMOVED.msg(),
            Err(refusal) => refusal.words(),
        }
    }

    /// The module in that slot of the window goes into the gate; nothing for what is no module.
    fn module_in(&self, host: &mut dyn ServerHost, player: PlayerRef, window: &Window, at: usize) -> Option<Msg> {
        let menu = host.menu(player.uuid(), window.window)?;
        let Some(MenuSlotBacking::Player(slot)) = menu.slot_backing(&*host, at) else { return None };
        let slot = u32::try_from(slot).ok()?;
        let stack = player.inventory_slots(&*host)?.into_iter().find(|(s, _)| *s == slot)?.1;
        let upgrade = Upgrade::ALL.into_iter().find(|u| item_key(host, *u) == Some(stack.item()))?;
        let (who, dimension, core) = (Some(player.uuid()), window.dimension.as_str(), window.core);
        let taken = {
            let mut state = locked(&self.state);
            let State { gates, changed, .. } = &mut *state;
            changed.insert(dimension.to_string());
            gates.permitted(dimension, core, who, Permission::Configure).map(|gate| gate.insert(upgrade))
        };
        match taken {
            Ok(true) => {
                if player.set_inventory_slot(host, slot, stack.clone().shrink(1)).is_err()
                    && let Ok(gate) = locked(&self.state).gates.permitted(dimension, core, who, Permission::Configure)
                {
                    gate.remove(upgrade);
                }
                None
            }
            Ok(false) => Some(words::NO_SLOT.msg()),
            Err(refusal) => Some(refusal.words()),
        }
    }
}
