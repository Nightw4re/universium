//! The gate window. It is a dialog the server writes and the game shows, so no client code is needed. Here is what
//! it says, what a press of its buttons means and whether that player may press them from where they stand.

use mod_api::{Compound, Tag};

use crate::settings::Settings;
use crate::words::{self, Msg, Word, raw, yes};

/// The id of every button of the window.
pub const CLICK: &str = "astraporta:gate";
/// How close a player stands to a Core or a console to use it.
const TOUCH: f64 = 8.0;
/// The longest thing a player may type.
const TYPED: usize = 64;

/// What the window was opened with.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Source {
    Core,
    Console([i32; 3]),
    Tablet,
}

/// Another gate the tablet could turn to, or an address it remembers.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Entry {
    pub label: Msg,
    pub address: String,
    /// Empty where it is in the dimension of whoever asks.
    pub dimension: String,
    pub core: [i32; 3],
}

#[derive(Clone, Debug, Default, PartialEq, Eq)]
pub struct View {
    pub address: String,
    /// The gate's dimension where it is not the player's.
    pub dimension: String,
    pub core: [i32; 3],
    /// What happened to the last press.
    pub message: Msg,
    pub state: Msg,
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
    pub color: usize,
    pub shield_share: i64,
    pub light: u8,
    pub look: crate::gates::Look,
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
    /// What the console offers to dial again, where the Core has a memory module.
    pub recent: Vec<String>,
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
    Light,
    Look(String),
    Remove(String),
    Save { name: String, address: String },
    Forget(String),
    Refresh,
}

/// The Core configures, the console only dials, and the tablet operates.
pub fn may(source: Source, action: &Action) -> bool {
    use Action::*;
    match source {
        Source::Core => matches!(
            action,
            Share | Public | EntrySide | ExitSide | Color | Light | Look(_) | NewKey(_) | Revoke(_) | Allow(_)
                | Deny(_) | DenyId(_) | Remove(_) | Refresh
        ),
        Source::Console(_) => matches!(action, Dial(_) | Close | Refresh),
        Source::Tablet => matches!(action, Dial(_) | Close | Unlock(_) | Shield | Save { .. } | Forget(_) | Refresh),
    }
}

/// A pressed button: the gate it was for, what it was opened with and what is asked.
#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Click {
    pub core: [i32; 3],
    pub dimension: String,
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

