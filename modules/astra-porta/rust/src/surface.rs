//! The portal surface drawn by the client, for a gate whose opacity, wave speed or ripples are not the default: the
//! server sends what is open, the client lays the surface model over every cell of the opening.

use crate::rules::geometry::{Plane, Pos};

/// The channel the server tells its players over.
pub const CHANNEL: &str = "astraporta:surfaces";

/// One rectangle of one open gate.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Sheet {
    pub plane: Plane,
    pub color: usize,
    /// Percent, 10 to 100.
    pub opacity: u8,
    /// 0 (still) to 3.
    pub speed: u8,
    /// 0 (flat) to 3.
    pub ripples: u8,
    pub emissive: bool,
    pub at: Pos,
    pub width: i32,
    pub height: i32,
}

/// One cell of a sheet at one moment: where the model goes and how much of it shows.
#[derive(Clone, Copy, Debug, PartialEq)]
pub struct Cell {
    pub origin: [f64; 3],
    pub alpha: u8,
}

impl Sheet {
    fn line(&self) -> String {
        let plane = match self.plane {
            Plane::Xy => "xy",
            Plane::Xz => "xz",
            Plane::Yz => "yz",
        };
        format!(
            "{plane} {} {} {} {} {} {} {} {} {} {}\n",
            self.color, self.opacity, self.speed, self.ripples, u8::from(self.emissive),
            self.at.x, self.at.y, self.at.z, self.width, self.height
        )
    }

    fn read(line: &str) -> Option<Sheet> {
        let mut words = line.split(' ');
        let plane = match words.next()? {
            "xy" => Plane::Xy,
            "xz" => Plane::Xz,
            "yz" => Plane::Yz,
            _ => return None,
        };
        let mut number = || words.next()?.parse::<i32>().ok();
        let [color, opacity, speed, ripples, emissive, x, y, z, width, height] =
            [(); 10].map(|()| number());
        let small = |value: Option<i32>, most: i32| value.map(|v| v.clamp(0, most) as u8);
        Some(Sheet {
            plane,
            color: color?.clamp(0, 16) as usize,
            opacity: small(opacity, 100)?,
            speed: small(speed, 3)?,
            ripples: small(ripples, 3)?,
            emissive: emissive? != 0,
            at: Pos::new(x?, y?, z?),
            width: width?.clamp(0, 64),
            height: height?.clamp(0, 64),
        })
    }

    /// The cells at that time, in ticks. Ripples move a cell off the plane and thin it in step.
    pub fn cells(&self, time: f64) -> impl Iterator<Item = Cell> + '_ {
        (0..self.height).flat_map(move |v| (0..self.width).map(move |u| self.cell(u, v, time)))
    }

    fn cell(&self, u: i32, v: i32, time: f64) -> Cell {
        let (du, dv) = match self.plane {
            Plane::Xy => ([1, 0, 0], [0, 1, 0]),
            Plane::Xz => ([1, 0, 0], [0, 0, 1]),
            Plane::Yz => ([0, 0, 1], [0, 1, 0]),
        };
        let normal = match self.plane {
            Plane::Xy => [0.0, 0.0, 1.0],
            Plane::Xz => [0.0, 1.0, 0.0],
            Plane::Yz => [1.0, 0.0, 0.0],
        };
        let phase = f64::from(u) * 1.3 + f64::from(v) * 0.9 + time * 0.05 * f64::from(self.speed);
        let wave = phase.sin() * f64::from(self.ripples);
        let base = [self.at.x, self.at.y, self.at.z];
        let origin =
            [0, 1, 2].map(|i| f64::from(base[i] + du[i] * u + dv[i] * v) + normal[i] * wave * 0.04);
        let alpha = (f64::from(self.opacity) * 2.55 + 12.0 * wave).clamp(0.0, 255.0) as u8;
        Cell { origin, alpha }
    }
}

pub fn write<'a>(sheets: impl IntoIterator<Item = &'a Sheet>) -> Vec<u8> {
    sheets.into_iter().map(Sheet::line).collect::<String>().into_bytes()
}

/// What can be read of it; a sheet that cannot is left out.
pub fn read(bytes: &[u8]) -> Vec<Sheet> {
    String::from_utf8_lossy(bytes).lines().filter_map(Sheet::read).collect()
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn sheets_cross_the_channel_and_ripple() {
        let sheet = Sheet {
            plane: Plane::Yz, color: 3, opacity: 40, speed: 2, ripples: 3, emissive: false,
            at: Pos::new(-5, 70, 9), width: 2, height: 3,
        };
        assert_eq!(read(&write(&[sheet])), [sheet]);
        assert_eq!(read(b"nonsense\nxy 1\n"), []);
        let cells: Vec<Cell> = sheet.cells(0.0).collect();
        assert_eq!(cells.len(), 6);
        assert_eq!(cells[0], Cell { origin: [-5.0, 70.0, 9.0], alpha: 102 });
        assert_eq!(cells[1].origin[1..], [70.0, 10.0]);
        assert_ne!(cells[1].origin[0], -5.0, "off the plane");
        assert_ne!(sheet.cells(10.0).next(), Some(cells[0]), "it moves");
        let flat = Sheet { ripples: 0, ..sheet };
        assert!(flat.cells(33.0).all(|c| c.alpha == 102 && c.origin[0] == -5.0));
    }
}
