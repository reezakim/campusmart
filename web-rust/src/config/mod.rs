use std::env;
use std::time::Duration;

#[derive(Debug, Clone)]
pub struct WebBffConfig {
    pub api_base_url: String,
    pub api_timeout: Duration,
    pub google_web_client_id: String,
    pub photon_base_url: String,
}

impl WebBffConfig {
    pub fn from_env() -> Self {
        let api_base_url = env::var("CAMPUSMART_API_BASE_URL")
            .unwrap_or_else(|_| "http://127.0.0.1:8000".to_string())
            .trim_end_matches('/')
            .to_string();

        let timeout_ms = env::var("CAMPUSMART_API_TIMEOUT_MS")
            .ok()
            .and_then(|v| v.parse::<u64>().ok())
            .unwrap_or(12_000)
            .clamp(2_000, 60_000);

        let google_web_client_id = env::var("GOOGLE_WEB_CLIENT_ID")
            .unwrap_or_default()
            .trim()
            .to_string();

        let photon_base_url = env::var("PHOTON_BASE_URL")
            .unwrap_or_else(|_| "https://photon.komoot.io".to_string())
            .trim_end_matches('/')
            .to_string();

        Self {
            api_base_url,
            api_timeout: Duration::from_millis(timeout_ms),
            google_web_client_id,
            photon_base_url,
        }
    }
}
