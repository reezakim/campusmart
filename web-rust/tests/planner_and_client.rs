use std::collections::HashSet;
use std::time::Duration;

use app::domain::models::{ClassSessionDto, RoutineActivityDto, SettingsDto, TrialDto};
use app::domain::planner::{estimate_duration, plan_for_date};
use app::services::api_client::{ApiError, CampusMartApiClient};
use chrono::NaiveDate;
use reqwest::Method;
use serde::Deserialize;
use wiremock::matchers::{header, method, path};
use wiremock::{Mock, MockServer, ResponseTemplate};

#[derive(Deserialize)]
struct GoldenFile {
    cases: Vec<GoldenCase>,
}

#[derive(Deserialize)]
struct GoldenCase {
    name: String,
    date: String,
    classes: Vec<GoldenClass>,
    activities: Vec<GoldenActivity>,
    commute: GoldenCommute,
    trials: Vec<GoldenTrial>,
    settings: GoldenSettings,
    skip_dates: Vec<String>,
    expected: GoldenExpected,
}

#[derive(Deserialize)]
struct GoldenClass {
    id: i64,
    course_name: String,
    day_of_week: u8,
    start_time: String,
    end_time: String,
}

#[derive(Deserialize)]
struct GoldenActivity {
    key: String,
    label: String,
    mode: String,
    manual_minutes: i32,
    enabled: bool,
}

#[derive(Deserialize)]
struct GoldenCommute {
    transport: String,
    mode: String,
    manual_minutes: i32,
}

#[derive(Deserialize)]
struct GoldenTrial {
    subject_type: String,
    subject_key: String,
    duration_seconds: i64,
    kept: bool,
    started_at: String,
}

#[derive(Deserialize)]
struct GoldenSettings {
    arrive_early: i32,
    traffic_buffer: i32,
    wake_grace: i32,
}

#[derive(Deserialize)]
struct GoldenExpected {
    has_plan: bool,
    first_class_name: Option<String>,
    prep_minutes: Option<i32>,
    commute_minutes: Option<i32>,
    arrive_at: Option<String>,
    depart_at: Option<String>,
    prep_start_at: Option<String>,
    wake_at: Option<String>,
    too_early: Option<bool>,
}

#[test]
fn shared_golden_fixtures_match_android_planner_exactly() {
    let raw = include_str!("../../docs/performance/planner_golden_fixtures.json");
    let file: GoldenFile = serde_json::from_str(raw).expect("valid golden fixture JSON");

    for case in file.cases {
        let date = NaiveDate::parse_from_str(&case.date, "%Y-%m-%d").unwrap();
        let classes: Vec<ClassSessionDto> = case
            .classes
            .into_iter()
            .map(|c| ClassSessionDto {
                id: c.id,
                course_name: c.course_name,
                day_of_week: c.day_of_week,
                start_time: c.start_time,
                end_time: c.end_time,
                room: None,
                lecturer: None,
                sks: None,
            })
            .collect();

        let trials: Vec<TrialDto> = case
            .trials
            .into_iter()
            .enumerate()
            .map(|(i, t)| TrialDto {
                client_uuid: format!("u-{i}"),
                subject_type: t.subject_type,
                subject_key: t.subject_key,
                started_at: Some(t.started_at.clone()),
                ended_at: Some(t.started_at),
                duration_seconds: t.duration_seconds,
                status: if t.kept {
                    "kept".to_string()
                } else {
                    "discarded".to_string()
                },
            })
            .collect();

        let activities: Vec<(RoutineActivityDto, _)> = case
            .activities
            .into_iter()
            .enumerate()
            .map(|(idx, a)| {
                let rel: Vec<TrialDto> = trials
                    .iter()
                    .filter(|t| t.subject_type == "activity" && t.subject_key == a.key)
                    .cloned()
                    .collect();
                let est = estimate_duration(&a.mode, a.manual_minutes, &rel);
                (
                    RoutineActivityDto {
                        key: a.key,
                        label: a.label,
                        icon: None,
                        mode: a.mode,
                        manual_minutes: a.manual_minutes,
                        is_enabled: a.enabled,
                        sort_order: idx as i32,
                    },
                    est,
                )
            })
            .collect();

        let commute_trials: Vec<TrialDto> = trials
            .iter()
            .filter(|t| t.subject_type == "commute" && t.subject_key == case.commute.transport)
            .cloned()
            .collect();
        let commute = estimate_duration(
            &case.commute.mode,
            case.commute.manual_minutes,
            &commute_trials,
        );

        let settings = SettingsDto {
            arrive_early_minutes: case.settings.arrive_early,
            traffic_buffer_minutes: case.settings.traffic_buffer,
            wake_grace_minutes: case.settings.wake_grace,
            ..SettingsDto::default()
        };

        let skips: HashSet<NaiveDate> = case
            .skip_dates
            .iter()
            .map(|s| NaiveDate::parse_from_str(s, "%Y-%m-%d").unwrap())
            .collect();

        let result = plan_for_date(date, &classes, &activities, &commute, &settings, &skips);
        assert_eq!(
            result.is_some(),
            case.expected.has_plan,
            "case {} has_plan mismatch",
            case.name
        );

        if let Some(plan) = result {
            assert_eq!(
                Some(plan.first_class.course_name),
                case.expected.first_class_name,
                "case {}",
                case.name
            );
            assert_eq!(
                Some(plan.prep_minutes),
                case.expected.prep_minutes,
                "case {}",
                case.name
            );
            assert_eq!(
                Some(plan.commute_minutes),
                case.expected.commute_minutes,
                "case {}",
                case.name
            );
            assert_eq!(
                Some(plan.arrive_at),
                case.expected.arrive_at,
                "case {}",
                case.name
            );
            assert_eq!(
                Some(plan.depart_at),
                case.expected.depart_at,
                "case {}",
                case.name
            );
            assert_eq!(
                Some(plan.prep_start_at),
                case.expected.prep_start_at,
                "case {}",
                case.name
            );
            assert_eq!(
                Some(plan.wake_at),
                case.expected.wake_at,
                "case {}",
                case.name
            );
            assert_eq!(
                Some(plan.too_early),
                case.expected.too_early,
                "case {}",
                case.name
            );
        }
    }
}

