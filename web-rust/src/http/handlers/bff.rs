use laravel::http::StatusCode;
use laravel::prelude::*;
use reqwest::Method;
use serde_json::Value;

use crate::config::WebBffConfig;
use crate::domain::planner::compute_dashboard;
use crate::http::handlers::auth::{SESSION_TOKEN_KEY, api_error_response};
use crate::services::api_client::{ApiError, CampusMartApiClient};
use crate::services::photon;

fn session_token(session: &Session) -> Result<String, Response> {
    session
        .get::<String>(SESSION_TOKEN_KEY)
        .ok_or_else(|| api_error_response(&ApiError::Unauthorized))
}

async fn forward_json(
    session: &Session,
    method: Method,
    path: &str,
    query: Option<Vec<(String, String)>>,
    body: Option<Value>,
) -> Response {
    let token = match session_token(session) {
        Ok(t) => t,
        Err(resp) => return resp,
    };
    let client = CampusMartApiClient::from_config(&WebBffConfig::from_env());
    match client
        .request_json(method, path, Some(&token), query.as_deref(), body.as_ref())
        .await
    {
        Ok((status, json)) => {
            if status == StatusCode::NO_CONTENT {
                return StatusCode::NO_CONTENT.into_response();
            }
            let code = StatusCode::from_u16(status.as_u16()).unwrap_or(StatusCode::OK);
            (code, Json(json)).into_response()
        }
        Err(ApiError::Unauthorized) => {
            let _ = session.invalidate();
            api_error_response(&ApiError::Unauthorized)
        }
        Err(err) => api_error_response(&err),
    }
}

fn read_body(request: &Request) -> Option<Value> {
    request.json::<Value>().ok()
}

fn validate_key_segment(s: &str) -> bool {
    !s.is_empty()
        && s.len() <= 64
        && s.chars()
            .all(|c| c.is_ascii_alphanumeric() || c == '_' || c == '-')
}

fn validate_date_segment(s: &str) -> bool {
    s.len() == 10
        && s.chars().enumerate().all(|(i, c)| {
            if i == 4 || i == 7 {
                c == '-'
            } else {
                c.is_ascii_digit()
            }
        })
}

// --- Bootstrap & Profile / Settings / Account ---

pub async fn get_bootstrap(session: Session) -> Response {
    let token = match session_token(&session) {
        Ok(t) => t,
        Err(resp) => return resp,
    };
    let client = CampusMartApiClient::from_config(&WebBffConfig::from_env());
    match client.bootstrap(&token).await {
        Ok(b) => {
            let computed = compute_dashboard(&b);
            Json(serde_json::json!({ "data": { "bootstrap": b, "computed": computed } }))
                .into_response()
        }
        Err(ApiError::Unauthorized) => {
            let _ = session.invalidate();
            api_error_response(&ApiError::Unauthorized)
        }
        Err(err) => api_error_response(&err),
    }
}

pub async fn patch_me(session: Session, request: Request) -> Response {
    forward_json(
        &session,
        Method::PATCH,
        "/api/me",
        None,
        read_body(&request),
    )
    .await
}

pub async fn patch_onboarding(session: Session, request: Request) -> Response {
    forward_json(
        &session,
        Method::PATCH,
        "/api/me/onboarding",
        None,
        read_body(&request),
    )
    .await
}

pub async fn patch_settings(session: Session, request: Request) -> Response {
    forward_json(
        &session,
        Method::PATCH,
        "/api/me/settings",
        None,
        read_body(&request),
    )
    .await
}

pub async fn delete_account(session: Session, request: Request) -> Response {
    let token = match session_token(&session) {
        Ok(t) => t,
        Err(resp) => return resp,
    };
    let client = CampusMartApiClient::from_config(&WebBffConfig::from_env());
    match client
        .request_json(
            Method::DELETE,
            "/api/me",
            Some(&token),
            None,
            read_body(&request).as_ref(),
        )
        .await
    {
        Ok(_) => {
            let _ = session.invalidate();
            Json(serde_json::json!({ "ok": true, "redirect": "/login" })).into_response()
        }
        Err(err) => api_error_response(&err),
    }
}

