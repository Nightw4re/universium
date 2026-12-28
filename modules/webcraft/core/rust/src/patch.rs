//! What a subscriber is sent when a feed changes: the changed fields, when that is shorter than the whole.

use serde_json::{Map, Value, json};

#[derive(Debug, PartialEq)]
pub enum Patch {
    /// Send the whole document.
    Full,
    Unchanged,
    Fields(Vec<u8>),
}

/// `baseline` is the last message, `{"status":..,"body":{..}}`; `current` the new body. `None` when either
/// is not the JSON it should be.
pub fn between(baseline: &[u8], status: i32, current: &[u8], full_size: usize) -> Option<Patch> {
    let previous: Value = serde_json::from_slice(baseline).ok()?;
    if previous.get("status")?.as_i64()? != i64::from(status) {
        return Some(Patch::Full);
    }
    let body = previous.get("body")?.as_object()?;
    let current: Map<String, Value> = serde_json::from_slice(current).ok()?;
    // With arbitrary precision numbers are compared as they are written, so no digits are lost.
    let set: Map<String, Value> = current
        .iter()
        .filter(|(key, value)| body.get(*key) != Some(*value))
        .map(|(key, value)| (key.clone(), value.clone()))
        .collect();
    let remove: Vec<&String> = body.keys().filter(|key| !current.contains_key(*key)).collect();
    if set.is_empty() && remove.is_empty() {
        return Some(Patch::Unchanged);
    }
    let bytes = serde_json::to_vec(&json!({ "set": set, "remove": remove })).ok()?;
    Some(if bytes.len() < full_size { Patch::Fields(bytes) } else { Patch::Full })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn patches() {
        let baseline = br#"{"status":200,"body":{"a":1,"b":{"c":[1,2]},"gone":true}}"#;
        let current = br#"{"a":1,"b":{"c":[1,2]},"new":"x"}"#;
        assert_eq!(
            between(baseline, 200, current, 1000),
            Some(Patch::Fields(br#"{"set":{"new":"x"},"remove":["gone"]}"#.to_vec()))
        );
        assert_eq!(between(baseline, 503, current, 1000), Some(Patch::Full));
        assert_eq!(between(baseline, 200, current, 5), Some(Patch::Full));
        assert_eq!(
            between(baseline, 200, br#"{"gone":true,"b":{"c":[1,2]},"a":1}"#, 1000),
            Some(Patch::Unchanged)
        );
        assert_eq!(between(b"nonsense", 200, current, 1000), None);
    }

    #[test]
    fn long_numbers_keep_their_digits() {
        let baseline = br#"{"status":200,"body":{"n":9007199254740993}}"#;
        assert_ne!(between(baseline, 200, br#"{"n":9007199254740992}"#, 1000), Some(Patch::Unchanged));
    }
}
