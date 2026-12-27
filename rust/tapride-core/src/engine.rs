use crate::models::{
    AccountRole, ActionRequest, ActionResponse, ActiveLoan, BikeStatus, DamageTicket,
    ImplementationPhase, LoanStatus, OfficerGrant, OfficerGrantStatus, QrTokenEntry, Station,
    StudentStatus, TapRideState, TicketStatus, TripHistory, TripResult, UserAccount,
};
use crate::qr::{extract_token_from_scan, generate_random_token};
use crate::seed::create_initial_state;

const WIB_OFFSET_SECS: i64 = 7 * 3600;

fn fail(state: TapRideState, message: impl Into<String>, code: &str) -> ActionResponse {
    ActionResponse {
        ok: false,
        message: message.into(),
        code: code.to_string(),
        state,
    }
}

fn succeed(state: TapRideState, message: impl Into<String>, code: &str) -> ActionResponse {
    ActionResponse {
        ok: true,
        message: message.into(),
        code: code.to_string(),
        state,
    }
}

fn is_valid_student_umy_email(email: &str) -> bool {
    let normalized = email.trim().to_ascii_lowercase();
    if let Some((local, domain)) = normalized.split_once('@') {
        !local.is_empty()
            && !local.chars().any(char::is_whitespace)
            && !domain.contains('@')
            && domain == "mail.umy.ac.id"
    } else {
        false
    }
}

fn is_valid_staff_umy_email(email: &str) -> bool {
    let normalized = email.trim().to_ascii_lowercase();
    if let Some((local, domain)) = normalized.split_once('@') {
        !local.is_empty()
            && !local.chars().any(char::is_whitespace)
            && !domain.contains('@')
            && (domain == "umy.ac.id" || domain == "mail.umy.ac.id")
    } else {
        false
    }
}

fn civil_from_days(days: i64) -> (i64, u32, u32) {
    // Howard Hinnant's civil-from-days algorithm
    let z = days + 719_468;
    let era = if z >= 0 { z } else { z - 146_096 } / 146_097;
    let doe = (z - era * 146_097) as u64;
    let yoe = (doe - doe / 1460 + doe / 36_524 - doe / 146_096) / 365;
    let y = yoe as i64 + era * 400;
    let doy = doe - (365 * yoe + yoe / 4 - yoe / 100);
    let mp = (5 * doy + 2) / 153;
    let d = doy - (153 * mp + 2) / 5 + 1;
    let m = if mp < 10 { mp + 3 } else { mp - 9 };
    let year = if m <= 2 { y + 1 } else { y };
    (year, m as u32, d as u32)
}

fn wib_components(now_ms: i64) -> (i64, u32, u32, u32, u32, u32) {
    let secs = now_ms.div_euclid(1000) + WIB_OFFSET_SECS;
    let days = secs.div_euclid(86_400);
    let sod = secs.rem_euclid(86_400) as u32;
    let hour = sod / 3600;
    let minute = (sod % 3600) / 60;
    let second = sod % 60;
    let (year, month, day) = civil_from_days(days);
    (year, month, day, hour, minute, second)
}

fn format_clock(now_ms: i64) -> String {
    let (_, _, _, h, m, s) = wib_components(now_ms);
    format!("{h:02}:{m:02}:{s:02} WIB")
}

fn format_hhmm(now_ms: i64) -> String {
    let (_, _, _, h, m, _) = wib_components(now_ms);
    format!("{h:02}:{m:02} WIB")
}

fn format_datestamp(now_ms: i64) -> String {
    let (y, mo, d, h, m, s) = wib_components(now_ms);
    format!("{y:04}-{mo:02}-{d:02} {h:02}:{m:02}:{s:02} WIB")
}

fn format_duration(started_at: &str, now_ms: i64) -> String {
    let time_part = started_at.split_whitespace().next().unwrap_or("");
    let parts: Vec<&str> = time_part.split(':').collect();
    if parts.len() != 3 {
        return "1 mnt".to_string();
    }
    let (Ok(sh), Ok(sm), Ok(ss)) = (
        parts[0].parse::<i64>(),
        parts[1].parse::<i64>(),
        parts[2].parse::<i64>(),
    ) else {
        return "1 mnt".to_string();
    };
    let (_, _, _, nh, nm, ns) = wib_components(now_ms);
    let start_secs = sh * 3600 + sm * 60 + ss;
    let now_secs = nh as i64 * 3600 + nm as i64 * 60 + ns as i64;
    let diff = (now_secs - start_secs).max(1);
    if diff < 60 {
        format!("{diff} dtk")
    } else {
        format!("{} mnt", (diff + 30) / 60)
    }
}

fn visible_stations(state: &TapRideState) -> Vec<Station> {
    if state.phase == ImplementationPhase::Pilot {
        state.stations.iter().filter(|s| s.pilot).cloned().collect()
    } else {
        state.stations.clone()
    }
}

fn find_station<'a>(state: &'a TapRideState, station_id: &str) -> Option<&'a Station> {
    state.stations.iter().find(|s| s.id == station_id)
}

fn current_account(state: &TapRideState) -> Option<&UserAccount> {
    let id = state.current_account_id.as_deref()?;
    state.accounts.iter().find(|a| a.id == id)
}

fn current_student_active_loan<'a>(
    state: &'a TapRideState,
    account: &UserAccount,
) -> Option<&'a ActiveLoan> {
    state
        .active_loans
        .iter()
        .find(|l| l.student_id == account.id || l.nim == account.nim)
}

fn build_distinct_token(
    station_code: &str,
    previous: Option<&str>,
    seed_base: u64,
    now_ms: i64,
) -> String {
    for attempt in 0..40_u64 {
        let candidate = generate_random_token(station_code, seed_base.wrapping_add(attempt * 31), now_ms);
        if previous != Some(candidate.as_str()) {
            return candidate;
        }
    }
    let prefix = if station_code.trim().is_empty() {
        "P1".to_string()
    } else {
        station_code.trim().to_ascii_uppercase()
    };
    for suffix in ["AAAA", "AAAB", "AABA", "ABAA"] {
        let candidate = format!("{prefix}-{suffix}");
        if previous != Some(candidate.as_str()) {
            return candidate;
        }
    }
    format!("{prefix}-AAAA")
}

fn station_prefix(state: &TapRideState, station_id: &str) -> String {
    if let Some(s) = find_station(state, station_id) {
        return s.code.clone();
    }
    if let Some(entry) = state.qr_tokens.get(station_id) {
        if let Some((prefix, _)) = entry.token.split_once('-') {
            return prefix.to_string();
        }
    }
    "P1".to_string()
}

fn rotate_single_qr(state: &mut TapRideState, station_id: &str, consumed: bool, now_ms: i64) {
    let prefix = station_prefix(state, station_id);
    let previous = state.qr_tokens.get(station_id).cloned();
    let prev_used = previous.as_ref().map_or(0, |e| e.used_count);
    let seed_base = (state.updated_at as u64)
        .wrapping_add(prev_used as u64 * 17)
        .wrapping_add(station_id.bytes().fold(0_u64, |acc, b| acc.wrapping_mul(33).wrapping_add(b as u64)));
    let token = build_distinct_token(
        &prefix,
        previous.as_ref().map(|e| e.token.as_str()),
        seed_base,
        now_ms,
    );
    state.qr_tokens.insert(
        station_id.to_string(),
        QrTokenEntry {
            token,
            used_count: prev_used + if consumed { 1 } else { 0 },
        },
    );
}

fn max_suffix(ids: impl Iterator<Item = String>, prefix: &str) -> u32 {
    let mut highest = 0_u32;
    for id in ids {
        if let Some(rest) = id.strip_prefix(prefix) {
            if let Ok(n) = rest.parse::<u32>() {
                if n > highest {
                    highest = n;
                }
            }
        }
    }
    highest
}

fn next_trip_id(state: &TapRideState) -> String {
    let all = state
        .active_loans
        .iter()
        .map(|l| l.id.clone())
        .chain(state.history.iter().map(|h| h.id.clone()));
    format!("TRX-{}", max_suffix(all, "TRX-") + 1)
}

fn next_ticket_id(state: &TapRideState) -> String {
    let next = max_suffix(state.damage_tickets.iter().map(|t| t.id.clone()), "TK-") + 1;
    format!("TK-{next:02}")
}

fn next_student_id(state: &TapRideState) -> String {
    let next = max_suffix(state.accounts.iter().map(|a| a.id.clone()), "m") + 1;
    format!("m{next}")
}

