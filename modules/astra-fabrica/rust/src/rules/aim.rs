//! How a turret is turned. Angles are the game's: degrees, yaw 0 to the south and 90 to the west, pitch downwards.

/// A turret does not tilt further up or down than this.
pub const UP: f32 = -70.0;
pub const DOWN: f32 = 45.0;

pub fn tilt(pitch: f32) -> f32 {
    pitch.clamp(UP, DOWN)
}

/// An arm of the turret at rest, turned: first to the south, then tilted, then to the yaw.
pub fn turn([x, y, z]: [f64; 3], rest: f32, yaw: f32, pitch: f32) -> [f64; 3] {
    let south = about_y(x, y, z, f64::from(rest).to_radians());
    let tilt = f64::from(tilt(pitch)).to_radians();
    about_y(
        south[0],
        south[1] * tilt.cos() - south[2] * tilt.sin(),
        south[1] * tilt.sin() + south[2] * tilt.cos(),
        -f64::from(yaw).to_radians(),
    )
}

fn about_y(x: f64, y: f64, z: f64, angle: f64) -> [f64; 3] {
    [x * angle.cos() + z * angle.sin(), y, z * angle.cos() - x * angle.sin()]
}