fn button(label: Msg, dimension: &str, core: [i32; 3], source: Source, settings: bool, verb: &str, argument: &str) -> Tag {
    let (kind, at) = match source {
        Source::Core => ("core", [0; 3]),
        Source::Console(at) => ("console", at),
        Source::Tablet => ("tablet", [0; 3]),
    };
    let additions = compound([
        ("dim", string(dimension)),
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
    compound([("label", label.tag()), ("action", action)])
}

fn field(key: &str, label: Word) -> Tag {
    compound([
        ("type", string("minecraft:text")),
        ("key", string(key)),
        ("label", label.msg().tag()),
        ("max_length", Tag::Int(TYPED as i32)),
    ])
}

/// A stored log entry in the reader's language; one of an unknown kind stays as it is.
fn logged(event: &str) -> Msg {
    [
        ("refused: ", words::LOG_REFUSED),
        ("connection from ", words::LOG_CONNECTION),
        ("accepted key from ", words::LOG_ACCEPTED),
        ("wrong key from ", words::LOG_WRONG),
    ]
    .into_iter()
    .find_map(|(start, word)| event.strip_prefix(start).map(|rest| word.with([raw(rest)])))
    .unwrap_or_else(|| raw(event))
}

fn danger(name: &str) -> Msg {
    let word = match name {
        "lava" => words::LAVA,
        "water" => words::WATER_DANGER,
        "fire" => words::FIRE,
        "fall" => words::FALL,
        "void" => words::VOID,
        "hostiles" => words::HOSTILES,
        _ => words::UNKNOWN,
    };
    word.msg()
}

/// The dialog, as a data pack would write it.
pub fn dialog(view: &View, source: Source) -> Compound {
    let mut lines = Vec::new();
    if !view.message.is_empty() {
        lines.push(view.message.clone());
    }
    lines.push(words::STATE.with([view.state.clone()]));
    // A console is public and tells nothing more.
    if !matches!(source, Source::Console(_)) {
        lines.push(words::ENERGY.with([raw(view.energy), raw(view.capacity)]));
        if let Some((on, stored)) = view.shield {
            lines.push(words::SHIELD_LINE.with([if on { words::ON } else { words::OFF }.msg(), raw(stored)]));
        }
        let upgrades = if view.upgrades.is_empty() {
            words::NONE.msg()
        } else {
            Msg::List(view.upgrades.iter().map(|id| words::upgrade(id)).collect())
        };
        lines.push(words::UPGRADES.with([upgrades]));

        if let Some(dangers) = &view.dangers {
            let seen = if dangers.is_empty() {
                words::NOTHING.msg()
            } else {
                Msg::List(dangers.iter().map(|name| danger(name)).collect())
            };
            lines.push(words::SCANNER_LINE.with([seen]));
        }
    }

    let core = view.core;
    let page = source == Source::Core;
    let at = |label: Msg, verb: &str, argument: &str| button(label, &view.dimension, core, source, page, verb, argument);
    let mut inputs = Vec::new();
    let mut actions = Vec::new();
    if source == Source::Core {
        let entry = match view.entry_side {
            0 => words::BOTH,
            // Stored as the direction of travel: who goes towards the front came from the back.
            -1 => words::FRONT,
            _ => words::BACK_SIDE,
        };
        let exit = if view.exit_side > 0 { words::FRONT } else { words::BACK_SIDE };
        lines.push(words::ENTRY_EXIT.with([entry.msg(), exit.msg()]));
        lines.push(words::MEMBERS.with([raw(view.members.len())]));
        inputs.extend([field("key", words::KEY_FIELD), field("player", words::PLAYER_FIELD)]);
        actions.extend([
            at(words::CHANGE_ENTRY.msg(), "entry", ""),
            at(words::CHANGE_EXIT.msg(), "exit", ""),
        ]);
        actions.push(at(words::COLOR_BUTTON.with([crate::colors::word(view.color)]), "color", ""));
        actions.push(at(words::LIGHT_BUTTON.with([raw(view.light)]), "light", ""));
        let look = view.look;
        actions.extend([
            at(words::EMISSIVE.with([yes(look.emissive)]), "look", "emissive"),
            at(words::TINT.with([words::tint(look.tint)]), "look", "tint"),
            at(words::GLOW.with([yes(look.glow)]), "look", "glow"),
            at(words::PARTICLES.with([yes(look.particles)]), "look", "particles"),
            at(words::OPACITY.with([raw(look.opacity)]), "look", "opacity"),
            at(words::SPEED.with([raw(look.speed)]), "look", "speed"),
            at(words::RIPPLES.with([raw(look.ripples)]), "look", "ripples"),
        ]);
        if view.shield.is_some() {
            actions.push(at(words::SHARE_BUTTON.with([raw(view.shield_share)]), "share", ""));
        }
        lines.extend(view.log.iter().map(|event| words::LOG_LINE.with([logged(event)])));
        let public = if view.open_to_all { words::CLOSE_OTHERS } else { words::OPEN_ALL };
        actions.push(at(public.msg(), "public", ""));
        actions.extend([
            at(words::ALLOW_PLAYER.msg(), "allow", ""),
            at(words::DENY_PLAYER.msg(), "deny", ""),
            at(words::NEW_KEY.msg(), "key", ""),
        ]);
        actions.extend(view.members.iter().map(|(name, id)| at(words::DENY_NAMED.with([raw(name)]), "deny_id", id)));
        actions.extend(view.keys.iter().map(|name| at(words::REVOKE_NAMED.with([raw(name)]), "revoke", name)));
        actions.extend(view.upgrades.iter().map(|id| at(words::REMOVE_NAMED.with([words::upgrade(id)]), "remove", id)));
        actions.push(at(words::REFRESH.msg(), "refresh", ""));
    } else {
        inputs.push(field("address", words::ADDRESS_FIELD));
        actions.extend([at(words::DIAL.msg(), "dial", ""), at(words::CLOSE.msg(), "close", "")]);
        if source == Source::Tablet {
            inputs.push(field("secret", words::SECRET_FIELD));
            actions.push(at(words::UNLOCK.msg(), "unlock", ""));
            if let Some((on, _)) = view.shield {
                let toggle = if on { words::SHIELD_OFF } else { words::SHIELD_ON };
                actions.push(at(toggle.msg(), "shield", ""));
            }
        } else {
            actions.extend(view.recent.iter().map(|to| at(words::DIAL_NAMED.with([raw(to), raw(to)]), "dial", to)));
        }
        actions.push(at(words::REFRESH.msg(), "refresh", ""));
    }
    if source == Source::Tablet {
        inputs.push(field("name", words::BOOK_FIELD));
        actions.push(at(words::SAVE_ADDRESS.msg(), "save", ""));
        for (name, address) in &view.book {
            actions.push(at(words::DIAL_NAMED.with([raw(name), raw(address)]), "dial", address));
            actions.push(at(words::FORGET_NAMED.with([raw(name)]), "forget", name));
        }
        for other in &view.others {
            actions.push(button(other.label.clone(), &other.dimension, other.core, source, false, "refresh", ""));
        }
    }

    let body = lines.iter().map(|line| compound([("type", string("minecraft:plain_message")), ("contents", line.tag())])).collect();
    [
        ("type", string("minecraft:multi_action")),
        ("title", words::TITLE.with([raw(&view.address)]).tag()),
        // A single world goes on while the window is open, dialing included.
        ("pause", Tag::Byte(0)),
        ("body", Tag::List(body)),
        ("inputs", Tag::List(inputs)),
        ("actions", Tag::List(actions)),
        ("exit_action", compound([("label", words::DONE.msg().tag())])),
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
        "console" => Source::Console([number("sx")?, number("sy")?, number("sz")?]),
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
        "light" => Action::Light,
        "look" => Action::Look(argument),
        "remove" => Action::Remove(argument),
        "save" => Action::Save { name: word("name")?, address: word("address")?.to_ascii_uppercase() },
        "forget" => Action::Forget(argument),
        "refresh" => Action::Refresh,
        _ => return None,
    };
    let settings = word("page")? == "settings";
    let dimension = match data.get(&"dim".into()) {
        Some(Tag::String(name)) => name.to_string().ok()?,
        _ => String::new(),
    };
    Some(Click {
        dimension, core, source, settings, action })
}

fn within(feet: [f64; 3], block: [i32; 3], range: f64) -> bool {
    (0..3).map(|i| (feet[i] - (f64::from(block[i]) + 0.5)).powi(2)).sum::<f64>() <= range * range
}

/// Whether the device named is really there and reaches. `paired` says that the console at that place holds the
/// address of this gate, `tablet` that the player holds one.
pub fn reaches(settings: &Settings, source: Source, core: [i32; 3], feet: [f64; 3], paired: bool, tablet: bool) -> bool {
    match source {
        Source::Core => within(feet, core, TOUCH),
        Source::Console(at) => {
            paired && within(feet, at, TOUCH) && within(centre(at), core, f64::from(settings.console_range))
        }
        // How far it reaches is the gate's to say: see `Gates::tablet_reaches`.
        Source::Tablet => tablet,
    }
}

fn centre(block: [i32; 3]) -> [f64; 3] {
    block.map(|c| f64::from(c) + 0.5)
}

#[cfg(test)]
mod tests {
    use super::*;

    /// The English of a component, as a client without the language file shows it.
    fn plain(tag: &Tag) -> String {
        let Tag::Compound(c) = tag else { panic!("not a component: {tag:?}") };
        let text = |tag: &Tag| match tag {
            Tag::String(s) => s.to_string().expect("plain text"),
            other => panic!("not a string: {other:?}"),
        };
        let mut out = c.get(&"text".into()).map(&text).unwrap_or_default();
        if let Some(fallback) = c.get(&"fallback".into()) {
            let mut template = text(fallback);
            if let Some(Tag::List(with)) = c.get(&"with".into()) {
                for argument in with {
                    template = template.replacen("%s", &plain(argument), 1);
                }
            }
            out.push_str(&template.replace("%%", "%"));
        }
        if let Some(Tag::List(extra)) = c.get(&"extra".into()) {
            out.extend(extra.iter().map(plain));
        }
        out
    }

    fn pressed(view: &View, source: Source, label: &str, typed: &[(&str, &str)]) -> Tag {
        let dialog = dialog(view, source);
        let Some(Tag::List(actions)) = dialog.get(&"actions".into()) else { panic!("no actions") };
        for action in actions {
            let Tag::Compound(button) = action else { panic!("not a button") };
            if button.get(&"label".into()).map(plain).as_deref() != Some(label) {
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
            others: vec![Entry { label: words::GATE_NAMED.with([raw("XYZ")]), dimension: String::new(), address: "XYZ".into(), core: [30, 100, 0] }],
            ..View::default()
        };
        let read = |label, typed: &[(&str, &str)]| click(&pressed(&view, Source::Tablet, label, typed)).unwrap();
        assert_eq!(read("Dial", &[("address", " abc7777 ")]).action, Action::Dial("ABC7777".into()));
        assert_eq!(read("Dial Home (HOME123)", &[("address", "OTHER00")]).action, Action::Dial("HOME123".into()));
        assert_eq!(read("Unlock shield", &[("secret", "Key1")]).action, Action::Unlock("Key1".into()));
        assert_eq!(read("Shield on", &[]).action, Action::Shield);
        assert_eq!(read("Forget Home", &[]).action, Action::Forget("Home".into()));
        assert_eq!(read("Gate XYZ", &[]).core, [30, 100, 0]);
        let second = View { keys: vec!["friend".into()], upgrades: vec!["capacitor_basic".into()], ..view.clone() };
        let on_it = |label, typed: &[(&str, &str)]| click(&pressed(&second, Source::Core, label, typed)).unwrap();
        assert_eq!(on_it("New key", &[("key", "guest")]).action, Action::NewKey("guest".into()));
        assert_eq!(on_it("Revoke friend", &[]).action, Action::Revoke("friend".into()));
        let third = View { members: vec![("Alex".into(), "7".into())], ..view.clone() };
        assert_eq!(click(&pressed(&third, Source::Core, "Deny Alex", &[])).unwrap().action, Action::DenyId(7));
        assert_eq!(on_it("Allow player", &[("player", "Alex")]).action, Action::Allow("Alex".into()));
        assert_eq!(on_it("Remove capacitor_basic", &[]).action, Action::Remove("capacitor_basic".into()));
        assert_eq!(on_it("Change exit side", &[]).action, Action::ExitSide);
        let console = Source::Console([4, 5, 6]);
        assert_eq!(click(&pressed(&view, console, "Close", &[])).unwrap().source, console);
        let long = "a".repeat(TYPED + 1);
        assert_eq!(click(&pressed(&view, Source::Tablet, "Dial", &[("address", &long)])), None);
        assert_eq!(click(&string("dial")), None);
    }

    #[test]
    fn the_entry_side_is_named_by_where_one_comes_from() {
        // -1 is travel towards the back, so whoever goes that way came from the front.
        for (stored, shown) in [(0, "both"), (-1, "front"), (1, "back")] {
            let view = View { entry_side: stored, exit_side: 1, ..View::default() };
            let dialog = dialog(&view, Source::Core);
            let Some(Tag::List(body)) = dialog.get(&"body".into()) else { panic!("no body") };
            let wanted = format!("Entry: {shown}, exit: front");
            assert!(body.iter().any(|line| matches!(line, Tag::Compound(c) if c.get(&"contents".into()).map(plain).as_ref() == Some(&wanted))));
        }
    }

    fn labels(view: &View, source: Source) -> Vec<String> {
        let dialog = dialog(view, source);
        let Some(Tag::List(actions)) = dialog.get(&"actions".into()) else { panic!("no actions") };
        actions.iter().map(|a| match a {
            Tag::Compound(button) => button.get(&"label".into()).map(plain).unwrap_or_default(),
            _ => panic!("not a button"),
        }).collect()
    }

    #[test]
    fn each_device_offers_only_its_own_buttons() {
        let view = View {
            shield: Some((false, 5)),
            keys: vec!["friend".into()],
            recent: vec!["HOME123".into()],
            book: vec![("Work".into(), "WORK123".into())],
            upgrades: vec!["memory_module".into()],
            ..View::default()
        };
        let console = Source::Console([1, 2, 3]);
        assert_eq!(labels(&view, console), ["Dial", "Close", "Dial HOME123 (HOME123)", "Refresh"]);
        for source in [Source::Core, console, Source::Tablet] {
            for label in labels(&view, source) {
                let pressed = click(&pressed(&view, source, &label, &[("address", "ABC1234"), ("name", "n")])).unwrap();
                assert!(may(source, &pressed.action), "{source:?} offers {label}");
            }
        }
        assert!(!may(console, &Action::Shield));
        assert!(!may(console, &Action::Save { name: "a".into(), address: "ABC1234".into() }));
        assert!(!may(Source::Core, &Action::Dial("ABC1234".into())));
        assert!(!may(Source::Tablet, &Action::Public));
    }

    #[test]
    fn a_device_reaches_only_from_where_it_is() {
        let settings = Settings::default();
        let core = [0, 0, 0];
        assert!(reaches(&settings, Source::Core, core, [5.0, 0.0, 0.0], false, false));
        assert!(!reaches(&settings, Source::Core, core, [20.0, 0.0, 0.0], false, false));
        let console = Source::Console([12, 0, 0]);
        assert!(reaches(&settings, console, core, [14.0, 0.0, 0.0], true, false));
        assert!(!reaches(&settings, console, core, [14.0, 0.0, 0.0], false, false), "not paired with it");
        assert!(!reaches(&settings, Source::Console([40, 0, 0]), core, [40.0, 0.0, 0.0], true, false));
        assert!(reaches(&settings, Source::Tablet, core, [30.0, 0.0, 0.0], false, true));
        assert!(!reaches(&settings, Source::Tablet, core, [30.0, 0.0, 0.0], false, false), "no tablet in hand");
    }
}
