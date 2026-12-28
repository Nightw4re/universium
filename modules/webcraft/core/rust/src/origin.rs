//! Which browser origins may open a WebSocket.

use std::net::{Ipv4Addr, Ipv6Addr};

/// `http(s)://host[:port]` with the scheme and host in lower case and the default port left out,
/// or `None` for anything with a path, query, fragment, user or a host that is not one.
pub fn canonical(value: &str) -> Option<String> {
    let (scheme, authority) = value.split_once("://")?;
    let scheme = scheme.to_ascii_lowercase();
    let default_port = match scheme.as_str() {
        "http" => 80,
        "https" => 443,
        _ => return None,
    };
    let (host, port) = if authority.starts_with('[') {
        let end = authority.find(']')?;
        authority[1..end].parse::<Ipv6Addr>().ok()?;
        let rest = &authority[end + 1..];
        let port = if rest.is_empty() { "" } else { rest.strip_prefix(':')? };
        (&authority[..=end], port)
    } else {
        let (host, port) = authority.split_once(':').unwrap_or((authority, ""));
        if !is_host(host) {
            return None;
        }
        (host, port)
    };
    let port: u32 = if port.is_empty() {
        default_port
    } else {
        if !port.bytes().all(|b| b.is_ascii_digit()) {
            return None;
        }
        port.parse().ok()?
    };
    if port == 0 || port > 65535 {
        return None;
    }
    let host = host.to_ascii_lowercase();
    Some(if port == default_port {
        format!("{scheme}://{host}")
    } else {
        format!("{scheme}://{host}:{port}")
    })
}

/// An IPv4 address, or a DNS name whose last label starts with a letter.
fn is_host(host: &str) -> bool {
    if host.parse::<Ipv4Addr>().is_ok() {
        return true;
    }
    let name = host.strip_suffix('.').unwrap_or(host);
    let label = |label: &str| {
        let bytes = label.as_bytes();
        !bytes.is_empty()
            && bytes.iter().all(|b| b.is_ascii_alphanumeric() || *b == b'-')
            && bytes[0] != b'-'
            && bytes[bytes.len() - 1] != b'-'
    };
    name.split('.').all(label)
        && name.rsplit('.').next().is_some_and(|top| top.starts_with(|c: char| c.is_ascii_alphabetic()))
}

/// A request without an Origin is not from a browser. Otherwise the one origin has to be configured, or be
/// the plain HTTP origin of the one host the request was sent to.
pub fn permits(configured: &[&str], origins: &[&str], hosts: &[&str]) -> bool {
    match origins {
        [] => true,
        [origin] => match canonical(origin) {
            Some(origin) => {
                configured.contains(&origin.as_str())
                    || matches!(hosts, [host] if canonical(&format!("http://{host}")) == Some(origin.clone()))
            }
            None => false,
        },
        _ => false,
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn canonical_origins() {
        assert_eq!(canonical("HTTPS://Example.ORG:443").as_deref(), Some("https://example.org"));
        assert_eq!(canonical("http://[::1]:8080").as_deref(), Some("http://[::1]:8080"));
        assert_eq!(canonical("http://10.0.0.1:080").as_deref(), Some("http://10.0.0.1"));
        for bad in ["ftp://a.b", "http://a.b/", "http://a.b?q", "http://u@a.b", "http://a_b.c", "http://999.1.1.1",
                    "http://a.b:0", "http://a.b:70000", "http://", "a.b", "http://-a.b"] {
            assert_eq!(canonical(bad), None, "{bad}");
        }
    }

    #[test]
    fn permitted() {
        assert!(permits(&[], &[], &[]));
        assert!(permits(&[], &["http://h:81"], &["h:81"]));
        assert!(permits(&["https://front.example"], &["https://front.example"], &["h"]));
        assert!(!permits(&[], &["https://h"], &["h"]));
        assert!(!permits(&[], &["http://h", "http://h"], &["h"]));
    }
}