// --- Places ---

pub async fn put_place(
    Params(kind): Params<String>,
    session: Session,
    request: Request,
) -> Response {
    if kind != "home" && kind != "campus" {
        return api_error_response(&ApiError::NotFound("Jenis lokasi tidak valid.".to_string()));
    }
    forward_json(
        &session,
        Method::PUT,
        &format!("/api/places/{kind}"),
        None,
        read_body(&request),
    )
    .await
}

// --- Class Sessions ---

pub async fn store_class(session: Session, request: Request) -> Response {
    forward_json(
        &session,
        Method::POST,
        "/api/class-sessions",
        None,
        read_body(&request),
    )
    .await
}

pub async fn update_class(Params(id): Params<u64>, session: Session, request: Request) -> Response {
    forward_json(
        &session,
        Method::PATCH,
        &format!("/api/class-sessions/{id}"),
        None,
        read_body(&request),
    )
    .await
}

pub async fn delete_class(Params(id): Params<u64>, session: Session) -> Response {
    forward_json(
        &session,
        Method::DELETE,
        &format!("/api/class-sessions/{id}"),
        None,
        None,
    )
    .await
}

// --- Routine Activities ---

pub async fn store_routine(session: Session, request: Request) -> Response {
    forward_json(
        &session,
        Method::POST,
        "/api/routine-activities",
        None,
        read_body(&request),
    )
    .await
}

pub async fn update_routine(
    Params(key): Params<String>,
    session: Session,
    request: Request,
) -> Response {
    if !validate_key_segment(&key) {
        return api_error_response(&ApiError::NotFound(
            "Aktivitas tidak ditemukan.".to_string(),
        ));
    }
    forward_json(
        &session,
        Method::PATCH,
        &format!("/api/routine-activities/{key}"),
        None,
        read_body(&request),
    )
    .await
}

pub async fn delete_routine(Params(key): Params<String>, session: Session) -> Response {
    if !validate_key_segment(&key) {
        return api_error_response(&ApiError::NotFound(
            "Aktivitas tidak ditemukan.".to_string(),
        ));
    }
    forward_json(
        &session,
        Method::DELETE,
        &format!("/api/routine-activities/{key}"),
        None,
        None,
    )
    .await
}

// --- Commute Options ---

pub async fn put_commute(
    Params(transport): Params<String>,
    session: Session,
    request: Request,
) -> Response {
    if !validate_key_segment(&transport) {
        return api_error_response(&ApiError::NotFound("Moda tidak ditemukan.".to_string()));
    }
    forward_json(
        &session,
        Method::PUT,
        &format!("/api/commute-options/{transport}"),
        None,
        read_body(&request),
    )
    .await
}

pub async fn delete_commute(Params(transport): Params<String>, session: Session) -> Response {
    if !validate_key_segment(&transport) {
        return api_error_response(&ApiError::NotFound("Moda tidak ditemukan.".to_string()));
    }
    forward_json(
        &session,
        Method::DELETE,
        &format!("/api/commute-options/{transport}"),
        None,
        None,
    )
    .await
}

// --- Trials ---

pub async fn list_trials(session: Session, request: Request) -> Response {
    let mut query = Vec::new();
    for key in ["subject_type", "subject_key", "limit"] {
        if let Some(val) = query_param(&request, key) {
            query.push((key.to_string(), val));
        }
    }
    forward_json(&session, Method::GET, "/api/trials", Some(query), None).await
}

pub async fn batch_trials(session: Session, request: Request) -> Response {
    forward_json(
        &session,
        Method::POST,
        "/api/trials/batch",
        None,
        read_body(&request),
    )
    .await
}

pub async fn patch_trial(
    Params(uuid): Params<String>,
    session: Session,
    request: Request,
) -> Response {
    if !validate_key_segment(&uuid) {
        return api_error_response(&ApiError::NotFound("Data uji tidak ditemukan.".to_string()));
    }
    forward_json(
        &session,
        Method::PATCH,
        &format!("/api/trials/{uuid}"),
        None,
        read_body(&request),
    )
    .await
}

