use super::*;
use rapier3d_f64::prelude::{Rotation, Vector};

const SPACE: Environment = Environment { gravity: 0.0, drag: 0.0 };
const EARTH: Environment = Environment { gravity: 9.81, drag: 0.1 };
const POWER: Kind = Kind::Power { output: 1000.0, storage: 1000.0 };
const HELM: Kind = Kind::Helm { turn: 500.0, level: 500.0, power: 1.0 };
const ENGINE: Kind = Kind::Engine { thrust: 90.0, ramp: 100.0, power: 10.0 };
/// An engine standing upright, strong enough to hold the test ships.
const LIFTER: Kind = Kind::Engine { thrust: 500.0, ramp: 100.0, power: 10.0 };
const FORWARD: Input = Input { forward: 1.0, strafe: 0.0, vertical: 0.0, turn: 0.0, fire: false, travel: false };

/// A world with one ship, number 1.
struct Solo(World);

impl Solo {
    fn new(environment: Environment, position: [f64; 3]) -> Self {
        let mut world = World::new(environment);
        world.add_ship(1, position);
        Solo(world)
    }
    fn set_block(&mut self, at: [i32; 3], mass: f64) {
        self.0.set_block(1, at, mass);
    }
    fn remove_block(&mut self, at: [i32; 3]) {
        self.0.remove_block(1, at);
    }
    fn fit(&mut self, module: Module) {
        self.0.fit(1, module);
    }
    fn set_enabled(&mut self, module: u32, enabled: bool) {
        self.0.set_enabled(1, module, enabled);
    }
    fn add_terrain(&mut self, min: [f64; 3], max: [f64; 3]) {
        self.0.add_terrain(0, min, max);
    }
    fn rebuild(&mut self) {
        self.0.rebuild(1);
    }
    fn tick(&mut self, input: Input) -> Vec<Event> {
        self.0.set_input(1, input);
        self.0.tick().into_iter().map(|(_, event)| event).collect()
    }
    fn state(&self) -> Flat {
        let s = self.0.state(1).unwrap();
        Flat { position: s.pose.position, rotation: s.pose.rotation, velocity: s.pose.velocity, spin: s.pose.spin, mass: s.mass, energy: s.energy, shield: s.shield }
    }
    fn damage(&mut self, amount: f64) -> f64 {
        self.0.damage(1, amount)
    }
}

#[allow(dead_code)]
#[derive(Debug, PartialEq)]
struct Flat {
    position: [f64; 3],
    rotation: [f64; 4],
    velocity: [f64; 3],
    spin: [f64; 3],
    mass: f64,
    energy: f64,
    shield: f64,
}

