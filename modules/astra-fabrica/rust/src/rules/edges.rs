//! The outline of a shape made of whole cubes: only where its surface turns, straight runs joined into one.

use std::collections::HashSet;

#[derive(Clone, Copy, PartialEq, Eq, Hash, Debug)]
pub struct Cell {
    pub x: i32,
    pub y: i32,
    pub z: i32,
}

/// A run of edges from a corner of the grid along an axis (0 x, 1 y, 2 z).
#[derive(Clone, Copy, PartialEq, Eq, Hash, Debug)]
pub struct Edge {
    pub x: i32,
    pub y: i32,
    pub z: i32,
    pub axis: u8,
    pub length: i32,
}

pub fn of(cells: &[Cell]) -> Vec<Edge> {
    let shape: HashSet<Cell> = cells.iter().copied().collect();
    let mut units = HashSet::new();
    for cell in &shape {
        for axis in 0..3 {
            for a in 0..2 {
                for b in 0..2 {
                    let x = cell.x + if axis == 0 { 0 } else { a };
                    let y = cell.y + if axis == 1 { 0 } else if axis == 0 { a } else { b };
                    let z = cell.z + if axis == 2 { 0 } else { b };
                    if drawn(&shape, x, y, z, axis) {
                        units.insert(Edge { x, y, z, axis, length: 1 });
                    }
                }
            }
        }
    }
    let mut sorted: Vec<Edge> = units.into_iter().collect();
    // By axis, then by the line, then along it, so that a run follows on itself.
    sorted.sort_by_key(|e| {
        (
            e.axis,
            if e.axis == 0 { e.y } else { e.x },
            if e.axis == 2 { e.y } else { e.z },
            match e.axis {
                0 => e.x,
                1 => e.y,
                _ => e.z,
            },
        )
    });
    let mut runs: Vec<Edge> = Vec::new();
    for next in sorted {
        match runs.last_mut() {
            Some(last)
                if last.axis == next.axis
                    && last.x + if last.axis == 0 { last.length } else { 0 } == next.x
                    && last.y + if last.axis == 1 { last.length } else { 0 } == next.y
                    && last.z + if last.axis == 2 { last.length } else { 0 } == next.z =>
            {
                last.length += 1;
            }
            _ => runs.push(next),
        }
    }
    runs
}

/// Of the four cubes about an edge: one or three in the shape, or two that only meet along it.
fn drawn(shape: &HashSet<Cell>, x: i32, y: i32, z: i32, axis: u8) -> bool {
    let inside: [bool; 4] = std::array::from_fn(|i| {
        let a = (i & 1) as i32 - 1;
        let b = (i >> 1) as i32 - 1;
        shape.contains(&Cell {
            x: x + if axis == 0 { 0 } else { a },
            y: y + if axis == 1 { 0 } else if axis == 0 { a } else { b },
            z: z + if axis == 2 { 0 } else { b },
        })
    });
    let count = inside.iter().filter(|&&is| is).count();
    count == 1 || count == 3 || count == 2 && inside[0] == inside[3]
}