pub async fn delete_trial(Params(uuid): Params<String>, session: Session) -> Response {
    if !validate_key_segment(&uuid) {
        return api_error_response(&ApiError::NotFound("Data uji tidak ditemukan.".to_string()));
    }
    forward_json(
        &session,
        Method::DELETE,
        &format!("/api/trials/{uuid}"),
        None,
        None,
    )
    .await
}

// --- Skip Dates ---

pub async fn put_skip_date(Params(date): Params<String>, session: Session) -> Response {
    if !validate_date_segment(&date) {
        return api_error_response(&ApiError::ForbiddenTarget);
    }
    forward_json(
        &session,
        Method::PUT,
        &format!("/api/skip-dates/{date}"),
        None,
        None,
    )
    .await
}

pub async fn delete_skip_date(Params(date): Params<String>, session: Session) -> Response {
    if !validate_date_segment(&date) {
        return api_error_response(&ApiError::ForbiddenTarget);
    }
    forward_json(
        &session,
        Method::DELETE,
        &format!("/api/skip-dates/{date}"),
        None,
        None,
    )
    .await
}

// --- Universities ---

pub async fn search_universities(session: Session, request: Request) -> Response {
    let mut query = Vec::new();
    for key in ["q", "province", "type", "per_page", "page"] {
        if let Some(val) = query_param(&request, key) {
            query.push((key.to_string(), val));
        }
    }
    forward_json(
        &session,
        Method::GET,
        "/api/universities",
        Some(query),
        None,
    )
    .await
}

pub async fn university_campuses(Params(id): Params<u64>, session: Session) -> Response {
    forward_json(
        &session,
        Method::GET,
        &format!("/api/universities/{id}/campuses"),
        None,
        None,
    )
    .await
}

// --- Morning Habits & Wake-up Feedback ---

pub async fn get_habits(session: Session, request: Request) -> Response {
    let mut query = Vec::new();
    if let Some(date) = query_param(&request, "date") {
        query.push(("date".to_string(), date));
    }
    forward_json(&session, Method::GET, "/api/habits", Some(query), None).await
}

pub async fn store_habit(session: Session, request: Request) -> Response {
    forward_json(
        &session,
        Method::POST,
        "/api/habits",
        None,
        read_body(&request),
    )
    .await
}

pub async fn update_habit(Params(id): Params<u64>, session: Session, request: Request) -> Response {
    forward_json(
        &session,
        Method::PATCH,
        &format!("/api/habits/{id}"),
        None,
        read_body(&request),
    )
    .await
}

pub async fn delete_habit(Params(id): Params<u64>, session: Session) -> Response {
    forward_json(
        &session,
        Method::DELETE,
        &format!("/api/habits/{id}"),
        None,
        None,
    )
    .await
}

pub async fn check_habit(Params((id, date)): Params<(u64, String)>, session: Session) -> Response {
    if !validate_date_segment(&date) {
        return api_error_response(&ApiError::ForbiddenTarget);
    }
    forward_json(
        &session,
        Method::PUT,
        &format!("/api/habits/{id}/check/{date}"),
        None,
        None,
    )
    .await
}

pub async fn uncheck_habit(
    Params((id, date)): Params<(u64, String)>,
    session: Session,
) -> Response {
    if !validate_date_segment(&date) {
        return api_error_response(&ApiError::ForbiddenTarget);
    }
    forward_json(
        &session,
        Method::DELETE,
        &format!("/api/habits/{id}/check/{date}"),
        None,
        None,
    )
    .await
}

pub async fn put_wakeup_feedback(
    Params(date): Params<String>,
    session: Session,
    request: Request,
) -> Response {
    if !validate_date_segment(&date) {
        return api_error_response(&ApiError::ForbiddenTarget);
    }
    forward_json(
        &session,
        Method::PUT,
        &format!("/api/wakeup-feedbacks/{date}"),
        None,
        read_body(&request),
    )
    .await
}

// --- Route Planning & Trip History ---

