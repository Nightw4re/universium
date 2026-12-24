//! Destinations that exist before anyone has been there: they have an address as soon as a writing tells of them
//! and are built when first dialed. They are data pack files, the same as on the Java loaders:
//! `data/<namespace>/astraporta/reserved_gates/<name>.json`.

#[cfg(test)]
use mod_api::serde_json;
use mod_api::serde_json::Value;

use crate::rules::geometry::Pos;
use crate::upgrades::Upgrade;

/// What a definition puts into the world.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Built {
    Core,
    Node,
    Frame,
    Air,
    Bricks,
}

#[derive(Clone, Debug, PartialEq, Eq)]
pub struct Definition {
    /// The name of its file; with the namespace where that is not `astraporta`.
    pub id: String,
    pub dimension: String,
    /// The lower left corner of the drawing, which stands in the x-y plane.
    origin: [i32; 3],
    /// The gate seen from the front, top row first: C Core, N Node, F Frame, a dot for air.
    rows: Vec<String>,
    /// How far the room around it reaches to each side of the gate.
    room: i32,
    pub upgrades: Vec<Upgrade>,
    pub energy: i64,
    /// Into how many parts a fragment cuts the address; one is never cut.
    pub fragments: usize,
    /// How a whole writing hides the address.
    pub puzzle: String,
    /// Translation keys of what a writing says.
    pub description: String,
    pub hint: String,
    pub history: String,
    pub warning: String,
}

/// The registry's path in the mod's namespace.
pub const REGISTRY: &str = "reserved_gates";
/// The largest drawing and room a file may ask for.
pub const SIDE: usize = 16;

/// The two that come with the mod, as the tests read them; a server reads them from its data packs.
#[cfg(test)]
pub fn builtin() -> Vec<Definition> {
    [
        ("astraporta:buried_vault", include_str!("../data/astraporta/astraporta/reserved_gates/buried_vault.json")),
        ("astraporta:nether_station", include_str!("../data/astraporta/astraporta/reserved_gates/nether_station.json")),
    ]
    .into_iter()
    .map(|(id, text)| {
        let value = serde_json::from_str(text).expect("the mod's own file is JSON");
        Definition::read(id, &value).expect("the mod's own file is a destination")
    })
    .collect()
}

impl Definition {
    /// A destination as its file has it; none where that cannot be built.
    pub fn read(id: &str, value: &Value) -> Option<Definition> {
        let text = |key: &str| value.get(key).and_then(Value::as_str).unwrap_or_default().to_string();
        let number = |key: &str, otherwise: i64| value.get(key).and_then(Value::as_i64).unwrap_or(otherwise);
        let list = |key: &str| value.get(key).and_then(Value::as_array).cloned().unwrap_or_default();
        let id = id.strip_prefix("astraporta:").unwrap_or(id).to_string();
        // Saved lines are split at spaces.
        if id.is_empty() || id.contains(char::is_whitespace) || id.starts_with('?') {
            return None;
        }
        let origin: Vec<i32> = list("origin").iter().filter_map(|c| c.as_i64()?.try_into().ok()).collect();
        let rows: Vec<String> = list("rows").iter().filter_map(|row| row.as_str().map(String::from)).collect();
        let fits = (1..=SIDE).contains(&rows.len()) && rows.iter().all(|row| (1..=SIDE).contains(&row.chars().count()));
        if !fits || rows.iter().flat_map(|row| row.chars()).filter(|&mark| mark == 'C').count() != 1 {
            return None;
        }
        Some(Definition {
            id,
            dimension: Some(text("dimension")).filter(|d| !d.is_empty())?,
            origin: origin.try_into().ok()?,
            rows,
            room: number("room", 4).clamp(0, SIDE as i64) as i32,
            upgrades: list("upgrades").iter().filter_map(|u| Upgrade::by_id(u.as_str()?)).collect(),
            energy: number("energy", 0).max(0),
            fragments: number("fragments", 1).max(1) as usize,
            puzzle: text("puzzle"),
            description: text("description"),
            hint: text("hint"),
            history: text("history"),
            warning: text("warning"),
        })
    }

    fn at(&self, column: i32, up: i32, off: i32) -> Pos {
        Pos::new(self.origin[0] + column, self.origin[1] + up, self.origin[2] + off)
    }

    pub fn core(&self) -> Pos {
        let found = self.rows.iter().enumerate().find_map(|(row, line)| {
            line.chars().position(|mark| mark == 'C').map(|column| (column, self.rows.len() - 1 - row))
        });
        let (column, up) = found.expect("read checks for one Core");
        self.at(column as i32, up as i32, 0)
    }

    /// The room around the gate, and the gate in it.
    pub fn blocks(&self) -> Vec<(Pos, Built)> {
        let (width, height, depth) = (self.rows.iter().map(|row| row.chars().count()).max().unwrap_or(0) as i32, self.rows.len() as i32, self.room + 1);
        let mut blocks = Vec::new();
        for column in -1..=width {
            for up in 0..=height {
                for off in -depth..=depth {
                    let wall = column == -1 || column == width || up == 0 || up == height || off.abs() == depth;
                    if wall {
                        blocks.push((self.at(column, up, off), Built::Bricks));
                    } else if off != 0 {
                        blocks.push((self.at(column, up, off), Built::Air));
                    }
                }
            }
        }
        for (row, line) in self.rows.iter().enumerate() {
            for (column, mark) in line.chars().enumerate() {
                let built = match mark {
                    'C' => Built::Core,
                    'N' => Built::Node,
                    'F' => Built::Frame,
                    '.' => Built::Air,
                    _ => continue,
                };
                let at = self.at(column as i32, height - 1 - row as i32, 0);
                blocks.retain(|(pos, _)| *pos != at);
                blocks.push((at, built));
            }
        }
        blocks
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn the_files_are_those_of_the_java_loaders_and_a_broken_one_is_refused() {
        for name in ["buried_vault", "nether_station"] {
            let theirs = std::fs::read_to_string(format!(
                "{}/../common/src/main/resources/data/astraporta/astraporta/reserved_gates/{name}.json",
                env!("CARGO_MANIFEST_DIR")
            ));
            let ours = std::fs::read_to_string(format!(
                "{}/data/astraporta/astraporta/reserved_gates/{name}.json",
                env!("CARGO_MANIFEST_DIR")
            ));
            assert_eq!(theirs.unwrap().replace('\r', ""), ours.unwrap().replace('\r', ""));
        }
        let all = builtin();
        assert_eq!(all[1].id, "nether_station");
        assert_eq!(all[1].core(), Pos::new(-518, 48, 610));
        let value = |rows: &str| {
            serde_json::from_str(&format!(r#"{{"dimension":"a:b","origin":[0,0,0],"rows":[{rows}]}}"#)).unwrap()
        };
        assert!(Definition::read("pack:here", &value(r#""FCF""#)).is_some_and(|d| d.id == "pack:here"));
        assert!(Definition::read("pack:here", &value(r#""FFF""#)).is_none(), "no Core");
        assert!(Definition::read("pack:here", &value(r#""CC""#)).is_none(), "two Cores");
        assert!(Definition::read("has space", &value(r#""C""#)).is_none());
    }
}
