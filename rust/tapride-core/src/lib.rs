pub mod engine;
pub mod models;
pub mod qr;
pub mod seed;

pub use engine::dispatch;
pub use models::{ActionRequest, ActionResponse, TapRideState};
pub use qr::{build_qr_payload, extract_token_from_scan, format_qr_token_input};
pub use seed::create_initial_state;

pub const ENGINE_VERSION: &str = "tapride-core/1.0.0";

pub fn init_state_json(now_ms: i64) -> String {
    let state = create_initial_state(now_ms);
    serde_json::to_string(&state).unwrap_or_else(|_| "{}".to_string())
}

pub fn dispatch_json(state_json: &str, action_json: &str, now_ms: i64) -> String {
    let state: TapRideState = match serde_json::from_str(state_json) {
        Ok(parsed) => parsed,
        Err(err) => {
            let fallback = ActionResponse {
                ok: false,
                message: format!("State JSON tidak valid: {err}"),
                code: "INVALID_STATE_JSON".to_string(),
                state: create_initial_state(now_ms),
            };
            return serde_json::to_string(&fallback).unwrap_or_else(|_| {
                r#"{"ok":false,"message":"Serialize error","code":"INTERNAL_ERROR"}"#.to_string()
            });
        }
    };

    let action: ActionRequest = match serde_json::from_str(action_json) {
        Ok(parsed) => parsed,
        Err(err) => {
            let resp = ActionResponse {
                ok: false,
                message: format!("Action JSON tidak valid: {err}"),
                code: "INVALID_ACTION_JSON".to_string(),
                state,
            };
            return serde_json::to_string(&resp).unwrap_or_else(|_| {
                r#"{"ok":false,"message":"Serialize error","code":"INTERNAL_ERROR"}"#.to_string()
            });
        }
    };

    let response = dispatch(state, action, now_ms);
    serde_json::to_string(&response).unwrap_or_else(|_| {
        r#"{"ok":false,"message":"Serialize error","code":"INTERNAL_ERROR"}"#.to_string()
    })
}