pub async fn plan_route(session: Session, request: Request) -> Response {
    forward_json(
        &session,
        Method::POST,
        "/api/routes/plan",
        None,
        read_body(&request),
    )
    .await
}

pub async fn route_trip_history(session: Session) -> Response {
    forward_json(
        &session,
        Method::GET,
        "/api/route-trips/history",
        Some(vec![("limit".to_string(), "30".to_string())]),
        None,
    )
    .await
}

pub async fn start_route_trip(session: Session, request: Request) -> Response {
    forward_json(
        &session,
        Method::POST,
        "/api/route-trips",
        None,
        read_body(&request),
    )
    .await
}

pub async fn complete_route_trip(
    Params(id): Params<u64>,
    session: Session,
    request: Request,
) -> Response {
    forward_json(
        &session,
        Method::POST,
        &format!("/api/route-trips/{id}/complete"),
        None,
        read_body(&request),
    )
    .await
}

pub async fn delete_route_trip(Params(id): Params<u64>, session: Session) -> Response {
    forward_json(
        &session,
        Method::DELETE,
        &format!("/api/route-trips/{id}"),
        None,
        None,
    )
    .await
}

pub async fn delete_all_route_trips(session: Session) -> Response {
    forward_json(&session, Method::DELETE, "/api/route-trips", None, None).await
}

// --- Server-side Photon Geocoding Proxy (authenticated, cached, throttled) ---

pub async fn photon_search(session: Session, request: Request) -> Response {
    if session_token(&session).is_err() {
        return api_error_response(&ApiError::Unauthorized);
    }
    let q = query_param(&request, "q").unwrap_or_default();
    let cfg = WebBffConfig::from_env();
    match photon::search(&cfg.photon_base_url, &q).await {
        Ok(places) => Json(serde_json::json!({ "data": places })).into_response(),
        Err(msg) => (
            StatusCode::SERVICE_UNAVAILABLE,
            Json(serde_json::json!({ "message": msg })),
        )
            .into_response(),
    }
}

pub async fn photon_reverse(session: Session, request: Request) -> Response {
    if session_token(&session).is_err() {
        return api_error_response(&ApiError::Unauthorized);
    }
    let lat = query_param(&request, "lat").and_then(|v| v.parse::<f64>().ok());
    let lng = query_param(&request, "lng").and_then(|v| v.parse::<f64>().ok());
    let (Some(lat), Some(lng)) = (lat, lng) else {
        return (
            StatusCode::UNPROCESSABLE_ENTITY,
            Json(serde_json::json!({ "message": "Koordinat tidak valid." })),
        )
            .into_response();
    };
    let cfg = WebBffConfig::from_env();
    match photon::reverse(&cfg.photon_base_url, lat, lng).await {
        Ok(place) => Json(serde_json::json!({ "data": place })).into_response(),
        Err(msg) => (
            StatusCode::SERVICE_UNAVAILABLE,
            Json(serde_json::json!({ "message": msg })),
        )
            .into_response(),
    }
}

fn query_param(request: &Request, name: &str) -> Option<String> {
    let full = request.full_url();
    let query = full.split_once('?')?.1;
    for pair in query.split('&') {
        let (k, v) = pair.split_once('=').unwrap_or((pair, ""));
        if k == name && !v.is_empty() {
            return Some(url_decode_simple(v));
        }
    }
    None
}

fn url_decode_simple(input: &str) -> String {
    let bytes = input.as_bytes();
    let mut out = Vec::with_capacity(bytes.len());
    let mut i = 0;
    while i < bytes.len() {
        if bytes[i] == b'+' {
            out.push(b' ');
            i += 1;
        } else if bytes[i] == b'%' && i + 2 < bytes.len() {
            if let Ok(hex) = std::str::from_utf8(&bytes[i + 1..i + 3])
                && let Ok(val) = u8::from_str_radix(hex, 16)
            {
                out.push(val);
                i += 3;
                continue;
            }
            out.push(bytes[i]);
            i += 1;
        } else {
            out.push(bytes[i]);
            i += 1;
        }
    }
    String::from_utf8_lossy(&out).to_string()
}
