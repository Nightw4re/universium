//! Public gate addresses: letters and digits, case does not matter.

pub const ALPHABET: &str = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZ";
pub const LENGTH: usize = 7;

/// The address in its stored form, or none when the input is not one.
pub fn parse(input: &str) -> Option<String> {
    let address = input.trim().to_uppercase();
    (address.chars().count() == LENGTH && address.chars().all(|c| ALPHABET.contains(c))).then_some(address)
}

/// A new address that is not taken; `random` gives a number below its argument.
pub fn generate(mut random: impl FnMut(usize) -> usize, taken: impl Fn(&str) -> bool) -> String {
    loop {
        let address: String = (0..LENGTH).map(|_| ALPHABET.as_bytes()[random(ALPHABET.len())] as char).collect();
        if !taken(&address) {
            return address;
        }
    }
}

/// The parts of an address that is given out in pieces.
pub fn split(address: &str, count: usize) -> Vec<String> {
    let chars: Vec<char> = address.chars().collect();
    assert!(count >= 1 && count <= chars.len(), "cannot split an address into {count} parts");
    (0..count).map(|i| chars[i * chars.len() / count..(i + 1) * chars.len() / count].iter().collect()).collect()
}

/// How a writing hides an address: `reverse` or `shift:N`; anything else leaves it as it is.
pub fn conceal(address: &str, puzzle: &str) -> String {
    if puzzle == "reverse" {
        return address.chars().rev().collect();
    }
    match puzzle.strip_prefix("shift:") {
        Some(n) if (1..=3).contains(&n.len()) && n.bytes().all(|b| b.is_ascii_digit()) => {
            let shift: usize = n.parse().unwrap_or(0);
            address
                .chars()
                .map(|c| match ALPHABET.find(c) {
                    Some(at) => ALPHABET.as_bytes()[(at + shift) % ALPHABET.len()] as char,
                    None => c,
                })
                .collect()
        }
        _ => address.to_string(),
    }
}
