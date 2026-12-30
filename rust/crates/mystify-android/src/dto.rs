use mystify_audio::eq::{EqConfig, EqEffect, EQ_MAX_DB};
use mystify_core::catalog::{LibraryItem, Track};
use mystify_core::login::DeviceCode;
use mystify_player::{PlayerCommand, PlayerState, RepeatMode, ShuffleMode, UpcomingItem, UpcomingSource};
use serde::{Deserialize, Serialize};

#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct PlayerStateDto {
    pub now_playing: Option<Track>,
    pub context_uri: String,
    pub context_label: String,
    pub context_len: usize,
    pub context_index: usize,
    pub shuffle: bool,
    pub repeat: &'static str,
    pub auto_advance: bool,
    pub audio_loading: bool,
    pub playing: bool,
    pub paused: bool,
    pub position_ms: u64,
    pub duration_ms: u64,
    pub volume: f32,
    pub error: Option<String>,
    pub format_label: String,
    pub queued_count: usize,
    pub upcoming_count: usize,
    pub playback_generation: u64,
}

impl From<&PlayerState> for PlayerStateDto {
    fn from(s: &PlayerState) -> Self {
        let repeat = match s.repeat {
            RepeatMode::Off => "off",
            RepeatMode::Context => "context",
            RepeatMode::Track => "track",
        };
        Self {
            now_playing: s.now_playing.clone(),
            context_uri: s.context_uri.clone(),
            context_label: s.context_label.clone(),
            context_len: s.context_len,
            context_index: s.context_index,
            shuffle: s.shuffle,
            repeat,
            auto_advance: s.auto_advance,
            audio_loading: s.audio_loading,
            playing: s.playing,
            paused: s.paused,
            position_ms: s.position_ms,
            duration_ms: s.duration_ms,
            volume: s.volume,
            error: s.error.clone(),
            format_label: s.format_label.clone(),
            queued_count: s.queued_count,
            upcoming_count: s.upcoming.len(),
            playback_generation: s.playback_generation,
        }
    }
}

#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct UpcomingItemDto {
    pub index: usize,
    pub source: &'static str,
    pub track: Track,
}

impl UpcomingItemDto {
    pub fn from_item(index: usize, item: &UpcomingItem) -> Self {
        let source = match item.source {
            UpcomingSource::UserQueue(_) => "queue",
            UpcomingSource::Context(_) => "context",
            UpcomingSource::Autoplay(_) => "autoplay",
            UpcomingSource::SmartShuffle(_) => "smart",
        };
        Self {
            index,
            source,
            track: item.track.clone(),
        }
    }
}

#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct DeviceCodeDto {
    pub device_code: String,
    pub user_code: String,
    pub verification_uri: String,
    pub verification_uri_complete: String,
    pub expires_in: u64,
    pub interval: u64,
}

impl From<DeviceCode> for DeviceCodeDto {
    fn from(d: DeviceCode) -> Self {
        Self {
            device_code: d.device_code,
            user_code: d.user_code,
            verification_uri: d.verification_uri,
            verification_uri_complete: d.verification_uri_complete,
            expires_in: d.expires_in,
            interval: d.interval,
        }
    }
}

#[derive(Clone, Debug, Serialize)]
#[serde(rename_all = "camelCase")]
pub struct LibraryDto {
    pub items: Vec<LibraryItem>,
    pub total_count: u64,
}

#[derive(Clone, Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct EqConfigDto {
    #[serde(default)]
    pub enabled: bool,
    #[serde(default)]
    pub gains: Vec<f32>,
    #[serde(default)]
    pub effect_index: usize,
    #[serde(default)]
    pub pitch_semitones: f32,
    #[serde(default)]
    pub pitch_current_only: bool,
    #[serde(default = "default_true")]
    pub auto_preamp: bool,
}

fn default_true() -> bool {
    true
}

