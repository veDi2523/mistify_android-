pub mod dto;
pub mod panic_guard;

use dto::{DeviceCodeDto, LibraryDto, PlayerStateDto};
use mystify_core::login::{self, DevicePoll, DEFAULT_SCOPES};
use mystify_core::{actions, catalog, user_data, ApiClient, AudioCache, AuthSession, Pathfinder, SpClient};
use mystify_player::Player;
use panic_guard::{error_json, ok_json, require_initialized_with};
use std::path::PathBuf;
use std::sync::{Arc, Mutex, OnceLock};

const AUDIO_CACHE_MAX_BYTES: u64 = 512 * 1024 * 1024;

pub type StateWaker = Arc<dyn Fn() + Send + Sync + 'static>;

pub struct EngineState {
    pub rt: tokio::runtime::Runtime,
    pub cache_dir: PathBuf,
    pub session: Mutex<Option<AuthSession>>,
    pub player: Mutex<Option<Player>>,
    pub waker: Mutex<Option<StateWaker>>,
}

static ENGINE: OnceLock<EngineState> = OnceLock::new();
static INIT_LOCK: Mutex<()> = Mutex::new(());

pub fn init_engine(data_dir: PathBuf, cache_dir: PathBuf) -> Result<String, String> {
    let _guard = INIT_LOCK.lock().unwrap_or_else(|e| e.into_inner());
    let _ = std::fs::create_dir_all(&data_dir);
    let _ = std::fs::create_dir_all(&cache_dir);
    let logs_dir = data_dir.join("logs");
    let _ = std::fs::create_dir_all(&logs_dir);
    install_crash_hook(logs_dir.join("last-crash.log"));

    user_data::set_data_dir(data_dir);

    if ENGINE.get().is_none() {
        let rt = tokio::runtime::Builder::new_multi_thread()
            .worker_threads(2)
            .enable_all()
            .build()
            .map_err(|e| format!("failed to start async runtime: {e}"))?;
        let state = EngineState {
            rt,
            cache_dir: cache_dir.clone(),
            session: Mutex::new(None),
            player: Mutex::new(None),
            waker: Mutex::new(None),
        };
        let _ = ENGINE.set(state);
    }

    let has_active_session = ENGINE
        .get()
        .is_some_and(|s| s.session.lock().unwrap_or_else(|e| e.into_inner()).is_some());
    if !has_active_session {
        if let Some(saved) = AuthSession::saved() {
            activate_session(saved);
        }
    }
    Ok(ok_json())
}

fn install_crash_hook(path: PathBuf) {
    static INSTALLED: OnceLock<()> = OnceLock::new();
    if INSTALLED.set(()).is_ok() {
        std::panic::set_hook(Box::new(move |info| {
            let msg = format!("{info}\n");
            let _ = std::fs::write(&path, msg);
        }));
    }
}

fn engine() -> Result<&'static EngineState, String> {
    require_initialized_with(ENGINE.get())
}

fn activate_session(session: AuthSession) {
    let Some(state) = ENGINE.get() else {
        return;
    };
    let mut player_guard = state.player.lock().unwrap_or_else(|e| e.into_inner());
    if let Some(old) = player_guard.take() {
        old.stop();
    }
    let cache = AudioCache::new(state.cache_dir.clone(), AUDIO_CACHE_MAX_BYTES);
    let player = Player::spawn_with(session.clone(), cache);
    if let Some(waker) = state.waker.lock().unwrap_or_else(|e| e.into_inner()).clone() {
        player.set_waker(move || waker());
    }
    *state.session.lock().unwrap_or_else(|e| e.into_inner()) = Some(session);
    *player_guard = Some(player);
}

fn require_session() -> Result<AuthSession, String> {
    let state = engine()?;
    if let Some(s) = state.session.lock().unwrap_or_else(|e| e.into_inner()).clone() {
        return Ok(s);
    }
    if let Some(saved) = AuthSession::saved() {
        activate_session(saved.clone());
        return Ok(saved);
    }
    Err("not signed in".to_string())
}

pub fn set_state_waker(waker: StateWaker) -> Result<(), String> {
    let state = engine()?;
    *state.waker.lock().unwrap_or_else(|e| e.into_inner()) = Some(waker.clone());
    if let Some(player) = state.player.lock().unwrap_or_else(|e| e.into_inner()).clone() {
        player.set_waker(move || waker());
    }
    Ok(())
}

pub fn has_session() -> bool {
    ENGINE
        .get()
        .and_then(|s| s.session.lock().unwrap_or_else(|e| e.into_inner()).clone())
        .is_some()
        || (ENGINE.get().is_some() && AuthSession::saved().is_some())
}

