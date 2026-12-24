//! Finds the gate a Core belongs to. The opening is flood-filled by face only, so a frame may run diagonally;
//! the construction blocks that touch the opening by a face are the gate.

use std::collections::{HashSet, VecDeque};

pub const NODES: usize = 8;
const FACES: [(i32, i32); 4] = [(1, 0), (-1, 0), (0, 1), (0, -1)];

#[derive(Clone, Copy, Debug, PartialEq, Eq, Hash)]
pub struct Pos {
    pub x: i32,
    pub y: i32,
    pub z: i32,
}

impl Pos {
    pub const fn new(x: i32, y: i32, z: i32) -> Self {
        Pos { x, y, z }
    }
}

/// The three planes a gate can stand in: u runs across the opening, v up it, w along its normal.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Plane {
    Xy,
    Xz,
    Yz,
}

impl Plane {
    pub fn at(self, u: i32, v: i32, w: i32) -> Pos {
        match self {
            Plane::Xy => Pos::new(u, v, w),
            Plane::Xz => Pos::new(u, w, v),
            Plane::Yz => Pos::new(w, v, u),
        }
    }

    pub fn u(self, p: Pos) -> i32 {
        if self == Plane::Yz { p.z } else { p.x }
    }

    pub fn v(self, p: Pos) -> i32 {
        if self == Plane::Xz { p.z } else { p.y }
    }

    pub fn w(self, p: Pos) -> i32 {
        match self {
            Plane::Xy => p.z,
            Plane::Xz => p.y,
            Plane::Yz => p.x,
        }
    }

    pub fn vertical(self) -> bool {
        self != Plane::Xz
    }
}

/// What the scanner finds at a position.
#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Cell {
    Empty,
    /// Any block that is not a construction block: an obstacle when it is inside the opening.
    Foreign,
    Frame,
    Node,
    Core,
    Interface,
    /// In a chunk that is not loaded.
    Unloaded,
}

impl Cell {
    pub fn construction(self) -> bool {
        matches!(self, Cell::Frame | Cell::Node | Cell::Core | Cell::Interface)
    }
}

#[derive(Clone, Copy)]
pub struct Limits {
    pub span: i32,
    pub area: usize,
    pub blocks: usize,
}

/// Ordered from the most to the least helpful failure to report.
#[derive(Clone, Copy, Debug, PartialEq, Eq, PartialOrd, Ord)]
pub enum Status {
    Ok,
    Obstructed,
    WrongNodeCount,
    ExtraCore,
    TooManyBlocks,
    TooLarge,
    Ambiguous,
    Unavailable,
    NotClosed,
    NoCore,
}

/// A closed gate: its plane, the opening as a mask over its bounding box, and the blocks that close it.
#[derive(Debug)]
pub struct GateShape {
    pub plane: Plane,
    pub w: i32,
    pub u_min: i32,
    pub v_min: i32,
    pub width: i32,
    pub height: i32,
    open: Vec<bool>,
    pub core: Pos,
    pub blocks: Vec<Pos>,
    pub nodes: Vec<Pos>,
    pub interfaces: Vec<Pos>,
}

impl GateShape {
    pub fn is_open(&self, u: i32, v: i32) -> bool {
        let (du, dv) = (u - self.u_min, v - self.v_min);
        du >= 0 && du < self.width && dv >= 0 && dv < self.height && self.open[(dv * self.width + du) as usize]
    }

    pub fn area(&self) -> usize {
        self.open.iter().filter(|o| **o).count()
    }

    pub fn opening(&self) -> impl Iterator<Item = Pos> + '_ {
        (0..self.open.len() as i32).filter(|i| self.open[*i as usize]).map(|i| {
            self.plane.at(self.u_min + i % self.width, self.v_min + i / self.width, self.w)
        })
    }

    /// The opening as few rectangles: the lowest corner of each and how far it goes along u and v.
    pub fn rectangles(&self) -> Vec<(Pos, i32, i32)> {
        let mut done: Vec<(i32, i32, i32, i32)> = Vec::new();
        for v in self.v_min..self.v_min + self.height {
            let mut u = self.u_min;
            while u < self.u_min + self.width {
                let start = u;
                while self.is_open(u, v) {
                    u += 1;
                }
                if u > start {
                    // A run as wide as the one right below it makes that one taller.
                    match done.iter_mut().find(|r| r.0 == start && r.2 == u - start && r.1 + r.3 == v) {
                        Some(below) => below.3 += 1,
                        None => done.push((start, v, u - start, 1)),
                    }
                }
                u += 1;
            }
        }
        done.into_iter().map(|(u, v, w, h)| (self.plane.at(u, v, self.w), w, h)).collect()
    }

    pub fn opens(&self, p: Pos) -> bool {
        self.plane.w(p) == self.w && self.is_open(self.plane.u(p), self.plane.v(p))
    }
}

pub struct ScanResult {
    pub status: Status,
    pub shape: Option<GateShape>,
    pub obstacles: Vec<Pos>,
}

impl ScanResult {
    pub fn ok(&self) -> bool {
        self.status == Status::Ok
    }

    fn failed(status: Status) -> Self {
        ScanResult { status, shape: None, obstacles: Vec::new() }
    }
}