pub fn parse_eq_config(json: &str) -> Result<EqConfig, String> {
    let dto: EqConfigDto = serde_json::from_str(json).map_err(|e| format!("invalid eq config: {e}"))?;
    let mut gains = [0.0f32; 12];
    for (dst, &val) in gains.iter_mut().zip(dto.gains.iter()) {
        *dst = if val.is_finite() {
            val.clamp(-EQ_MAX_DB, EQ_MAX_DB)
        } else {
            0.0
        };
    }
    let pitch = if dto.pitch_semitones.is_finite() {
        dto.pitch_semitones.clamp(-12.0, 12.0)
    } else {
        0.0
    };
    Ok(EqConfig {
        enabled: dto.enabled,
        gains,
        preamp: if dto.auto_preamp { None } else { Some(0.0) },
        effect: EqEffect::from_index(dto.effect_index),
        pitch_semitones: pitch,
        pitch_current_only: dto.pitch_current_only,
    })
}

#[derive(Clone, Debug, Deserialize)]
#[serde(rename_all = "camelCase")]
pub struct AudioSettingsDto {
    #[serde(default)]
    pub streaming_quality_index: usize,
    #[serde(default = "default_true")]
    pub normalize_volume: bool,
    #[serde(default = "default_normal")]
    pub volume_level: String,
    #[serde(default)]
    pub crossfade_enabled: bool,
    #[serde(default = "default_crossfade_secs")]
    pub crossfade_secs: u8,
    #[serde(default = "default_true")]
    pub smart_crossfade: bool,
    #[serde(default = "default_true")]
    pub gapless_playback: bool,
    #[serde(default = "default_true")]
    pub auto_advance: bool,
    #[serde(default = "default_random")]
    pub shuffle_mode: String,
    #[serde(default)]
    pub keep_queue: bool,
    #[serde(default = "default_true")]
    pub pause_on_disconnect: bool,
}

fn default_normal() -> String {
    "normal".to_string()
}

fn default_random() -> String {
    "random".to_string()
}

fn default_crossfade_secs() -> u8 {
    5
}

pub fn volume_level_lufs(level: &str) -> f32 {
    match level.to_ascii_lowercase().as_str() {
        "loud" => -11.0,
        "quiet" => -19.0,
        _ => -14.0,
    }
}

pub fn parse_audio_settings(json: &str) -> Result<AudioSettingsDto, String> {
    let mut dto: AudioSettingsDto =
        serde_json::from_str(json).map_err(|e| format!("invalid audio settings: {e}"))?;
    dto.streaming_quality_index = dto.streaming_quality_index.min(5);
    dto.crossfade_secs = dto.crossfade_secs.clamp(1, 12);
    Ok(dto)
}

pub fn log_band_edges(bands: usize) -> Vec<f32> {
    let min_hz = 32.0f32;
    let max_hz = 16_000.0f32;
    let ratio = max_hz / min_hz;
    (0..=bands)
        .map(|i| min_hz * ratio.powf(i as f32 / bands.max(1) as f32))
        .collect()
}

#[derive(Clone, Debug, Deserialize)]
#[serde(tag = "type")]
pub enum CommandDto {
    PlayContext {
        label: String,
        uri: String,
        tracks: Vec<Track>,
        start: usize,
    },
    PlayTrack {
        track: Track,
    },
    TogglePause,
    Pause,
    Next,
    Previous,
    SeekMs {
        ms: u64,
    },
    SetVolume {
        volume: f32,
    },
    ToggleShuffle,
    SetShuffleMode {
        mode: String,
    },
    SetSmartCrossfade {
        enabled: bool,
    },
    CycleRepeat,
    SetRepeat {
        mode: String,
    },
    PlayNext {
        track: Track,
    },
    AddToQueue {
        track: Track,
    },
    PlayUpcoming {
        index: usize,
    },
    MoveUpcoming {
        from: usize,
        to: usize,
    },
    ClearUpcoming,
    Stop,
}

