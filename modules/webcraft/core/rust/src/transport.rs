//! The `routeTransports` setting: exact paths, each with HTTP, WEBSOCKET or BOTH.

/// The path and mode of `/api/v1/...=MODE`, or `None` when the entry is not written that way.
pub fn entry(entry: &str) -> Option<(&str, &str)> {
    let (path, mode) = entry.split_once('=')?;
    if !matches!(mode, "HTTP" | "WEBSOCKET" | "BOTH") {
        return None;
    }
    let segment = |segment: &str| {
        !segment.is_empty()
            && segment.bytes().all(|b| matches!(b, b'a'..=b'z' | b'0'..=b'9' | b'_' | b'.' | b'-'))
    };
    path.strip_prefix("/api/v1/")?.split('/').all(segment).then_some((path, mode))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn entries() {
        assert_eq!(entry("/api/v1/a/b.c=BOTH"), Some(("/api/v1/a/b.c", "BOTH")));
        for bad in ["/api/v1=HTTP", "/api/v1/=HTTP", "/api/v1/A=HTTP", "/api/v1/a//b=HTTP", "/api/v1/a=INHERIT",
                    "/api/v2/a=HTTP", "/api/v1/a", "/api/v1/a=HTTP=HTTP"] {
            assert_eq!(entry(bad), None, "{bad}");
        }
    }
}
