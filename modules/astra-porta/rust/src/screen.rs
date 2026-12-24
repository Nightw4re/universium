//! The gate window. It is a dialog the server writes and the game shows, so no client code is needed. Here is what
//! it says, what a press of its buttons means and whether that player may press them from where they stand.

use mod_api::{Compound, Tag};

use crate::settings::Settings;

/// The id of every button of the window.
pub const CLICK: &str = "astraporta:gate";
/// How close a player stands to a Core or a controller to use it.
const TOUCH: f64 = 8.0;
/// The longest thing a player may type.
const TYPED: usize = 64;

/// What the window was opened with.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Source {
    Core,
    Controller([i32; 3]),
    Tablet,
}

/// Another gate the tablet could turn to, or an address it remembers.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Entry {
    pub label: String,
    pub address: String,
    pub core: [i32; 3],
}

#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct View {
    pub address: String,
    pub core: [i32; 3],
    /// What happened to the last press.
    pub message: String,
    pub state: String,
    pub energy: i64,
    pub capacity: i64,
    pub upgrades: Vec<String>,
    /// Whether the shield is on and what it has, where there is one.
    pub shield: Option<(bool, i64)>,
    pub open_to_all: bool,
    /// The second page, with what changes the gate.
    pub settings: bool,
    pub entry_side: i32,
    pub exit_side: i32,
    pub color: String,
    pub shield_share: i64,
    /// What the destination scanner sees, where it sees anything.
    pub dangers: Option<Vec<String>>,
    pub log: Vec<String>,
    /// Name to show and player id of everyone allowed.
    pub members: Vec<(String, String)>,
    /// Names of the keys, for whoever may see them.
    pub keys: Vec<String>,
    /// Gates near a tablet, this one left out.
    pub others: Vec<Entry>,
    /// Name and address the tablet remembers.
    pub book: Vec<(String, String)>,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub enum Action {
    Dial(String),
    Close,
    Unlock(String),
    Shield,
    Public,
    Page(bool),
    NewKey(String),
    Revoke(String),
    Allow(String),
    Deny(String),
    /// By player id, for one who is not here.
    DenyId(u128),
    EntrySide,
    ExitSide,
    Color,
    Share,
    Remove(String),
    Save { name: String, address: String },
    Forget(String),
    Refresh,
}

/// A pressed button: the gate it was for, what it was opened with and what is asked.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Click {
    pub core: [i32; 3],
    pub source: Source,
    pub settings: bool,
    pub action: Action,
}

fn compound<const N: usize>(entries: [(&str, Tag); N]) -> Tag {
    Tag::Compound(entries.into_iter().map(|(name, value)| (name.into(), value)).collect())
}

fn string(value: impl AsRef<str>) -> Tag {
    Tag::String(value.as_ref().into())
}

fn button(label: &str, core: [i32; 3], source: Source, settings: bool, verb: &str, argument: &str) -> Tag {
    let (kind, at) = match source {
        Source::Core => ("core", [0; 3]),
        Source::Controller(at) => ("controller", at),
        Source::Tablet => ("tablet", [0; 3]),
    };
    let additions = compound([
        ("x", Tag::Int(core[0])),
        ("y", Tag::Int(core[1])),
        ("z", Tag::Int(core[2])),
        ("source", string(kind)),
        ("sx", Tag::Int(at[0])),
        ("sy", Tag::Int(at[1])),
        ("sz", Tag::Int(at[2])),
        ("do", string(verb)),
        ("arg", string(argument)),
        ("page", string(if settings { "settings" } else { "" })),
    ]);
    let action = compound([("type", string("minecraft:dynamic/custom")), ("id", string(CLICK)), ("additions", additions)]);
    compound([("label", string(label)), ("action", action)])
}

fn field(key: &str, label: &str) -> Tag {
    compound([
        ("type", string("minecraft:text")),
        ("key", string(key)),
        ("label", string(label)),
        ("max_length", Tag::Int(TYPED as i32)),
    ])
}