fn next_officer_id(state: &TapRideState, now_ms: i64) -> String {
    let idx = state.accounts.len() + 1;
    format!("off-{idx}-{}", (now_ms.unsigned_abs() % 10_000))
}

fn empty_grant_with_device(device_id: String, device_name: String) -> OfficerGrant {
    OfficerGrant {
        status: OfficerGrantStatus::None,
        station_id: None,
        device_id,
        device_name,
        requested_at: None,
        granted_by: None,
        granted_at: None,
        revoked_at: None,
        note: None,
    }
}

fn require_admin(state: &TapRideState) -> Result<String, &'static str> {
    match current_account(state) {
        Some(acc) if acc.role == AccountRole::Admin => Ok(acc.name.clone()),
        _ => Err("ADMIN_ONLY"),
    }
}

fn build_history_entry(
    state: &TapRideState,
    loan: &ActiveLoan,
    to_station: &Station,
    returned_at: String,
    duration: String,
    return_method: String,
    token_used: String,
    verified_by: String,
    note: String,
    result: TripResult,
    route_override: Option<String>,
) -> TripHistory {
    let from_short = find_station(state, &loan.from_station)
        .map(|s| s.short_name.clone())
        .unwrap_or_else(|| loan.from_station.clone());
    let route = route_override.unwrap_or_else(|| format!("{from_short} → {}", to_station.short_name));
    TripHistory {
        id: loan.id.clone(),
        student_id: loan.student_id.clone(),
        student_name: loan.student_name.clone(),
        nim: loan.nim.clone(),
        email: loan.email.clone(),
        bike_id: loan.bike_id.clone(),
        from_station: loan.from_station.clone(),
        to_station: to_station.id.clone(),
        route,
        started_at: loan.started_at.clone(),
        returned_at,
        duration,
        borrow_method: if loan.borrow_method.is_empty() {
            "QR Dinamis Pos".to_string()
        } else {
            loan.borrow_method.clone()
        },
        return_method,
        token_used,
        verified_by,
        note,
        result,
        damage_reported: false,
    }
}

