//! What Java calls; the calling convention is the one of WebCraft Core's module.

use std::cell::RefCell;

use webcraft_essentials_rules::accounts::{Accounts, Issue, Player, Redemption};
use webcraft_essentials_rules::{attribution, text as rules};

thread_local! {
    /// The codes of the one `AccountLinks` that owns this instance.
    static ACCOUNTS: RefCell<Accounts> = RefCell::new(Accounts::default());
}

#[unsafe(no_mangle)]
pub extern "C" fn we_alloc(length: u32) -> u32 {
    Box::into_raw(vec![0u8; length as usize].into_boxed_slice()) as *mut u8 as u32
}

/// # Safety
/// `address` and `length` are a buffer from `we_alloc` or an answer of this module, freed once.
#[unsafe(no_mangle)]
pub unsafe extern "C" fn we_free(address: u32, length: u32) {
    let slice = std::ptr::slice_from_raw_parts_mut(address as *mut u8, length as usize);
    drop(unsafe { Box::from_raw(slice) });
}

fn read<'a>(address: u32, length: u32) -> &'a [u8] {
    // Java wrote exactly these bytes into a buffer it got from we_alloc.
    unsafe { std::slice::from_raw_parts(address as *const u8, length as usize) }
}

fn arguments<'a>(address: u32, length: u32) -> Vec<&'a [u8]> {
    let mut rest = read(address, length);
    let mut arguments = Vec::new();
    while rest.len() >= 4 {
        let (size, tail) = rest.split_at(4);
        let size = (u32::from_le_bytes([size[0], size[1], size[2], size[3]]) as usize).min(tail.len());
        arguments.push(&tail[..size]);
        rest = &tail[size..];
    }
    arguments
}

fn text(bytes: &[u8]) -> &str {
    std::str::from_utf8(bytes).unwrap_or("")
}

fn answer(bytes: Vec<u8>) -> u64 {
    let length = bytes.len() as u64;
    let address = Box::into_raw(bytes.into_boxed_slice()) as *mut u8 as u32;
    (u64::from(address) << 32) | length
}

fn id(bytes: &[u8]) -> [u8; 16] {
    let mut id = [0; 16];
    id.iter_mut().zip(bytes).for_each(|(to, from)| *to = *from);
    id
}

/// Arguments: player id, name, the new code. 0 issued, 1 full, 2 the code is taken.
#[unsafe(no_mangle)]
pub extern "C" fn we_issue(address: u32, length: u32, now: i64, capacity: i32) -> i32 {
    let [uuid, name, code] = arguments(address, length)[..] else { return 1 };
    let player = Player { uuid: id(uuid), name: text(name).to_owned() };
    ACCOUNTS.with_borrow_mut(|accounts| {
        match accounts.issue(now, capacity.max(0) as usize, player, text(code)) {
            Issue::Issued => 0,
            Issue::Full => 1,
            Issue::Taken => 2,
        }
    })
}

/// Arguments: code, attempt id. The first byte: 0 redeemed (player id and name follow), 1 invalid code,
/// 2 attempt conflict, 3 rate limited.
#[unsafe(no_mangle)]
pub extern "C" fn we_redeem(address: u32, length: u32, now: i64) -> u64 {
    let [code, attempt] = arguments(address, length)[..] else { return answer(vec![1]) };
    answer(match ACCOUNTS.with_borrow_mut(|accounts| accounts.redeem(now, text(code), id(attempt))) {
        Redemption::Redeemed(player) => [&[0][..], &player.uuid, player.name.as_bytes()].concat(),
        Redemption::InvalidCode => vec![1],
        Redemption::AttemptConflict => vec![2],
        Redemption::RateLimited => vec![3],
    })
}

#[unsafe(no_mangle)]
pub extern "C" fn we_value(address: u32, length: u32) -> i32 {
    i32::from(attribution::value(text(read(address, length))))
}

#[unsafe(no_mangle)]
pub extern "C" fn we_project_email(address: u32, length: u32) -> i32 {
    i32::from(attribution::project_email(text(read(address, length))))
}

#[unsafe(no_mangle)]
pub extern "C" fn we_project_url(address: u32, length: u32) -> i32 {
    i32::from(attribution::project_url(text(read(address, length))))
}

/// Arguments: place and text, in turn. 0 missing, 1 ambiguous, 2 declared, 3 multiple, 4 conflicting.
#[unsafe(no_mangle)]
pub extern "C" fn we_license(address: u32, length: u32, ambiguous_notice: i32) -> i32 {
    let said = arguments(address, length);
    let declarations: Vec<(&str, &str)> = said.chunks_exact(2).map(|pair| (text(pair[0]), text(pair[1]))).collect();
    attribution::license(&declarations, ambiguous_notice != 0) as i32
}

/// The modpack name or version to publish, or nothing.
#[unsafe(no_mangle)]
pub extern "C" fn we_identity(address: u32, length: u32) -> u64 {
    answer(rules::identity(text(read(address, length))).unwrap_or_default().as_bytes().to_vec())
}