pub fn validate_authorized_username(username: Option<&str>) -> Result<String, String> {
    username
        .map(str::trim)
        .filter(|s| !s.is_empty())
        .map(str::to_string)
        .ok_or_else(|| "Spotify sign-in succeeded, but account profile could not be loaded".to_string())
}

pub fn parse_command(json: &str) -> Result<PlayerCommand, String> {
    let dto: CommandDto = serde_json::from_str(json).map_err(|e| format!("invalid command: {e}"))?;
    Ok(match dto {
        CommandDto::PlayContext {
            label,
            uri,
            tracks,
            start,
        } => PlayerCommand::PlayContext {
            label,
            uri,
            tracks,
            start,
        },
        CommandDto::PlayTrack { track } => PlayerCommand::PlayTrack(track),
        CommandDto::TogglePause => PlayerCommand::TogglePause,
        CommandDto::Pause => PlayerCommand::SetPaused(true),
        CommandDto::Next => PlayerCommand::Next,
        CommandDto::Previous => PlayerCommand::Previous,
        CommandDto::SeekMs { ms } => PlayerCommand::SeekMs(ms),
        CommandDto::SetVolume { volume } => PlayerCommand::SetVolume(volume.clamp(0.0, 1.0)),
        CommandDto::ToggleShuffle => PlayerCommand::ToggleShuffle,
        CommandDto::SetShuffleMode { mode } => {
            let parsed = match mode.as_str() {
                "balanced" => ShuffleMode::Balanced,
                "fresh" => ShuffleMode::Fresh,
                "smart" => ShuffleMode::Smart,
                _ => ShuffleMode::Random,
            };
            PlayerCommand::SetShuffleMode(parsed)
        }
        CommandDto::SetSmartCrossfade { enabled } => PlayerCommand::SetSmartCrossfade(enabled),
        CommandDto::CycleRepeat => PlayerCommand::CycleRepeat,
        CommandDto::SetRepeat { mode } => {
            let parsed = match mode.as_str() {
                "track" | "one" => RepeatMode::Track,
                "context" | "all" => RepeatMode::Context,
                _ => RepeatMode::Off,
            };
            PlayerCommand::SetRepeat(parsed)
        }
        CommandDto::PlayNext { track } => PlayerCommand::PlayNext(track),
        CommandDto::AddToQueue { track } => PlayerCommand::AddToQueue(track),
        CommandDto::PlayUpcoming { index } => PlayerCommand::PlayUpcoming(index),
        CommandDto::MoveUpcoming { from, to } => PlayerCommand::MoveUpcoming { from, to },
        CommandDto::ClearUpcoming => PlayerCommand::ClearUpcoming,
        CommandDto::Stop => PlayerCommand::Stop,
    })
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parse_seek_command() {
        let cmd = parse_command(r#"{"type":"SeekMs","ms":12345}"#).unwrap();
        match cmd {
            PlayerCommand::SeekMs(12345) => {}
            _ => panic!("unexpected command variant"),
        }
    }

    #[test]
    fn parse_unknown_command_returns_error() {
        let Err(err) = parse_command(r#"{"type":"Unknown"}"#) else {
            panic!("expected error for unknown command");
        };
        assert!(!err.is_empty());
    }

    #[test]
    fn player_state_dto_serializes_cleanly() {
        let state = mystify_player::PlayerState::default();
        let dto = PlayerStateDto::from(&state);
        let json = serde_json::to_string(&dto).unwrap();
        let v: serde_json::Value = serde_json::from_str(&json).unwrap();
        assert_eq!(v["playing"], false);
        assert_eq!(v["repeat"], "off");
        assert!(v["nowPlaying"].is_null());
    }

    #[test]
    fn parse_play_track_with_playcount_null_succeeds() {
        let raw = r#"{
            "type": "PlayTrack",
            "track": {
                "uri": "spotify:track:abc",
                "title": "Song",
                "artists": [],
                "artist_names": "Artist",
                "album": null,
                "duration_ms": 180000,
                "art": {"sources": []},
                "color": null,
                "playable": true,
                "explicit": false,
                "track_number": 1,
                "disc_number": 1,
                "playcount": null
            }
        }"#;
        let cmd = parse_command(raw);
        assert!(cmd.is_ok(), "PlayTrack failed: {:?}", cmd.err());
    }

    #[test]
    fn parse_pause_and_set_repeat_commands() {
        assert!(matches!(
            parse_command(r#"{"type":"Pause"}"#),
            Ok(PlayerCommand::SetPaused(true))
        ));
        assert!(matches!(
            parse_command(r#"{"type":"SetRepeat","mode":"track"}"#),
            Ok(PlayerCommand::SetRepeat(RepeatMode::Track))
        ));
    }

    #[test]
    fn parse_queue_and_shuffle_mode_commands() {
        assert!(matches!(
            parse_command(r#"{"type":"SetShuffleMode","mode":"balanced"}"#),
            Ok(PlayerCommand::SetShuffleMode(ShuffleMode::Balanced))
        ));
        assert!(matches!(
            parse_command(r#"{"type":"PlayUpcoming","index":2}"#),
            Ok(PlayerCommand::PlayUpcoming(2))
        ));
        assert!(matches!(
            parse_command(r#"{"type":"MoveUpcoming","from":1,"to":3}"#),
            Ok(PlayerCommand::MoveUpcoming { from: 1, to: 3 })
        ));
        assert!(matches!(
            parse_command(r#"{"type":"ClearUpcoming"}"#),
            Ok(PlayerCommand::ClearUpcoming)
        ));
    }

    #[test]
    fn parse_eq_config_clamps_values() {
        let raw = r#"{"enabled":true,"gains":[50.0,-50.0,3.0],"effectIndex":2,"pitchSemitones":99.0,"pitchCurrentOnly":true,"autoPreamp":false}"#;
        let cfg = parse_eq_config(raw).unwrap();
        assert!(cfg.enabled);
        assert_eq!(cfg.gains[0], EQ_MAX_DB);
        assert_eq!(cfg.gains[1], -EQ_MAX_DB);
        assert_eq!(cfg.gains[2], 3.0);
        assert_eq!(cfg.effect, EqEffect::UnderwaterWave);
        assert_eq!(cfg.pitch_semitones, 12.0);
        assert!(cfg.pitch_current_only);
        assert_eq!(cfg.preamp, Some(0.0));
    }

    #[test]
    fn log_band_edges_is_monotonic_and_bounded() {
        let edges = log_band_edges(24);
        assert_eq!(edges.len(), 25);
        assert!(edges[0] >= 31.9 && edges[0] <= 32.1);
        assert!(edges[24] >= 15999.0 && edges[24] <= 16001.0);
        for w in edges.windows(2) {
            assert!(w[1] > w[0]);
        }
    }

    #[test]
    fn poll_username_validation_rejects_blank() {
        assert!(validate_authorized_username(None).is_err());
        assert!(validate_authorized_username(Some("")).is_err());
        assert_eq!(validate_authorized_username(Some("alice")).unwrap(), "alice");
    }

    #[test]
    fn parse_audio_settings_clamps_and_maps_lufs() {
        let raw = r#"{"streamingQualityIndex":99,"normalizeVolume":true,"volumeLevel":"loud","crossfadeEnabled":true,"crossfadeSecs":30,"smartCrossfade":false,"gaplessPlayback":true,"autoAdvance":false,"shuffleMode":"balanced","keepQueue":true,"pauseOnDisconnect":false}"#;
        let s = parse_audio_settings(raw).unwrap();
        assert_eq!(s.streaming_quality_index, 5);
        assert_eq!(s.crossfade_secs, 12);
        assert_eq!(volume_level_lufs(&s.volume_level), -11.0);
        assert_eq!(volume_level_lufs("quiet"), -19.0);
        assert_eq!(volume_level_lufs("normal"), -14.0);
    }
}