pub fn get_session_info() -> Result<String, String> {
    let state = engine()?;
    let session = state
        .session
        .lock()
        .unwrap_or_else(|e| e.into_inner())
        .clone()
        .or_else(|| {
            let s = AuthSession::saved()?;
            activate_session(s.clone());
            Some(s)
        });
    let json = match session {
        Some(s) => match state.rt.block_on(s.token()) {
            Ok(_) => serde_json::json!({
                "authenticated": true,
                "username": s.username(),
            }),
            Err(err) if mystify_core::auth::login_rejected(&err) => {
                let _ = logout();
                serde_json::json!({
                    "authenticated": false,
                    "username": serde_json::Value::Null,
                })
            }
            Err(_) => serde_json::json!({
                "authenticated": true,
                "username": s.username(),
            }),
        },
        None => serde_json::json!({
            "authenticated": false,
            "username": serde_json::Value::Null,
        }),
    };
    Ok(json.to_string())
}

pub fn start_device_login() -> Result<String, String> {
    let state = engine()?;
    let code = state
        .rt
        .block_on(login::start_device_login(DEFAULT_SCOPES))
        .map_err(|e| e.to_string())?;
    serde_json::to_string(&DeviceCodeDto::from(code)).map_err(|e| e.to_string())
}

pub fn poll_device_login(device_code: &str) -> Result<String, String> {
    let state = engine()?;
    let poll = state
        .rt
        .block_on(login::poll_device_token(device_code))
        .map_err(|e| e.to_string())?;
    let json = match poll {
        DevicePoll::Pending => serde_json::json!({ "status": "pending" }),
        DevicePoll::SlowDown => serde_json::json!({ "status": "slow_down" }),
        DevicePoll::Expired => serde_json::json!({ "status": "expired" }),
        DevicePoll::Denied => serde_json::json!({ "status": "denied" }),
        DevicePoll::Approved(mut stored) => {
            if stored.username.as_deref().unwrap_or("").trim().is_empty() {
                stored.username = state
                    .rt
                    .block_on(login::fetch_current_username(&stored.access_token));
            }
            let username = dto::validate_authorized_username(stored.username.as_deref())?;
            stored.username = Some(username.clone());
            login::save_stored_session(&stored).map_err(|e| e.to_string())?;
            if let Some(session) = AuthSession::saved() {
                activate_session(session);
            } else {
                return Err("failed to activate saved Spotify session".to_string());
            }
            serde_json::json!({ "status": "authorized", "username": username })
        }
    };
    Ok(json.to_string())
}

pub fn logout() -> Result<String, String> {
    let state = engine()?;
    if let Some(player) = state.player.lock().unwrap_or_else(|e| e.into_inner()).take() {
        player.stop();
    }
    *state.session.lock().unwrap_or_else(|e| e.into_inner()) = None;
    let _ = login::logout();
    Ok(ok_json())
}

pub fn load_home() -> Result<String, String> {
    let state = engine()?;
    let session = require_session()?;
    let pf = Pathfinder::new(ApiClient::from_session(&session));
    let home = state
        .rt
        .block_on(catalog::load_home(&pf, ""))
        .map_err(|e| e.to_string())?;
    serde_json::to_string(&home).map_err(|e| e.to_string())
}

pub fn search(query: &str) -> Result<String, String> {
    let state = engine()?;
    let session = require_session()?;
    let pf = Pathfinder::new(ApiClient::from_session(&session));
    let res = state
        .rt
        .block_on(catalog::load_search(&pf, query))
        .map_err(|e| e.to_string())?;
    serde_json::to_string(&res).map_err(|e| e.to_string())
}

pub fn load_library() -> Result<String, String> {
    let state = engine()?;
    let session = require_session()?;
    let viewer = session.username();
    let pf = Pathfinder::new(ApiClient::from_session(&session));
    let lib = state
        .rt
        .block_on(catalog::load_library_v3(&pf, viewer.as_deref()))
        .map_err(|e| e.to_string())?;
    serde_json::to_string(&LibraryDto {
        items: lib.items,
        total_count: lib.total_count,
    })
    .map_err(|e| e.to_string())
}

pub fn load_liked_songs() -> Result<String, String> {
    let state = engine()?;
    let session = require_session()?;
    let viewer = session.username();
    let api = ApiClient::from_session(&session);
    let sp = SpClient::new(api.clone());
    let page = state
        .rt
        .block_on(catalog::load_liked_songs_for(&sp, &api, viewer.as_deref()))
        .map_err(|e| e.to_string())?;
    serde_json::to_string(&page).map_err(|e| e.to_string())
}

