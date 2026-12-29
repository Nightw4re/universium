//! The scenarios of `scenarios/rules.txt`, the same ones the Java tests read.

use std::collections::{HashMap, HashSet};

use super::address;
use super::connection::{CloseReason, Link, Reservations};
use super::energy::{Costs, EnergyBuffer, Meter, Point};
use super::geometry::{Cell, Limits, Pos, ScanResult, Status, scan};
use super::passage::{self, Relative, Vec3};
use super::security::{Access, KeyRing, Permission, RateLimit};

fn drawn(text: &str) -> ScanResult {
    let rows: Vec<&str> = text.split('/').collect();
    let mut world = HashMap::new();
    for (row, line) in rows.iter().enumerate() {
        for (column, mark) in line.chars().enumerate() {
            let cell = match mark {
                'C' => Cell::Core,
                'N' => Cell::Node,
                'F' => Cell::Frame,
                'I' => Cell::Interface,
                'X' => Cell::Foreign,
                _ => Cell::Empty,
            };
            world.insert(Pos::new(column as i32, (rows.len() - 1 - row) as i32, 0), cell);
        }
    }
    let core = *world.iter().find(|(_, c)| **c == Cell::Core).expect("a core").0;
    let limits = Limits { span: 32, area: 1024, blocks: 256 };
    scan(|p| world.get(&p).copied().unwrap_or(Cell::Empty), core, limits)
}

fn name(status: Status) -> &'static str {
    match status {
        Status::Ok => "OK",
        Status::Obstructed => "OBSTRUCTED",
        Status::WrongNodeCount => "WRONG_NODE_COUNT",
        Status::NotClosed => "NOT_CLOSED",
        _ => "OTHER",
    }
}

fn number<T: std::str::FromStr>(text: &str) -> T {
    text.parse().unwrap_or_else(|_| panic!("a number: {text}"))
}

fn vec3(text: &str) -> Vec3 {
    let n: Vec<f64> = text.split(',').map(number).collect();
    [n[0], n[1], n[2]]
}

fn point(text: &str) -> Point<'_> {
    let (galaxy, at) = text.split_once(',').expect("a point");
    Point { galaxy, at: vec3(at) }
}

#[test]
fn shared_scenarios() {
    let mut read = 0;
    for line in include_str!("../../../scenarios/rules.txt").lines() {
        if line.starts_with('#') || line.trim().is_empty() {
            continue;
        }
        run(line, &line.split('|').collect::<Vec<_>>());
        read += 1;
    }
    assert!(read > 40, "read {read}");
}

