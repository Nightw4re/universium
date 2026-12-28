//! Where a shield meets a ship: the points of its outside, and who crosses the ball around it.

/// Corners of the blocks on the outside: all that stick out, and one every few blocks of the rest.
pub fn outside(cells: &[[i32; 3]]) -> Vec<[i32; 3]> {
    let mut corners = Vec::with_capacity(cells.len() * 8);
    for &[x, y, z] in cells {
        for corner in 0..8 {
            corners.push([x + (corner & 1), y + (corner >> 1 & 1), z + (corner >> 2)]);
        }
    }
    corners.sort_unstable();
    corners
        .chunk_by(|a, b| a == b)
        .filter(|same| same.len() == 1 || same.len() < 8 && (same[0].iter().sum::<i32>()).rem_euclid(3) == 0)
        .map(|same| same[0])
        .collect()
}

/// Whether a step from `last` to `now` goes through the ball, `inwards` and `outwards` saying which ways count. A jump
/// that long is a teleport, not a walk.
pub fn crossed(last: [f64; 3], now: [f64; 3], middle: [f64; 3], radius: f64, inwards: bool, outwards: bool) -> bool {
    let square = |a: [f64; 3], b: [f64; 3]| (0..3).map(|i| (a[i] - b[i]) * (a[i] - b[i])).sum::<f64>();
    if square(last, now) > 64.0 {
        return false;
    }
    let was = square(last, middle) < radius * radius;
    let is = square(now, middle) < radius * radius;
    was != is && if is { inwards } else { outwards }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn a_lone_block_has_its_eight_corners() {
        assert_eq!(outside(&[[0, 0, 0]]).len(), 8);
    }

    #[test]
    fn the_inside_of_a_cube_is_left_out() {
        let cells: Vec<_> = (0..27).map(|i| [i % 3, i / 3 % 3, i / 9]).collect();
        let points = outside(&cells);
        // The eight corners of the cube belong to one block each.
        assert!(points.contains(&[0, 0, 0]) && points.contains(&[3, 3, 3]));
        assert!(!points.contains(&[1, 1, 1]));
    }

    #[test]
    fn crossing_counts_only_the_ways_asked_and_no_teleports() {
        let middle = [0.0; 3];
        assert!(crossed([6.0, 0.0, 0.0], [3.0, 0.0, 0.0], middle, 5.0, true, false));
        assert!(!crossed([3.0, 0.0, 0.0], [6.0, 0.0, 0.0], middle, 5.0, true, false));
        assert!(!crossed([20.0, 0.0, 0.0], [3.0, 0.0, 0.0], middle, 5.0, true, true));
    }
}
