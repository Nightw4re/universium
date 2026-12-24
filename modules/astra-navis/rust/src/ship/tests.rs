use super::*;

const SPACE: Environment = Environment { gravity: 0.0, drag: 0.0 };
const EARTH: Environment = Environment { gravity: 9.81, drag: 0.1 };
const POWER: Kind = Kind::Power { output: 1000.0, storage: 1000.0 };
const HELM: Kind = Kind::Helm { turn: 500.0, level: 500.0, power: 1.0 };
const ENGINE: Kind = Kind::Engine { thrust: 90.0, ramp: 100.0, power: 10.0 };
const FORWARD: Input = Input { forward: 1.0, strafe: 0.0, vertical: 0.0, turn: 0.0, fire: false, travel: false };

/// A flat deck of 3 by 3 blocks of mass 1, with a reactor and a helm in the middle row.
fn deck(environment: Environment, position: [f64; 3]) -> Ship {
    let mut ship = Ship::new(environment, position);
    for x in -1..=1 {
        for z in -1..=1 {
            ship.set_block([x, 0, z], 1.0);
        }
    }
    ship.fit(Module::new(1, POWER, [0, 0, 0], Facing::Up));
    ship.fit(Module::new(2, HELM, [0, 0, 1], Facing::South));
    ship.rebuild();
    ship
}

fn run(ship: &mut Ship, input: Input, ticks: u32) -> Vec<Event> {
    (0..ticks).flat_map(|_| ship.tick(input)).collect()
}

#[test]
fn thrust_accelerates_by_force_over_mass() {
    let mut ship = deck(SPACE, [0.0; 3]);
    ship.fit(Module::new(3, ENGINE, [0, 0, -1], Facing::South));
    run(&mut ship, FORWARD, 20);
    // 90 on a mass of 9 for one second.
    let v = ship.state().velocity;
    assert!((v[2] - 10.0).abs() < 0.2 && v[0].abs() < 0.1, "{v:?}");
}

#[test]
fn an_engine_off_the_middle_turns_the_ship() {
    let mut ship = deck(SPACE, [0.0; 3]);
    ship.fit(Module::new(2, Kind::Helm { turn: 0.0, level: 0.0, power: 1.0 }, [0, 0, 1], Facing::South));
    ship.fit(Module::new(3, ENGINE, [1, 0, -1], Facing::South));
    run(&mut ship, FORWARD, 20);
    assert!(ship.state().spin[1] < -0.5, "{:?}", ship.state().spin);
}

#[test]
fn nothing_answers_without_power_or_without_a_helm() {
    for missing in [1, 2] {
        let mut ship = deck(SPACE, [0.0; 3]);
        ship.fit(Module::new(3, ENGINE, [0, 0, -1], Facing::South));
        ship.set_enabled(missing, false);
        run(&mut ship, FORWARD, 20);
        assert!(ship.state().velocity[2].abs() < 1e-6, "module {missing}: {:?}", ship.state());
    }
}

#[test]
fn lift_holds_the_weight_and_climbs_when_asked() {
    let mut ship = deck(EARTH, [0.0, 100.0, 0.0]);
    ship.fit(Module::new(3, Kind::Lift { force: 500.0, power: 10.0 }, [-1, 0, -1], Facing::Up));
    run(&mut ship, Input::default(), 100);
    let held = ship.state();
    assert!((held.position[1] - 100.0).abs() < 1.0 && held.velocity[1].abs() < 0.1, "{held:?}");
    run(&mut ship, Input { vertical: 1.0, ..Input::default() }, 40);
    assert!(ship.state().position[1] > held.position[1] + 5.0, "{:?}", ship.state());
}

#[test]
fn a_ship_without_lift_lands_and_rests() {
    let mut ship = deck(EARTH, [0.0, 5.0, 0.0]);
    ship.add_terrain([-64.0, -1.0, -64.0], [64.0, 0.0, 64.0]);
    run(&mut ship, Input::default(), 200);
    let state = ship.state();
    assert!(state.position[1].abs() < 0.05 && state.velocity[1].abs() < 0.05, "{state:?}");
}

