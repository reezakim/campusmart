use std::collections::HashMap;
use std::time::Duration;

use reqwest::{Client, Method, StatusCode};
use serde::Serialize;
use serde::de::DeserializeOwned;
use serde_json::Value;
use thiserror::Error;

use crate::config::WebBffConfig;
use crate::domain::models::{BootstrapDto, PhpAuthData, UserDto};

const MAX_RESPONSE_BYTES: usize = 4 * 1024 * 1024; // 4 MiB safety cap

#[derive(Debug, Error)]
pub enum ApiError {
    #[error("Permintaan tidak diizinkan oleh BFF.")]
    ForbiddenTarget,
    #[error("Sesi telah berakhir. Silakan masuk kembali.")]
    Unauthorized,
    #[error("{0}")]
    Forbidden(String),
    #[error("{0}")]
    NotFound(String),
    #[error("{message}")]
    Validation {
        message: String,
        errors: HashMap<String, Vec<String>>,
    },
    #[error("Terlalu banyak permintaan. Coba lagi sebentar lagi.")]
    RateLimited { retry_after: Option<u64> },
    #[error("{0}")]
    Upstream(String),
    #[error("Tidak dapat terhubung ke server CampuSmart. Coba lagi.")]
    Network,
}

impl ApiError {
    pub fn http_status(&self) -> u16 {
        match self {
            ApiError::ForbiddenTarget => 400,
            ApiError::Unauthorized => 401,
            ApiError::Forbidden(_) => 403,
            ApiError::NotFound(_) => 404,
            ApiError::Validation { .. } => 422,
            ApiError::RateLimited { .. } => 429,
            ApiError::Upstream(_) => 503,
            ApiError::Network => 503,
        }
    }

    pub fn to_json_body(&self) -> Value {
        match self {
            ApiError::Validation { message, errors } => serde_json::json!({
                "message": message,
                "errors": errors,
            }),
            ApiError::RateLimited { retry_after } => serde_json::json!({
                "message": self.to_string(),
                "retry_after": retry_after,
            }),
            _ => serde_json::json!({
                "message": self.to_string(),
            }),
        }
    }
}

#[derive(Clone)]
pub struct CampusMartApiClient {
    base_url: String,
    http: Client,
}

impl CampusMartApiClient {
    pub fn from_config(cfg: &WebBffConfig) -> Self {
        Self::new(cfg.api_base_url.clone(), cfg.api_timeout)
    }

    pub fn new(base_url: String, timeout: Duration) -> Self {
        let http = Client::builder()
            .timeout(timeout)
            .connect_timeout(Duration::from_secs(5))
            .redirect(reqwest::redirect::Policy::none())
            .build()
            .expect("reqwest client build");

        Self {
            base_url: base_url.trim_end_matches('/').to_string(),
            http,
        }
    }

    /// Strict allowlist check to prevent SSRF / open proxy behavior.
    pub fn validate_api_path(path: &str) -> Result<(), ApiError> {
        if !path.starts_with("/api/")
            || path.contains("://")
            || path.contains("..")
            || path.contains('\\')
            || path.contains('\r')
            || path.contains('\n')
        {
            return Err(ApiError::ForbiddenTarget);
        }
        Ok(())
    }