/// The dialog, as a data pack would write it.
pub fn dialog(view: &View, source: Source) -> Compound {
    let mut lines = Vec::new();
    if !view.message.is_empty() {
        lines.push(view.message.clone());
    }
    lines.push(format!("State: {}", view.state));
    lines.push(format!("Energy: {} of {} FE", view.energy, view.capacity));
    if let Some((on, stored)) = view.shield {
        lines.push(format!("Shield: {}, {stored} FE", if on { "on" } else { "off" }));
    }
    let upgrades = if view.upgrades.is_empty() { "none".to_string() } else { view.upgrades.join(", ") };
    lines.push(format!("Upgrades: {upgrades}"));

    if let Some(dangers) = &view.dangers {
        let seen = if dangers.is_empty() { "nothing".to_string() } else { dangers.join(", ") };
        lines.push(format!("Scanner: {seen}"));
    }

    let core = view.core;
    let page = view.settings;
    let at = |label: &str, verb: &str, argument: &str| button(label, core, source, page, verb, argument);
    let mut inputs = Vec::new();
    let mut actions = Vec::new();
    if view.settings {
        let entry = match view.entry_side {
            0 => "both",
            // Stored as the direction of travel: who goes towards the front came from the back.
            -1 => "front",
            _ => "back",
        };
        lines.push(format!("Entry: {entry}, exit: {}", if view.exit_side > 0 { "front" } else { "back" }));
        lines.push(format!("Allowed players: {}", view.members.len()));
        inputs.extend([field("key", "Name of a key"), field("player", "Name of a player")]);
        actions.extend([at("Back", "page", ""), at("Change entry side", "entry", ""), at("Change exit side", "exit", "")]);
        actions.push(at(&format!("Colour: {}", view.color), "color", ""));
        if view.shield.is_some() {
            actions.push(at(&format!("Shield charge: {}%", view.shield_share), "share", ""));
        }
        lines.extend(view.log.iter().map(|event| format!("Log: {event}")));
        actions.push(at(if view.open_to_all { "Close to others" } else { "Open to everyone" }, "public", ""));
        actions.extend([at("Allow player", "allow", ""), at("Deny player", "deny", ""), at("New key", "key", "")]);
        actions.extend(view.members.iter().map(|(name, id)| at(&format!("Deny {name}"), "deny_id", id)));
        actions.extend(view.keys.iter().map(|name| at(&format!("Revoke {name}"), "revoke", name)));
        actions.extend(view.upgrades.iter().map(|id| at(&format!("Remove {id}"), "remove", id)));
    } else {
        inputs.extend([field("address", "Address"), field("secret", "Access key")]);
        actions.extend([at("Dial", "dial", ""), at("Close", "close", ""), at("Unlock shield", "unlock", "")]);
        if let Some((on, _)) = view.shield {
            actions.push(at(if on { "Shield off" } else { "Shield on" }, "shield", ""));
        }
        actions.extend([at("Settings", "page", "settings"), at("Refresh", "refresh", "")]);
    }
    if source == Source::Tablet && !view.settings {
        inputs.push(field("name", "Name in the address book"));
        actions.push(at("Save address", "save", ""));
        for (name, address) in &view.book {
            actions.push(at(&format!("Dial {name} ({address})"), "dial", address));
            actions.push(at(&format!("Forget {name}"), "forget", name));
        }
        for other in &view.others {
            actions.push(button(&other.label, other.core, source, false, "refresh", ""));
        }
    }

    let body = lines
        .iter()
        .map(|line| compound([("type", string("minecraft:plain_message")), ("contents", string(line))]))
        .collect();
    [
        ("type", string("minecraft:multi_action")),
        ("title", string(format!("Astra Porta {}", view.address))),
        // A single world goes on while the window is open, dialing included.
        ("pause", Tag::Byte(0)),
        ("body", Tag::List(body)),
        ("inputs", Tag::List(inputs)),
        ("actions", Tag::List(actions)),
        ("exit_action", compound([("label", string("Done"))])),
        ("columns", Tag::Int(2)),
    ]
    .into_iter()
    .map(|(name, value)| (name.into(), value))
    .collect()
}

