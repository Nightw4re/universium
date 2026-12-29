//! The rules of Astra Porta without any game: a port of `core/`, held to the Java behaviour by
//! `scenarios/rules.txt`. Not everything is used by the mod yet.

#![allow(dead_code)]

pub mod address;
pub mod connection;
pub mod energy;
pub mod geometry;
pub mod passage;
pub mod security;
#[cfg(test)]
mod scenarios;