pub fn load_playlist(uri: &str) -> Result<String, String> {
    let state = engine()?;
    let session = require_session()?;
    let api = ApiClient::from_session(&session);
    let sp = SpClient::new(api.clone());
    let page = state
        .rt
        .block_on(catalog::load_playlist(&sp, &api, uri))
        .map_err(|e| e.to_string())?;
    serde_json::to_string(&page).map_err(|e| e.to_string())
}

pub fn load_album(uri: &str) -> Result<String, String> {
    let state = engine()?;
    let session = require_session()?;
    let pf = Pathfinder::new(ApiClient::from_session(&session));
    let page = state
        .rt
        .block_on(catalog::load_album(&pf, uri))
        .map_err(|e| e.to_string())?;
    serde_json::to_string(&page).map_err(|e| e.to_string())
}

pub fn load_artist(uri: &str) -> Result<String, String> {
    let state = engine()?;
    let session = require_session()?;
    let pf = Pathfinder::new(ApiClient::from_session(&session));
    let page = state
        .rt
        .block_on(catalog::load_artist(&pf, uri))
        .map_err(|e| e.to_string())?;
    serde_json::to_string(&page).map_err(|e| e.to_string())
}

pub fn like_tracks(uris_json: &str, like: bool) -> Result<String, String> {
    let state = engine()?;
    let session = require_session()?;
    let uris: Vec<String> = serde_json::from_str(uris_json).map_err(|e| e.to_string())?;
    let api = ApiClient::from_session(&session);
    let res = state.rt.block_on(async move {
        if like {
            actions::like_tracks(&api, &uris).await
        } else {
            actions::unlike_tracks(&api, &uris).await
        }
    });
    res.map_err(|e| e.to_string())?;
    Ok(ok_json())
}

pub fn send_player_command(command_json: &str) -> Result<String, String> {
    let state = engine()?;
    let cmd = dto::parse_command(command_json)?;
    let player = state
        .player
        .lock()
        .unwrap_or_else(|e| e.into_inner())
        .clone()
        .ok_or_else(|| "player not active (sign in required)".to_string())?;
    player.send(cmd);
    Ok(ok_json())
}

pub fn get_player_state() -> Result<String, String> {
    let state = engine()?;
    let dto = match state.player.lock().unwrap_or_else(|e| e.into_inner()).clone() {
        Some(player) => PlayerStateDto::from(player.snapshot().as_ref()),
        None => PlayerStateDto::from(&mystify_player::PlayerState::default()),
    };
    serde_json::to_string(&dto).map_err(|e| e.to_string())
}

pub fn get_position_ms() -> i64 {
    ENGINE
        .get()
        .and_then(|s| s.player.lock().unwrap_or_else(|e| e.into_inner()).clone())
        .map(|p| p.snapshot().position_ms as i64)
        .unwrap_or(0)
}

pub fn get_spectrum(out: &mut [f32]) -> usize {
    out.fill(0.0);
    0
}

#[allow(dead_code)]
fn _error_json_used(msg: &str) -> String {
    error_json(msg)
}

#[cfg(target_os = "android")]
mod jni_api {
    use super::*;
    use jni::objects::{GlobalRef, JClass, JFloatArray, JObject, JString};
    use jni::sys::{jboolean, jint, jlong, jstring, JNI_FALSE, JNI_TRUE};
    use jni::{JNIEnv, JavaVM};
    use std::ffi::c_void;
    use std::sync::atomic::{AtomicBool, Ordering};

    static NDK_CTX_INIT: AtomicBool = AtomicBool::new(false);

    fn jstr_to_string(env: &mut JNIEnv, s: &JString) -> String {
        env.get_string(s)
            .map(|js| js.into())
            .unwrap_or_default()
    }

    fn string_to_jstring(env: &JNIEnv, s: String) -> jstring {
        env.new_string(s)
            .map(|js| js.into_raw())
            .unwrap_or(std::ptr::null_mut())
    }

