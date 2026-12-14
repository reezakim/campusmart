use laravel::inertia::{self, Props, props};
use laravel::prelude::*;

use crate::config::WebBffConfig;

pub struct HandleInertiaRequests;

impl inertia::Middleware for HandleInertiaRequests {
    async fn share(&self, request: &Request) -> laravel::Result<Props> {
        let cfg = WebBffConfig::from_env();
        let status = request
            .session()
            .ok()
            .and_then(|session| session.get::<String>("status"));
        let authenticated = request
            .session()
            .ok()
            .and_then(|session| session.get::<String>("sanctum_token"))
            .is_some();

        // SECURITY: Sanctum bearer token is NEVER placed in shared Inertia props.
        Ok(props! {
            appName => laravel::config().app.name.clone(),
            googleWebClientId => cfg.google_web_client_id,
            authenticated => authenticated,
            flashStatus => status,
        })
    }

    fn error_page(&self) -> Option<&str> {
        Some("Error")
    }
}