#[test]
fn api_client_blocks_ssrf_and_arbitrary_paths() {
    assert!(CampusMartApiClient::validate_api_path("/api/me").is_ok());
    assert!(CampusMartApiClient::validate_api_path("/api/routes/plan").is_ok());

    for bad in [
        "http://evil.com/api/me",
        "https://169.254.169.254/latest/meta-data",
        "/api/../etc/passwd",
        "/privacy",
        "//evil.com/api/me",
        "/api/me\r\nX-Injected: 1",
    ] {
        assert!(
            matches!(
                CampusMartApiClient::validate_api_path(bad),
                Err(ApiError::ForbiddenTarget)
            ),
            "expected ForbiddenTarget for {bad}"
        );
    }
}

#[tokio::test]
async fn api_client_maps_200_204_401_422_429_503_and_sends_bearer() {
    let server = MockServer::start().await;
    let client = CampusMartApiClient::new(server.uri(), Duration::from_secs(3));

    // 200 OK with Bearer header
    Mock::given(method("GET"))
        .and(path("/api/me"))
        .and(header("authorization", "Bearer secret-sanctum-token"))
        .and(header("accept", "application/json"))
        .respond_with(ResponseTemplate::new(200).set_body_json(serde_json::json!({
            "data": { "id": 7, "email": "dina@example.com", "name": "Dina" }
        })))
        .mount(&server)
        .await;

    let (status, body) = client
        .request_json(
            Method::GET,
            "/api/me",
            Some("secret-sanctum-token"),
            None,
            None,
        )
        .await
        .expect("200 ok");
    assert_eq!(status.as_u16(), 200);
    assert_eq!(body["data"]["email"], "dina@example.com");

    // 204 No Content
    Mock::given(method("DELETE"))
        .and(path("/api/class-sessions/10"))
        .respond_with(ResponseTemplate::new(204))
        .mount(&server)
        .await;
    let (status_204, body_204) = client
        .request_json(
            Method::DELETE,
            "/api/class-sessions/10",
            Some("t"),
            None,
            None,
        )
        .await
        .expect("204 ok");
    assert_eq!(status_204.as_u16(), 204);
    assert!(body_204.is_null());

    // 401 Unauthorized
    Mock::given(method("GET"))
        .and(path("/api/bootstrap"))
        .respond_with(ResponseTemplate::new(401).set_body_json(serde_json::json!({
            "message": "Unauthenticated."
        })))
        .mount(&server)
        .await;
    assert!(matches!(
        client.bootstrap("expired-token").await,
        Err(ApiError::Unauthorized)
    ));

    // 422 Validation
    Mock::given(method("POST"))
        .and(path("/api/class-sessions"))
        .respond_with(ResponseTemplate::new(422).set_body_json(serde_json::json!({
            "message": "Jam selesai harus setelah jam mulai.",
            "errors": { "end_time": ["Jam selesai harus setelah jam mulai."] }
        })))
        .mount(&server)
        .await;
    match client
        .request_json(
            Method::POST,
            "/api/class-sessions",
            Some("t"),
            None,
            Some(&serde_json::json!({})),
        )
        .await
    {
        Err(ApiError::Validation { message, errors }) => {
            assert_eq!(message, "Jam selesai harus setelah jam mulai.");
            assert!(errors.contains_key("end_time"));
        }
        other => panic!("expected 422 validation, got {other:?}"),
    }

    // 429 Rate limit
    Mock::given(method("POST"))
        .and(path("/api/routes/plan"))
        .respond_with(ResponseTemplate::new(429).insert_header("Retry-After", "45"))
        .mount(&server)
        .await;
    assert!(matches!(
        client
            .request_json(Method::POST, "/api/routes/plan", Some("t"), None, None)
            .await,
        Err(ApiError::RateLimited {
            retry_after: Some(45)
        })
    ));

    // 503 Upstream
    Mock::given(method("GET"))
        .and(path("/api/universities"))
        .respond_with(ResponseTemplate::new(503).set_body_json(serde_json::json!({
            "message": "Layanan sibuk."
        })))
        .mount(&server)
        .await;
    assert!(matches!(
        client
            .request_json(Method::GET, "/api/universities", Some("t"), None, None)
            .await,
        Err(ApiError::Upstream(_))
    ));
}
