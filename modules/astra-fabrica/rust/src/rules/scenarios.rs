//! The scenarios of `scenarios/rules.txt`, the same ones the Java tests read.

use std::collections::HashSet;

use super::barrier::{self, Ball};
use super::edges::{self, Cell};
use super::{aim, charge, hanging, load, rooms, spin, sweep, torn};

/// Six places, without the zeros behind, as the Java test writes them.
fn number(value: f64) -> String {
    let text = format!("{value:.6}");
    let text = text.trim_end_matches('0').trim_end_matches('.');
    if text == "-0" { "0".into() } else { text.into() }
}

fn whole(text: &str) -> i64 {
    text.parse().expect("a whole number")
}

fn real(text: &str) -> f64 {
    text.parse().expect("a number")
}

fn numbers<const N: usize>(text: &str) -> [f64; N] {
    let values: Vec<f64> = text.split(',').map(real).collect();
    values.try_into().expect("as many numbers as asked")
}

fn list<T>(text: &str, read: impl Fn(&str) -> T) -> Vec<T> {
    if text == "-" { Vec::new() } else { text.split(';').map(read).collect() }
}

fn joined(items: impl IntoIterator<Item = String>) -> String {
    let text = items.into_iter().collect::<Vec<_>>().join(";");
    if text.is_empty() { "-".into() } else { text }
}

fn cell(text: &str) -> Cell {
    let [x, y, z] = numbers::<3>(text);
    Cell { x: x as i32, y: y as i32, z: z as i32 }
}

fn named(cell: Cell) -> String {
    format!("{},{},{}", cell.x, cell.y, cell.z)
}

fn flat(text: &str) -> sweep::Cell {
    let [u, w] = numbers::<2>(text);
    sweep::Cell { u: u as i32, w: w as i32 }
}

fn ball(text: &str) -> Ball {
    let [x, y, z, radius] = numbers::<4>(text);
    Ball { middle: [x, y, z], radius }
}

fn run(a: &[&str]) -> String {
    let flag = |text: &str| text == "true";
    let along = |found: Option<f64>| found.map_or("-1".into(), number);
    match a[0] {
        "tilt" => number(f64::from(aim::tilt(real(a[1]) as f32))),
        "turn" => aim::turn(numbers(a[1]), real(a[2]) as f32, real(a[3]) as f32, real(a[4]) as f32)
            .map(number)
            .join(","),
        "raised" => charge::raised(whole(a[1]), whole(a[2]), whole(a[3]) as i32).to_string(),
        "filled" => charge::filled(whole(a[1]), whole(a[2]), whole(a[3]), whole(a[4]), whole(a[5])).to_string(),
        "tint" => format!("{:06x}", charge::tint(whole(a[1]), whole(a[2]))),
        "surface" => load::surface(real(a[1])).to_string(),
        "passive" => load::passive(whole(a[1]), whole(a[2]) as i32, real(a[3])).to_string(),
        "fireball" => load::fireball(whole(a[1]) as i32, real(a[2])).to_string(),
        "bullet" => load::bullet(real(a[1])).to_string(),
        "arrow" => load::arrow(real(a[1])).to_string(),
        "crossing" => along(barrier::crossing(
            ball(a[1]),
            &list(a[2], ball),
            numbers(a[3]),
            numbers(a[4]),
            flag(a[5]),
            flag(a[6]),
        )),
        "entering" => along(barrier::entering(
            &list(a[1], cell).into_iter().collect(),
            numbers(a[2]),
            numbers(a[3]),
            numbers(a[4]),
            flag(a[5]),
            flag(a[6]),
        )),
        "edges" => joined(
            edges::of(&list(a[1], cell))
                .iter()
                .map(|e| format!("{},{},{},{},{}", e.x, e.y, e.z, e.axis, e.length)),
        ),
        "loose" => {
            let held: HashSet<Cell> = list(a[2], cell).into_iter().collect();
            let picked = list(a[1], cell).into_iter().collect();
            let mut loose: Vec<Cell> = hanging::loose(&picked, |at| held.contains(&at)).into_iter().collect();
            loose.sort_by_key(|c| (c.x, c.y, c.z));
            joined(loose.into_iter().map(named))
        }
        "sealed" => {
            let open: HashSet<Cell> = list(a[3], cell).into_iter().collect();
            joined(rooms::sealed(cell(a[1]), whole(a[2]) as usize, |at| open.contains(&at)).into_iter().map(named))
        }
        "brakes" => spin::brakes(whole(a[1]), whole(a[2])).to_string(),
        "ends" => spin::ends(whole(a[1]), whole(a[2])).to_string(),
        "angle" => number(spin::angle(real(a[1]), whole(a[2]), whole(a[3]))),
        "turned" => {
            let at = sweep::turned(flat(a[1]), whole(a[2]) as i32);
            format!("{},{}", at.u, at.w)
        }
        "path" => joined(sweep::path(flat(a[1]), whole(a[2]) as i32).iter().map(|c| format!("{},{}", c.u, c.w))),
        "torn" => {
            let places = list(a[1], |item| {
                let (chunk, found) = item.split_once(':').expect("chunk:found");
                let found = match found {
                    "BEFORE" => torn::Found::Before,
                    "AFTER" => torn::Found::After,
                    "OTHER" => torn::Found::Other,
                    "UNFINISHED" => torn::Found::Unfinished,
                    other => panic!("unknown: {other}"),
                };
                torn::Place { chunk: whole(chunk), found }
            });
            let plan = torn::plan(&places);
            format!("{};{}", plan.moved, joined(plan.change.iter().map(usize::to_string)))
        }
        other => panic!("unknown rule: {other}"),
    }
}

#[test]
fn shared_scenarios() {
    let mut wrong = Vec::new();
    let mut read = 0;
    for line in include_str!("../../../scenarios/rules.txt").lines() {
        if line.trim().is_empty() || line.starts_with('#') {
            continue;
        }
        let (asked, expected) = line.split_once(" = ").expect("rule = result");
        let actual = run(&asked.split(' ').collect::<Vec<_>>());
        if actual != expected {
            wrong.push(format!("{asked} = {actual}, not {expected}"));
        }
        read += 1;
    }
    assert!(wrong.is_empty(), "{}", wrong.join("\n"));
    assert!(read > 50);
}
