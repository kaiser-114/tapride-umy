use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub enum ImplementationPhase {
    Pilot,
    Iot,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub enum AccountRole {
    Student,
    Officer,
    Admin,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum StudentStatus {
    #[serde(rename = "Aktif")]
    Aktif,
    #[serde(rename = "Auto-Suspended")]
    AutoSuspended,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub enum OfficerGrantStatus {
    None,
    Pending,
    Active,
    Revoked,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct OfficerGrant {
    pub status: OfficerGrantStatus,
    pub station_id: Option<String>,
    pub device_id: String,
    pub device_name: String,
    pub requested_at: Option<String>,
    pub granted_by: Option<String>,
    pub granted_at: Option<String>,
    pub revoked_at: Option<String>,
    pub note: Option<String>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct UserAccount {
    pub id: String,
    pub name: String,
    pub nim: String,
    pub email: String,
    pub role: AccountRole,
    pub student_status: StudentStatus,
    pub officer_grant: OfficerGrant,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Station {
    pub id: String,
    pub code: String,
    pub name: String,
    pub short_name: String,
    pub pilot: bool,
    pub officers: String,
    pub total_fleet: u32,
    pub iot_enabled: bool,
    pub trips: u32,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum BikeStatus {
    #[serde(rename = "Siap Pakai")]
    SiapPakai,
    #[serde(rename = "Dipinjam")]
    Dipinjam,
    #[serde(rename = "Perlu Cek Rem")]
    PerluCekRem,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct Bike {
    pub id: String,
    pub station_id: String,
    pub status: BikeStatus,
    pub brake: String,
    pub lock_state: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct QrTokenEntry {
    pub token: String,
    pub used_count: u32,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum LoanStatus {
    #[serde(rename = "Sedang Dipinjam")]
    SedangDipinjam,
    #[serde(rename = "Menunggu Verifikasi Fisik")]
    MenungguVerifikasiFisik,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ActiveLoan {
    pub id: String,
    pub student_id: String,
    pub student_name: String,
    pub nim: String,
    pub email: String,
    pub bike_id: String,
    pub from_station: String,
    pub to_station: Option<String>,
    pub started_at: String,
    pub status: LoanStatus,
    pub borrow_method: String,
    pub return_mode: Option<String>,
    pub watermark: Option<String>,
    pub photo_data_url: Option<String>,
    pub token_used: String,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum TicketStatus {
    #[serde(rename = "Menunggu Mekanik")]
    MenungguMekanik,
    #[serde(rename = "Selesai")]
    Selesai,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DamageTicket {
    pub id: String,
    pub bike_id: String,
    pub station_name: String,
    pub issue: String,
    pub reporter: String,
    pub time: String,
    pub status: TicketStatus,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub enum TripResult {
    #[serde(rename = "Selesai")]
    Selesai,
    #[serde(rename = "Ditangguhkan")]
    Ditangguhkan,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TripHistory {
    pub id: String,
    pub student_id: String,
    pub student_name: String,
    pub nim: String,
    pub email: String,
    pub bike_id: String,
    pub from_station: String,
    pub to_station: String,
    pub route: String,
    pub started_at: String,
    pub returned_at: String,
    pub duration: String,
    pub borrow_method: String,
    pub return_method: String,
    pub token_used: String,
    pub verified_by: String,
    pub note: String,
    pub result: TripResult,
    #[serde(default)]
    pub damage_reported: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct DemoProgress {
    pub checked_stock: bool,
    pub borrowed_bike: bool,
    pub returned_bike: bool,
    pub reported_damage: bool,
    pub inspected_iot: bool,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct TapRideState {
    pub phase: ImplementationPhase,
    pub current_account_id: Option<String>,
    pub accounts: Vec<UserAccount>,
    pub stations: Vec<Station>,
    pub bikes: Vec<Bike>,
    pub qr_seconds_left: u32,
    pub qr_tokens: BTreeMap<String, QrTokenEntry>,
    pub active_station_id: String,
    pub scanned_station_id: Option<String>,
    pub scanned_token: Option<String>,
    pub active_loans: Vec<ActiveLoan>,
    pub damage_tickets: Vec<DamageTicket>,
    pub history: Vec<TripHistory>,
    pub demo_progress: DemoProgress,
    pub updated_at: i64,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(tag = "type", rename_all = "camelCase")]
pub enum ActionRequest {
    LoginEmail {
        name: String,
        nim: String,
        email: String,
        #[serde(rename = "deviceId")]
        device_id: String,
        #[serde(rename = "deviceName")]
        device_name: String,
    },
    LoginPreset {
        #[serde(rename = "accountId")]
        account_id: String,
        #[serde(rename = "deviceId")]
        device_id: String,
        #[serde(rename = "deviceName")]
        device_name: String,
    },
    Logout,
    RequestOfficerAccess {
        #[serde(rename = "stationId")]
        station_id: String,
        #[serde(rename = "deviceId")]
        device_id: String,
        #[serde(rename = "deviceName")]
        device_name: String,
    },
    GrantOfficerAccess {
        #[serde(rename = "targetAccountId")]
        target_account_id: String,
        #[serde(rename = "stationId")]
        station_id: String,
        note: Option<String>,
    },
    GrantOfficerByEmail {
        name: String,
        email: String,
        #[serde(rename = "stationId")]
        station_id: String,
    },
    RevokeOfficerAccess {
        #[serde(rename = "targetAccountId")]
        target_account_id: String,
        note: Option<String>,
    },
    TickQrCountdown,
    RotateStationQr {
        #[serde(rename = "stationId")]
        station_id: String,
        consumed: bool,
    },
    ScanToken {
        #[serde(rename = "rawToken")]
        raw_token: String,
        method: String,
        #[serde(rename = "targetStationId")]
        target_station_id: Option<String>,
    },
    ClearScanState,
    BorrowBike {
        #[serde(rename = "bikeId")]
        bike_id: String,
        #[serde(rename = "safetyChecked")]
        safety_checked: bool,
    },
    SubmitPhotoReturn {
        #[serde(rename = "stationId")]
        station_id: String,
        #[serde(rename = "photoDataUrl")]
        photo_data_url: Option<String>,
    },
    VerifyPhysicalReturn {
        #[serde(rename = "loanId")]
        loan_id: String,
        #[serde(rename = "isValid")]
        is_valid: bool,
    },
    ReportDamage {
        #[serde(rename = "historyId")]
        history_id: String,
        issue: Option<String>,
    },
    ResolveDamageTicket {
        #[serde(rename = "ticketId")]
        ticket_id: String,
    },
    RestoreSuspendedStudent {
        #[serde(rename = "accountId")]
        account_id: String,
    },
    SetPhase {
        phase: ImplementationPhase,
    },
    SelectStation {
        #[serde(rename = "stationId")]
        station_id: String,
    },
    MarkStockChecked,
    ResetSimulation,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct ActionResponse {
    pub ok: bool,
    pub message: String,
    pub code: String,
    pub state: TapRideState,
}
