use std::panic::{catch_unwind, AssertUnwindSafe};

/// Formats an error message as a standard JSON error envelope.
pub fn error_json(msg: &str) -> String {
    serde_json::json!({ "error": msg }).to_string()
}

/// Formats a successful JSON payload envelope for commands without data.
pub fn ok_json() -> String {
    r#"{"ok":true}"#.to_string()
}

/// Checks whether a `OnceLock` / `Option` engine handle has been initialized.
pub fn require_initialized_with<T>(handle: Option<&T>) -> Result<&T, String> {
    handle.ok_or_else(|| "native engine not initialized".to_string())
}

/// Runs a fallible operation returning a JSON string, converting any Rust panic
/// into a JSON error payload so panics never unwind across the JNI boundary.
pub fn guard_json<F>(f: F) -> String
where
    F: FnOnce() -> Result<String, String>,
{
    match catch_unwind(AssertUnwindSafe(f)) {
        Ok(Ok(json)) => json,
        Ok(Err(msg)) => error_json(&msg),
        Err(payload) => {
            let msg = if let Some(s) = payload.downcast_ref::<&str>() {
                (*s).to_string()
            } else if let Some(s) = payload.downcast_ref::<String>() {
                s.clone()
            } else {
                "unknown native panic".to_string()
            };
            error_json(&format!("native panic: {msg}"))
        }
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn guard_json_catches_panic_without_unwinding() {
        let out = guard_json(|| -> Result<String, String> {
            panic!("boom");
        });
        let v: serde_json::Value = serde_json::from_str(&out).unwrap();
        let err = v["error"].as_str().unwrap_or("");
        assert!(err.contains("boom"), "expected panic message in {out}");
    }

    #[test]
    fn require_initialized_returns_error_before_init() {
        let res = require_initialized_with(None::<&()>);
        assert!(res.is_err());
        let json = error_json(&res.unwrap_err());
        let v: serde_json::Value = serde_json::from_str(&json).unwrap();
        assert_eq!(v["error"], "native engine not initialized");
    }
}
