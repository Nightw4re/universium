//! Where writings about gates turn up outside their ruins: the same tables and chances as on the Java loaders. A
//! data pack that replaces one of these tables gets them too.

use mod_api::serde_json::{Value, json};

/// A table gets a pool of its own, rolled once with this chance.
const FINDS: [(&str, &str, f64); 9] = [
    ("minecraft:chests/simple_dungeon", "address_scroll", 0.15),
    ("minecraft:chests/stronghold_library", "expedition_journal", 0.3),
    ("minecraft:chests/shipwreck_map", "expedition_journal", 0.2),
    ("minecraft:chests/shipwreck_treasure", "address_scroll", 0.15),
    ("minecraft:chests/desert_pyramid", "address_fragment", 0.25),
    ("minecraft:chests/jungle_temple", "address_fragment", 0.25),
    ("minecraft:chests/ancient_city", "data_crystal", 0.2),
    ("minecraft:chests/end_city_treasure", "data_crystal", 0.15),
    ("minecraft:gameplay/fishing/treasure", "address_scroll", 0.1),
];

/// Archaeology keeps a single item of its table, so there a find takes this share of it.
const DIGS: [(&str, &str, f64); 2] = [
    ("minecraft:archaeology/ocean_ruin_cold", "address_fragment", 0.05),
    ("minecraft:archaeology/trail_ruins_rare", "address_fragment", 0.2),
];

/// Adds what this table may hold of the mod's writings.
pub fn add(id: &str, table: &mut Value) {
    let item = |name: &str| json!({ "type": "minecraft:item", "name": format!("astraporta:{name}") });
    if let Some(&(_, name, chance)) = FINDS.iter().find(|f| f.0 == id) {
        let pool = json!({
            "rolls": 1,
            "condition": { "type": "minecraft:random_chance", "chance": chance },
            "entries": [item(name)],
        });
        if let Some(pools) = table.get_mut("pools").and_then(Value::as_array_mut) {
            pools.push(pool);
        }
    } else if let Some(&(_, name, share)) = DIGS.iter().find(|f| f.0 == id)
        && let Some(entries) = table.pointer_mut("/pools/0/entries").and_then(Value::as_array_mut)
    {
        // Weighted so that the find is drawn with that share of all the weight.
        let weight = |e: &Value| e.get("weight").and_then(Value::as_u64).unwrap_or(1);
        for entry in entries.iter_mut() {
            entry["weight"] = json!(weight(entry) * 100);
        }
        let rest: u64 = entries.iter().map(weight).sum();
        let mut find = item(name);
        find["weight"] = json!((rest as f64 * share / (1.0 - share)).round() as u64);
        entries.push(find);
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_chest_gets_a_pool_and_a_dig_a_share() {
        let mut chest = json!({ "pools": [] });
        add("minecraft:chests/simple_dungeon", &mut chest);
        assert_eq!(chest["pools"][0]["entries"][0]["name"], "astraporta:address_scroll");
        let mut dig = json!({ "pools": [{ "entries": [{ "weight": 2 }, {}, {}] }] });
        add("minecraft:archaeology/trail_ruins_rare", &mut dig);
        let weights: Vec<u64> =
            dig["pools"][0]["entries"].as_array().unwrap().iter().map(|e| e["weight"].as_u64().unwrap()).collect();
        assert_eq!(weights, [200, 100, 100, 100], "a fifth of 500");
        let mut other = json!({ "pools": [] });
        add("minecraft:chests/igloo_chest", &mut other);
        assert_eq!(other, json!({ "pools": [] }));
    }
}
