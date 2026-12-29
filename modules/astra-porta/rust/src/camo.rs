//! Camouflage: a construction block shows another block and stays what it is. One look for the gate at rest and,
//! if wanted, another for the connected one.

use std::collections::{BTreeMap, HashMap};

use crate::gates::{Gates, World};
use crate::rules::geometry::{Cell, Pos};

/// Block ids.
#[derive(Clone, Debug, Default, PartialEq, Eq)]
struct Look {
    rest: Option<String>,
    lit: Option<String>,
}

type At = (String, [i32; 3]);

#[derive(Default)]
pub struct Wardrobe {
    looks: BTreeMap<At, Look>,
    /// What is shown at the moment.
    worn: HashMap<At, String>,
}

fn pos(at: [i32; 3]) -> Pos {
    Pos::new(at[0], at[1], at[2])
}

impl Wardrobe {
    /// One saved line per block of that dimension.
    pub fn save(&self, dimension: &str) -> String {
        let word = |look: &Option<String>| look.clone().unwrap_or_else(|| "-".into());
        self.looks
            .iter()
            .filter(|((d, _), _)| d == dimension)
            .map(|((d, [x, y, z]), look)| format!("camo {d} {x} {y} {z} {} {}\n", word(&look.rest), word(&look.lit)))
            .collect()
    }

    /// Takes a saved line of that dimension; false for a line that is not one.
    pub fn load(&mut self, dimension: &str, line: &str) -> bool {
        let parts: Vec<&str> = line.split(' ').collect();
        let ["camo", d, x, y, z, rest, lit] = parts[..] else { return false };
        let (Ok(x), Ok(y), Ok(z)) = (x.parse(), y.parse(), z.parse()) else { return false };
        // A block id goes into a command, so nothing else may pass for one.
        let word = |w: &str| {
            let plain = |c: char| c.is_ascii_alphanumeric() || "_:./-".contains(c);
            (w != "-" && w.chars().all(plain)).then(|| w.to_string())
        };
        if d == dimension {
            self.looks.insert((d.to_string(), [x, y, z]), Look { rest: word(rest), lit: word(lit) });
        }
        true
    }
}

impl Gates {
    /// Gives the construction block there the look of that block; false where there is none.
    pub fn dress(&mut self, world: &impl World, dimension: &str, at: Pos, block: &str, lit: bool) -> bool {
        if !world.cell(dimension, at).construction() {
            return false;
        }
        let look = self.wardrobe.looks.entry((dimension.to_string(), [at.x, at.y, at.z])).or_default();
        *(if lit { &mut look.lit } else { &mut look.rest }) = Some(block.to_string());
        self.changed.insert(dimension.to_string());
        true
    }

    /// Gives the block its own look back; false where it had no other.
    pub fn strip(&mut self, world: &mut impl World, dimension: &str, at: Pos) -> bool {
        let key = (dimension.to_string(), [at.x, at.y, at.z]);
        if self.wardrobe.looks.remove(&key).is_none() {
            return false;
        }
        if self.wardrobe.worn.remove(&key).is_some() {
            world.wear(dimension, at, None);
        }
        self.changed.insert(dimension.to_string());
        true
    }

    /// Shows what each block of that dimension should look like. A block that is gone loses its looks.
    pub(crate) fn wear(&mut self, world: &mut impl World, dimension: &str, now: u64) {
        let here: Vec<At> = self.wardrobe.looks.keys().filter(|(d, _)| d == dimension).cloned().collect();
        for key in here {
            let at = pos(key.1);
            let lit = self.shines(dimension, at);
            let look = &self.wardrobe.looks[&key];
            let wanted = if lit { look.lit.clone().or_else(|| look.rest.clone()) } else { look.rest.clone() };
            let differs = wanted.as_ref() != self.wardrobe.worn.get(&key);
            if !differs && now % 10 != 0 {
                continue;
            }
            match world.cell(dimension, at) {
                // Shown anew when the chunk is back.
                Cell::Unloaded => {
                    self.wardrobe.worn.remove(&key);
                }
                cell if !cell.construction() => {
                    self.strip(world, dimension, at);
                }
                _ if differs && world.wear(dimension, at, wanted.as_deref()) => {
                    match wanted {
                        Some(block) => self.wardrobe.worn.insert(key, block),
                        None => self.wardrobe.worn.remove(&key),
                    };
                }
                _ => {}
            }
        }
    }
}
