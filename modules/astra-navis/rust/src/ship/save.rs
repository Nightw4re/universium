//! A ship as bytes, so that it survives a restart. Little endian, and the version comes first.

use super::modules::{Facing, Kind, Module};

pub const VERSION: u32 = 1;
const MAGIC: [u8; 4] = *b"ANSH";

#[derive(Default)]
pub struct Writer(pub Vec<u8>);

impl Writer {
    pub fn start() -> Self {
        let mut writer = Writer(MAGIC.to_vec());
        writer.u32(VERSION);
        writer
    }

    pub fn u32(&mut self, v: u32) {
        self.0.extend(v.to_le_bytes());
    }

    pub fn i32(&mut self, v: i32) {
        self.0.extend(v.to_le_bytes());
    }

    pub fn f64(&mut self, v: f64) {
        self.0.extend(v.to_le_bytes());
    }

    pub fn module(&mut self, module: &Module) {
        let (kind, params) = module.kind.parts();
        self.u32(module.id);
        self.u32(kind);
        self.u32(params.len() as u32);
        params.iter().for_each(|&p| self.f64(p));
        module.at.iter().for_each(|&v| self.i32(v));
        self.u32(module.facing as u32);
        self.u32(u32::from(module.enabled));
    }
}

pub struct Reader<'a>(&'a [u8]);

impl<'a> Reader<'a> {
    /// `None` for anything that is not a ship of a version this code reads.
    pub fn start(bytes: &'a [u8]) -> Option<Self> {
        let mut reader = Reader(bytes.strip_prefix(&MAGIC)?);
        (reader.u32()? == VERSION).then_some(reader)
    }

    fn take<const N: usize>(&mut self) -> Option<[u8; N]> {
        let (head, rest) = self.0.split_first_chunk::<N>()?;
        self.0 = rest;
        Some(*head)
    }

    pub fn u32(&mut self) -> Option<u32> {
        self.take().map(u32::from_le_bytes)
    }

    pub fn i32(&mut self) -> Option<i32> {
        self.take().map(i32::from_le_bytes)
    }

    pub fn f64(&mut self) -> Option<f64> {
        self.take().map(f64::from_le_bytes).filter(|v| v.is_finite())
    }

    pub fn array<const N: usize>(&mut self) -> Option<[f64; N]> {
        let mut out = [0.0; N];
        for v in &mut out {
            *v = self.f64()?;
        }
        Some(out)
    }

    pub fn module(&mut self) -> Option<Module> {
        let (id, kind, count) = (self.u32()?, self.u32()?, self.u32()?);
        if count > 16 {
            return None;
        }
        let params: Option<Vec<f64>> = (0..count).map(|_| self.f64()).collect();
        let at = [self.i32()?, self.i32()?, self.i32()?];
        let facing = Facing::from_index(self.u32()?)?;
        let mut module = Module::new(id, Kind::from_parts(kind, &params?)?, at, facing);
        module.enabled = self.u32()? != 0;
        Some(module)
    }

    pub fn done(&self) -> bool {
        self.0.is_empty()
    }
}
