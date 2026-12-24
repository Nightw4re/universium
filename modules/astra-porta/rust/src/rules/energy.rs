//! The energy of a gate and what a connection costs.

/// A 64-bit storage, with amounts that never go below zero.
pub struct EnergyBuffer {
    amount: i64,
    capacity: i64,
}

impl EnergyBuffer {
    pub fn new(capacity: i64) -> Self {
        EnergyBuffer { amount: 0, capacity: capacity.max(0) }
    }

    pub fn amount(&self) -> i64 {
        self.amount
    }

    pub fn capacity(&self) -> i64 {
        self.capacity
    }

    pub fn set(&mut self, value: i64) {
        self.amount = value.max(0);
    }

    /// Refuses a capacity that would lose stored energy.
    pub fn resize(&mut self, value: i64) -> bool {
        if value < self.amount {
            return false;
        }
        self.capacity = value;
        true
    }

    /// The part that fitted.
    pub fn add(&mut self, energy: i64) -> i64 {
        let added = energy.clamp(0, (self.capacity - self.amount).max(0));
        self.amount += added;
        added
    }

    /// Takes all of it or nothing.
    pub fn take(&mut self, energy: i64) -> bool {
        if energy < 0 || energy > self.amount {
            return false;
        }
        self.amount -= energy;
        true
    }
}

/// Spreads an amount over equal steps without losing the remainder of the division.
#[derive(Default)]
pub struct Meter {
    rest: i64,
}

impl Meter {
    pub fn step(&mut self, amount: i64, numerator: i64, denominator: i64) -> i64 {
        let product = amount.checked_mul(numerator).filter(|p| (0..=i64::MAX / 2).contains(p));
        let total = self.rest.saturating_add(product.unwrap_or(i64::MAX / 2));
        self.rest = total % denominator;
        total / denominator
    }
}

#[derive(Clone, Copy)]
pub struct Costs {
    pub base: i64,
    pub per_block: i64,
    pub per_dimension_unit: i64,
    pub between_galaxies: i64,
    pub size_weight: f64,
    pub upkeep_seconds: i64,
}

/// Where a dimension lies in the virtual universe.
pub struct Point<'a> {
    pub galaxy: &'a str,
    pub at: [f64; 3],
}

impl Default for Costs {
    fn default() -> Self {
        Costs {
            base: 2_000_000,
            per_block: 100,
            per_dimension_unit: 1_000_000,
            between_galaxies: 1_000_000_000,
            size_weight: 0.02,
            upkeep_seconds: 20,
        }
    }
}

impl Costs {
    pub fn same_dimension(&self, blocks: f64, area: usize, efficiency: i32) -> i64 {
        self.adjust(self.base as f64 + blocks * self.per_block as f64, area, efficiency)
    }

    pub fn between_dimensions(&self, from: &Point, to: &Point, area: usize, efficiency: i32) -> i64 {
        let units = from.at.iter().zip(to.at).map(|(a, b)| (a - b) * (a - b)).sum::<f64>().sqrt();
        let galaxy = if from.galaxy == to.galaxy { 0 } else { self.between_galaxies };
        let cost = self.base as f64 + units * self.per_dimension_unit as f64 + galaxy as f64;
        self.adjust(cost, area, efficiency)
    }

    pub fn upkeep_per_second(&self, activation: i64) -> i64 {
        (activation / self.upkeep_seconds.max(1)).max(1)
    }

    fn adjust(&self, cost: f64, area: usize, efficiency: i32) -> i64 {
        let size = 1.0 + self.size_weight * (area as f64).sqrt();
        let saved = 1.0 - f64::from(efficiency.clamp(0, 50)) / 100.0;
        // The cast saturates: a cost beyond the range of i64 is one that no storage can pay.
        ((cost * size * saved).round() as i64).max(1)
    }
}