    pub async fn request_json(
        &self,
        method: Method,
        path: &str,
        bearer_token: Option<&str>,
        query: Option<&[(String, String)]>,
        body: Option<&Value>,
    ) -> Result<(StatusCode, Value), ApiError> {
        Self::validate_api_path(path)?;
        let url = format!("{}{}", self.base_url, path);

        let mut req = self
            .http
            .request(method, &url)
            .header("Accept", "application/json");

        if let Some(token) = bearer_token {
            req = req.bearer_auth(token);
        }
        if let Some(q) = query {
            req = req.query(q);
        }
        if let Some(b) = body {
            req = req.json(b);
        }

        let resp = req.send().await.map_err(|_| ApiError::Network)?;
        let status = resp.status();
        let retry_after = resp
            .headers()
            .get("retry-after")
            .and_then(|v| v.to_str().ok())
            .and_then(|s| s.parse::<u64>().ok());

        let bytes = resp.bytes().await.map_err(|_| ApiError::Network)?;
        if bytes.len() > MAX_RESPONSE_BYTES {
            return Err(ApiError::Upstream(
                "Respons server terlalu besar.".to_string(),
            ));
        }

        if status == StatusCode::NO_CONTENT {
            return Ok((status, Value::Null));
        }

        let parsed: Value = if bytes.is_empty() {
            Value::Null
        } else {
            serde_json::from_slice(&bytes).unwrap_or(Value::Null)
        };

        if status.is_success() {
            return Ok((status, parsed));
        }

        let msg = parsed
            .get("message")
            .and_then(|v| v.as_str())
            .unwrap_or("Terjadi kesalahan saat memproses permintaan.")
            .to_string();

        Err(match status {
            StatusCode::UNAUTHORIZED => ApiError::Unauthorized,
            StatusCode::FORBIDDEN => ApiError::Forbidden(msg),
            StatusCode::NOT_FOUND => ApiError::NotFound(msg),
            StatusCode::UNPROCESSABLE_ENTITY => {
                let errors: HashMap<String, Vec<String>> = parsed
                    .get("errors")
                    .and_then(|v| serde_json::from_value(v.clone()).ok())
                    .unwrap_or_default();
                ApiError::Validation {
                    message: msg,
                    errors,
                }
            }
            StatusCode::TOO_MANY_REQUESTS => ApiError::RateLimited { retry_after },
            _ => ApiError::Upstream(if msg.is_empty() {
                "Layanan sedang tidak tersedia. Coba lagi.".to_string()
            } else {
                msg
            }),
        })
    }

    pub async fn request_typed<T: DeserializeOwned, B: Serialize>(
        &self,
        method: Method,
        path: &str,
        bearer_token: Option<&str>,
        body: Option<&B>,
    ) -> Result<T, ApiError> {
        let body_val = match body {
            Some(b) => Some(serde_json::to_value(b).map_err(|_| ApiError::ForbiddenTarget)?),
            None => None,
        };
        let (_, json) = self
            .request_json(method, path, bearer_token, None, body_val.as_ref())
            .await?;

        let data = json.get("data").cloned().unwrap_or(json);
        serde_json::from_value(data)
            .map_err(|_| ApiError::Upstream("Format respons server tidak sesuai.".to_string()))
    }

    pub async fn auth_google(&self, id_token: &str) -> Result<PhpAuthData, ApiError> {
        let payload = serde_json::json!({
            "id_token": id_token,
            "device_name": "CampusMart Web",
        });
        self.request_typed(Method::POST, "/api/auth/google", None, Some(&payload))
            .await
    }

    pub async fn auth_login(&self, email: &str, password: &str) -> Result<PhpAuthData, ApiError> {
        let payload = serde_json::json!({
            "email": email,
            "password": password,
            "device_name": "CampusMart Web",
        });
        self.request_typed(Method::POST, "/api/auth/login", None, Some(&payload))
            .await
    }

    pub async fn auth_register(
        &self,
        name: &str,
        email: &str,
        password: &str,
        password_confirmation: &str,
    ) -> Result<PhpAuthData, ApiError> {
        let payload = serde_json::json!({
            "name": name,
            "email": email,
            "password": password,
            "password_confirmation": password_confirmation,
            "device_name": "CampusMart Web",
        });
        self.request_typed(Method::POST, "/api/auth/register", None, Some(&payload))
            .await
    }

    pub async fn auth_logout(&self, token: &str) -> Result<(), ApiError> {
        self.request_json(Method::POST, "/api/auth/logout", Some(token), None, None)
            .await?;
        Ok(())
    }

    pub async fn bootstrap(&self, token: &str) -> Result<BootstrapDto, ApiError> {
        self.request_typed::<BootstrapDto, ()>(Method::GET, "/api/bootstrap", Some(token), None)
            .await
    }

    pub async fn me(&self, token: &str) -> Result<UserDto, ApiError> {
        self.request_typed::<UserDto, ()>(Method::GET, "/api/me", Some(token), None)
            .await
    }
}