pub fn dispatch(mut state: TapRideState, action: ActionRequest, now_ms: i64) -> ActionResponse {
    match action {
        ActionRequest::LoginEmail {
            name,
            nim,
            email,
            device_id,
            device_name,
        } => {
            let trimmed_name = name.trim().to_string();
            let trimmed_nim = nim.trim().to_string();
            let normalized_email = email.trim().to_ascii_lowercase();
            let clean_device_id = if device_id.trim().is_empty() {
                "AND-DEV-01".to_string()
            } else {
                device_id.trim().to_string()
            };
            let clean_device_name = if device_name.trim().is_empty() {
                "Perangkat Android".to_string()
            } else {
                device_name.trim().to_string()
            };

            if !is_valid_staff_umy_email(&normalized_email) {
                return fail(
                    state,
                    "Gunakan email kampus resmi @mail.umy.ac.id atau @umy.ac.id.",
                    "INVALID_EMAIL",
                );
            }

            if let Some(existing_idx) = state
                .accounts
                .iter()
                .position(|a| a.email.eq_ignore_ascii_case(&normalized_email))
            {
                let acc_id = state.accounts[existing_idx].id.clone();
                let acc_name = state.accounts[existing_idx].name.clone();
                let acc_role = state.accounts[existing_idx].role;
                if acc_role == AccountRole::Officer
                    && state.accounts[existing_idx].officer_grant.device_id.is_empty()
                {
                    state.accounts[existing_idx].officer_grant.device_id = clean_device_id;
                    state.accounts[existing_idx].officer_grant.device_name = clean_device_name;
                }
                if acc_role == AccountRole::Officer
                    && state.accounts[existing_idx].officer_grant.status == OfficerGrantStatus::Active
                {
                    if let Some(st_id) = state.accounts[existing_idx].officer_grant.station_id.clone() {
                        state.active_station_id = st_id;
                    }
                }
                state.current_account_id = Some(acc_id);
                state.scanned_station_id = None;
                state.scanned_token = None;
                state.updated_at = now_ms;
                let code = match acc_role {
                    AccountRole::Admin => "LOGGED_IN_ADMIN",
                    AccountRole::Officer => "LOGGED_IN_OFFICER",
                    AccountRole::Student => "LOGGED_IN",
                };
                return succeed(state, format!("Masuk sebagai {acc_name}"), code);
            }

            if trimmed_name.is_empty() {
                return fail(state, "Nama lengkap wajib diisi.", "MISSING_FIELDS");
            }

            if is_valid_student_umy_email(&normalized_email) {
                if trimmed_nim.is_empty() {
                    return fail(
                        state,
                        "NIM wajib diisi untuk akun mahasiswa baru.",
                        "MISSING_FIELDS",
                    );
                }
                let new_id = next_student_id(&state);
                state.accounts.push(UserAccount {
                    id: new_id.clone(),
                    name: trimmed_name.clone(),
                    nim: trimmed_nim,
                    email: normalized_email,
                    role: AccountRole::Student,
                    student_status: StudentStatus::Aktif,
                    officer_grant: empty_grant_with_device(clean_device_id, clean_device_name),
                });
                state.current_account_id = Some(new_id);
                state.scanned_station_id = None;
                state.scanned_token = None;
                state.updated_at = now_ms;
                return succeed(
                    state,
                    format!("Akun mahasiswa {trimmed_name} berhasil dibuat dan masuk"),
                    "LOGGED_IN",
                );
            }

            // New @umy.ac.id staff email defaults to ungranted Officer until Admin approves
            let new_id = next_officer_id(&state, now_ms);
            state.accounts.push(UserAccount {
                id: new_id.clone(),
                name: trimmed_name.clone(),
                nim: if trimmed_nim.is_empty() {
                    "STF-NEW".to_string()
                } else {
                    trimmed_nim
                },
                email: normalized_email,
                role: AccountRole::Officer,
                student_status: StudentStatus::Aktif,
                officer_grant: empty_grant_with_device(clean_device_id, clean_device_name),
            });
            state.current_account_id = Some(new_id);
            state.scanned_station_id = None;
            state.scanned_token = None;
            state.updated_at = now_ms;
            succeed(
                state,
                format!("Masuk sebagai {trimmed_name}. Perangkat belum di-grant Admin Web."),
                "LOGGED_IN_OFFICER",
            )
        }

        ActionRequest::LoginPreset {
            account_id,
            device_id,
            device_name,
        } => {
            let Some(idx) = state.accounts.iter().position(|a| a.id == account_id) else {
                return fail(state, "Akun tidak ditemukan.", "ACCOUNT_NOT_FOUND");
            };
            let role = state.accounts[idx].role;
            let name = state.accounts[idx].name.clone();
            if !device_id.trim().is_empty()
                && state.accounts[idx].officer_grant.device_id.is_empty()
            {
                state.accounts[idx].officer_grant.device_id = device_id.trim().to_string();
                state.accounts[idx].officer_grant.device_name = device_name.trim().to_string();
            }
            if role == AccountRole::Officer
                && state.accounts[idx].officer_grant.status == OfficerGrantStatus::Active
            {
                if let Some(st_id) = state.accounts[idx].officer_grant.station_id.clone() {
                    state.active_station_id = st_id;
                }
            }
            state.current_account_id = Some(account_id);
            state.scanned_station_id = None;
            state.scanned_token = None;
            state.updated_at = now_ms;
            succeed(state, format!("Masuk sebagai {name}"), "LOGGED_IN")
        }

        ActionRequest::Logout => {
            state.current_account_id = None;
            state.scanned_station_id = None;
            state.scanned_token = None;
            state.updated_at = now_ms;
            succeed(state, "Berhasil keluar dari akun.", "LOGGED_OUT")
        }

        ActionRequest::RequestOfficerAccess {
            station_id,
            device_id,
            device_name,
        } => {
            let Some(account_id) = state.current_account_id.clone() else {
                return fail(state, "Silakan masuk terlebih dahulu.", "LOGGED_OUT");
            };
            let Some(station) = find_station(&state, &station_id).cloned() else {
                return fail(state, "Pos penjaga tidak ditemukan.", "STATION_NOT_FOUND");
            };
            let Some(idx) = state.accounts.iter().position(|a| a.id == account_id) else {
                return fail(state, "Akun tidak ditemukan.", "ACCOUNT_NOT_FOUND");
            };
            if state.accounts[idx].role == AccountRole::Officer
                && state.accounts[idx].officer_grant.status == OfficerGrantStatus::Active
            {
                return fail(
                    state,
                    "Perangkat ini sudah memiliki grant aktif sebagai petugas pos.",
                    "ALREADY_GRANTED",
                );
            }
            let req_time = format_hhmm(now_ms);
            let clean_dev_id = if device_id.trim().is_empty() {
                "AND-DEV-01".to_string()
            } else {
                device_id.trim().to_string()
            };
            let clean_dev_name = if device_name.trim().is_empty() {
                "Perangkat Android".to_string()
            } else {
                device_name.trim().to_string()
            };
            state.accounts[idx].role = AccountRole::Officer;
            state.accounts[idx].officer_grant = OfficerGrant {
                status: OfficerGrantStatus::Pending,
                station_id: Some(station.id.clone()),
                device_id: clean_dev_id,
                device_name: clean_dev_name,
                requested_at: Some(req_time),
                granted_by: None,
                granted_at: None,
                revoked_at: None,
                note: Some(format!("Mengajukan perangkat pos {}", station.code)),
            };
            state.updated_at = now_ms;
            succeed(
                state,
                format!(
                    "Permintaan akses perangkat pos {} terkirim. Menunggu grant Admin Web.",
                    station.code
                ),
                "OFFICER_REQUEST_SUBMITTED",
            )
        }

        ActionRequest::GrantOfficerAccess {
            target_account_id,
            station_id,
            note,
        } => {
            let admin_name = match require_admin(&state) {
                Ok(n) => n,
                Err(code) => {
                    return fail(
                        state,
                        "Hanya Admin Web yang dapat memberikan akses perangkat pos.",
                        code,
                    );
                }
            };
            let Some(station) = find_station(&state, &station_id).cloned() else {
                return fail(state, "Pos tujuan tidak ditemukan.", "STATION_NOT_FOUND");
            };
            let Some(idx) = state.accounts.iter().position(|a| a.id == target_account_id) else {
                return fail(state, "Akun petugas tidak ditemukan.", "OFFICER_NOT_FOUND");
            };
            let target_name = state.accounts[idx].name.clone();
            let device_id = state.accounts[idx].officer_grant.device_id.clone();
            state.accounts[idx].role = AccountRole::Officer;
            state.accounts[idx].officer_grant.status = OfficerGrantStatus::Active;
            state.accounts[idx].officer_grant.station_id = Some(station.id.clone());
            state.accounts[idx].officer_grant.granted_by = Some(admin_name);
            state.accounts[idx].officer_grant.granted_at = Some(format_hhmm(now_ms));
            state.accounts[idx].officer_grant.revoked_at = None;
            state.accounts[idx].officer_grant.note =
                note.or_else(|| Some(format!("Akses perangkat pos {} aktif", station.code)));
            state.updated_at = now_ms;
            succeed(
                state,
                format!("Akses pos {} diberikan ke {target_name} ({device_id})", station.code),
                "OFFICER_GRANTED",
            )
        }

        ActionRequest::GrantOfficerByEmail {
            name,
            email,
            station_id,
        } => {
            let admin_name = match require_admin(&state) {
                Ok(n) => n,
                Err(code) => {
                    return fail(
                        state,
                        "Hanya Admin Web yang dapat memberikan akses perangkat pos.",
                        code,
                    );
                }
            };
            let trimmed_name = name.trim().to_string();
            let normalized_email = email.trim().to_ascii_lowercase();
            if trimmed_name.is_empty() {
                return fail(state, "Nama petugas wajib diisi.", "MISSING_FIELDS");
            }
            if !is_valid_staff_umy_email(&normalized_email) {
                return fail(
                    state,
                    "Gunakan email kampus @umy.ac.id atau @mail.umy.ac.id.",
                    "INVALID_EMAIL",
                );
            }
            let Some(station) = find_station(&state, &station_id).cloned() else {
                return fail(state, "Pos tujuan tidak ditemukan.", "STATION_NOT_FOUND");
            };
            let now_hhmm = format_hhmm(now_ms);
            if let Some(idx) = state
                .accounts
                .iter()
                .position(|a| a.email.eq_ignore_ascii_case(&normalized_email))
            {
                state.accounts[idx].name = trimmed_name.clone();
                state.accounts[idx].role = AccountRole::Officer;
                state.accounts[idx].officer_grant.status = OfficerGrantStatus::Active;
                state.accounts[idx].officer_grant.station_id = Some(station.id.clone());
                state.accounts[idx].officer_grant.granted_by = Some(admin_name);
                state.accounts[idx].officer_grant.granted_at = Some(now_hhmm);
                state.accounts[idx].officer_grant.revoked_at = None;
                state.accounts[idx].officer_grant.note = Some(format!(
                    "Akses pos {} diberikan langsung oleh Admin",
                    station.code
                ));
            } else {
                let slug = format!("{:02}", state.accounts.len() + 1);
                let new_id = next_officer_id(&state, now_ms);
                state.accounts.push(UserAccount {
                    id: new_id,
                    name: trimmed_name.clone(),
                    nim: format!("STF-{slug}"),
                    email: normalized_email,
                    role: AccountRole::Officer,
                    student_status: StudentStatus::Aktif,
                    officer_grant: OfficerGrant {
                        status: OfficerGrantStatus::Active,
                        station_id: Some(station.id.clone()),
                        device_id: format!("AND-{}-{slug}", station.code),
                        device_name: "HP Android Petugas".to_string(),
                        requested_at: Some(now_hhmm.clone()),
                        granted_by: Some(admin_name),
                        granted_at: Some(now_hhmm),
                        revoked_at: None,
                        note: Some(format!(
                            "Akses pos {} diberikan langsung oleh Admin",
                            station.code
                        )),
                    },
                });
            }
            state.updated_at = now_ms;
            succeed(
                state,
                format!("Akses pos {} berhasil diberikan kepada {trimmed_name}", station.code),
                "OFFICER_GRANTED",
            )
        }

        ActionRequest::RevokeOfficerAccess {
            target_account_id,
            note,
        } => {
            if let Err(code) = require_admin(&state) {
                return fail(
                    state,
                    "Hanya Admin Web yang dapat mencabut akses perangkat pos.",
                    code,
                );
            }
            let Some(idx) = state.accounts.iter().position(|a| a.id == target_account_id) else {
                return fail(state, "Akun petugas tidak ditemukan.", "OFFICER_NOT_FOUND");
            };
            let target_name = state.accounts[idx].name.clone();
            state.accounts[idx].officer_grant.status = OfficerGrantStatus::Revoked;
            state.accounts[idx].officer_grant.revoked_at = Some(format_hhmm(now_ms));
            state.accounts[idx].officer_grant.note =
                note.or_else(|| Some("Akses perangkat pos dicabut oleh Admin".to_string()));
            state.updated_at = now_ms;
            succeed(
                state,
                format!("Akses perangkat pos {target_name} telah dicabut"),
                "OFFICER_REVOKED",
            )
        }

        ActionRequest::TickQrCountdown => {
            if state.qr_seconds_left > 1 {
                state.qr_seconds_left -= 1;
            } else {
                let ids: Vec<String> = state.stations.iter().map(|s| s.id.clone()).collect();
                for station_id in ids {
                    rotate_single_qr(&mut state, &station_id, false, now_ms);
                }
                state.qr_seconds_left = 30;
            }
            state.updated_at = now_ms;
            succeed(state, "Countdown QR diperbarui.", "QR_TICKED")
        }

        ActionRequest::RotateStationQr {
            station_id,
            consumed,
        } => {
            let Some(acc) = current_account(&state).cloned() else {
                return fail(state, "Silakan masuk terlebih dahulu.", "LOGGED_OUT");
            };
            match acc.role {
                AccountRole::Officer => {
                    if acc.officer_grant.status != OfficerGrantStatus::Active {
                        return fail(
                            state,
                            "Perangkat belum memiliki izin aktif dari Admin Web.",
                            "OFFICER_NOT_GRANTED",
                        );
                    }
                    if acc.officer_grant.station_id.as_deref() != Some(station_id.as_str()) {
                        return fail(
                            state,
                            "Anda hanya dapat mengelola QR pos yang ditugaskan.",
                            "WRONG_STATION",
                        );
                    }
                }
                AccountRole::Admin => {}
                AccountRole::Student => {
                    return fail(
                        state,
                        "Hanya petugas pos yang di-grant Admin yang dapat mengganti QR.",
                        "OFFICER_NOT_GRANTED",
                    );
                }
            }
            if find_station(&state, &station_id).is_none()
                && !state.qr_tokens.contains_key(&station_id)
            {
                return fail(state, "Pos tidak ditemukan.", "STATION_NOT_FOUND");
            }
            rotate_single_qr(&mut state, &station_id, consumed, now_ms);
            if consumed {
                state.qr_seconds_left = 30;
            }
            state.updated_at = now_ms;
            succeed(state, "QR Code pos berhasil diperbarui.", "QR_ROTATED")
        }

        ActionRequest::ScanToken {
            raw_token,
            method,
            target_station_id,
        } => {
            let Some(account) = current_account(&state).cloned() else {
                return fail(state, "Silakan masuk terlebih dahulu.", "LOGGED_OUT");
            };
            if account.student_status == StudentStatus::AutoSuspended {
                return fail(
                    state,
                    "Akun ditangguhkan. Tidak dapat memindai QR atau meminjam unit.",
                    "ACCOUNT_SUSPENDED",
                );
            }

            let visible = visible_stations(&state);
            let is_rfid = method.eq_ignore_ascii_case("rfid");
            let (matched, used_token) = if is_rfid {
                if state.phase != ImplementationPhase::Iot {
                    return fail(
                        state,
                        "Tap KTM (RFID) hanya tersedia pada Tahap 2 Smart-Lock IoT.",
                        "RFID_UNAVAILABLE",
                    );
                }
                let target_id = target_station_id
                    .as_deref()
                    .unwrap_or(&state.active_station_id);
                let Some(st) = visible
                    .iter()
                    .find(|s| s.id == target_id && s.iot_enabled)
                    .cloned()
                else {
                    return fail(
                        state,
                        "Pos ini belum dilengkapi perangkat IoT aktif untuk Tap KTM.",
                        "RFID_UNAVAILABLE",
                    );
                };
                let tail = if account.nim.len() >= 4 {
                    &account.nim[account.nim.len() - 4..]
                } else {
                    &account.nim
                };
                (st, format!("RFID-{tail}"))
            } else {
                let formatted = extract_token_from_scan(&raw_token);
                let Some(st) = visible
                    .iter()
                    .find(|s| {
                        state
                            .qr_tokens
                            .get(&s.id)
                            .is_some_and(|e| e.token == formatted)
                    })
                    .cloned()
                else {
                    return fail(
                        state,
                        "Token QR tidak cocok atau sudah kedaluwarsa.",
                        "INVALID_TOKEN",
                    );
                };
                (st, formatted)
            };

            if let Some(existing_loan) = current_student_active_loan(&state, &account).cloned() {
                if existing_loan.status == LoanStatus::MenungguVerifikasiFisik {
                    return fail(
                        state,
                        "Pengembalian masih menunggu verifikasi fisik petugas.",
                        "PENDING_VERIFICATION",
                    );
                }
                for bike in &mut state.bikes {
                    if bike.id == existing_loan.bike_id {
                        bike.station_id = matched.id.clone();
                        bike.status = BikeStatus::SiapPakai;
                        bike.lock_state = if state.phase == ImplementationPhase::Iot {
                            "Terkunci 12V".to_string()
                        } else {
                            "Terkunci".to_string()
                        };
                    }
                }
                let history_entry = build_history_entry(
                    &state,
                    &existing_loan,
                    &matched,
                    format_clock(now_ms),
                    format_duration(&existing_loan.started_at, now_ms),
                    if is_rfid {
                        "Dok IoT (KTM)".to_string()
                    } else {
                        "QR Dinamis Pos".to_string()
                    },
                    format!("{} / {used_token}", existing_loan.token_used),
                    if is_rfid {
                        "Sensor Solenoid IoT".to_string()
                    } else {
                        format!("Petugas {}", matched.code)
                    },
                    if is_rfid {
                        "Terkunci otomatis di dok IoT".to_string()
                    } else {
                        "Unit dikembalikan langsung dan dikunci di rak".to_string()
                    },
                    TripResult::Selesai,
                    None,
                );
                state.history.insert(0, history_entry);
                state.active_loans.retain(|l| l.id != existing_loan.id);
                if !is_rfid {
                    rotate_single_qr(&mut state, &matched.id, true, now_ms);
                    state.qr_seconds_left = 30;
                }
                state.scanned_station_id = None;
                state.scanned_token = None;
                state.demo_progress.returned_bike = true;
                state.updated_at = now_ms;
                return succeed(
                    state,
                    format!(
                        "Unit {} dikembalikan di {}",
                        existing_loan.bike_id, matched.short_name
                    ),
                    "RETURNED",
                );
            }

            if !is_rfid {
                rotate_single_qr(&mut state, &matched.id, true, now_ms);
                state.qr_seconds_left = 30;
            }
            state.active_station_id = matched.id.clone();
            state.scanned_station_id = Some(matched.id.clone());
            state.scanned_token = Some(used_token);
            state.updated_at = now_ms;
            let msg = if is_rfid {
                format!("KTM terbaca di {}", matched.short_name)
            } else {
                format!("Token valid · Terdeteksi di {}", matched.short_name)
            };
            succeed(state, msg, "SCANNED_FOR_BORROW")
        }

        ActionRequest::ClearScanState => {
            state.scanned_station_id = None;
            state.scanned_token = None;
            state.updated_at = now_ms;
            succeed(state, "Status scan dibatalkan.", "SCAN_CLEARED")
        }

        ActionRequest::BorrowBike {
            bike_id,
            safety_checked,
        } => {
            let Some(account) = current_account(&state).cloned() else {
                return fail(
                    state,
                    "Silakan masuk terlebih dahulu untuk meminjam unit.",
                    "LOGGED_OUT",
                );
            };
            if account.student_status == StudentStatus::AutoSuspended {
                return fail(
                    state,
                    "Akun ditangguhkan. Hubungi Admisi/Kemahasiswaan UMY.",
                    "ACCOUNT_SUSPENDED",
                );
            }
            if current_student_active_loan(&state, &account).is_some() {
                return fail(
                    state,
                    "Kembalikan unit aktif terlebih dahulu sebelum meminjam kembali.",
                    "MAX_ONE_BIKE",
                );
            }
            let Some(station_id) = state.scanned_station_id.clone() else {
                return fail(
                    state,
                    "Pindai QR pos terlebih dahulu untuk mendeteksi lokasi.",
                    "SCAN_REQUIRED",
                );
            };
            let Some(bike_idx) = state.bikes.iter().position(|b| {
                b.id == bike_id
                    && b.station_id == station_id
                    && b.status == BikeStatus::SiapPakai
            }) else {
                return fail(
                    state,
                    "Pilih nomor unit berstatus Siap Pakai di pos yang terdeteksi.",
                    "BIKE_UNAVAILABLE",
                );
            };
            if !safety_checked {
                return fail(
                    state,
                    "Centang konfirmasi pemeriksaan rem sebelum meminjam.",
                    "BRAKE_CHECK_REQUIRED",
                );
            }

            let used_token = state
                .scanned_token
                .clone()
                .or_else(|| state.qr_tokens.get(&station_id).map(|e| e.token.clone()))
                .unwrap_or_default();
            let is_rfid = used_token.starts_with("RFID-");
            let station_short = find_station(&state, &station_id)
                .map(|s| s.short_name.clone())
                .unwrap_or_else(|| station_id.clone());

            let loan = ActiveLoan {
                id: next_trip_id(&state),
                student_id: account.id.clone(),
                student_name: account.name.clone(),
                nim: account.nim.clone(),
                email: account.email.clone(),
                bike_id: bike_id.clone(),
                from_station: station_id.clone(),
                to_station: None,
                started_at: format_clock(now_ms),
                status: LoanStatus::SedangDipinjam,
                borrow_method: if is_rfid {
                    "Tap KTM (RFID)".to_string()
                } else {
                    "QR Dinamis Pos".to_string()
                },
                return_mode: None,
                watermark: None,
                photo_data_url: None,
                token_used: used_token,
            };

            state.bikes[bike_idx].status = BikeStatus::Dipinjam;
            state.bikes[bike_idx].lock_state = "Terbuka".to_string();
            for st in &mut state.stations {
                if st.id == station_id {
                    st.trips += 1;
                }
            }
            state.active_loans.insert(0, loan);
            state.scanned_station_id = None;
            state.scanned_token = None;
            state.demo_progress.borrowed_bike = true;
            state.updated_at = now_ms;
            let msg = if is_rfid {
                format!("Kunci solenoid terbuka via Tap KTM. Unit {bike_id} aktif")
            } else {
                format!("Unit {bike_id} aktif dari {station_short}")
            };
            succeed(state, msg, "BORROWED")
        }

        ActionRequest::SubmitPhotoReturn {
            station_id,
            photo_data_url,
        } => {
            let Some(account) = current_account(&state).cloned() else {
                return fail(state, "Silakan masuk terlebih dahulu.", "LOGGED_OUT");
            };
            let Some(loan_idx) = state.active_loans.iter().position(|l| {
                (l.student_id == account.id || l.nim == account.nim)
                    && l.status == LoanStatus::SedangDipinjam
            }) else {
                return fail(
                    state,
                    "Tidak ada peminjaman aktif yang dapat dikembalikan via foto.",
                    "NO_ACTIVE_LOAN",
                );
            };
            let Some(station) = find_station(&state, &station_id).cloned() else {
                return fail(state, "Pos pengembalian tidak ditemukan.", "STATION_NOT_FOUND");
            };
            let watermark = format!(
                "{} | {} | UNIT {} | NIM {}",
                format_datestamp(now_ms),
                station.code,
                state.active_loans[loan_idx].bike_id,
                state.active_loans[loan_idx].nim
            );
            state.active_loans[loan_idx].to_station = Some(station.id);
            state.active_loans[loan_idx].status = LoanStatus::MenungguVerifikasiFisik;
            state.active_loans[loan_idx].return_mode = Some("Kamera Langsung".to_string());
            state.active_loans[loan_idx].watermark = Some(watermark);
            state.active_loans[loan_idx].photo_data_url = photo_data_url;
            state.demo_progress.returned_bike = true;
            state.updated_at = now_ms;
            succeed(
                state,
                "Bukti foto terkirim. Menunggu cek fisik petugas pos.",
                "PHOTO_SUBMITTED",
            )
        }

        ActionRequest::VerifyPhysicalReturn { loan_id, is_valid } => {
            let Some(acc) = current_account(&state).cloned() else {
                return fail(state, "Silakan masuk terlebih dahulu.", "LOGGED_OUT");
            };
            let Some(loan) = state.active_loans.iter().find(|l| l.id == loan_id).cloned() else {
                return fail(state, "Pengembalian aktif tidak ditemukan.", "LOAN_NOT_FOUND");
            };
            let target_station_id = loan
                .to_station
                .clone()
                .unwrap_or_else(|| loan.from_station.clone());
            match acc.role {
                AccountRole::Officer => {
                    if acc.officer_grant.status != OfficerGrantStatus::Active {
                        return fail(
                            state,
                            "Perangkat belum memiliki izin aktif dari Admin Web.",
                            "OFFICER_NOT_GRANTED",
                        );
                    }
                    if acc.officer_grant.station_id.as_deref() != Some(target_station_id.as_str()) {
                        return fail(
                            state,
                            "Hanya petugas di pos tujuan yang dapat memverifikasi unit ini.",
                            "WRONG_STATION",
                        );
                    }
                }
                AccountRole::Admin => {}
                AccountRole::Student => {
                    return fail(
                        state,
                        "Hanya petugas pos yang di-grant Admin yang dapat memverifikasi pengembalian.",
                        "OFFICER_NOT_GRANTED",
                    );
                }
            }
            let Some(target_station) = find_station(&state, &target_station_id).cloned() else {
                return fail(state, "Pos tujuan tidak ditemukan.", "STATION_NOT_FOUND");
            };
            state.active_loans.retain(|l| l.id != loan_id);

            if is_valid {
                for bike in &mut state.bikes {
                    if bike.id == loan.bike_id {
                        bike.station_id = target_station.id.clone();
                        bike.status = BikeStatus::SiapPakai;
                        bike.lock_state = if state.phase == ImplementationPhase::Iot {
                            "Terkunci 12V".to_string()
                        } else {
                            "Terkunci".to_string()
                        };
                    }
                }
                let entry = build_history_entry(
                    &state,
                    &loan,
                    &target_station,
                    format_clock(now_ms),
                    format_duration(&loan.started_at, now_ms),
                    "Verifikasi Foto".to_string(),
                    loan.token_used.clone(),
                    format!("Petugas {}", target_station.code),
                    "Foto parkir dan fisik unit terverifikasi di rak".to_string(),
                    TripResult::Selesai,
                    None,
                );
                state.history.insert(0, entry);
                state.demo_progress.returned_bike = true;
                state.updated_at = now_ms;
                succeed(
                    state,
                    format!("Fisik unit {} terverifikasi valid", loan.bike_id),
                    "RETURN_VERIFIED",
                )
            } else {
                let from_short = find_station(&state, &loan.from_station)
                    .map(|s| s.short_name.clone())
                    .unwrap_or_else(|| loan.from_station.clone());
                for a in &mut state.accounts {
                    if a.id == loan.student_id || a.nim == loan.nim {
                        a.student_status = StudentStatus::AutoSuspended;
                    }
                }
                let entry = build_history_entry(
                    &state,
                    &loan,
                    &target_station,
                    format_clock(now_ms),
                    "Eskalasi".to_string(),
                    "Ditolak Petugas".to_string(),
                    loan.token_used.clone(),
                    format!("Petugas {}", target_station.code),
                    "Sepeda tidak ditemukan di rak; akun ditangguhkan otomatis".to_string(),
                    TripResult::Ditangguhkan,
                    Some(format!("{from_short} → Tidak Sesuai")),
                );
                state.history.insert(0, entry);
                state.updated_at = now_ms;
                succeed(
                    state,
                    format!("Akun NIM {} ditangguhkan otomatis", loan.nim),
                    "RETURN_REJECTED",
                )
            }
        }

        ActionRequest::ReportDamage { history_id, issue } => {
            let Some(account) = current_account(&state).cloned() else {
                return fail(state, "Silakan masuk terlebih dahulu.", "LOGGED_OUT");
            };
            let Some(h_idx) = state.history.iter().position(|h| h.id == history_id) else {
                return fail(state, "Riwayat peminjaman tidak ditemukan.", "NOT_FOUND");
            };
            if state.history[h_idx].damage_reported {
                return fail(
                    state,
                    "Kerusakan unit pada transaksi ini sudah dilaporkan.",
                    "ALREADY_REPORTED",
                );
            }
            let bike_id = state.history[h_idx].bike_id.clone();
            let Some(b_idx) = state.bikes.iter().position(|b| b.id == bike_id) else {
                return fail(state, "Unit sepeda tidak ditemukan.", "BIKE_NOT_FOUND");
            };
            let station_name = find_station(&state, &state.bikes[b_idx].station_id)
                .map(|s| s.name.split('(').next().unwrap_or(&s.name).trim().to_string())
                .unwrap_or_else(|| "Pos Kampus".to_string());
            let clean_issue = issue
                .filter(|s| !s.trim().is_empty())
                .unwrap_or_else(|| "Rem Kurang Pakem (Laporan Pengguna)".to_string());

            let ticket = DamageTicket {
                id: next_ticket_id(&state),
                bike_id: bike_id.clone(),
                station_name,
                issue: clean_issue.clone(),
                reporter: format!("{} ({})", account.name, account.nim),
                time: format_hhmm(now_ms),
                status: TicketStatus::MenungguMekanik,
            };
            state.history[h_idx].damage_reported = true;
            state.bikes[b_idx].status = BikeStatus::PerluCekRem;
            state.bikes[b_idx].brake = clean_issue;
            state.bikes[b_idx].lock_state = "Dikunci Mekanik".to_string();
            state.damage_tickets.insert(0, ticket);
            state.demo_progress.reported_damage = true;
            state.updated_at = now_ms;
            succeed(
                state,
                format!("Laporan unit {bike_id} diteruskan ke mekanik"),
                "DAMAGE_REPORTED",
            )
        }

        ActionRequest::ResolveDamageTicket { ticket_id } => {
            if let Err(code) = require_admin(&state) {
                return fail(
                    state,
                    "Hanya Admin Web yang dapat menyelesaikan tiket mekanik.",
                    code,
                );
            }
            let Some(t_idx) = state.damage_tickets.iter().position(|t| t.id == ticket_id) else {
                return fail(state, "Tiket kerusakan tidak ditemukan.", "TICKET_NOT_FOUND");
            };
            let bike_id = state.damage_tickets[t_idx].bike_id.clone();
            state.damage_tickets[t_idx].status = TicketStatus::Selesai;
            for bike in &mut state.bikes {
                if bike.id == bike_id {
                    bike.status = BikeStatus::SiapPakai;
                    bike.brake = "Layak".to_string();
                    bike.lock_state = if state.phase == ImplementationPhase::Iot {
                        "Terkunci 12V".to_string()
                    } else {
                        "Terkunci".to_string()
                    };
                }
            }
            state.updated_at = now_ms;
            succeed(
                state,
                format!("Unit {bike_id} selesai diperbaiki dan siap pakai"),
                "TICKET_RESOLVED",
            )
        }

        ActionRequest::RestoreSuspendedStudent { account_id } => {
            if let Err(code) = require_admin(&state) {
                return fail(
                    state,
                    "Hanya Admin Web yang dapat memulihkan akun yang ditangguhkan.",
                    code,
                );
            }
            let Some(a_idx) = state.accounts.iter().position(|a| a.id == account_id) else {
                return fail(state, "Akun mahasiswa tidak ditemukan.", "STUDENT_NOT_FOUND");
            };
            let student_name = state.accounts[a_idx].name.clone();
            state.accounts[a_idx].student_status = StudentStatus::Aktif;
            state.updated_at = now_ms;
            succeed(
                state,
                format!("Akun {student_name} dipulihkan"),
                "STUDENT_RESTORED",
            )
        }

        ActionRequest::SetPhase { phase } => {
            state.phase = phase;
            let visible = visible_stations(&state);
            if !visible.iter().any(|s| s.id == state.active_station_id) {
                if let Some(first) = visible.first() {
                    state.active_station_id = first.id.clone();
                }
            }
            state.scanned_station_id = None;
            state.scanned_token = None;
            if phase == ImplementationPhase::Iot {
                state.demo_progress.inspected_iot = true;
            }
            state.updated_at = now_ms;
            succeed(state, "Tahap implementasi diperbarui.", "PHASE_UPDATED")
        }

        ActionRequest::SelectStation { station_id } => {
            if find_station(&state, &station_id).is_none() {
                return fail(state, "Pos tidak ditemukan.", "STATION_NOT_FOUND");
            }
            state.active_station_id = station_id;
            state.updated_at = now_ms;
            succeed(state, "Pos aktif diperbarui.", "STATION_SELECTED")
        }

        ActionRequest::MarkStockChecked => {
            state.demo_progress.checked_stock = true;
            state.updated_at = now_ms;
            succeed(state, "Cek stok sepeda tercatat.", "STOCK_CHECKED")
        }

        ActionRequest::ResetSimulation => succeed(
            create_initial_state(now_ms),
            "Simulasi direset ke kondisi awal.",
            "RESET",
        ),
    }
}

