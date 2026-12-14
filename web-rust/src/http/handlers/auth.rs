use laravel::http::StatusCode;
use laravel::inertia::{self, props};
use laravel::prelude::*;

use crate::config::WebBffConfig;
use crate::services::api_client::{ApiError, CampusMartApiClient};

pub const SESSION_TOKEN_KEY: &str = "sanctum_token";

#[laravel::input]
struct EmailLoginInput {
    email: String,
    password: String,
}

#[laravel::input]
struct EmailRegisterInput {
    name: String,
    email: String,
    password: String,
    password_confirmation: String,
}

#[laravel::input]
struct GoogleLoginInput {
    id_token: String,
}

pub async fn show_login(session: Session) -> Response {
    if session.get::<String>(SESSION_TOKEN_KEY).is_some() {
        return Redirect::to("/app").into_response();
    }
    let cfg = WebBffConfig::from_env();
    inertia::render(
        "Auth/Login",
        props! {
            googleWebClientId => cfg.google_web_client_id,
        },
    )
    .into_response()
}

pub async fn login_email(session: Session, request: Request) -> Response {
    let input: EmailLoginInput = match request.json() {
        Ok(v) => v,
        Err(_) => {
            return (
                StatusCode::UNPROCESSABLE_ENTITY,
                Json(serde_json::json!({ "message": "Email dan kata sandi wajib diisi." })),
            )
                .into_response();
        }
    };

    let client = CampusMartApiClient::from_config(&WebBffConfig::from_env());
    match client.auth_login(input.email.trim(), &input.password).await {
        Ok(auth) => finish_login(session, auth),
        Err(err) => api_error_response(&err),
    }
}

pub async fn register_email(session: Session, request: Request) -> Response {
    let input: EmailRegisterInput = match request.json() {
        Ok(v) => v,
        Err(_) => {
            return (
                StatusCode::UNPROCESSABLE_ENTITY,
                Json(serde_json::json!({ "message": "Lengkapi nama, email, dan kata sandi." })),
            )
                .into_response();
        }
    };

    let client = CampusMartApiClient::from_config(&WebBffConfig::from_env());
    match client
        .auth_register(
            input.name.trim(),
            input.email.trim(),
            &input.password,
            &input.password_confirmation,
        )
        .await
    {
        Ok(auth) => finish_login(session, auth),
        Err(err) => api_error_response(&err),
    }
}

pub async fn login_google(session: Session, request: Request) -> Response {
    let input: GoogleLoginInput = match request.json() {
        Ok(v) => v,
        Err(_) => {
            return (
                StatusCode::UNPROCESSABLE_ENTITY,
                Json(serde_json::json!({ "message": "Token Google tidak ditemukan." })),
            )
                .into_response();
        }
    };

    if input.id_token.trim().is_empty() {
        return (
            StatusCode::UNPROCESSABLE_ENTITY,
            Json(serde_json::json!({ "message": "Token Google tidak valid." })),
        )
            .into_response();
    }

    let client = CampusMartApiClient::from_config(&WebBffConfig::from_env());
    match client.auth_google(input.id_token.trim()).await {
        Ok(auth) => finish_login(session, auth),
        Err(err) => api_error_response(&err),
    }
}

pub async fn logout(session: Session) -> Response {
    let token = session.get::<String>(SESSION_TOKEN_KEY);
    let mut server_revoked = true;
    if let Some(tok) = token {
        let client = CampusMartApiClient::from_config(&WebBffConfig::from_env());
        if client.auth_logout(&tok).await.is_err() {
            server_revoked = false;
            tracing::warn!(
                "PHP API token revoke failed during web logout; local session still invalidated"
            );
        }
    }
    let _ = session.invalidate();
    if !server_revoked {
        session.flash(
            "status",
            "Sesi browser dihapus, namun pencabutan token server tidak dapat dikonfirmasi.",
        );
    }
    Json(serde_json::json!({ "ok": true, "redirect": "/login" })).into_response()
}

fn finish_login(session: Session, auth: crate::domain::models::PhpAuthData) -> Response {
    // Rotate session ID to prevent session fixation
    if session.regenerate().is_err() {
        return (
            StatusCode::INTERNAL_SERVER_ERROR,
            Json(serde_json::json!({ "message": "Gagal membuat sesi login." })),
        )
            .into_response();
    }
    // Store Sanctum token strictly server-side; never include in response JSON
    session.put(SESSION_TOKEN_KEY, auth.token);

    let redirect = if auth.user.onboarding_step != "done" {
        "/app/onboarding"
    } else {
        "/app"
    };

    Json(serde_json::json!({
        "ok": true,
        "redirect": redirect,
        "is_new_user": auth.is_new_user,
        "user": auth.user,
    }))
    .into_response()
}

pub fn api_error_response(err: &ApiError) -> Response {
    let code = StatusCode::from_u16(err.http_status()).unwrap_or(StatusCode::SERVICE_UNAVAILABLE);
    (code, Json(err.to_json_body())).into_response()
}
