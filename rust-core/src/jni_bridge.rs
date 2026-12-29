use jni::objects::{JClass, JString};
use jni::sys::{jint, jlong, jstring};
use jni::JNIEnv;

use crate::api;

fn read_jstring(env: &mut JNIEnv, input: &JString) -> Result<String, String> {
    env.get_string(input)
        .map(|s| s.into())
        .map_err(|e| format!("Failed to read JNI string: {}", e))
}

fn to_jstring(env: &JNIEnv, value: &str) -> jstring {
    match env.new_string(value) {
        Ok(s) => s.into_raw(),
        Err(_) => std::ptr::null_mut(),
    }
}

fn jni_error_json(msg: &str) -> String {
    serde_json::json!({ "ok": false, "error": msg }).to_string()
}

#[no_mangle]
pub extern "system" fn Java_com_chilltimer_core_NativeBridge_listBrandsJson<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
) -> jstring {
    let out = api::list_brands_json();
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_chilltimer_core_NativeBridge_encodeAcCommandJson<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    brand_id: JString<'local>,
    command_json: JString<'local>,
) -> jstring {
    let out = match (
        read_jstring(&mut env, &brand_id),
        read_jstring(&mut env, &command_json),
    ) {
        (Ok(b), Ok(c)) => api::encode_ac_command_json(&b, &c),
        (Err(e), _) | (_, Err(e)) => jni_error_json(&e),
    };
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_chilltimer_core_NativeBridge_encodeBrandOffJson<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    brand_id: JString<'local>,
) -> jstring {
    let out = match read_jstring(&mut env, &brand_id) {
        Ok(b) => api::encode_brand_off_json(&b),
        Err(e) => jni_error_json(&e),
    };
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_chilltimer_core_NativeBridge_parseCustomIrJson<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    format: JString<'local>,
    input: JString<'local>,
) -> jstring {
    let out = match (
        read_jstring(&mut env, &format),
        read_jstring(&mut env, &input),
    ) {
        (Ok(f), Ok(i)) => api::parse_custom_ir_json(&f, &i),
        (Err(e), _) | (_, Err(e)) => jni_error_json(&e),
    };
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_chilltimer_core_NativeBridge_computeNextTriggerJson<'local>(
    mut env: JNIEnv<'local>,
    _class: JClass<'local>,
    schedule_json: JString<'local>,
    now_epoch_ms: jlong,
    tz_offset_mins: jint,
) -> jstring {
    let out = match read_jstring(&mut env, &schedule_json) {
        Ok(s) => api::compute_next_trigger_json(&s, now_epoch_ms as i64, tz_offset_mins as i32),
        Err(e) => jni_error_json(&e),
    };
    to_jstring(&env, &out)
}

#[no_mangle]
pub extern "system" fn Java_com_chilltimer_core_NativeBridge_computeSleepTimerJson<'local>(
    env: JNIEnv<'local>,
    _class: JClass<'local>,
    duration_mins: jint,
    now_epoch_ms: jlong,
    pre_fire_reminder_mins: jint,
) -> jstring {
    let out = api::compute_sleep_timer_json(
        duration_mins as i32,
        now_epoch_ms as i64,
        pre_fire_reminder_mins as i32,
    );
    to_jstring(&env, &out)
}