#[cfg(test)]
mod tests {
    use super::*;
    use crate::qr::{build_qr_payload, extract_token_from_scan, format_qr_token_input};

    const NOW: i64 = 1_766_883_600_000; // deterministic timestamp

    fn login_as(state: TapRideState, id: &str) -> TapRideState {
        let res = dispatch(
            state,
            ActionRequest::LoginPreset {
                account_id: id.to_string(),
                device_id: "AND-TEST-01".to_string(),
                device_name: "Pixel Test".to_string(),
            },
            NOW,
        );
        assert!(res.ok, "login_as({id}) failed: {}", res.message);
        res.state
    }

    #[test]
    fn seed_invariants() {
        let s = create_initial_state(NOW);
        assert_eq!(s.phase, ImplementationPhase::Pilot);
        assert!(s.current_account_id.is_none());
        assert_eq!(s.stations.len(), 9);
        assert_eq!(s.bikes.len(), 40);
        assert_eq!(s.accounts.len(), 7);
        assert_eq!(s.qr_tokens.len(), 9);
        assert_eq!(s.active_loans.len(), 1);
        assert_eq!(s.damage_tickets.len(), 2);
        assert_eq!(s.history.len(), 2);
    }

    #[test]
    fn qr_formatting_and_extraction() {
        assert_eq!(format_qr_token_input("p184k9"), "P1-84K9");
        assert_eq!(format_qr_token_input("P1"), "P1");
        assert_eq!(extract_token_from_scan("TAPRIDE:p1-84k9"), "P1-84K9");
        assert_eq!(extract_token_from_scan("tapride : P2 52v4"), "P2-52V4");
        assert_eq!(build_qr_payload("pos-f", "p184k9"), "TAPRIDE:P1-84K9");
    }