/// What a press means; none for anything the window does not send. The client writes all of it, so nothing here is
/// believed beyond its shape.
pub fn click(payload: &Tag) -> Option<Click> {
    let Tag::Compound(data) = payload else { return None };
    let number = |key: &str| match data.get(&key.into()) {
        Some(&Tag::Int(value)) => Some(value),
        _ => None,
    };
    let word = |key: &str| match data.get(&key.into()) {
        Some(Tag::String(value)) => Some(value.to_string_lossy().trim().to_string()).filter(|v| v.len() <= TYPED),
        None => Some(String::new()),
        _ => None,
    };
    let core = [number("x")?, number("y")?, number("z")?];
    let source = match word("source")?.as_str() {
        "core" => Source::Core,
        "controller" => Source::Controller([number("sx")?, number("sy")?, number("sz")?]),
        "tablet" => Source::Tablet,
        _ => return None,
    };
    let argument = word("arg")?;
    let typed = |key: &str| if argument.is_empty() { word(key) } else { Some(argument.clone()) };
    let action = match word("do")?.as_str() {
        "dial" => Action::Dial(typed("address")?.to_ascii_uppercase()),
        "close" => Action::Close,
        "unlock" => Action::Unlock(word("secret")?),
        "shield" => Action::Shield,
        "public" => Action::Public,
        "page" => Action::Page(argument == "settings"),
        "key" => Action::NewKey(word("key")?),
        "revoke" => Action::Revoke(argument),
        "allow" => Action::Allow(word("player")?),
        "deny" => Action::Deny(word("player")?),
        "deny_id" => Action::DenyId(argument.parse().ok()?),
        "entry" => Action::EntrySide,
        "exit" => Action::ExitSide,
        "color" => Action::Color,
        "share" => Action::Share,
        "remove" => Action::Remove(argument),
        "save" => Action::Save { name: word("name")?, address: word("address")?.to_ascii_uppercase() },
        "forget" => Action::Forget(argument),
        "refresh" => Action::Refresh,
        _ => return None,
    };
    let settings = word("page")? == "settings";
    Some(Click { core, source, settings, action })
}

fn within(feet: [f64; 3], block: [i32; 3], range: f64) -> bool {
    (0..3).map(|i| (feet[i] - (f64::from(block[i]) + 0.5)).powi(2)).sum::<f64>() <= range * range
}

/// Whether the device named is really there and reaches. `paired` says that the controller at that place holds the
/// address of this gate, `tablet` that the player holds one.
pub fn reaches(settings: &Settings, source: Source, core: [i32; 3], feet: [f64; 3], paired: bool, tablet: bool) -> bool {
    match source {
        Source::Core => within(feet, core, TOUCH),
        Source::Controller(at) => {
            paired && within(feet, at, TOUCH) && within(centre(at), core, f64::from(settings.controller_range))
        }
        Source::Tablet => tablet && within(feet, core, f64::from(settings.tablet_range)),
    }
}

fn centre(block: [i32; 3]) -> [f64; 3] {
    block.map(|c| f64::from(c) + 0.5)
}

#[cfg(test)]
mod tests {
    use super::*;

    fn pressed(view: &View, source: Source, label: &str, typed: &[(&str, &str)]) -> Tag {
        let dialog = dialog(view, source);
        let Some(Tag::List(actions)) = dialog.get(&"actions".into()) else { panic!("no actions") };
        for action in actions {
            let Tag::Compound(button) = action else { panic!("not a button") };
            if button.get(&"label".into()) != Some(&string(label)) {
                continue;
            }
            let Some(Tag::Compound(action)) = button.get(&"action".into()) else { panic!("no action") };
            let Some(Tag::Compound(additions)) = action.get(&"additions".into()) else { panic!("no additions") };
            // What the game sends back: the button's own values and what the fields hold.
            let mut payload = additions.clone();
            payload.extend(typed.iter().map(|&(key, value)| (key.into(), string(value))));
            return Tag::Compound(payload);
        }
        panic!("no button {label}");
    }

