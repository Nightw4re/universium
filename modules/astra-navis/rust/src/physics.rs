//! The first prototype of ship physics: a rigid body of blocks falls on flat ground.
//! One unit is one block. No game types here, so that it runs in plain tests.

use rapier3d::prelude::*;

/// The game runs twenty ticks a second.
pub const TICK: f32 = 1.0 / 20.0;

/// Where the middle of the body is, and how fast it moves.
#[derive(Debug, Clone, Copy, PartialEq)]
pub struct State {
    pub position: [f32; 3],
    pub velocity: [f32; 3],
}

/// Drops a body made of the given blocks from `height` above the ground (at y = 0) and returns
/// its state after `ticks`. A block is given by its place within the body.
pub fn drop_body(blocks: &[[i32; 3]], height: f32, ticks: u32) -> State {
    let mut world = PhysicsWorld::default();
    world.integration_parameters.dt = TICK;
    world.insert(RigidBodyBuilder::fixed(), ColliderBuilder::cuboid(64.0, 0.5, 64.0).translation(Vector::new(0.0, -0.5, 0.0)));

    let body = world.insert_body(RigidBodyBuilder::dynamic().translation(Vector::new(0.0, height, 0.0)));
    for &[x, y, z] in blocks {
        let at = Vector::new(x as f32, y as f32, z as f32);
        world.insert_collider(ColliderBuilder::cuboid(0.5, 0.5, 0.5).translation(at), Some(body));
    }

    for _ in 0..ticks {
        world.step();
    }
    let body = &world.bodies[body];
    State { position: body.translation().into(), velocity: body.linvel().into() }
}

#[cfg(test)]
mod tests {
    use super::*;

    const PAIR: [[i32; 3]; 2] = [[0, 0, 0], [1, 0, 0]];

    #[test]
    fn a_body_falls() {
        let state = drop_body(&PAIR, 10.0, 10);
        assert!(state.position[1] < 10.0 && state.velocity[1] < 0.0, "{state:?}");
    }

    #[test]
    fn a_body_comes_to_rest_on_the_ground() {
        let state = drop_body(&PAIR, 10.0, 200);
        // The middle of a block that lies on the ground is half a block above it.
        assert!((state.position[1] - 0.5).abs() < 0.05, "{state:?}");
        assert!(state.velocity.iter().all(|v| v.abs() < 0.05), "{state:?}");
    }

    #[test]
    fn the_same_start_gives_the_same_result() {
        assert_eq!(drop_body(&PAIR, 10.0, 200), drop_body(&PAIR, 10.0, 200));
    }
}