pub fn scan(world: impl Fn(Pos) -> Cell, core: Pos, limits: Limits) -> ScanResult {
    match world(core) {
        Cell::Core => {}
        Cell::Unloaded => return ScanResult::failed(Status::Unavailable),
        _ => return ScanResult::failed(Status::NoCore),
    }
    let mut found = Vec::new();
    for plane in [Plane::Xy, Plane::Xz, Plane::Yz] {
        let mut seen = HashSet::new();
        for (du, dv) in FACES {
            let (u, v, w) = (plane.u(core) + du, plane.v(core) + dv, plane.w(core));
            if !world(plane.at(u, v, w)).construction() && !seen.contains(&(u, v)) {
                found.push(region(&world, plane, (u, v), w, core, limits, &mut seen));
            }
        }
    }
    match found.iter().filter(|r| r.ok()).count() {
        0 => found.into_iter().min_by_key(|r| r.status).unwrap_or_else(|| ScanResult::failed(Status::NotClosed)),
        1 => found.into_iter().find(ScanResult::ok).expect("counted"),
        _ => ScanResult::failed(Status::Ambiguous),
    }
}

fn region(
    world: &impl Fn(Pos) -> Cell,
    plane: Plane,
    start: (i32, i32),
    w: i32,
    core: Pos,
    limits: Limits,
    seen: &mut HashSet<(i32, i32)>,
) -> ScanResult {
    // The cells in the order they were found, so that the lists of blocks come out the same every time.
    let mut cells = vec![start];
    let mut inside = HashSet::from([start]);
    let mut foreign = Vec::new();
    seen.insert(start);
    let (mut u_min, mut u_max, mut v_min, mut v_max) = (start.0, start.0, start.1, start.1);
    let mut next = 0;
    while next < cells.len() {
        let (au, av) = cells[next];
        next += 1;
        match world(plane.at(au, av, w)) {
            Cell::Unloaded => return ScanResult::failed(Status::Unavailable),
            Cell::Foreign => foreign.push(plane.at(au, av, w)),
            _ => {}
        }
        (u_min, u_max, v_min, v_max) = (u_min.min(au), u_max.max(au), v_min.min(av), v_max.max(av));
        if u_max - u_min >= limits.span || v_max - v_min >= limits.span {
            return ScanResult::failed(Status::NotClosed);
        }
        for (du, dv) in FACES {
            let c = (au + du, av + dv);
            if !inside.contains(&c) && !world(plane.at(c.0, c.1, w)).construction() {
                inside.insert(c);
                seen.insert(c);
                cells.push(c);
            }
        }
    }
    if cells.len() > limits.area {
        return ScanResult::failed(Status::TooLarge);
    }

    let outside = outside(&inside, (u_min - 1, u_max + 1), (v_min - 1, v_max + 1));
    let (mut blocks, mut nodes, mut interfaces) = (Vec::new(), Vec::new(), Vec::new());
    let mut obstacles = foreign;
    let mut counted = HashSet::new();
    let (mut cores, mut has_core) = (0, false);
    for &(cu, cv) in &cells {
        for (du, dv) in FACES {
            let c = (cu + du, cv + dv);
            if inside.contains(&c) || !counted.insert(c) {
                continue;
            }
            let pos = plane.at(c.0, c.1, w);
            // An island inside the opening is in the way, it does not close the gate.
            if !outside.contains(&c) {
                obstacles.push(pos);
                continue;
            }
            blocks.push(pos);
            match world(pos) {
                Cell::Node => nodes.push(pos),
                Cell::Interface => interfaces.push(pos),
                Cell::Core => {
                    cores += 1;
                    has_core |= pos == core;
                }
                _ => {}
            }
        }
    }
    if !has_core {
        return ScanResult::failed(Status::NotClosed);
    }
    let (width, height) = (u_max - u_min + 1, v_max - v_min + 1);
    let mut open = vec![false; (width * height) as usize];
    for &(cu, cv) in &cells {
        open[((cv - v_min) * width + cu - u_min) as usize] = true;
    }
    let status = if blocks.len() > limits.blocks {
        Status::TooManyBlocks
    } else if cores > 1 {
        Status::ExtraCore
    } else if nodes.len() != NODES {
        Status::WrongNodeCount
    } else if !obstacles.is_empty() {
        Status::Obstructed
    } else {
        Status::Ok
    };
    let shape = GateShape { plane, w, u_min, v_min, width, height, open, core, blocks, nodes, interfaces };
    ScanResult { status, shape: Some(shape), obstacles }
}

/// The cells of the padded bounding box reachable from its edge without crossing the opening, corners included.
fn outside(region: &HashSet<(i32, i32)>, u: (i32, i32), v: (i32, i32)) -> HashSet<(i32, i32)> {
    let mut outside = HashSet::from([(u.0, v.0)]);
    let mut queue = VecDeque::from([(u.0, v.0)]);
    while let Some((au, av)) = queue.pop_front() {
        for du in -1..=1 {
            for dv in -1..=1 {
                let c = (au + du, av + dv);
                if c.0 >= u.0 && c.0 <= u.1 && c.1 >= v.0 && c.1 <= v.1 && !region.contains(&c) && outside.insert(c) {
                    queue.push_back(c);
                }
            }
        }
    }
    outside
}