#[test]
fn a_shield_takes_damage_first_and_recharges() {
    let mut ship = deck(SPACE, [0.0; 3]);
    ship.fit(Module::new(3, Kind::Shield { capacity: 50.0, recharge: 10.0, power: 5.0 }, [1, 0, 0], Facing::Up));
    run(&mut ship, Input::default(), 200);
    assert_eq!(ship.state().shield, 50.0);
    assert_eq!(ship.damage(30.0), 0.0);
    assert_eq!(ship.damage(30.0), 10.0);
    run(&mut ship, Input::default(), 20);
    assert!((ship.state().shield - 10.0).abs() < 1e-6);
}

#[test]
fn a_weapon_waits_for_its_cooldown_and_pushes_back() {
    let mut ship = deck(SPACE, [0.0; 3]);
    ship.fit(Module::new(3, Kind::Weapon { cooldown: 0.5, energy: 10.0, recoil: 9.0 }, [0, 0, -1], Facing::South));
    let events = run(&mut ship, Input { fire: true, ..Input::default() }, 20);
    assert_eq!(events.len(), 2, "{events:?}");
    assert!(ship.state().velocity[2] < -1.5, "{:?}", ship.state().velocity);
}

#[test]
fn a_drive_sends_once_it_is_charged_and_refuses_a_heavy_ship() {
    let drive = |max_mass| Kind::Drive { charge: 1.0, cooldown: 60.0, power: 100.0, max_mass };
    let travel = Input { travel: true, ..Input::default() };
    let mut ship = deck(SPACE, [0.0; 3]);
    ship.fit(Module::new(3, drive(100.0), [-1, 0, 0], Facing::Up));
    assert!(run(&mut ship, travel, 19).is_empty());
    assert_eq!(run(&mut ship, travel, 40), vec![Event::Travel { module: 3 }]);
    ship.fit(Module::new(3, drive(5.0), [-1, 0, 0], Facing::Up));
    assert_eq!(ship.tick(travel), vec![Event::TooHeavy { module: 3 }]);
}

#[test]
fn a_removed_block_takes_its_mass_and_module_with_it() {
    let mut ship = deck(SPACE, [0.0; 3]);
    ship.fit(Module::new(3, ENGINE, [0, 0, -1], Facing::South));
    ship.remove_block([0, 0, -1]);
    ship.rebuild();
    run(&mut ship, FORWARD, 20);
    assert_eq!(ship.state().mass, 8.0);
    assert!(ship.state().velocity[2].abs() < 1e-6);
}

#[test]
fn the_order_modules_are_fitted_in_changes_nothing() {
    let parts = [
        Module::new(3, ENGINE, [1, 0, -1], Facing::South),
        Module::new(4, ENGINE, [-1, 0, -1], Facing::South),
        Module::new(5, Kind::Lift { force: 500.0, power: 10.0 }, [1, 0, 1], Facing::Up),
    ];
    let fly = |order: [usize; 3]| {
        let mut ship = deck(EARTH, [0.0, 50.0, 0.0]);
        for i in order {
            ship.fit(parts[i]);
        }
        run(&mut ship, Input { turn: 0.5, ..FORWARD }, 60);
        ship.state()
    };
    assert_eq!(fly([0, 1, 2]), fly([2, 0, 1]));
}

#[test]
fn a_ship_behaves_the_same_far_from_the_origin() {
    let fly = |x: f64| {
        let mut ship = deck(EARTH, [x, 5.0, 0.0]);
        ship.add_terrain([x - 64.0, -1.0, -64.0], [x + 64.0, 0.0, 64.0]);
        run(&mut ship, Input::default(), 200);
        ship.state().position[1]
    };
    assert!((fly(0.0) - fly(10_000_000.0)).abs() < 0.01);
}

#[test]
fn step_time_of_a_large_ship() {
    let mut ship = Ship::new(EARTH, [0.0, 0.5, 0.0]);
    for x in 0..25 {
        for y in 0..8 {
            for z in 0..25 {
                ship.set_block([x, y, z], 1.0);
            }
        }
    }
    ship.rebuild();
    ship.add_terrain([-64.0, -1.0, -64.0], [64.0, 0.0, 64.0]);
    let started = std::time::Instant::now();
    run(&mut ship, Input::default(), 40);
    println!("5000 blocks resting on the ground: {:?} a tick", started.elapsed() / 40);
}