/// A flat deck of 3 by 3 blocks of mass 1, with a reactor and a helm in the middle row.
fn deck(environment: Environment, position: [f64; 3]) -> Solo {
    let mut ship = Solo::new(environment, position);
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

fn run(ship: &mut Solo, input: Input, ticks: u32) -> Vec<Event> {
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
fn an_upright_engine_holds_the_weight_and_climbs_when_asked() {
    let mut ship = deck(EARTH, [0.0, 100.0, 0.0]);
    ship.fit(Module::new(3, LIFTER, [0, 0, 0], Facing::Up));
    run(&mut ship, Input::default(), 100);
    let held = ship.state();
    assert!((held.position[1] - 100.0).abs() < 1.0 && held.velocity[1].abs() < 0.1, "{held:?}");
    run(&mut ship, Input { vertical: 1.0, ..Input::default() }, 40);
    assert!(ship.state().position[1] > held.position[1] + 5.0, "{:?}", ship.state());
}

#[test]
fn without_gravity_upright_engines_move_a_ship_up_and_down() {
    let mut ship = deck(SPACE, [0.0, 50.0, 0.0]);
    ship.fit(Module::new(3, LIFTER, [0, 0, 0], Facing::Up));
    let up = Input { vertical: 1.0, ..Input::default() };
    run(&mut ship, up, 40);
    let top = ship.state().position[1];
    assert!(top > 52.0, "climbed to {top}");
    run(&mut ship, Input { vertical: -1.0, ..Input::default() }, 200);
    assert!(ship.state().position[1] < top - 2.0, "sank");
    // Nothing drags there: what it has it keeps until it is steered against.
    let sinking = ship.state().velocity[1];
    assert!(sinking < -1.0, "sinking at {sinking}");
    run(&mut ship, Input::default(), 60);
    assert!((ship.state().velocity[1] - sinking).abs() < 0.01, "coasts");
}

#[test]
fn a_ship_without_upright_engines_lands_and_rests() {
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
    // Refitted, as by an upgrade, it goes on where it was: still cooling.
    ship.fit(Module::new(3, drive(5.0), [-1, 0, 0], Facing::Up));
    assert!(ship.tick(travel).is_empty());
    let mut ship = deck(SPACE, [0.0; 3]);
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
        Module::new(5, LIFTER, [0, 0, 0], Facing::Up),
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
    let mut ship = Solo::new(EARTH, [0.0, 0.5, 0.0]);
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

#[test]
fn the_helm_levels_a_small_ship_without_shaking_it() {
    let mut ship = deck(SPACE, [0.0; 3]);
    ship.fit(Module::new(3, Kind::Weapon { cooldown: 60.0, energy: 10.0, recoil: 5.0 }, [1, 0, -1], Facing::Up));
    ship.tick(Input { fire: true, ..Input::default() });
    run(&mut ship, Input::default(), 100);
    let state = ship.state();
    assert!(state.spin.iter().all(|v| v.abs() < 0.05), "{state:?}");
    assert!(state.rotation[0].abs() < 0.05 && state.rotation[2].abs() < 0.05, "{state:?}");
}

#[test]
fn turning_goes_towards_x_and_a_large_ship_levels_too() {
    let mut ship = deck(SPACE, [0.0; 3]);
    ship.fit(Module::new(3, ENGINE, [-1, 0, 0], Facing::South));
    ship.fit(Module::new(4, ENGINE, [1, 0, 0], Facing::South));
    run(&mut ship, Input { turn: 1.0, ..Input::default() }, 20);
    assert!((ship.state().spin[1] - 1.0).abs() < 0.05, "{:?}", ship.state());

    let mut large = Solo::new(SPACE, [0.0; 3]);
    for x in -5..=5 {
        for z in -10..=10 {
            large.set_block([x, 0, z], 1.0);
        }
    }
    large.fit(Module::new(1, POWER, [0, 0, 0], Facing::Up));
    large.fit(Module::new(2, Kind::Helm { turn: 20000.0, level: 20000.0, power: 1.0 }, [0, 0, 1], Facing::South));
    large.rebuild();
    let mut tilted = Pose6::at([0.0; 3]);
    tilted.rotation = [0.17364817766693033, 0.0, 0.0, 0.984807753012208];
    large.0.set_pose(1, tilted);
    run(&mut large, Input::default(), 200);
    let state = large.state();
    assert!(state.rotation[0].abs() < 0.02 && state.spin.iter().all(|v| v.abs() < 0.02), "{state:?}");
}

fn add_deck(world: &mut World, id: u32, position: [f64; 3]) {
    world.add_ship(id, position);
    for x in -1..=1 {
        for z in -1..=1 {
            world.set_block(id, [x, 0, z], 1.0);
        }
    }
    world.fit(id, Module::new(1, POWER, [0, 0, 0], Facing::Up));
    world.rebuild(id);
}

#[test]
fn one_ship_rams_another_and_both_react() {
    let mut world = World::new(SPACE);
    add_deck(&mut world, 1, [0.0; 3]);
    add_deck(&mut world, 2, [0.0, 0.0, 8.0]);
    let mut moving = Pose6::at([0.0; 3]);
    moving.velocity = [0.0, 0.0, 10.0];
    world.set_pose(1, moving);
    for _ in 0..40 {
        world.tick();
    }
    let (first, second) = (world.state(1).unwrap().pose, world.state(2).unwrap().pose);
    assert!(first.velocity[2] < 8.0 && second.velocity[2] > 2.0, "{first:?} {second:?}");
}

#[test]
fn a_fast_ship_does_not_pass_through_a_wall() {
    let mut world = World::new(SPACE);
    add_deck(&mut world, 1, [0.0; 3]);
    world.add_terrain(7, [-20.0, -20.0, 30.0], [20.0, 20.0, 31.0]);
    let mut fast = Pose6::at([0.0; 3]);
    fast.velocity = [0.0, 0.0, 200.0];
    world.set_pose(1, fast);
    for _ in 0..40 {
        world.tick();
    }
    assert!(world.state(1).unwrap().pose.position[2] < 30.0, "{:?}", world.state(1));

    // Without the wall it goes on.
    world.remove_terrain(7);
    world.set_pose(1, fast);
    for _ in 0..40 {
        world.tick();
    }
    assert!(world.state(1).unwrap().pose.position[2] > 60.0, "{:?}", world.state(1));
}

#[test]
fn a_ship_moves_to_another_world_as_it_is() {
    let mut space = World::new(SPACE);
    let mut planet = World::new(EARTH);
    add_deck(&mut space, 1, [0.0; 3]);
    space.fit(1, Module::new(2, HELM, [0, 0, 1], Facing::South));
    space.fit(1, Module::new(3, Kind::Weapon { cooldown: 60.0, energy: 10.0, recoil: 0.0 }, [1, 0, 0], Facing::Up));
    space.set_input(1, Input { fire: true, ..Input::default() });
    assert_eq!(space.tick().len(), 1);
    let before = space.state(1).unwrap();

    assert!(space.transfer(1, &mut planet, Pose6::at([0.0, 100.0, 0.0])));
    assert!(space.state(1).is_none());
    let after = planet.state(1).unwrap();
    assert_eq!((after.energy, after.mass, after.pose.position), (before.energy, before.mass, [0.0, 100.0, 0.0]));
    // The weapon is still cooling down, and the ship now falls.
    assert!(planet.tick().is_empty());
    assert!(planet.state(1).unwrap().pose.velocity[1] < -0.4);
}

#[test]
fn a_saved_ship_comes_back_and_flies_the_same() {
    let mut world = World::new(EARTH);
    add_deck(&mut world, 1, [3.0, 50.0, -2.0]);
    world.fit(1, Module::new(2, HELM, [0, 0, 1], Facing::South));
    world.fit(1, Module::new(3, ENGINE, [1, 0, -1], Facing::South));
    world.fit(1, Module::new(4, Kind::Shield { capacity: 50.0, recharge: 10.0, power: 5.0 }, [1, 0, 0], Facing::Up));
    world.set_input(1, Input { forward: 1.0, ..Input::default() });
    for _ in 0..20 {
        world.tick();
    }
    let bytes = world.save(1).unwrap();
    let mut other = World::new(EARTH);
    assert!(other.load(1, &bytes));
    assert_eq!(other.save(1).unwrap(), bytes);
    other.set_input(1, Input { forward: 1.0, ..Input::default() });
    for _ in 0..20 {
        world.tick();
        other.tick();
    }
    let (a, b) = (world.state(1).unwrap(), other.state(1).unwrap());
    for i in 0..3 {
        assert!((a.pose.position[i] - b.pose.position[i]).abs() < 0.05, "{a:?} {b:?}");
    }
    assert_eq!((a.energy, a.shield), (b.energy, b.shield));
}

#[test]
fn a_broken_save_is_refused() {
    let mut world = World::new(SPACE);
    add_deck(&mut world, 1, [0.0; 3]);
    let bytes = world.save(1).unwrap();
    assert!(!world.load(1, &bytes), "the id is taken");
    for cut in [0, 3, 8, bytes.len() - 1] {
        assert!(!world.load(2, &bytes[..cut]), "{cut}");
    }
    let mut newer = bytes.clone();
    newer[4] = 99;
    assert!(!world.load(2, &newer));
    let mut longer = bytes.clone();
    longer.push(0);
    assert!(!world.load(2, &longer));
    assert!(world.state(2).is_none());
}

#[test]
fn the_box_around_a_ship_follows_its_turning() {
    let mut world = World::new(SPACE);
    add_deck(&mut world, 1, [0.0; 3]);
    let (min, max) = world.bounds(1).unwrap();
    assert!((max[0] - min[0] - 3.0).abs() < 1e-6 && (max[1] - min[1] - 1.0).abs() < 1e-6, "{min:?} {max:?}");
    let mut turned = Pose6::at([0.0; 3]);
    let half = std::f64::consts::FRAC_PI_8;
    turned.rotation = [0.0, half.sin(), 0.0, half.cos()];
    world.set_pose(1, turned);
    let (min, max) = world.bounds(1).unwrap();
    assert!(max[0] - min[0] > 4.0, "{min:?} {max:?}");
}

#[test]
fn air_holders_work_only_with_power() {
    let mut world = World::new(SPACE);
    add_deck(&mut world, 1, [0.0; 3]);
    world.fit(1, Module::new(2, Kind::Oxygen { volume: 100.0, power: 20.0 }, [1, 0, 0], Facing::Up));
    world.fit(1, Module::new(3, Kind::Containment { radius: 8.0, power: 1e9 }, [-1, 0, 0], Facing::Up));
    world.tick();
    assert!(world.powered(1, 2) && !world.powered(1, 3));
    world.set_enabled(1, 1, false);
    for _ in 0..1200 {
        world.tick();
    }
    assert!(!world.powered(1, 2));
}

#[test]
fn a_ship_is_the_blocks_that_touch_and_no_more_than_the_limit() {
    let line = |p: [i32; 3]| p[1] == 0 && p[2] == 0 && (0..5).contains(&p[0]) || p == [9, 0, 0] || p == [5, 1, 0];
    // The block over the end of the line touches it by an edge, and belongs too.
    assert_eq!(fill::connected([0, 0, 0], 100, line).unwrap().len(), 6);
    assert!(fill::connected([0, 0, 0], 5, line).is_none());
    let corner = |p: [i32; 3]| p == [0, 0, 0] || p == [1, 1, 1];
    assert_eq!(fill::connected([0, 0, 0], 100, corner).unwrap().len(), 1);
    assert!(fill::connected([0, 5, 0], 100, line).is_none());
}

/// A ship of `length` blocks a row, three rows wide, with one of each of the modules that move it.
fn barge(length: i32, engine: Kind, extra: Option<Kind>) -> World {
    let mut world = World::new(SPACE);
    world.add_ship(1, [0.0; 3]);
    for x in -1..=1 {
        for z in 0..length {
            world.set_block(1, [x, 0, z - length / 2], 1.0);
        }
    }
    world.fit(1, Module::new(1, POWER, [0, 0, 0], Facing::Up));
    world.fit(1, Module::new(2, Kind::Helm { turn: 100.0, level: 100.0, power: 1.0 }, [0, 0, 0], Facing::Up));
    world.fit(1, Module::new(3, engine, [0, 0, 0], Facing::South));
    world.fit(1, Module::new(5, engine, [-1, 0, 0], Facing::South));
    world.fit(1, Module::new(6, engine, [1, 0, 0], Facing::South));
    if let Some(kind) = extra {
        world.fit(1, Module::new(4, kind, [0, 0, 0], Facing::Up));
    }
    world.rebuild(1);
    world
}

fn turned_and_sped(mut world: World) -> (f64, f64) {
    world.set_input(1, Input { forward: 1.0, turn: 1.0, ..Input::default() });
    for _ in 0..20 {
        world.tick();
    }
    let pose = world.state(1).unwrap().pose;
    (pose.spin[1], pose.velocity.iter().map(|v| v * v).sum::<f64>().sqrt())
}

#[test]
fn a_larger_ship_answers_slower_until_it_is_fitted_better() {
    let (small_spin, small_speed) = turned_and_sped(barge(5, ENGINE, None));
    let (large_spin, large_speed) = turned_and_sped(barge(15, ENGINE, None));
    assert!(large_spin < small_spin * 0.6, "{small_spin} {large_spin}");
    assert!(large_speed < small_speed * 0.6, "{small_speed} {large_speed}");
    let gyroscope = Kind::Gyroscope { torque: 600.0, power: 5.0 };
    let (helped, _) = turned_and_sped(barge(15, ENGINE, Some(gyroscope)));
    assert!(helped > large_spin * 2.0, "{large_spin} {helped}");
}

#[test]
fn holding_up_a_larger_ship_takes_more_energy() {
    // A store that one tick does not fill up again, so that what is left tells what the lift took.
    let left = |length: i32| {
        let mut world = barge(length, ENGINE, Some(Kind::Engine { thrust: 2000.0, ramp: 100.0, power: 1000.0 }));
        world.set_environment(EARTH);
        world.tick();
        world.state(1).unwrap().energy
    };
    let (small, large) = (left(5), left(15));
    // The reactor makes 50 a tick; the small ship weighs 15 and the large one 45.
    let (small_used, large_used) = (50.0 - small, 50.0 - large);
    assert!(large_used > small_used * 2.5, "{small_used} {large_used}");
}

#[test]
fn a_stabiliser_brakes_drift_nobody_ordered() {
    let coasting = |stabiliser: Option<Kind>| {
        let mut world = barge(5, ENGINE, stabiliser);
        world.set_input(1, Input { forward: 1.0, ..Input::default() });
        for _ in 0..20 {
            world.tick();
        }
        world.set_input(1, Input::default());
        for _ in 0..80 {
            world.tick();
        }
        world.state(1).unwrap().pose.velocity[2]
    };
    let free = coasting(None);
    let held = coasting(Some(Kind::Stabiliser { force: 500.0, power: 5.0 }));
    assert!(free > 3.0 && held.abs() < 0.3, "{free} {held}");
}

/// The deck with engines astern at these places across it, pushing ahead.
fn astern(at: &[(i32, f64)]) -> Solo {
    let mut ship = Solo::new(SPACE, [0.0; 3]);
    for x in -3..=3 {
        for z in -1..=1 {
            ship.set_block([x, 0, z], 1.0);
        }
    }
    ship.fit(Module::new(1, POWER, [0, 0, 0], Facing::Up));
    ship.fit(Module::new(2, HELM, [0, 0, 1], Facing::South));
    for (number, &(x, thrust)) in at.iter().enumerate() {
        let engine = Kind::Engine { thrust, ramp: 100.0, power: 1.0 };
        ship.fit(Module::new(3 + number as u32, engine, [x, 0, -1], Facing::South));
    }
    ship.rebuild();
    ship
}

/// Speed ahead and turning after a second of the order.
fn after(mut ship: Solo, input: Input) -> (f64, f64) {
    run(&mut ship, input, 20);
    let state = ship.state();
    let [x, y, z, w] = state.rotation;
    let ahead = Rotation::from_xyzw(x, y, z, w) * Vector::Z;
    (ahead.dot(state.velocity.into()), state.spin[1])
}

const TURN: Input = Input { forward: 0.0, strafe: 0.0, vertical: 0.0, turn: 1.0, fire: false, travel: false };

#[test]
fn engines_on_both_sides_move_and_turn() {
    let (speed, spin) = after(astern(&[(-2, 90.0), (2, 90.0)]), FORWARD);
    assert!(speed > 5.0 && spin.abs() < 0.01, "{speed} {spin}");
    let (_, spin) = after(astern(&[(-2, 90.0), (2, 90.0)]), TURN);
    assert!(spin > 0.3, "{spin}");
    let back = Input { forward: -1.0, ..Input::default() };
    let (speed, _) = after(astern(&[(-2, 90.0), (2, 90.0)]), back);
    assert!(speed < -5.0, "one set of engines goes astern too: {speed}");
}

#[test]
fn the_stronger_side_holds_back_to_the_weaker() {
    let weak = after(astern(&[(-2, 30.0), (2, 30.0)]), FORWARD).0;
    let strong = [(-2, 90.0), (-2, 90.0), (-3, 90.0), (-3, 90.0), (2, 30.0)];
    let (speed, spin) = after(astern(&strong), FORWARD);
    assert!((speed - weak).abs() < 0.3 && spin.abs() < 0.01, "{speed} {weak} {spin}");
}

#[test]
fn engines_on_one_side_only_turn_the_ship() {
    let (speed, spin) = after(astern(&[(-2, 90.0), (-3, 90.0)]), FORWARD);
    assert!(speed.abs() < 0.01 && spin > 0.3, "{speed} {spin}");
    let (_, spin) = after(astern(&[(-2, 90.0)]), TURN);
    assert!(spin.abs() < 0.01, "no turning as ordered without both sides: {spin}");
}

#[test]
fn a_middle_engine_moves_the_ship_whatever_else_is_left() {
    for engines in [&[(0, 90.0)][..], &[(0, 90.0), (2, 90.0)]] {
        let (speed, spin) = after(astern(engines), FORWARD);
        assert!(speed > 2.0 && spin.abs() < 0.01, "{engines:?}: {speed} {spin}");
    }
}

#[test]
fn more_engines_at_the_sides_turn_faster() {
    let few = after(astern(&[(-2, 3.0), (2, 3.0)]), TURN).1;
    let more = after(astern(&[(-2, 3.0), (2, 3.0), (-3, 3.0), (3, 3.0)]), TURN).1;
    assert!(more > few * 1.5, "{few} {more}");
}

/// The deck in the air over ground, on upright engines at these places.
fn standing(environment: Environment, at: &[[i32; 2]]) -> Solo {
    let mut ship = deck(environment, [0.0, 80.0, 0.0]);
    for (number, &[x, z]) in at.iter().enumerate() {
        let engine = Kind::Engine { thrust: 100.0, ramp: 1.0, power: 1.0 };
        ship.fit(Module::new(3 + number as u32, engine, [x, 0, z], Facing::Down));
    }
    ship
}

#[test]
fn upright_engines_hold_the_ship_level_until_a_side_is_gone() {
    let corners = [[-1, -1], [1, -1], [-1, 1], [1, 1]];
    // Three corners left are enough: the two across from each other carry it.
    for left in [&corners[..], &corners[..3]] {
        let mut ship = standing(EARTH, left);
        run(&mut ship, Input::default(), 60);
        let state = ship.state();
        assert!((state.position[1] - 80.0).abs() < 1.0 && state.rotation[2].abs() < 0.01, "{left:?}: {state:?}");
    }
    // Only those towards -x left: it goes down, the other side first.
    let mut ship = standing(EARTH, &[[-1, -1], [-1, 1]]);
    run(&mut ship, Input::default(), 40);
    let state = ship.state();
    assert!(state.position[1] < 70.0 && state.rotation[2] < -0.05, "{state:?}");
    let mut ship = standing(EARTH, &[]);
    run(&mut ship, Input::default(), 40);
    assert!(ship.state().position[1] < 70.0);
}

#[test]
fn in_space_nothing_needs_holding_up() {
    let mut ship = standing(SPACE, &[[-1, -1], [-1, 1]]);
    run(&mut ship, Input::default(), 40);
    let state = ship.state();
    assert!((state.position[1] - 80.0).abs() < 0.01 && state.rotation[2].abs() < 0.001, "{state:?}");
}

#[test]
fn a_ship_off_its_middle_but_balanced_hovers_level() {
    let mut ship = deck(EARTH, [0.0, 80.0, 0.0]);
    ship.set_block([2, 0, 0], 6.0);
    for (number, x) in [-1, 2].into_iter().enumerate() {
        let engine = Kind::Engine { thrust: 300.0, ramp: 1.0, power: 1.0 };
        ship.fit(Module::new(3 + number as u32, engine, [x, 0, 0], Facing::Up));
    }
    ship.rebuild();
    run(&mut ship, Input::default(), 100);
    let state = ship.state();
    assert!((state.position[1] - 80.0).abs() < 1.0 && state.rotation[2].abs() < 0.01, "{state:?}");
}

#[test]
fn speed_carries_a_plane_and_without_it_the_plane_sinks() {
    let air = Environment { gravity: 9.81, drag: 0.1 };
    let mut ship = deck(air, [0.0, 0.0, 0.0]);
    ship.fit(Module::new(3, Kind::Engine { thrust: 120.0, ramp: 1.0, power: 1.0 }, [0, 0, -1], Facing::South));
    ship.add_terrain([-16.0, -1.0, -16.0], [16.0, 0.0, 2000.0]);
    run(&mut ship, Input { vertical: 1.0, ..FORWARD }, 100);
    let flying = ship.state();
    assert!(flying.position[1] > 3.0, "took off: {flying:?}");
    run(&mut ship, Input::default(), 400);
    assert!(ship.state().position[1] < flying.position[1] - 3.0, "sank: {:?}", ship.state());
}

#[test]
fn a_spinning_ship_does_not_wind_up_and_stops_when_let_go() {
    let mut ship = astern(&[(-2, 90.0), (-3, 90.0)]);
    run(&mut ship, FORWARD, 400);
    let spin = ship.state().spin[1];
    assert!(spin > 0.3 && spin < 1.2, "{spin}");
    run(&mut ship, Input::default(), 100);
    assert!(ship.state().spin[1].abs() < 0.05, "{:?}", ship.state().spin);
}

#[test]
fn a_sideways_engine_at_one_end_helps_to_turn() {
    let mut ship = astern(&[(0, 90.0)]);
    assert!(after(astern(&[(0, 90.0)]), TURN).1.abs() < 0.01, "one engine in the middle cannot turn");
    ship.fit(Module::new(9, ENGINE, [0, 0, 1], Facing::East));
    ship.set_block([0, 0, 4], 1.0);
    ship.fit(Module::new(10, ENGINE, [0, 0, 4], Facing::East));
    ship.rebuild();
    assert!(after(ship, TURN).1 > 0.1);
}

#[test]
fn turning_takes_energy() {
    let spent = |input: Input| {
        let mut ship = astern(&[(-2, 90.0), (2, 90.0)]);
        ship.fit(Module::new(1, Kind::Power { output: 10.0, storage: 1000.0 }, [0, 0, 0], Facing::Up));
        run(&mut ship, input, 1);
        ship.state().energy
    };
    assert!(spent(TURN) < spent(Input::default()));
}

#[test]
fn a_ship_slides_over_ground_of_single_blocks() {
    let mut ship = deck(Environment { gravity: 9.81, drag: 0.1 }, [0.0; 3]);
    ship.fit(Module::new(3, Kind::Engine { thrust: 150.0, ramp: 1.0, power: 1.0 }, [0, 0, -1], Facing::South));
    let mut key = 0;
    for x in -4..=4 {
        for z in -4..60 {
            ship.0.add_terrain(key, [x as f64, -1.0, z as f64], [x as f64 + 1.0, 0.0, z as f64 + 1.0]);
            key += 1;
        }
    }
    run(&mut ship, FORWARD, 60);
    assert!(ship.state().velocity[2] > 10.0, "{:?}", ship.state());
}

#[test]
fn a_hard_landing_is_told_of_and_a_soft_one_is_not() {
    let drop = |height: f64| {
        let mut ship = deck(Environment { gravity: 9.81, drag: 0.0 }, [0.0, height + 1.0, 0.0]);
        for x in -4..8_i32 {
            for z in -4..8_i32 {
                let at = [f64::from(x), 0.0, f64::from(z)];
                ship.0.add_terrain((x + 100) as u64 * 1000 + (z + 100) as u64, at, [at[0] + 1.0, 1.0, at[2] + 1.0]);
            }
        }
        run(&mut ship, Input::default(), 100)
            .into_iter()
            .filter_map(|event| match event {
                Event::Impact { speed, direction } => Some((speed, direction)),
                _ => None,
            })
            .collect::<Vec<_>>()
    };
    assert!(drop(2.0).is_empty());
    let hard = drop(20.0);
    assert!(!hard.is_empty());
    assert!(hard[0].1[1] < -0.9, "hit below: {:?}", hard[0]);
}

#[test]
fn a_ship_reports_what_holds_and_drives_it() {
    let mut ship = deck(EARTH, [0.0, 100.0, 0.0]);
    ship.fit(Module::new(3, LIFTER, [0, 0, 0], Facing::Up));
    ship.fit(Module::new(4, ENGINE, [1, 0, 0], Facing::South));
    let report = ship.0.report(1).unwrap();
    assert_eq!((report.mass, report.lift, report.upright, report.supply), (9.0, 500.0, 500.0, 1000.0));
    assert!(report.drive_one_sided && !report.upright_one_sided);
    ship.set_enabled(3, false);
    ship.fit(Module::new(5, LIFTER, [1, 0, 1], Facing::Up));
    let report = ship.0.report(1).unwrap();
    assert!(report.upright_one_sided);
    assert_eq!(report.lift, 0.0);
}

#[test]
fn energy_from_outside_fills_the_store_and_no_further() {
    let mut world = World::new(Environment { gravity: 0.0, drag: 0.0 });
    add_deck(&mut world, 1, [0.0, 100.0, 0.0]);
    world.fit(1, Module::new(9, Kind::Power { output: 0.0, storage: 100.0 }, [0, 0, 0], Facing::Up));
    let before = world.state(1).unwrap().energy;
    let room = world.report(1).unwrap().storage - before;
    assert_eq!(world.charge(1, 1e12), room);
    assert_eq!(world.charge(1, 1.0), 0.0);
    assert_eq!(world.charge(7, 1.0), 0.0);
}

#[test]
fn energy_is_drawn_whole_or_not_at_all() {
    let mut world = World::new(EARTH);
    assert!(!world.draw(1, 1.0));
    world.add_ship(1, [0.0; 3]);
    world.set_block(1, [0, 0, 0], 1.0);
    world.fit(1, Module::new(1, Kind::Power { output: 0.0, storage: 50.0 }, [0, 0, 0], Facing::Up));
    world.charge(1, 30.0);
    assert!(!world.draw(1, 31.0));
    assert!(world.draw(1, 30.0));
    assert!(!world.draw(1, 1.0));
}

#[test]
fn climbing_and_sinking_go_by_the_strength_to_spare() {
    let air = Environment { gravity: 9.81, drag: 0.5 };
    let flown = |thrust: f64| {
        let mut ship = deck(air, [0.0, 1000.0, 0.0]);
        ship.fit(Module::new(3, Kind::Engine { thrust, ramp: 100.0, power: 1.0 }, [0, 0, 0], Facing::Up));
        ship
    };
    let up = Input { vertical: 1.0, ..Input::default() };
    let down = Input { vertical: -1.0, ..Input::default() };
    let mut strong = flown(2000.0);
    run(&mut strong, up, 200);
    assert!((strong.state().velocity[1] - 40.0).abs() < 1.0, "{:?}", strong.state());
    // Letting go stops it, without falling back fast.
    let top = strong.state().position[1];
    run(&mut strong, Input::default(), 200);
    assert!(strong.state().velocity[1].abs() < 0.2, "{:?}", strong.state());
    assert!(strong.state().position[1] - top < 45.0, "{top} {:?}", strong.state());
    run(&mut strong, down, 200);
    assert!((strong.state().velocity[1] + 40.0).abs() < 1.0, "{:?}", strong.state());
    // A part of an order keeps to the plain rate.
    let mut part = flown(2000.0);
    run(&mut part, Input { vertical: 0.99, ..Input::default() }, 100);
    assert!((part.state().velocity[1] - 4.95).abs() < 0.3, "{:?}", part.state());
    // 9 blocks of mass 1 weigh 88: this one has little to spare.
    let mut weak = flown(110.0);
    run(&mut weak, up, 200);
    assert!((weak.state().velocity[1] - 5.0).abs() < 1.0, "{:?}", weak.state());
}

#[test]
fn strong_engines_reach_the_top_speed_through_the_air() {
    let mut ship = deck(Environment { gravity: 0.0, drag: 0.5 }, [0.0; 3]);
    ship.fit(Module::new(3, Kind::Engine { thrust: 2000.0, ramp: 100.0, power: 1.0 }, [0, 0, -1], Facing::South));
    run(&mut ship, FORWARD, 300);
    assert!((ship.state().velocity[2] - 50.0).abs() < 0.5, "{:?}", ship.state());
}
