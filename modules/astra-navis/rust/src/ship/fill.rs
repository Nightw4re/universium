//! Walking over neighbouring blocks: what belongs to a ship, and which air is closed in.

use std::collections::{BTreeSet, VecDeque};

const SIDES: [[i32; 3]; 6] = [[0, -1, 0], [0, 1, 0], [0, 0, -1], [0, 0, 1], [-1, 0, 0], [1, 0, 0]];

/// The sides and the edges of a cell: built things often hang together by no more than an edge.
const AROUND: [[i32; 3]; 18] = [
    [0, -1, 0], [0, 1, 0], [0, 0, -1], [0, 0, 1], [-1, 0, 0], [1, 0, 0],
    [-1, -1, 0], [1, -1, 0], [-1, 1, 0], [1, 1, 0], [0, -1, -1], [0, -1, 1],
    [0, 1, -1], [0, 1, 1], [-1, 0, -1], [1, 0, -1], [-1, 0, 1], [1, 0, 1],
];

/// Everything that belongs together from `start` on: the cells `takes` accepts that touch by a face or an edge.
/// `None` when there is nothing at the start, or more than `limit` cells.
pub fn connected(start: [i32; 3], limit: usize, takes: impl FnMut([i32; 3]) -> bool) -> Option<Vec<[i32; 3]>> {
    flood(&AROUND, start, limit, takes)
}

fn flood(
    steps: &[[i32; 3]],
    start: [i32; 3],
    limit: usize,
    mut takes: impl FnMut([i32; 3]) -> bool,
) -> Option<Vec<[i32; 3]>> {
    if limit == 0 || !takes(start) {
        return None;
    }
    let mut found = BTreeSet::from([start]);
    let mut next = VecDeque::from([start]);
    while let Some([x, y, z]) = next.pop_front() {
        for &[dx, dy, dz] in steps {
            let (Some(a), Some(b), Some(c)) = (x.checked_add(dx), y.checked_add(dy), z.checked_add(dz)) else {
                continue;
            };
            let cell = [a, b, c];
            if !found.contains(&cell) && takes(cell) {
                if found.len() == limit {
                    return None;
                }
                found.insert(cell);
                next.push_back(cell);
            }
        }
    }
    Some(found.into_iter().collect())
}

/// The room an oxygen generator at `generator` fills: the open cells reached from its sides, as long
/// as they are closed in. A side that leads out, past `limit` cells, gives nothing; the others still do.
pub fn sealed_room(generator: [i32; 3], limit: usize, mut open: impl FnMut([i32; 3]) -> bool) -> Vec<[i32; 3]> {
    let mut air = BTreeSet::new();
    for [dx, dy, dz] in SIDES {
        let side = [generator[0] + dx, generator[1] + dy, generator[2] + dz];
        if air.contains(&side) {
            continue;
        }
        if let Some(room) = flood(&SIDES, side, limit, &mut open) {
            air.extend(room);
        }
    }
    // One generator holds no more than its limit, however many rooms it touches.
    if air.len() > limit { Vec::new() } else { air.into_iter().collect() }
}
