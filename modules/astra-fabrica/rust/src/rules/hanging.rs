//! Which picked places hang loose: not reached from a place that is held, going face to face over picked ones.

use std::collections::{HashSet, VecDeque};

use super::edges::Cell;

const SIDES: [[i32; 3]; 6] = [[1, 0, 0], [-1, 0, 0], [0, 1, 0], [0, -1, 0], [0, 0, 1], [0, 0, -1]];

pub fn loose(picked: &HashSet<Cell>, held: impl Fn(Cell) -> bool) -> HashSet<Cell> {
    let mut loose = picked.clone();
    let mut next: VecDeque<Cell> = picked.iter().copied().filter(|&cell| held(cell)).collect();
    for cell in &next {
        loose.remove(cell);
    }
    while let Some(at) = next.pop_front() {
        for [x, y, z] in SIDES {
            let other = Cell { x: at.x + x, y: at.y + y, z: at.z + z };
            if loose.remove(&other) {
                next.push_back(other);
            }
        }
    }
    loose
}
