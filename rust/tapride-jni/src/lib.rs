use std::panic::{catch_unwind, AssertUnwindSafe};
use std::time::{SystemTime, UNIX_EPOCH};

use jni::objects::{JClass, JString};
use jni::sys::jstring;
use jni::JNIEnv;

use tapride_core::{build_qr_payload, dispatch_json, format_qr_token_input, init_state_json, ENGINE_VERSION};

fn now_epoch_ms() -> i64 {
    SystemTime::now()
        .duration_since(UNIX_EPOCH)
        .map(|d| d.as_millis() as i64)
        .unwrap_or(0)
}

fn to_jstring(env: &mut JNIEnv, value: String) -> jstring {
    env.new_string(value)
        .map(|s| s.into_raw())
        .unwrap_or(std::ptr::null_mut())
}

fn from_jstring(env: &mut JNIEnv, value: &JString) -> String {
    env.get_string(value)
        .map(|s| s.into())
        .unwrap_or_default()
}

#[no_mangle]
pub extern "system" fn Java_id_ac_umy_tapride_bridge_TapRideNativeBridge_nativeInitState(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    let result = catch_unwind(|| init_state_json(now_epoch_ms()))
        .unwrap_or_else(|_| "{}".to_string());
    to_jstring(&mut env, result)
}

#[no_mangle]
pub extern "system" fn Java_id_ac_umy_tapride_bridge_TapRideNativeBridge_nativeDispatch(
    mut env: JNIEnv,
    _class: JClass,
    state_json: JString,
    action_json: JString,
) -> jstring {
    let state_str = from_jstring(&mut env, &state_json);
    let action_str = from_jstring(&mut env, &action_json);
    let result = catch_unwind(AssertUnwindSafe(|| {
        dispatch_json(&state_str, &action_str, now_epoch_ms())
    }))
    .unwrap_or_else(|_| {
        r#"{"ok":false,"message":"Terjadi panic internal pada mesin Rust","code":"RUST_PANIC"}"#
            .to_string()
    });
    to_jstring(&mut env, result)
}

#[no_mangle]
pub extern "system" fn Java_id_ac_umy_tapride_bridge_TapRideNativeBridge_nativeBuildQrPayload(
    mut env: JNIEnv,
    _class: JClass,
    station_id: JString,
    token: JString,
) -> jstring {
    let st = from_jstring(&mut env, &station_id);
    let tok = from_jstring(&mut env, &token);
    let result = catch_unwind(AssertUnwindSafe(|| build_qr_payload(&st, &tok)))
        .unwrap_or_else(|_| "TAPRIDE:".to_string());
    to_jstring(&mut env, result)
}

#[no_mangle]
pub extern "system" fn Java_id_ac_umy_tapride_bridge_TapRideNativeBridge_nativeFormatQrInput(
    mut env: JNIEnv,
    _class: JClass,
    raw: JString,
) -> jstring {
    let raw_str = from_jstring(&mut env, &raw);
    let result = catch_unwind(AssertUnwindSafe(|| format_qr_token_input(&raw_str)))
        .unwrap_or_default();
    to_jstring(&mut env, result)
}

#[no_mangle]
pub extern "system" fn Java_id_ac_umy_tapride_bridge_TapRideNativeBridge_nativeGetEngineVersion(
    mut env: JNIEnv,
    _class: JClass,
) -> jstring {
    to_jstring(&mut env, ENGINE_VERSION.to_string())
}
