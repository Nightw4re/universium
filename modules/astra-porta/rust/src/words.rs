//! What players are told: a translation key of the mod's language file and its English, sent along as the fallback
//! for who has no such file, the console included.

use mod_api::{Compound, Tag, Text};

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Word {
    key: &'static str,
    english: &'static str,
}

macro_rules! words {
    ($($name:ident = $key:literal, $english:literal;)*) => {
        $(pub const $name: Word = Word { key: $key, english: $english };)*
        #[cfg(test)]
        const ALL: &[Word] = &[$($name),*];
    };
}

words! {
    OBSTRUCTED = "astraporta.refusal.obstructed", "Something blocks the opening";
    INCOMPLETE = "astraporta.refusal.incomplete", "This is not a complete gate";
    UNKNOWN_ADDRESS = "astraporta.refusal.unknown_address", "No gate has that address";
    OWN_ADDRESS = "astraporta.refusal.own_address", "That is this gate's own address";
    BUSY = "astraporta.refusal.busy", "That gate is busy";
    DENIED_ACT = "astraporta.refusal.denied", "You are not allowed to do that";
    NO_ENERGY = "astraporta.refusal.no_energy", "Not enough energy";
    NOT_CONNECTED = "astraporta.refusal.not_connected", "The gate is not connected";
    WRONG_KEY = "astraporta.refusal.wrong_key", "The key is wrong";
    TOO_OFTEN = "astraporta.refusal.too_often", "Too many attempts, wait a moment";
    NO_SHIELD = "astraporta.refusal.no_shield", "There is no shield module";
    NO_ROOM_BEYOND = "astraporta.message.no_room_beyond", "There is no room on the other side";
    DIALING = "astraporta.message.dialing", "Dialing %s";
    DIALING_SECONDS = "astraporta.message.dialing_seconds", "Dialing %s: %s seconds";
    CLOSED = "astraporta.message.closed", "Closed";
    UNLOCKED = "astraporta.message.unlocked", "Unlocked";
    ALLOWED = "astraporta.message.allowed", "Allowed";
    ALLOWED_SET = "astraporta.message.allowed_set", "Allowed: %s";
    NOT_ALLOWED = "astraporta.message.not_allowed", "Denied";
    NO_PLAYER = "astraporta.message.no_player", "No such player here";
    REVOKED = "astraporta.message.revoked", "Revoked";
    NO_KEY = "astraporta.message.no_key", "No such key";
    SHIELD_SET = "astraporta.message.shield_set", "Shield on: %s";
    OPEN_SET = "astraporta.message.open_set", "Open to everyone: %s";
    ENTRY_CHANGED = "astraporta.message.entry_changed", "Entry side changed";
    EXIT_CHANGED = "astraporta.message.exit_changed", "Exit side changed";
    SHARE_SET = "astraporta.message.share_set", "Shield charge: %s%% of the input";
    COLOR_SET = "astraporta.message.color_set", "Colour: %s";
    SAVED = "astraporta.message.saved", "Saved %s";
    FORGOT = "astraporta.message.forgot", "Forgot %s";
    NEED_NAME = "astraporta.message.need_name", "A name and an address of seven characters are needed";
    OUT_OF_REACH = "astraporta.message.out_of_reach", "Out of reach";
    NO_GATE = "astraporta.message.no_gate_in_range", "No gate in range";
    PAIRED = "astraporta.message.paired", "Paired with %s";
    TABLET_KEEPS = "astraporta.message.tablet_keeps", "The tablet keeps the key";
    BAD_KEY_NAME = "astraporta.message.bad_key_name", "A key is named with letters, digits, - and _";
    KEY_ON_CARD = "astraporta.message.key_on_card", "Key %s is on a new card: %s";
    KEY_IS = "astraporta.message.key_is", "Key %s: %s";
    KEYS_FULL = "astraporta.message.keys_full", "The gate has all the keys it can hold";
    REMOVED = "astraporta.message.removed", "Removed: %s";
    NOT_REMOVED = "astraporta.message.not_removed", "It is not there, or what is stored would not fit without it";
    INSERTED = "astraporta.message.inserted", "Inserted: %s";
    NO_SLOT = "astraporta.message.no_slot", "The Core has no room for it";
    ADDRESS_IS = "astraporta.message.address", "Address: %s";
    NO_DESTINATION = "astraporta.message.no_destination", "No such destination";
    STATUS_LINE = "astraporta.message.status", "%s: %s of %s FE, shield %s FE, upgrades: %s";
    YES = "astraporta.message.yes", "true";
    NO = "astraporta.message.no", "false";
    STATE = "astraporta.window.state", "State: %s";
    ENERGY = "astraporta.window.energy", "Energy: %s of %s FE";
    SHIELD_LINE = "astraporta.window.shield", "Shield: %s, %s FE";
    ON = "astraporta.window.on", "on";
    OFF = "astraporta.window.off", "off";
    UPGRADES = "astraporta.window.upgrades", "Upgrades: %s";
    NONE = "astraporta.window.none", "none";
    SCANNER_LINE = "astraporta.window.scanner", "Scanner: %s";
    NOTHING = "astraporta.window.nothing", "nothing";
    ENTRY_EXIT = "astraporta.window.entry_exit", "Entry: %s, exit: %s";
    BOTH = "astraporta.window.both", "both";
    FRONT = "astraporta.window.front", "front";
    MODULES_BUTTON = "astraporta.window.button.modules", "Modules";
    SLOT_SETTINGS = "astraporta.window.slot.settings", "Settings and state";
    SLOT_CLOSED = "astraporta.window.slot.closed", "No slot";
    BACK_SIDE = "astraporta.window.back_side", "back";
    MEMBERS = "astraporta.window.members", "Allowed players: %s";
    LOG_LINE = "astraporta.window.log", "Log: %s";
    LOG_REFUSED = "astraporta.window.log.refused", "refused: %s";
    LOG_CONNECTION = "astraporta.window.log.connection", "connection from %s";
    LOG_ACCEPTED = "astraporta.window.log.accepted", "accepted key from %s";
    LOG_WRONG = "astraporta.window.log.wrong", "wrong key from %s";
    STATE_NO_GATE = "astraporta.window.state.no_gate", "no gate";
    STATE_IDLE = "astraporta.window.state.idle", "idle";
    STATE_DIALED = "astraporta.window.state.dialed", "a gate has dialed this one";
    STATE_DIALING = "astraporta.window.state.dialing", "dialing %s";
    STATE_OPEN = "astraporta.window.state.open", "open to %s, %s seconds left";
    WATER = "astraporta.window.color.water", "water";
    LAVA = "astraporta.window.danger.lava", "lava";
    WATER_DANGER = "astraporta.window.danger.water", "water";
    FIRE = "astraporta.window.danger.fire", "fire";
    FALL = "astraporta.window.danger.fall", "fall";
    VOID = "astraporta.window.danger.void", "void";
    HOSTILES = "astraporta.window.danger.hostiles", "hostiles";
    UNKNOWN = "astraporta.window.danger.unknown", "unknown";
    TITLE = "astraporta.window.title", "Astra Porta %s";
    GATE_NAMED = "astraporta.window.gate", "Gate %s";
    KEY_FIELD = "astraporta.window.field.key", "Name of a key";
    PLAYER_FIELD = "astraporta.window.field.player", "Name of a player";
    ADDRESS_FIELD = "astraporta.window.field.address", "Address";
    SECRET_FIELD = "astraporta.window.field.secret", "Access key";
    BOOK_FIELD = "astraporta.window.field.name", "Name in the address book";
    CHANGE_ENTRY = "astraporta.window.button.entry", "Change entry side";
    CHANGE_EXIT = "astraporta.window.button.exit", "Change exit side";
    COLOR_BUTTON = "astraporta.window.button.color", "Colour: %s";
    LIGHT_SET = "astraporta.message.light_set", "Light: %s";
    LIGHT_BUTTON = "astraporta.window.button.light", "Light: %s";
    EMISSIVE = "astraporta.message.emissive", "Glowing surface: %s";
    GLOW = "astraporta.message.glow", "Glowing blocks: %s";
    PARTICLES = "astraporta.message.particles", "Particles: %s";
    TINT = "astraporta.message.tint", "Tint: %s";
    OPACITY = "astraporta.message.opacity", "Opacity: %s%%";
    SPEED = "astraporta.message.speed", "Wave speed: %s";
    RIPPLES = "astraporta.message.ripples", "Ripples: %s";
    SHARE_BUTTON = "astraporta.window.button.share", "Shield charge: %s%%";
    CLOSE_OTHERS = "astraporta.window.button.close_others", "Close to others";
    OPEN_ALL = "astraporta.window.button.open_all", "Open to everyone";
    ALLOW_PLAYER = "astraporta.window.button.allow", "Allow player";
    DENY_PLAYER = "astraporta.window.button.deny", "Deny player";
    NEW_KEY = "astraporta.window.button.new_key", "New key";
    DENY_NAMED = "astraporta.window.button.deny_named", "Deny %s";
    REVOKE_NAMED = "astraporta.window.button.revoke", "Revoke %s";
    DIAL = "astraporta.window.button.dial", "Dial";
    CLOSE = "astraporta.window.button.close", "Close";
    UNLOCK = "astraporta.window.button.unlock", "Unlock shield";
    SHIELD_OFF = "astraporta.window.button.shield_off", "Shield off";
    SHIELD_ON = "astraporta.window.button.shield_on", "Shield on";
    REFRESH = "astraporta.window.button.refresh", "Refresh";
    SAVE_ADDRESS = "astraporta.window.button.save", "Save address";
    DIAL_NAMED = "astraporta.window.button.dial_named", "Dial %s (%s)";
    FORGET_NAMED = "astraporta.window.button.forget", "Forget %s";
    DONE = "astraporta.window.button.done", "Done";
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub enum Msg {
    Say(Word, Vec<Msg>),
    /// A name another owns: a key of theirs and what to show without it.
    Theirs(String, String),
    /// As it is: names, addresses, numbers.
    Raw(String),
    /// Separated by commas.
    List(Vec<Msg>),
}

impl Default for Msg {
    fn default() -> Self {
        Msg::Raw(String::new())
    }
}

impl Word {
    pub fn msg(self) -> Msg {
        Msg::Say(self, Vec::new())
    }

    pub fn with<const N: usize>(self, arguments: [Msg; N]) -> Msg {
        Msg::Say(self, arguments.into())
    }
}

pub fn raw(value: impl ToString) -> Msg {
    Msg::Raw(value.to_string())
}

pub fn yes(value: bool) -> Msg {
    if value { YES.msg() } else { NO.msg() }
}

/// The dye colour of a tint, or none.
pub fn tint(tint: usize) -> Msg {
    if tint == 0 { NONE.msg() } else { crate::colors::word(tint) }
}

pub fn upgrade(id: &str) -> Msg {
    Msg::Theirs(format!("item.astraporta.{id}"), id.to_string())
}

#[cfg(test)]
/// The template with each `%s` replaced by the next argument, and `%%` by a percent sign.
fn filled(template: &str, arguments: &[String]) -> String {
    let mut arguments = arguments.iter();
    let mut pieces = template.split("%%").map(|piece| {
        let mut parts = piece.split("%s");
        let mut out = parts.next().unwrap_or_default().to_string();
        for part in parts {
            out.push_str(arguments.next().map_or("", String::as_str));
            out.push_str(part);
        }
        out
    });
    let mut out = pieces.next().unwrap_or_default();
    for piece in pieces {
        out.push('%');
        out.push_str(&piece);
    }
    out
}

fn compound<const N: usize>(entries: [(&str, Tag); N]) -> Tag {
    Tag::Compound(entries.into_iter().map(|(name, value)| (name.into(), value)).collect::<Compound>())
}

fn string(value: &str) -> Tag {
    Tag::String(value.into())
}

impl Msg {
    pub fn is_empty(&self) -> bool {
        matches!(self, Msg::Raw(text) if text.is_empty())
    }

    #[cfg(test)]
    pub fn english(&self) -> String {
        match self {
            Msg::Say(word, arguments) => filled(word.english, &arguments.iter().map(Msg::english).collect::<Vec<_>>()),
            Msg::Theirs(_, fallback) => fallback.clone(),
            Msg::Raw(text) => text.clone(),
            Msg::List(items) => items.iter().map(Msg::english).collect::<Vec<_>>().join(", "),
        }
    }

    /// The text component as a dialog holds it.
    pub fn tag(&self) -> Tag {
        match self {
            Msg::Say(word, arguments) if arguments.is_empty() => {
                compound([("translate", string(word.key)), ("fallback", string(word.english))])
            }
            Msg::Say(word, arguments) => compound([
                ("translate", string(word.key)),
                ("fallback", string(word.english)),
                ("with", Tag::List(arguments.iter().map(Msg::tag).collect())),
            ]),
            Msg::Theirs(key, fallback) => compound([("translate", string(key)), ("fallback", string(fallback))]),
            Msg::Raw(text) => compound([("text", string(text))]),
            Msg::List(items) if items.is_empty() => compound([("text", string(""))]),
            Msg::List(items) => {
                let mut extra = Vec::new();
                for (index, item) in items.iter().enumerate() {
                    if index > 0 {
                        extra.push(compound([("text", string(", "))]));
                    }
                    extra.push(item.tag());
                }
                compound([("text", string("")), ("extra", Tag::List(extra))])
            }
        }
    }

    /// The same for the chat and the line above the hotbar.
    pub fn text(&self) -> Text {
        match self {
            Msg::Say(word, arguments) => {
                Text::translate_with_fallback(word.key, word.english, arguments.iter().map(Msg::text).collect())
            }
            Msg::Theirs(key, fallback) => Text::translate_with_fallback(key.as_str(), fallback.as_str(), Vec::new()),
            Msg::Raw(text) => Text::literal(text.as_str()),
            Msg::List(items) => items.iter().enumerate().fold(Text::literal(""), |all, (index, item)| {
                let all = if index > 0 { all.append(Text::literal(", ")) } else { all };
                all.append(item.text())
            }),
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_language_file_has_every_word_as_it_is_written_here() {
        let file = include_str!("../assets/astraporta/lang/en_us.json");
        for word in ALL {
            let line = format!("\"{}\": \"{}\"", word.key, word.english);
            assert!(file.contains(&line), "{line}");
        }
    }

    #[test]
    fn arguments_and_percent_signs_are_filled_in() {
        assert_eq!(SHARE_SET.with([raw(40)]).english(), "Shield charge: 40% of the input");
        assert_eq!(ENERGY.with([raw(1), raw(2)]).english(), "Energy: 1 of 2 FE");
    }
}
