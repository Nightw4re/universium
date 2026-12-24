//! Destinations that exist before anyone has been there: they have an address as soon as a writing tells of them
//! and are built when first dialed. The same two as the data files of the Java loaders.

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

pub struct Definition {
    pub id: &'static str,
    pub dimension: &'static str,
    /// The lower left corner of the drawing, which stands in the x-y plane.
    origin: [i32; 3],
    pub upgrades: &'static [Upgrade],
    pub energy: i64,
    /// Into how many parts a fragment cuts the address; one is never cut.
    pub fragments: usize,
    /// How a whole writing hides the address.
    pub puzzle: &'static str,
    /// The translation key of its hint.
    pub hint: &'static str,
}

const ROWS: [&str; 5] = [" NNN ", "N...N", "N...N", "N...F", " FCF "];
/// How far the room around it reaches to each side of the gate.
const ROOM: i32 = 4;

pub const DEFINITIONS: [Definition; 2] = [
    Definition {
        id: "buried_vault",
        dimension: "minecraft:overworld",
        origin: [3170, -32, -2740],
        upgrades: &[Upgrade::CapacitorAdvanced],
        energy: 60_000_000,
        fragments: 3,
        puzzle: "",
        hint: "astraporta.destination.buried_vault.hint",
    },
    Definition {
        id: "nether_station",
        dimension: "minecraft:the_nether",
        origin: [-520, 48, 610],
        upgrades: &[Upgrade::CapacitorBasic],
        energy: 30_000_000,
        fragments: 1,
        puzzle: "reverse",
        hint: "astraporta.destination.nether_station.riddle",
    },
];

impl Definition {
    pub fn by_id(id: &str) -> Option<&'static Definition> {
        DEFINITIONS.iter().find(|d| d.id == id)
    }

    fn at(&self, column: i32, up: i32, off: i32) -> Pos {
        Pos::new(self.origin[0] + column, self.origin[1] + up, self.origin[2] + off)
    }

    pub fn core(&self) -> Pos {
        let column = ROWS[ROWS.len() - 1].find('C').expect("the bottom row holds the Core");
        self.at(column as i32, 0, 0)
    }

    /// The room around the gate, and the gate in it.
    pub fn blocks(&self) -> Vec<(Pos, Built)> {
        let (width, height, depth) = (ROWS[0].len() as i32, ROWS.len() as i32, ROOM + 1);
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
        for (row, line) in ROWS.iter().enumerate() {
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
