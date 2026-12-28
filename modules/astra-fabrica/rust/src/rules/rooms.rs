//! Which air is closed in around a generator.

use std::collections::{HashSet, VecDeque};

use super::edges::Cell;

const SIDES: [[i32; 3]; 6] = [[0, -1, 0], [0, 1, 0], [0, 0, -1], [0, 0, 1], [-1, 0, 0], [1, 0, 0]];

fn beside(cell: Cell, [x, y, z]: [i32; 3]) -> Cell {
    Cell { x: cell.x + x, y: cell.y + y, z: cell.z + z }
}

/// The room a generator at this place fills: the open cells reached from its sides, as long as they are closed in.
/// A side that leads out, past `limit` cells, gives nothing; the others still do. One generator holds no more than
/// its limit, however many rooms it touches.
pub fn sealed(from: Cell, limit: usize, open: impl Fn(Cell) -> bool) -> Vec<Cell> {
    let mut air = Vec::new();
    let mut seen = HashSet::new();
    for side in SIDES {
        let start = beside(from, side);
        if !seen.contains(&start) {
            for cell in flood(start, limit, &open) {
                if seen.insert(cell) {
                    air.push(cell);
                }
            }
        }
    }
    if air.len() > limit { Vec::new() } else { air }
}

/// The open cells that hang together by their faces from the start on; none when there are more than the limit.
fn flood(start: Cell, limit: usize, open: &impl Fn(Cell) -> bool) -> Vec<Cell> {
    if limit == 0 || !open(start) {
        return Vec::new();
    }
    let mut found = vec![start];
    let mut seen = HashSet::from([start]);
    let mut next = VecDeque::from([start]);
    while let Some(from) = next.pop_front() {
        for side in SIDES {
            let cell = beside(from, side);
            if !seen.contains(&cell) && open(cell) {
                if found.len() == limit {
                    return Vec::new();
                }
                seen.insert(cell);
                found.push(cell);
                next.push_back(cell);
            }
        }
    }
    found
}