    #[test]
    fn random_token_changes_with_seed() {
        let t1 = generate_random_token("P1", 1, NOW);
        let t2 = generate_random_token("P1", 2, NOW);
        assert!(t1.starts_with("P1-"));
        assert_eq!(t1.len(), 7);
        assert_ne!(t1, t2);
    }

    #[test]
    fn login_email_validates_and_routes_roles() {
        let s = create_initial_state(NOW);
        let bad = dispatch(
            s.clone(),
            ActionRequest::LoginEmail {
                name: "Bukan UMY".to_string(),
                nim: "123".to_string(),
                email: "user@gmail.com".to_string(),
                device_id: "D1".to_string(),
                device_name: "HP".to_string(),
            },
            NOW,
        );
        assert!(!bad.ok);
        assert_eq!(bad.code, "INVALID_EMAIL");

        let adm = dispatch(
            s.clone(),
            ActionRequest::LoginEmail {
                name: "Admin".to_string(),
                nim: "".to_string(),
                email: "admin.sarpras@umy.ac.id".to_string(),
                device_id: "D1".to_string(),
                device_name: "Web".to_string(),
            },
            NOW,
        );
        assert!(adm.ok);
        assert_eq!(adm.code, "LOGGED_IN_ADMIN");

        let off = dispatch(
            s.clone(),
            ActionRequest::LoginEmail {
                name: "Agus".to_string(),
                nim: "".to_string(),
                email: "agus.pos@umy.ac.id".to_string(),
                device_id: "D1".to_string(),
                device_name: "HP".to_string(),
            },
            NOW,
        );
        assert!(off.ok);
        assert_eq!(off.code, "LOGGED_IN_OFFICER");

        let new_stu = dispatch(
            s,
            ActionRequest::LoginEmail {
                name: "Raka".to_string(),
                nim: "20260140001".to_string(),
                email: "raka@mail.umy.ac.id".to_string(),
                device_id: "D1".to_string(),
                device_name: "HP".to_string(),
            },
            NOW,
        );
        assert!(new_stu.ok);
        assert_eq!(new_stu.code, "LOGGED_IN");
        assert_eq!(new_stu.state.accounts.len(), 8);
    }