    #[test]
    fn every_button_comes_back_as_what_it_says() {
        let view = View {
            address: "ABC1234".into(),
            core: [2, 100, 0],
            shield: Some((false, 5)),
            book: vec![("Home".into(), "HOME123".into())],
            others: vec![Entry { label: "Gate XYZ".into(), address: "XYZ".into(), core: [30, 100, 0] }],
            ..View::default()
        };
        let read = |label, typed: &[(&str, &str)]| click(&pressed(&view, Source::Tablet, label, typed)).unwrap();
        assert_eq!(read("Dial", &[("address", " abc7777 ")]).action, Action::Dial("ABC7777".into()));
        assert_eq!(read("Dial Home (HOME123)", &[("address", "OTHER00")]).action, Action::Dial("HOME123".into()));
        assert_eq!(read("Unlock shield", &[("secret", "Key1")]).action, Action::Unlock("Key1".into()));
        assert_eq!(read("Shield on", &[]).action, Action::Shield);
        assert_eq!(read("Forget Home", &[]).action, Action::Forget("Home".into()));
        assert_eq!(read("Gate XYZ", &[]).core, [30, 100, 0]);
        assert_eq!(read("Settings", &[]).action, Action::Page(true));
        let second = View { settings: true, keys: vec!["friend".into()], upgrades: vec!["capacitor_basic".into()], ..view.clone() };
        let on_it = |label, typed: &[(&str, &str)]| click(&pressed(&second, Source::Core, label, typed)).unwrap();
        assert_eq!(on_it("New key", &[("key", "guest")]).action, Action::NewKey("guest".into()));
        assert_eq!(on_it("Revoke friend", &[]).action, Action::Revoke("friend".into()));
        let third = View { settings: true, members: vec![("Alex".into(), "7".into())], ..view.clone() };
        assert_eq!(click(&pressed(&third, Source::Core, "Deny Alex", &[])).unwrap().action, Action::DenyId(7));
        assert_eq!(on_it("Allow player", &[("player", "Alex")]).action, Action::Allow("Alex".into()));
        assert_eq!(on_it("Remove capacitor_basic", &[]).action, Action::Remove("capacitor_basic".into()));
        assert!(on_it("Change exit side", &[]).settings);
        let controller = Source::Controller([4, 5, 6]);
        assert_eq!(click(&pressed(&view, controller, "Close", &[])).unwrap().source, controller);
        let long = "a".repeat(TYPED + 1);
        assert_eq!(click(&pressed(&view, Source::Core, "Dial", &[("address", &long)])), None);
        assert_eq!(click(&string("dial")), None);
    }

    #[test]
    fn the_entry_side_is_named_by_where_one_comes_from() {
        // -1 is travel towards the back, so whoever goes that way came from the front.
        for (stored, shown) in [(0, "both"), (-1, "front"), (1, "back")] {
            let view = View { settings: true, entry_side: stored, exit_side: 1, ..View::default() };
            let dialog = dialog(&view, Source::Core);
            let Some(Tag::List(body)) = dialog.get(&"body".into()) else { panic!("no body") };
            let wanted = string(&format!("Entry: {shown}, exit: front"));
            assert!(body.iter().any(|line| matches!(line, Tag::Compound(c) if c.get(&"contents".into()) == Some(&wanted))));
        }
    }

    #[test]
    fn a_device_reaches_only_from_where_it_is() {
        let settings = Settings::default();
        let core = [0, 0, 0];
        assert!(reaches(&settings, Source::Core, core, [5.0, 0.0, 0.0], false, false));
        assert!(!reaches(&settings, Source::Core, core, [20.0, 0.0, 0.0], false, false));
        let controller = Source::Controller([12, 0, 0]);
        assert!(reaches(&settings, controller, core, [14.0, 0.0, 0.0], true, false));
        assert!(!reaches(&settings, controller, core, [14.0, 0.0, 0.0], false, false), "not paired with it");
        assert!(!reaches(&settings, Source::Controller([40, 0, 0]), core, [40.0, 0.0, 0.0], true, false));
        assert!(reaches(&settings, Source::Tablet, core, [30.0, 0.0, 0.0], false, true));
        assert!(!reaches(&settings, Source::Tablet, core, [30.0, 0.0, 0.0], false, false), "no tablet in hand");
        assert!(!reaches(&settings, Source::Tablet, core, [50.0, 0.0, 0.0], false, true));
    }
}
