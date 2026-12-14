use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ProfileDto {
    pub university_id: Option<i64>,
    #[serde(default)]
    pub university: String,
    pub faculty: Option<String>,
    pub major: Option<String>,
    pub semester: Option<i32>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SettingsDto {
    #[serde(default = "default_arrive_early")]
    pub arrive_early_minutes: i32,
    #[serde(default)]
    pub traffic_buffer_minutes: i32,
    #[serde(default = "default_wake_grace")]
    pub wake_grace_minutes: i32,
    #[serde(default = "default_true")]
    pub wake_alarm_enabled: bool,
    #[serde(default = "default_true")]
    pub depart_alarm_enabled: bool,
    #[serde(default = "default_true")]
    pub depart_reminder_enabled: bool,
    #[serde(default)]
    pub route_history_opt_in: bool,
}

fn default_arrive_early() -> i32 {
    10
}
fn default_wake_grace() -> i32 {
    5
}
fn default_true() -> bool {
    true
}

impl Default for SettingsDto {
    fn default() -> Self {
        Self {
            arrive_early_minutes: 10,
            traffic_buffer_minutes: 0,
            wake_grace_minutes: 5,
            wake_alarm_enabled: true,
            depart_alarm_enabled: true,
            depart_reminder_enabled: true,
            route_history_opt_in: false,
        }
    }
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct UserDto {
    pub id: i64,
    pub email: String,
    pub name: String,
    pub nickname: Option<String>,
    pub avatar_url: Option<String>,
    #[serde(default = "default_timezone")]
    pub timezone: String,
    #[serde(default = "default_onboarding_step")]
    pub onboarding_step: String,
    pub profile: Option<ProfileDto>,
    pub settings: Option<SettingsDto>,
}

fn default_timezone() -> String {
    "Asia/Jakarta".to_string()
}
fn default_onboarding_step() -> String {
    "profile".to_string()
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct PlaceDto {
    pub id: i64,
    pub kind: String,
    pub label: String,
    pub address: String,
    pub building: Option<String>,
    pub lat: Option<f64>,
    pub lng: Option<f64>,
    pub coordinate_source: Option<String>,
    pub university_id: Option<i64>,
    pub university_campus_id: Option<i64>,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct ClassSessionDto {
    pub id: i64,
    pub course_name: String,
    pub day_of_week: u8,
    pub start_time: String,
    pub end_time: String,
    pub room: Option<String>,
    pub lecturer: Option<String>,
    pub sks: Option<i32>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct RoutineActivityDto {
    pub key: String,
    pub label: String,
    pub icon: Option<String>,
    pub mode: String,
    pub manual_minutes: i32,
    #[serde(default = "default_true")]
    pub is_enabled: bool,
    #[serde(default)]
    pub sort_order: i32,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct CommuteOptionDto {
    pub transport: String,
    pub mode: String,
    pub manual_minutes: i32,
    #[serde(default)]
    pub is_primary: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct TrialDto {
    pub client_uuid: String,
    pub subject_type: String,
    pub subject_key: String,
    pub started_at: Option<String>,
    pub ended_at: Option<String>,
    pub duration_seconds: i64,
    #[serde(default = "default_kept")]
    pub status: String,
}

fn default_kept() -> String {
    "kept".to_string()
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct BootstrapDto {
    pub user: UserDto,
    #[serde(default)]
    pub places: Vec<PlaceDto>,
    #[serde(default)]
    pub class_sessions: Vec<ClassSessionDto>,
    #[serde(default)]
    pub routine_activities: Vec<RoutineActivityDto>,
    #[serde(default)]
    pub commute_options: Vec<CommuteOptionDto>,
    #[serde(default)]
    pub trials: Vec<TrialDto>,
    #[serde(default)]
    pub skip_dates: Vec<String>,
}

/// Auth response from Laravel PHP API. Token is NEVER serialized to Inertia/browser.
#[derive(Debug, Clone, Deserialize)]
pub struct PhpAuthData {
    pub token: String,
    pub is_new_user: bool,
    pub user: UserDto,
}