    #[test]
    fn login_new_staff_defaults_ungranted() {
        let s = create_initial_state(NOW);
        let res = dispatch(
            s,
            ActionRequest::LoginEmail {
                name: "Calon Petugas".to_string(),
                nim: "".to_string(),
                email: "calon.baru@umy.ac.id".to_string(),
                device_id: "AND-99".to_string(),
                device_name: "Redmi".to_string(),
            },
            NOW,
        );
        assert!(res.ok);
        let acc = current_account(&res.state).unwrap();
        assert_eq!(acc.role, AccountRole::Officer);
        assert_eq!(acc.officer_grant.status, OfficerGrantStatus::None);
    }

    #[test]
    fn officer_ungranted_blocked_from_qr_rotate() {
        let s = login_as(create_initial_state(NOW), "off-budi");
        let res = dispatch(
            s,
            ActionRequest::RotateStationQr {
                station_id: "pos-f".to_string(),
                consumed: false,
            },
            NOW,
        );
        assert!(!res.ok);
        assert_eq!(res.code, "OFFICER_NOT_GRANTED");
    }

    #[test]
    fn officer_request_admin_grant_unlock_and_revoke() {
        let s = login_as(create_initial_state(NOW), "m2");
        let req = dispatch(
            s,
            ActionRequest::RequestOfficerAccess {
                station_id: "pos-p".to_string(),
                device_id: "AND-M2".to_string(),
                device_name: "Oppo Reno".to_string(),
            },
            NOW,
        );
        assert!(req.ok);
        assert_eq!(req.code, "OFFICER_REQUEST_SUBMITTED");

        // Non-admin cannot grant
        let denied = dispatch(
            req.state.clone(),
            ActionRequest::GrantOfficerAccess {
                target_account_id: "m2".to_string(),
                station_id: "pos-p".to_string(),
                note: None,
            },
            NOW,
        );
        assert!(!denied.ok);
        assert_eq!(denied.code, "ADMIN_ONLY");

        // Admin grants
        let adm = login_as(req.state, "adm-1");
        let granted = dispatch(
            adm,
            ActionRequest::GrantOfficerAccess {
                target_account_id: "m2".to_string(),
                station_id: "pos-p".to_string(),
                note: Some("Shift pagi".to_string()),
            },
            NOW,
        );
        assert!(granted.ok);
        assert_eq!(granted.code, "OFFICER_GRANTED");

        // Granted officer can rotate pos-p but NOT pos-f
        let off = login_as(granted.state, "m2");
        let wrong = dispatch(
            off.clone(),
            ActionRequest::RotateStationQr {
                station_id: "pos-f".to_string(),
                consumed: false,
            },
            NOW,
        );
        assert!(!wrong.ok);
        assert_eq!(wrong.code, "WRONG_STATION");

        let ok_rot = dispatch(
            off,
            ActionRequest::RotateStationQr {
                station_id: "pos-p".to_string(),
                consumed: false,
            },
            NOW,
        );
        assert!(ok_rot.ok);

        // Admin revokes -> blocked again
        let adm2 = login_as(ok_rot.state, "adm-1");
        let revoked = dispatch(
            adm2,
            ActionRequest::RevokeOfficerAccess {
                target_account_id: "m2".to_string(),
                note: None,
            },
            NOW,
        );
        assert!(revoked.ok);
        assert_eq!(revoked.code, "OFFICER_REVOKED");

        let off_rev = login_as(revoked.state, "m2");
        let blocked = dispatch(
            off_rev,
            ActionRequest::RotateStationQr {
                station_id: "pos-p".to_string(),
                consumed: false,
            },
            NOW,
        );
        assert!(!blocked.ok);
        assert_eq!(blocked.code, "OFFICER_NOT_GRANTED");
    }

