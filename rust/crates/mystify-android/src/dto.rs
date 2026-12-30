use mystify_core::catalog::{LibraryItem, Track};
use mystify_core::login::DeviceCode;
use mystify_player::{PlayerCommand, PlayerState, RepeatMode};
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
            playback_generation: s.playback_generation,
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
    CycleRepeat,
    SetRepeat {
        mode: String,
    },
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
        CommandDto::CycleRepeat => PlayerCommand::CycleRepeat,
        CommandDto::SetRepeat { mode } => {
            let parsed = match mode.as_str() {
                "track" | "one" => RepeatMode::Track,
                "context" | "all" => RepeatMode::Context,
                _ => RepeatMode::Off,
            };
            PlayerCommand::SetRepeat(parsed)
        }
        CommandDto::Stop => PlayerCommand::Stop,
    })
}

#[cfg(test)]
mod tests {
    use super::*;
    use mystify_player::PlayerCommand;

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
            Ok(PlayerCommand::SetRepeat(mystify_player::RepeatMode::Track))
        ));
    }

    #[test]
    fn poll_username_validation_rejects_blank() {
        assert!(validate_authorized_username(None).is_err());
        assert!(validate_authorized_username(Some("")).is_err());
        assert_eq!(validate_authorized_username(Some("alice")).unwrap(), "alice");
    }
}
