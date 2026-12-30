pub mod dto;
pub mod panic_guard;

use dto::{DeviceCodeDto, LibraryDto, PlayerStateDto, UpcomingItemDto};
use mystify_audio::Spectrum;
use mystify_core::catalog::Track;
use mystify_core::login::{self, DevicePoll, DEFAULT_SCOPES};
use mystify_core::{actions, catalog, lyrics, user_data, ApiClient, AudioCache, AuthSession, Pathfinder, SpClient};
use mystify_player::Player;
use panic_guard::{ok_json, require_initialized_with};
use std::path::PathBuf;
use std::sync::{Arc, Mutex, OnceLock};

const AUDIO_CACHE_MAX_BYTES: u64 = 512 * 1024 * 1024;
const MAX_SPECTRUM_BANDS: usize = 64;

pub type StateWaker = Arc<dyn Fn() + Send + Sync + 'static>;

pub struct EngineState {
    pub rt: tokio::runtime::Runtime,
    pub cache_dir: PathBuf,
    pub session: Mutex<Option<AuthSession>>,
    pub player: Mutex<Option<Player>>,
    pub waker: Mutex<Option<StateWaker>>,
    pub spectrum: Mutex<Spectrum>,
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
            spectrum: Mutex::new(Spectrum::default()),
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

pub fn load_lyrics(track_json: &str) -> Result<String, String> {
    let state = engine()?;
    let session = require_session()?;
    let api = ApiClient::from_session(&session);
    let loaded = match serde_json::from_str::<Track>(track_json) {
        Ok(track) => state
            .rt
            .block_on(lyrics::load_lyrics_with_track(&api, &track.uri, Some(&track)))
            .map_err(|e| e.to_string())?,
        Err(parse_err) => {
            let v: serde_json::Value = serde_json::from_str(track_json)
                .map_err(|e| format!("invalid track JSON: {e} ({parse_err})"))?;
            let uri = v
                .get("uri")
                .and_then(|u| u.as_str())
                .filter(|u| !u.trim().is_empty())
                .ok_or_else(|| format!("missing track uri: {parse_err}"))?;
            state
                .rt
                .block_on(lyrics::load_lyrics(&api, uri))
                .map_err(|e| e.to_string())?
        }
    };
    serde_json::to_string(&loaded).map_err(|e| e.to_string())
}

pub fn are_in_library(uris_json: &str) -> Result<String, String> {
    let state = engine()?;
    let session = require_session()?;
    let uris: Vec<String> = serde_json::from_str(uris_json).map_err(|e| e.to_string())?;
    let api = ApiClient::from_session(&session);
    let pairs = state
        .rt
        .block_on(actions::are_in_library(&api, &uris))
        .map_err(|e| e.to_string())?;
    let mut map = serde_json::Map::new();
    for (uri, saved) in pairs {
        map.insert(uri, serde_json::Value::Bool(saved));
    }
    Ok(serde_json::Value::Object(map).to_string())
}

pub fn add_to_playlist(playlist_uri: &str, track_uri: &str) -> Result<String, String> {
    let state = engine()?;
    let session = require_session()?;
    let api = ApiClient::from_session(&session);
    let items = vec![track_uri.to_string()];
    state
        .rt
        .block_on(actions::add_to_playlist(
            &api,
            playlist_uri,
            &items,
            actions::PlaylistPosition::Bottom,
            None,
        ))
        .map_err(|e| e.to_string())?;
    Ok(ok_json())
}

pub fn create_playlist(name: &str, track_uri: &str) -> Result<String, String> {
    let state = engine()?;
    let session = require_session()?;
    let username = session
        .username()
        .filter(|u| !u.trim().is_empty())
        .ok_or_else(|| "Spotify username unavailable".to_string())?;
    let api = ApiClient::from_session(&session);
    let playlist_uri = state
        .rt
        .block_on(actions::create_playlist(
            &api,
            &username,
            name.trim(),
            actions::RootlistPosition::Top,
        ))
        .map_err(|e| e.to_string())?;
    if !track_uri.trim().is_empty() {
        let items = vec![track_uri.to_string()];
        let _ = state.rt.block_on(actions::add_to_playlist(
            &api,
            &playlist_uri,
            &items,
            actions::PlaylistPosition::Bottom,
            None,
        ));
    }
    Ok(serde_json::json!({ "uri": playlist_uri }).to_string())
}

pub fn resolve_jam_link(input: &str) -> Result<String, String> {
    let state = engine()?;
    let token = state
        .rt
        .block_on(mystify_core::jam::resolve_jam_token(input))
        .map_err(|e| format!("{e:?}"))?;
    Ok(serde_json::json!({ "token": token }).to_string())
}

pub fn register_local_folders(folders_json: &str) -> Result<String, String> {
    let _ = engine()?;
    let raw_folders: Vec<String> = serde_json::from_str(folders_json).map_err(|e| e.to_string())?;
    let folders: Vec<PathBuf> = raw_folders.into_iter().map(PathBuf::from).collect();
    let files = mystify_core::local_files::scan_and_register(&folders).map_err(|e| e.to_string())?;
    Ok(serde_json::json!({ "count": files.len() }).to_string())
}

pub fn scan_cast_speakers() -> Result<String, String> {
    use std::sync::atomic::{AtomicBool, Ordering};
    use std::time::Duration;

    let stop = Arc::new(AtomicBool::new(false));
    let found: Arc<Mutex<Vec<mystify_core::cast::Speaker>>> = Arc::new(Mutex::new(Vec::new()));
    let stop_bg = stop.clone();
    let found_bg = found.clone();
    let handle = std::thread::spawn(move || {
        mystify_core::cast::search(&stop_bg, Vec::new(), |list| {
            *found_bg.lock().unwrap_or_else(|e| e.into_inner()) = list;
        });
    });
    std::thread::sleep(Duration::from_millis(2500));
    stop.store(true, Ordering::Relaxed);
    let _ = handle.join();
    let list = found.lock().unwrap_or_else(|e| e.into_inner()).clone();
    let json: Vec<serde_json::Value> = list
        .into_iter()
        .map(|s| {
            serde_json::json!({
                "id": s.id,
                "name": s.name,
                "model": s.model,
                "video": s.video,
            })
        })
        .collect();
    serde_json::to_string(&json).map_err(|e| e.to_string())
}

pub fn set_eq(config_json: &str) -> Result<String, String> {
    let state = engine()?;
    let cfg = dto::parse_eq_config(config_json)?;
    let player = state
        .player
        .lock()
        .unwrap_or_else(|e| e.into_inner())
        .clone()
        .ok_or_else(|| "player not active".to_string())?;
    player.equalizer().configure(cfg);
    Ok(ok_json())
}

pub fn apply_audio_settings(settings_json: &str) -> Result<String, String> {
    let state = engine()?;
    let s = dto::parse_audio_settings(settings_json)?;
    let quality = mystify_core::spclient::AudioQuality::from_index(s.streaming_quality_index);
    mystify_core::spclient::set_audio_quality(quality);

    if let Some(player) = state.player.lock().unwrap_or_else(|e| e.into_inner()).clone() {
        let lufs = if s.normalize_volume {
            Some(dto::volume_level_lufs(&s.volume_level))
        } else {
            None
        };
        player.set_level(lufs);

        let crossfade_ms = if s.crossfade_enabled {
            u64::from(s.crossfade_secs) * 1000
        } else {
            0
        };
        player.send(mystify_player::PlayerCommand::SetTransitions {
            gapless: s.gapless_playback,
            crossfade_ms,
        });
        player.send(mystify_player::PlayerCommand::SetSmartCrossfade(s.smart_crossfade));
        player.send(mystify_player::PlayerCommand::SetAutoAdvance(s.auto_advance));
        player.send(mystify_player::PlayerCommand::SetKeepQueue(s.keep_queue));
        player.send(mystify_player::PlayerCommand::SetPauseOnDisconnect(s.pause_on_disconnect));
        let shuffle = match s.shuffle_mode.as_str() {
            "balanced" => mystify_player::ShuffleMode::Balanced,
            "fresh" => mystify_player::ShuffleMode::Fresh,
            "smart" => mystify_player::ShuffleMode::Smart,
            _ => mystify_player::ShuffleMode::Random,
        };
        player.send(mystify_player::PlayerCommand::SetShuffleMode(shuffle));
    }
    Ok(ok_json())
}

pub fn get_upcoming_queue() -> Result<String, String> {
    let state = engine()?;
    let items: Vec<UpcomingItemDto> = match state.player.lock().unwrap_or_else(|e| e.into_inner()).clone() {
        Some(player) => {
            let snap = player.snapshot();
            snap.upcoming
                .iter()
                .enumerate()
                .map(|(i, item)| UpcomingItemDto::from_item(i, item))
                .collect()
        }
        None => Vec::new(),
    };
    serde_json::to_string(&items).map_err(|e| e.to_string())
}

pub fn get_position_ms() -> i64 {
    ENGINE
        .get()
        .and_then(|s| s.player.lock().unwrap_or_else(|e| e.into_inner()).clone())
        .map(|p| p.snapshot().position_ms as i64)
        .unwrap_or(0)
}

pub fn get_spectrum(out: &mut [f32]) -> usize {
    let count = out.len().min(MAX_SPECTRUM_BANDS);
    if count == 0 {
        return 0;
    }
    let Some(state) = ENGINE.get() else {
        out[..count].fill(0.0);
        return 0;
    };
    let Some(player) = state.player.lock().unwrap_or_else(|e| e.into_inner()).clone() else {
        out[..count].fill(0.0);
        return 0;
    };
    let edges = dto::log_band_edges(count);
    let mut fft = state.spectrum.lock().unwrap_or_else(|e| e.into_inner());
    fft.read(player.equalizer(), &edges, &mut out[..count]);
    count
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
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeLoadLyrics(
        mut env: JNIEnv,
        _class: JClass,
        track_json: JString,
    ) -> jstring {
        let t = jstr_to_string(&mut env, &track_json);
        let out = panic_guard::guard_json(|| load_lyrics(&t));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeAreInLibrary(
        mut env: JNIEnv,
        _class: JClass,
        uris_json: JString,
    ) -> jstring {
        let u = jstr_to_string(&mut env, &uris_json);
        let out = panic_guard::guard_json(|| are_in_library(&u));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeAddToPlaylist(
        mut env: JNIEnv,
        _class: JClass,
        playlist_uri: JString,
        track_uri: JString,
    ) -> jstring {
        let p = jstr_to_string(&mut env, &playlist_uri);
        let t = jstr_to_string(&mut env, &track_uri);
        let out = panic_guard::guard_json(|| add_to_playlist(&p, &t));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeCreatePlaylist(
        mut env: JNIEnv,
        _class: JClass,
        name: JString,
        track_uri: JString,
    ) -> jstring {
        let n = jstr_to_string(&mut env, &name);
        let t = jstr_to_string(&mut env, &track_uri);
        let out = panic_guard::guard_json(|| create_playlist(&n, &t));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeSetEq(
        mut env: JNIEnv,
        _class: JClass,
        config_json: JString,
    ) -> jstring {
        let c = jstr_to_string(&mut env, &config_json);
        let out = panic_guard::guard_json(|| set_eq(&c));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeApplyAudioSettings(
        mut env: JNIEnv,
        _class: JClass,
        settings_json: JString,
    ) -> jstring {
        let s = jstr_to_string(&mut env, &settings_json);
        let out = panic_guard::guard_json(|| apply_audio_settings(&s));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeGetUpcomingQueue(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let out = panic_guard::guard_json(get_upcoming_queue);
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeResolveJamLink(
        mut env: JNIEnv,
        _class: JClass,
        link: JString,
    ) -> jstring {
        let l = jstr_to_string(&mut env, &link);
        let out = panic_guard::guard_json(|| resolve_jam_link(&l));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeRegisterLocalFolders(
        mut env: JNIEnv,
        _class: JClass,
        folders_json: JString,
    ) -> jstring {
        let f = jstr_to_string(&mut env, &folders_json);
        let out = panic_guard::guard_json(|| register_local_folders(&f));
        string_to_jstring(&env, out)
    }

    #[no_mangle]
    pub extern "system" fn Java_com_mystify_android_core_RustBridge_nativeScanCastSpeakers(
        env: JNIEnv,
        _class: JClass,
    ) -> jstring {
        let out = panic_guard::guard_json(scan_cast_speakers);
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
        let len = (env.get_array_length(&out).unwrap_or(0).max(0) as usize).min(MAX_SPECTRUM_BANDS);
        let mut buf = vec![0.0f32; len];
        let written = get_spectrum(&mut buf);
        if written > 0 {
            let _ = env.set_float_array_region(&out, 0, &buf[..written]);
        }
        written as jint
    }
}