    #[test]
    fn admin_grant_by_email_creates_active_officer() {
        let adm = login_as(create_initial_state(NOW), "adm-1");
        let res = dispatch(
            adm,
            ActionRequest::GrantOfficerByEmail {
                name: "Bpk. Joko".to_string(),
                email: "joko.satpam@umy.ac.id".to_string(),
                station_id: "pos-f".to_string(),
            },
            NOW,
        );
        assert!(res.ok);
        let joko = res
            .state
            .accounts
            .iter()
            .find(|a| a.email == "joko.satpam@umy.ac.id")
            .unwrap();
        assert_eq!(joko.role, AccountRole::Officer);
        assert_eq!(joko.officer_grant.status, OfficerGrantStatus::Active);
    }

    #[test]
    fn non_admin_blocked_from_admin_actions() {
        let stu = login_as(create_initial_state(NOW), "m1");
        assert_eq!(
            dispatch(
                stu.clone(),
                ActionRequest::ResolveDamageTicket {
                    ticket_id: "TK-01".to_string()
                },
                NOW
            )
            .code,
            "ADMIN_ONLY"
        );
        assert_eq!(
            dispatch(
                stu.clone(),
                ActionRequest::RestoreSuspendedStudent {
                    account_id: "m1".to_string()
                },
                NOW
            )
            .code,
            "ADMIN_ONLY"
        );
        assert_eq!(
            dispatch(
                stu.clone(),
                ActionRequest::GrantOfficerByEmail {
                    name: "X".to_string(),
                    email: "x@umy.ac.id".to_string(),
                    station_id: "pos-f".to_string()
                },
                NOW
            )
            .code,
            "ADMIN_ONLY"
        );
        assert_eq!(
            dispatch(
                stu,
                ActionRequest::RevokeOfficerAccess {
                    target_account_id: "off-agus".to_string(),
                    note: None
                },
                NOW
            )
            .code,
            "ADMIN_ONLY"
        );
    }

    #[test]
    fn qr_countdown_auto_rotates_at_zero() {
        let mut s = create_initial_state(NOW);
        let old_p1 = s.qr_tokens["pos-f"].token.clone();
        s.qr_seconds_left = 1;
        let res = dispatch(s, ActionRequest::TickQrCountdown, NOW + 1000);
        assert!(res.ok);
        assert_eq!(res.state.qr_seconds_left, 30);
        assert_ne!(res.state.qr_tokens["pos-f"].token, old_p1);
    }

    #[test]
    fn scan_anti_replay_and_borrow_flow() {
        let s = login_as(create_initial_state(NOW), "m1");
        let old_token = s.qr_tokens["pos-f"].token.clone();
        let scan = dispatch(
            s,
            ActionRequest::ScanToken {
                raw_token: format!("TAPRIDE:{old_token}"),
                method: "qr".to_string(),
                target_station_id: None,
            },
            NOW,
        );
        assert!(scan.ok);
        assert_eq!(scan.code, "SCANNED_FOR_BORROW");
        assert_ne!(scan.state.qr_tokens["pos-f"].token, old_token);
        assert_eq!(scan.state.qr_tokens["pos-f"].used_count, 1);

        // Replay old token fails
        let replay = dispatch(
            scan.state.clone(),
            ActionRequest::ScanToken {
                raw_token: old_token,
                method: "qr".to_string(),
                target_station_id: None,
            },
            NOW,
        );
        assert!(!replay.ok);
        assert_eq!(replay.code, "INVALID_TOKEN");

        // Damaged bike F-04 blocked
        let dmg = dispatch(
            scan.state.clone(),
            ActionRequest::BorrowBike {
                bike_id: "F-04".to_string(),
                safety_checked: true,
            },
            NOW,
        );
        assert!(!dmg.ok);
        assert_eq!(dmg.code, "BIKE_UNAVAILABLE");

        // Without brake check blocked
        let no_brake = dispatch(
            scan.state.clone(),
            ActionRequest::BorrowBike {
                bike_id: "F-01".to_string(),
                safety_checked: false,
            },
            NOW,
        );
        assert!(!no_brake.ok);
        assert_eq!(no_brake.code, "BRAKE_CHECK_REQUIRED");

        // Borrow F-01 succeeds
        let borrowed = dispatch(
            scan.state,
            ActionRequest::BorrowBike {
                bike_id: "F-01".to_string(),
                safety_checked: true,
            },
            NOW,
        );
        assert!(borrowed.ok);
        assert_eq!(borrowed.code, "BORROWED");
        assert!(borrowed.state.scanned_station_id.is_none());
        assert!(borrowed.state.demo_progress.borrowed_bike);

        // Max one bike
        let tok2 = borrowed.state.qr_tokens["pos-f"].token.clone();
        let ret = dispatch(
            borrowed.state,
            ActionRequest::ScanToken {
                raw_token: tok2,
                method: "qr".to_string(),
                target_station_id: None,
            },
            NOW + 120_000,
        );
        assert!(ret.ok);
        assert_eq!(ret.code, "RETURNED");
        assert!(ret.state.demo_progress.returned_bike);
    }

    #[test]
    fn borrow_requires_scan_and_login() {
        let s = create_initial_state(NOW);
        assert_eq!(
            dispatch(
                s.clone(),
                ActionRequest::BorrowBike {
                    bike_id: "F-01".to_string(),
                    safety_checked: true
                },
                NOW
            )
            .code,
            "LOGGED_OUT"
        );
        let stu = login_as(s, "m1");
        assert_eq!(
            dispatch(
                stu,
                ActionRequest::BorrowBike {
                    bike_id: "F-01".to_string(),
                    safety_checked: true
                },
                NOW
            )
            .code,
            "SCAN_REQUIRED"
        );
    }