    fn spawn_waker(vm: JavaVM, callback: GlobalRef) -> StateWaker {
        Arc::new(move || {
            if let Ok(mut env) = vm.attach_current_thread() {
                let _ = env.call_method(callback.as_obj(), "onStateChanged", "()V", &[]);
                if env.exception_check().unwrap_or(false) {
                    let _ = env.exception_clear();
                }
            }
        })
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeInit(
        mut env: JNIEnv,
        _class: JClass,
        context: JObject,
        data_dir: JString,
        cache_dir: JString,
    ) -> jstring {
        let out = panic_guard::guard_json(|| {
            if !NDK_CTX_INIT.load(Ordering::SeqCst) {
                let _lock = INIT_LOCK.lock().unwrap_or_else(|e| e.into_inner());
                if !NDK_CTX_INIT.load(Ordering::SeqCst) {
                    let vm = env.get_java_vm().map_err(|e| e.to_string())?;
                    let ctx_ref = env.new_global_ref(context).map_err(|e| e.to_string())?;
                    let ctx_ptr = ctx_ref.as_obj().as_raw() as *mut c_void;
                    let vm_ptr = vm.get_java_vm_pointer() as *mut c_void;
                    std::mem::forget(ctx_ref);
                    unsafe {
                        ndk_context::initialize_android_context(vm_ptr, ctx_ptr);
                    }
                    NDK_CTX_INIT.store(true, Ordering::SeqCst);
                }
            }
            let data = PathBuf::from(jstr_to_string(&mut env, &data_dir));
            let cache = PathBuf::from(jstr_to_string(&mut env, &cache_dir));
            init_engine(data, cache)
        });
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeSetStateListener(
        env: JNIEnv,
        _class: JClass,
        listener: JObject,
    ) {
        let _ = panic_guard::guard_json(|| {
            let vm = env.get_java_vm().map_err(|e| e.to_string())?;
            let global = env.new_global_ref(listener).map_err(|e| e.to_string())?;
            set_state_waker(spawn_waker(vm, global))?;
            Ok(ok_json())
        });
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeHasSession(
        _env: JNIEnv,
        _class: JClass,
    ) -> jboolean {
        if has_session() { JNI_TRUE } else { JNI_FALSE }
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeGetSessionInfo(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let out = panic_guard::guard_json(get_session_info);
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeStartDeviceLogin(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let out = panic_guard::guard_json(start_device_login);
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativePollDeviceLogin(
        mut env: JNIEnv,
        _class: JClass,
        device_code: JString,
    ) -> jstring {
        let code = jstr_to_string(&mut env, &device_code);
        let out = panic_guard::guard_json(|| poll_device_login(&code));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeLogout(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let out = panic_guard::guard_json(logout);
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeLoadHome(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let out = panic_guard::guard_json(load_home);
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeSearch(
        mut env: JNIEnv,
        _class: JClass,
        query: JString,
    ) -> jstring {
        let q = jstr_to_string(&mut env, &query);
        let out = panic_guard::guard_json(|| search(&q));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeLoadLibrary(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let out = panic_guard::guard_json(load_library);
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeLoadLikedSongs(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let out = panic_guard::guard_json(load_liked_songs);
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeLoadPlaylist(
        mut env: JNIEnv,
        _class: JClass,
        uri: JString,
    ) -> jstring {
        let u = jstr_to_string(&mut env, &uri);
        let out = panic_guard::guard_json(|| load_playlist(&u));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeLoadAlbum(
        mut env: JNIEnv,
        _class: JClass,
        uri: JString,
    ) -> jstring {
        let u = jstr_to_string(&mut env, &uri);
        let out = panic_guard::guard_json(|| load_album(&u));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeLoadArtist(
        mut env: JNIEnv,
        _class: JClass,
        uri: JString,
    ) -> jstring {
        let u = jstr_to_string(&mut env, &uri);
        let out = panic_guard::guard_json(|| load_artist(&u));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeLikeTracks(
        mut env: JNIEnv,
        _class: JClass,
        uris_json: JString,
        like: jboolean,
    ) -> jstring {
        let uris = jstr_to_string(&mut env, &uris_json);
        let out = panic_guard::guard_json(|| like_tracks(&uris, like == JNI_TRUE));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeSendPlayerCommand(
        mut env: JNIEnv,
        _class: JClass,
        command_json: JString,
    ) -> jstring {
        let cmd = jstr_to_string(&mut env, &command_json);
        let out = panic_guard::guard_json(|| send_player_command(&cmd));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeGetPlayerState(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let out = panic_guard::guard_json(get_player_state);
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeGetPositionMs(
        _env: JNIEnv,
        _class: JClass,
    ) -> jlong {
        get_position_ms()
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeGetSpectrum(
        env: JNIEnv,
        _class: JClass,
        out: JFloatArray,
    ) -> jint {
        let len = env.get_array_length(&out).unwrap_or(0).max(0) as usize;
        let mut buf = vec![0.0f32; len];
        let written = get_spectrum(&mut buf);
        if written > 0 {
            let _ = env.set_float_array_region(&out, 0, &buf[..written]);
        }
        written as jint
    }
}