fn run(line: &str, p: &[&str]) {
    match p[0] {
        "address" => assert_eq!(address::parse(p[1]).unwrap_or("-".into()), p[2], "{line}"),
        "split" => assert_eq!(address::split(p[1], number(p[2])).join(","), p[3], "{line}"),
        "puzzle" => assert_eq!(address::conceal(p[1], p[2]), p[3], "{line}"),
        "scan" => {
            let result = drawn(p[1]);
            assert_eq!(name(result.status), p[2], "{line}");
            if p[3] != "-" {
                assert_eq!(result.shape.as_ref().expect("a shape").area(), number::<usize>(p[3]), "{line}");
            }
            if p[4] != "-" {
                assert_eq!(result.shape.as_ref().expect("a shape").blocks.len(), number::<usize>(p[4]), "{line}");
            }
        }
        "cost_same" => assert_eq!(
            Costs::default().same_dimension(number(p[1]), number(p[2]), number(p[3])),
            number::<i64>(p[4]),
            "{line}"
        ),
        "cost_between" => assert_eq!(
            Costs::default().between_dimensions(&point(p[1]), &point(p[2]), number(p[3]), number(p[4])),
            number::<i64>(p[5]),
            "{line}"
        ),
        "upkeep" => assert_eq!(Costs::default().upkeep_per_second(number(p[1])), number::<i64>(p[2]), "{line}"),
        "meter" => {
            let mut meter = Meter::default();
            let total: i64 =
                (0..number(p[4])).map(|_: u32| meter.step(number(p[1]), number(p[2]), number(p[3]))).sum();
            assert_eq!(total, number::<i64>(p[5]), "{line}");
        }
        "energy" => {
            let mut buffer = EnergyBuffer::new(number(p[1]));
            for step in p[2].split(',') {
                let (op, n) = step.split_once(':').expect("an operation");
                match op {
                    "add" => {
                        buffer.add(number(n));
                    }
                    "take" => {
                        buffer.take(number(n));
                    }
                    _ => {
                        buffer.resize(number(n));
                    }
                }
            }
            assert_eq!(buffer.amount(), number::<i64>(p[3]), "{line}");
        }
        "reserve" => {
            let mut reservations = Reservations::default();
            for step in p[1].split(',') {
                let op: Vec<&str> = step.split(':').collect();
                match op[0] {
                    "dial" => {
                        reservations.dial(number(op[1]));
                    }
                    "connect" => {
                        reservations.connect(number(op[1]), number(op[2]));
                    }
                    _ => reservations.release(number(op[1])),
                }
            }
            assert_eq!(reservations.len(), number::<usize>(p[2]), "{line}");
        }
        "link" => {
            let reason = match Link::new(0).expired(number(p[1]), number(p[2]), number(p[3])) {
                None => "-",
                Some(CloseReason::Idle) => "IDLE",
                Some(CloseReason::MaxDuration) => "MAX_DURATION",
                Some(_) => "OTHER",
            };
            assert_eq!(reason, p[4], "{line}");
        }
        "access" => {
            let permission = |text: &str| match text {
                "DIAL" => Permission::Dial,
                "KEYS" => Permission::Keys,
                "CONFIGURE" => Permission::Configure,
                _ => panic!("a permission: {text}"),
            };
            let mut access = Access::default();
            access.owner = (p[1] != "none").then_some(1);
            access.open = p[1] == "open";
            if let Some(granted) = p[1].strip_prefix("member:") {
                access.grant(2, HashSet::from([permission(granted)]));
            }
            let who = if p[2] == "owner" { 1 } else { 2 };
            assert_eq!(access.may(who, permission(p[3])), p[4] == "yes", "{line}");
        }
        "rate" => {
            let mut limit = RateLimit::new(number(p[1]), number(p[2]));
            let passed: String =
                p[3].split(',').map(|t| if limit.allow(1, number(t)) { '1' } else { '0' }).collect();
            assert_eq!(passed, p[4], "{line}");
        }
        "cross" => {
            let shape = drawn(p[1]).shape.expect("a shape");
            let sign = passage::crossing(&shape, vec3(p[2]), vec3(p[3])).map(|c| c.0.to_string());
            assert_eq!(sign.unwrap_or("-".into()), p[4], "{line}");
        }
        "exit" => {
            let shape = drawn(p[1]).shape.expect("a shape");
            let relative = Relative { across: number(p[3]), up: number(p[4]) };
            let feet = passage::exit(&shape, number(p[2]), relative, number(p[5]), number(p[6]), |_| true);
            let text = feet.map(|f| format!("{:.3},{:.3},{:.3}", f[0], f[1], f[2]));
            assert_eq!(text.unwrap_or("-".into()), p[7], "{line}");
        }
        other => panic!("an unknown scenario: {other}"),
    }
}

#[test]
fn keys_match_only_themselves() {
    let mut ring = KeyRing::default();
    let mut n = 0;
    let secret = ring.create("friend", |most| {
        n += 1;
        n % most
    });
    let secret = secret.expect("a key");
    assert!(ring.matches(&secret) && !ring.matches(&secret[1..]) && !ring.matches("") && ring.revoke("friend"));
    assert!(!ring.matches(&secret));
}