    #[test]
    fn photo_return_verify_and_reject_suspend_restore() {
        let s = login_as(create_initial_state(NOW), "m3");
        // m3 already has TRX-101 waiting verification -> cannot scan
        let tok = s.qr_tokens["pos-f"].token.clone();
        let blocked = dispatch(
            s.clone(),
            ActionRequest::ScanToken {
                raw_token: tok,
                method: "qr".to_string(),
                target_station_id: None,
            },
            NOW,
        );
        assert!(!blocked.ok);
        assert_eq!(blocked.code, "PENDING_VERIFICATION");

        // Wrong station officer (pos-p) cannot verify TRX-101 (pos-f)
        let off_p2 = login_as(s.clone(), "off-suryo");
        let wrong = dispatch(
            off_p2,
            ActionRequest::VerifyPhysicalReturn {
                loan_id: "TRX-101".to_string(),
                is_valid: true,
            },
            NOW,
        );
        assert!(!wrong.ok);
        assert_eq!(wrong.code, "WRONG_STATION");

        // Officer pos-f rejects -> m3 auto-suspended
        let off_p1 = login_as(s, "off-agus");
        let rej = dispatch(
            off_p1,
            ActionRequest::VerifyPhysicalReturn {
                loan_id: "TRX-101".to_string(),
                is_valid: false,
            },
            NOW,
        );
        assert!(rej.ok);
        assert_eq!(rej.code, "RETURN_REJECTED");
        let m3 = rej.state.accounts.iter().find(|a| a.id == "m3").unwrap();
        assert_eq!(m3.student_status, StudentStatus::AutoSuspended);

        // Suspended student cannot scan
        let m3_logged = login_as(rej.state, "m3");
        let tok2 = m3_logged.qr_tokens["pos-f"].token.clone();
        assert_eq!(
            dispatch(
                m3_logged.clone(),
                ActionRequest::ScanToken {
                    raw_token: tok2,
                    method: "qr".to_string(),
                    target_station_id: None
                },
                NOW
            )
            .code,
            "ACCOUNT_SUSPENDED"
        );

        // Admin restores m3
        let adm = login_as(m3_logged, "adm-1");
        let restored = dispatch(
            adm,
            ActionRequest::RestoreSuspendedStudent {
                account_id: "m3".to_string(),
            },
            NOW,
        );
        assert!(restored.ok);
        let m3_after = restored.state.accounts.iter().find(|a| a.id == "m3").unwrap();
        assert_eq!(m3_after.student_status, StudentStatus::Aktif);
    }

    #[test]
    fn damage_report_duplicate_guard_and_admin_resolve() {
        let s = login_as(create_initial_state(NOW), "m1");
        let rep = dispatch(
            s,
            ActionRequest::ReportDamage {
                history_id: "TRX-098".to_string(),
                issue: Some("Rantai kendor".to_string()),
            },
            NOW,
        );
        assert!(rep.ok);
        assert_eq!(rep.code, "DAMAGE_REPORTED");
        let f02 = rep.state.bikes.iter().find(|b| b.id == "F-02").unwrap();
        assert_eq!(f02.status, BikeStatus::PerluCekRem);

        let dup = dispatch(
            rep.state.clone(),
            ActionRequest::ReportDamage {
                history_id: "TRX-098".to_string(),
                issue: None,
            },
            NOW,
        );
        assert!(!dup.ok);
        assert_eq!(dup.code, "ALREADY_REPORTED");

        let ticket_id = rep.state.damage_tickets[0].id.clone();
        let adm = login_as(rep.state, "adm-1");
        let resolved = dispatch(
            adm,
            ActionRequest::ResolveDamageTicket { ticket_id },
            NOW,
        );
        assert!(resolved.ok);
        let f02_fixed = resolved.state.bikes.iter().find(|b| b.id == "F-02").unwrap();
        assert_eq!(f02_fixed.status, BikeStatus::SiapPakai);
    }

    #[test]
    fn iot_phase_enables_rfid_tap() {
        let s = login_as(create_initial_state(NOW), "m1");
        let blocked = dispatch(
            s.clone(),
            ActionRequest::ScanToken {
                raw_token: String::new(),
                method: "rfid".to_string(),
                target_station_id: Some("pos-f".to_string()),
            },
            NOW,
        );
        assert!(!blocked.ok);
        assert_eq!(blocked.code, "RFID_UNAVAILABLE");

        let iot = dispatch(
            s,
            ActionRequest::SetPhase {
                phase: ImplementationPhase::Iot,
            },
            NOW,
        );
        assert!(iot.ok);
        assert!(iot.state.demo_progress.inspected_iot);

        let tap = dispatch(
            iot.state,
            ActionRequest::ScanToken {
                raw_token: String::new(),
                method: "rfid".to_string(),
                target_station_id: Some("pos-f".to_string()),
            },
            NOW,
        );
        assert!(tap.ok);
        assert_eq!(tap.code, "SCANNED_FOR_BORROW");
        assert!(tap.state.scanned_token.as_deref().unwrap().starts_with("RFID-"));
    }

    #[test]
    fn submit_photo_return_and_verify_valid() {
        let s = login_as(create_initial_state(NOW), "m1");
        let tok = s.qr_tokens["pos-f"].token.clone();
        let scanned = dispatch(
            s,
            ActionRequest::ScanToken {
                raw_token: tok,
                method: "qr".to_string(),
                target_station_id: None,
            },
            NOW,
        )
        .state;
        let borrowed = dispatch(
            scanned,
            ActionRequest::BorrowBike {
                bike_id: "F-01".to_string(),
                safety_checked: true,
            },
            NOW,
        )
        .state;
        let loan_id = borrowed.active_loans[0].id.clone();

        let photo = dispatch(
            borrowed,
            ActionRequest::SubmitPhotoReturn {
                station_id: "pos-p".to_string(),
                photo_data_url: Some("data:image/jpeg;base64,AAAA".to_string()),
            },
            NOW + 60_000,
        );
        assert!(photo.ok);
        assert_eq!(photo.code, "PHOTO_SUBMITTED");
        assert!(photo.state.active_loans[0]
            .watermark
            .as_deref()
            .unwrap()
            .contains("UNIT F-01"));

        let off_p2 = login_as(photo.state, "off-suryo");
        let verified = dispatch(
            off_p2,
            ActionRequest::VerifyPhysicalReturn {
                loan_id,
                is_valid: true,
            },
            NOW + 90_000,
        );
        assert!(verified.ok);
        assert_eq!(verified.code, "RETURN_VERIFIED");
        let f01 = verified.state.bikes.iter().find(|b| b.id == "F-01").unwrap();
        assert_eq!(f01.station_id, "pos-p");
        assert_eq!(f01.status, BikeStatus::SiapPakai);
    }

    #[test]
    fn reset_and_clear_scan_and_stock_check() {
        let s = login_as(create_initial_state(NOW), "m1");
        let checked = dispatch(s, ActionRequest::MarkStockChecked, NOW);
        assert!(checked.state.demo_progress.checked_stock);
        let cleared = dispatch(checked.state, ActionRequest::ClearScanState, NOW);
        assert!(cleared.state.scanned_station_id.is_none());
        let reset = dispatch(cleared.state, ActionRequest::ResetSimulation, NOW);
        assert!(reset.ok);
        assert!(reset.state.current_account_id.is_none());
        assert!(!reset.state.demo_progress.checked_stock);
    }

    #[test]
    fn logout_and_select_station() {
        let s = login_as(create_initial_state(NOW), "m1");
        let sel = dispatch(
            s,
            ActionRequest::SelectStation {
                station_id: "pos-p".to_string(),
            },
            NOW,
        );
        assert!(sel.ok);
        assert_eq!(sel.state.active_station_id, "pos-p");
        let out = dispatch(sel.state, ActionRequest::Logout, NOW);
        assert!(out.ok);
        assert!(out.state.current_account_id.is_none());
    }

    #[test]
    fn pilot_hides_non_pilot_stations_from_scan() {
        let s = login_as(create_initial_state(NOW), "m1");
        let p3_tok = s.qr_tokens["pos-u"].token.clone();
        let res = dispatch(
            s,
            ActionRequest::ScanToken {
                raw_token: p3_tok,
                method: "qr".to_string(),
                target_station_id: None,
            },
            NOW,
        );
        assert!(!res.ok);
        assert_eq!(res.code, "INVALID_TOKEN");
    }

    #[test]
    fn dispatch_json_handles_malformed_input_safely() {
        let raw = crate::dispatch_json("{bad-json", "{bad-action", NOW);
        let parsed: ActionResponse = serde_json::from_str(&raw).unwrap();
        assert!(!parsed.ok);
        assert_eq!(parsed.code, "INVALID_STATE_JSON");
    }

    #[test]
    fn wib_clock_and_datestamp_format() {
        let clock = format_clock(NOW);
        assert!(clock.ends_with(" WIB"));
        assert_eq!(clock.len(), 12);
        let ds = format_datestamp(NOW);
        assert!(ds.ends_with(" WIB"));
        assert_eq!(ds.len(), 23);
    }
}
