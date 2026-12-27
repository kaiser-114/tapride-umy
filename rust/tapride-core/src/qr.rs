pub const TOKEN_ALPHABET: &[u8] = b"ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

pub fn format_qr_token_input(raw: &str) -> String {
    let clean: String = raw
        .chars()
        .filter(|c| c.is_ascii_alphanumeric())
        .map(|c| c.to_ascii_uppercase())
        .take(6)
        .collect();

    if clean.len() <= 2 {
        clean
    } else {
        format!("{}-{}", &clean[..2], &clean[2..])
    }
}

pub fn extract_token_from_scan(raw_scan: &str) -> String {
    let trimmed = raw_scan.trim();
    let without_prefix = if let Some(rest) = strip_tapride_prefix(trimmed) {
        rest
    } else {
        trimmed
    };
    format_qr_token_input(without_prefix)
}

fn strip_tapride_prefix(input: &str) -> Option<&str> {
    let bytes = input.as_bytes();
    let target = b"tapride";
    if bytes.len() < target.len() {
        return None;
    }
    if !bytes[..target.len()].eq_ignore_ascii_case(target) {
        return None;
    }
    let mut idx = target.len();
    while idx < bytes.len() && bytes[idx].is_ascii_whitespace() {
        idx += 1;
    }
    if idx >= bytes.len() || bytes[idx] != b':' {
        return None;
    }
    idx += 1;
    while idx < bytes.len() && bytes[idx].is_ascii_whitespace() {
        idx += 1;
    }
    Some(&input[idx..])
}

pub fn build_qr_payload(_station_id: &str, token: &str) -> String {
    let formatted = format_qr_token_input(token);
    format!("TAPRIDE:{formatted}")
}

pub fn generate_random_token(station_code: &str, seed_counter: u64, now_ms: i64) -> String {
    let prefix = {
        let trimmed = station_code.trim().to_ascii_uppercase();
        if trimmed.is_empty() {
            "P1".to_string()
        } else {
            trimmed
        }
    };

    let mut x = (now_ms as u64)
        .wrapping_mul(0x9E37_79B9_7F4A_7C15)
        .wrapping_add(seed_counter.wrapping_mul(0xBF58_476D_1CE4_E5B9))
        ^ 0x517C_C1B7_2722_0A95;
    if x == 0 {
        x = 0xA5A5_5A5A_1234_5678;
    }

    let mut suffix = String::with_capacity(4);
    for _ in 0..4 {
        x ^= x << 13;
        x ^= x >> 7;
        x ^= x << 17;
        let idx = (x as usize) % TOKEN_ALPHABET.len();
        suffix.push(TOKEN_ALPHABET[idx] as char);
    }

    format!("{prefix}-{suffix}")
}
