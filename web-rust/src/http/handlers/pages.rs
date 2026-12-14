use laravel::inertia::{self, props};
use laravel::prelude::*;
use reqwest::Method;
use serde_json::Value;

use crate::config::WebBffConfig;
use crate::domain::models::BootstrapDto;
use crate::domain::planner::compute_dashboard;
use crate::http::handlers::auth::SESSION_TOKEN_KEY;
use crate::services::api_client::{ApiError, CampusMartApiClient};

async fn require_bootstrap(session: &Session) -> Result<(String, BootstrapDto), Response> {
    let Some(token) = session.get::<String>(SESSION_TOKEN_KEY) else {
        return Err(Redirect::to("/login").into_response());
    };
    let client = CampusMartApiClient::from_config(&WebBffConfig::from_env());
    match client.bootstrap(&token).await {
        Ok(b) => Ok((token, b)),
        Err(ApiError::Unauthorized) => {
            let _ = session.invalidate();
            Err(Redirect::to("/login").into_response())
        }
        Err(_) => Err(inertia::render(
            "Error",
            props! {
                status => 503u16,
                message => "Tidak dapat memuat data dari server CampuSmart. Coba muat ulang halaman.",
            },
        )
        .into_response()),
    }
}

pub async fn root(session: Session) -> Response {
    if session.get::<String>(SESSION_TOKEN_KEY).is_some() {
        Redirect::to("/app").into_response()
    } else {
        Redirect::to("/login").into_response()
    }
}

pub async fn dashboard(session: Session) -> Response {
    let (token, bootstrap) = match require_bootstrap(&session).await {
        Ok(v) => v,
        Err(resp) => return resp,
    };
    if bootstrap.user.onboarding_step != "done" {
        return Redirect::to("/app/onboarding").into_response();
    }

    let computed = compute_dashboard(&bootstrap);
    let client = CampusMartApiClient::from_config(&WebBffConfig::from_env());
    let habits_path = format!("/api/habits?date={}", computed.today_date);
    let habits: Value = client
        .request_json(Method::GET, &habits_path, Some(&token), None, None)
        .await
        .map(|(_, v)| v.get("data").cloned().unwrap_or(v))
        .unwrap_or(Value::Null);

    inertia::render(
        "Dashboard",
        props! {
            bootstrap => bootstrap,
            computed => computed,
            habitsDashboard => habits,
        },
    )
    .into_response()
}

pub async fn onboarding(session: Session) -> Response {
    let (_token, bootstrap) = match require_bootstrap(&session).await {
        Ok(v) => v,
        Err(resp) => return resp,
    };
    let computed = compute_dashboard(&bootstrap);
    inertia::render(
        "Onboarding",
        props! {
            bootstrap => bootstrap,
            computed => computed,
        },
    )
    .into_response()
}

pub async fn schedule(session: Session) -> Response {
    let (_token, bootstrap) = match require_bootstrap(&session).await {
        Ok(v) => v,
        Err(resp) => return resp,
    };
    if bootstrap.user.onboarding_step != "done" {
        return Redirect::to("/app/onboarding").into_response();
    }
    inertia::render(
        "Schedule",
        props! {
            bootstrap => bootstrap,
        },
    )
    .into_response()
}

pub async fn routine(session: Session) -> Response {
    let (token, bootstrap) = match require_bootstrap(&session).await {
        Ok(v) => v,
        Err(resp) => return resp,
    };
    if bootstrap.user.onboarding_step != "done" {
        return Redirect::to("/app/onboarding").into_response();
    }
    let computed = compute_dashboard(&bootstrap);
    let client = CampusMartApiClient::from_config(&WebBffConfig::from_env());
    let habits_path = format!("/api/habits?date={}", computed.today_date);
    let habits: Value = client
        .request_json(Method::GET, &habits_path, Some(&token), None, None)
        .await
        .map(|(_, v)| v.get("data").cloned().unwrap_or(v))
        .unwrap_or(Value::Null);

    inertia::render(
        "Routine",
        props! {
            bootstrap => bootstrap,
            computed => computed,
            habitsDashboard => habits,
        },
    )
    .into_response()
}

pub async fn route_planner(session: Session) -> Response {
    let (token, bootstrap) = match require_bootstrap(&session).await {
        Ok(v) => v,
        Err(resp) => return resp,
    };
    if bootstrap.user.onboarding_step != "done" {
        return Redirect::to("/app/onboarding").into_response();
    }
    let client = CampusMartApiClient::from_config(&WebBffConfig::from_env());
    let trip_history: Value = client
        .request_json(
            Method::GET,
            "/api/route-trips/history?limit=30",
            Some(&token),
            None,
            None,
        )
        .await
        .map(|(_, v)| v.get("data").cloned().unwrap_or(Value::Array(vec![])))
        .unwrap_or(Value::Array(vec![]));

    inertia::render(
        "Route",
        props! {
            bootstrap => bootstrap,
            tripHistory => trip_history,
        },
    )
    .into_response()
}

pub async fn alarm_planner(session: Session) -> Response {
    let (_token, bootstrap) = match require_bootstrap(&session).await {
        Ok(v) => v,
        Err(resp) => return resp,
    };
    if bootstrap.user.onboarding_step != "done" {
        return Redirect::to("/app/onboarding").into_response();
    }
    let computed = compute_dashboard(&bootstrap);
    inertia::render(
        "AlarmPlanner",
        props! {
            bootstrap => bootstrap,
            computed => computed,
        },
    )
    .into_response()
}

pub async fn settings(session: Session) -> Response {
    let (_token, bootstrap) = match require_bootstrap(&session).await {
        Ok(v) => v,
        Err(resp) => return resp,
    };
    inertia::render(
        "Settings",
        props! {
            bootstrap => bootstrap,
        },
    )
    .into_response()
}
