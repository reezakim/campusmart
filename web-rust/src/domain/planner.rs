use std::collections::HashSet;

use chrono::{Datelike, Duration, NaiveDate, NaiveDateTime, NaiveTime, Utc};
use chrono_tz::Tz;
use serde::{Deserialize, Serialize};

use crate::domain::models::{
    BootstrapDto, ClassSessionDto, CommuteOptionDto, RoutineActivityDto, SettingsDto, TrialDto,
};

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
#[serde(rename_all = "snake_case")]
pub enum EstimateSource {
    Manual,
    NotTested,
    TrialRough,
    TrialAccurate,
    RouteBaseline,
    RouteHistorical,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct Estimate {
    pub minutes: i32,
    pub source: EstimateSource,
    pub trial_count: usize,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ActivityEstimate {
    pub key: String,
    pub label: String,
    pub enabled: bool,
    pub mode: String,
    pub manual_minutes: i32,
    pub estimate: Estimate,
}

#[derive(Debug, Clone, PartialEq, Eq, Serialize, Deserialize)]
pub struct DayPlan {
    pub date: String,
    pub weekday_iso: u8,
    pub first_class: ClassSessionDto,
    pub wake_at: String,
    pub prep_start_at: String,
    pub depart_at: String,
    pub arrive_at: String,
    pub class_at: String,
    pub prep_minutes: i32,
    pub commute_minutes: i32,
    pub too_early: bool,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct Insight {
    pub priority: u8,
    pub text: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ComputedDashboard {
    pub timezone: String,
    pub today_date: String,
    pub tomorrow_date: String,
    pub skip_tomorrow: bool,
    pub today_plan: Option<DayPlan>,
    pub next_plan: Option<DayPlan>,
    pub weekly_plans: Vec<DayPlan>,
    pub activity_estimates: Vec<ActivityEstimate>,
    pub commute_estimate: Estimate,
    pub insights: Vec<Insight>,
}

/// Exact port of Android `Estimator.kt`:
/// - Manual mode -> manual_minutes, source = Manual
/// - Trial mode with 0 kept trials -> manual_minutes, source = NotTested
/// - Trial mode with 1..2 kept trials -> median of kept trials rounded UP to minutes, TrialRough
/// - Trial mode with >=3 kept trials -> median of latest 5 kept trials rounded UP to minutes, TrialAccurate
pub fn estimate_duration(mode: &str, manual_minutes: i32, trials: &[TrialDto]) -> Estimate {
    if mode != "trial" {
        return Estimate {
            minutes: manual_minutes,
            source: EstimateSource::Manual,
            trial_count: 0,
        };
    }

    let mut kept: Vec<&TrialDto> = trials.iter().filter(|t| t.status == "kept").collect();
    if kept.is_empty() {
        return Estimate {
            minutes: manual_minutes,
            source: EstimateSource::NotTested,
            trial_count: 0,
        };
    }

    // Sort descending by ended_at (or started_at) to mirror Android `sortedByDescending { it.endedAt }.take(5)`
    kept.sort_by(|a, b| {
        let ta = a
            .ended_at
            .as_deref()
            .or(a.started_at.as_deref())
            .unwrap_or("");
        let tb = b
            .ended_at
            .as_deref()
            .or(b.started_at.as_deref())
            .unwrap_or("");
        tb.cmp(ta)
    });

    let total_kept = kept.len();
    let mut durations: Vec<i64> = kept
        .into_iter()
        .take(5)
        .map(|t| t.duration_seconds)
        .collect();
    durations.sort_unstable();

    let n = durations.len();
    let median_seconds: f64 = if n % 2 == 1 {
        durations[n / 2] as f64
    } else {
        (durations[n / 2 - 1] + durations[n / 2]) as f64 / 2.0
    };

    let minutes = (median_seconds / 60.0).ceil().max(1.0) as i32;
    let source = if total_kept >= 3 {
        EstimateSource::TrialAccurate
    } else {
        EstimateSource::TrialRough
    };

    Estimate {
        minutes,
        source,
        trial_count: total_kept,
    }
}

fn parse_hhmm(s: &str) -> Option<NaiveTime> {
    let trimmed = s.trim();
    NaiveTime::parse_from_str(trimmed, "%H:%M")
        .or_else(|_| NaiveTime::parse_from_str(trimmed, "%H:%M:%S"))
        .ok()
}

fn fmt_local_dt(dt: NaiveDateTime) -> String {
    dt.format("%Y-%m-%dT%H:%M").to_string()
}

/// Exact port of Android `PlanCalculator.kt::planFor(date)`
pub fn plan_for_date(
    date: NaiveDate,
    classes: &[ClassSessionDto],
    activities: &[(RoutineActivityDto, Estimate)],
    commute: &Estimate,
    settings: &SettingsDto,
    skip_dates: &HashSet<NaiveDate>,
) -> Option<DayPlan> {
    if skip_dates.contains(&date) {
        return None;
    }

    let iso_day = date.weekday().number_from_monday() as u8;
    let first = classes
        .iter()
        .filter(|c| c.day_of_week == iso_day)
        .filter_map(|c| parse_hhmm(&c.start_time).map(|t| (t, c)))
        .min_by_key(|(t, _)| *t)?
        .1
        .clone();

    let start_time = parse_hhmm(&first.start_time)?;
    let class_at = date.and_time(start_time);
    let arrive_at = class_at - Duration::minutes(settings.arrive_early_minutes as i64);
    let depart_at = arrive_at
        - Duration::minutes(commute.minutes as i64)
        - Duration::minutes(settings.traffic_buffer_minutes as i64);

    let prep_minutes: i32 = activities
        .iter()
        .filter(|(a, _)| a.is_enabled)
        .map(|(_, e)| e.minutes)
        .sum();
    let prep_start_at = depart_at - Duration::minutes(prep_minutes as i64);
    let wake_at = prep_start_at - Duration::minutes(settings.wake_grace_minutes as i64);

    let four_am = NaiveTime::from_hms_opt(4, 0, 0).expect("valid time");
    let too_early = wake_at.time() < four_am || wake_at.date() < date;

    Some(DayPlan {
        date: date.format("%Y-%m-%d").to_string(),
        weekday_iso: iso_day,
        first_class: first,
        wake_at: fmt_local_dt(wake_at),
        prep_start_at: fmt_local_dt(prep_start_at),
        depart_at: fmt_local_dt(depart_at),
        arrive_at: fmt_local_dt(arrive_at),
        class_at: fmt_local_dt(class_at),
        prep_minutes,
        commute_minutes: commute.minutes,
        too_early,
    })
}

pub fn next_plans(
    now_local: NaiveDateTime,
    days: i64,
    classes: &[ClassSessionDto],
    activities: &[(RoutineActivityDto, Estimate)],
    commute: &Estimate,
    settings: &SettingsDto,
    skip_dates: &HashSet<NaiveDate>,
) -> Vec<DayPlan> {
    let start = now_local.date();
    let mut plans: Vec<DayPlan> = (0..days)
        .filter_map(|offset| {
            let d = start + Duration::days(offset);
            plan_for_date(d, classes, activities, commute, settings, skip_dates)
        })
        .filter(|p| {
            NaiveDateTime::parse_from_str(&p.depart_at, "%Y-%m-%dT%H:%M")
                .map(|dt| dt > now_local)
                .unwrap_or(false)
        })
        .collect();

    plans.sort_by(|a, b| a.depart_at.cmp(&b.depart_at));
    plans
}

fn day_label_id(iso: u8) -> &'static str {
    match iso {
        1 => "Senin",
        2 => "Selasa",
        3 => "Rabu",
        4 => "Kamis",
        5 => "Jumat",
        6 => "Sabtu",
        7 => "Minggu",
        _ => "Hari",
    }
}

pub fn compute_dashboard(bootstrap: &BootstrapDto) -> ComputedDashboard {
    let tz: Tz = bootstrap
        .user
        .timezone
        .parse()
        .unwrap_or(chrono_tz::Asia::Jakarta);
    let now_local = Utc::now().with_timezone(&tz).naive_local();
    let today = now_local.date();
    let tomorrow = today + Duration::days(1);

    let skip_dates: HashSet<NaiveDate> = bootstrap
        .skip_dates
        .iter()
        .filter_map(|s| NaiveDate::parse_from_str(s, "%Y-%m-%d").ok())
        .collect();

    let settings = bootstrap.user.settings.clone().unwrap_or_default();

    let mut activity_pairs: Vec<(RoutineActivityDto, Estimate)> = Vec::new();
    let mut activity_estimates: Vec<ActivityEstimate> = Vec::new();

    for act in &bootstrap.routine_activities {
        let rel: Vec<TrialDto> = bootstrap
            .trials
            .iter()
            .filter(|t| t.subject_type == "activity" && t.subject_key == act.key)
            .cloned()
            .collect();
        let est = estimate_duration(&act.mode, act.manual_minutes, &rel);
        activity_pairs.push((act.clone(), est.clone()));
        activity_estimates.push(ActivityEstimate {
            key: act.key.clone(),
            label: act.label.clone(),
            enabled: act.is_enabled,
            mode: act.mode.clone(),
            manual_minutes: act.manual_minutes,
            estimate: est,
        });
    }

    let primary_commute: Option<&CommuteOptionDto> = bootstrap
        .commute_options
        .iter()
        .find(|c| c.is_primary)
        .or_else(|| bootstrap.commute_options.first());

    let commute_trials: Vec<TrialDto> = match primary_commute {
        Some(c) => bootstrap
            .trials
            .iter()
            .filter(|t| t.subject_type == "commute" && t.subject_key == c.transport)
            .cloned()
            .collect(),
        None => Vec::new(),
    };

    let commute_estimate = match primary_commute {
        Some(c) => estimate_duration(&c.mode, c.manual_minutes, &commute_trials),
        None => Estimate {
            minutes: 30,
            source: EstimateSource::Manual,
            trial_count: 0,
        },
    };

    let today_plan = plan_for_date(
        today,
        &bootstrap.class_sessions,
        &activity_pairs,
        &commute_estimate,
        &settings,
        &skip_dates,
    );

    let upcoming = next_plans(
        now_local,
        8,
        &bootstrap.class_sessions,
        &activity_pairs,
        &commute_estimate,
        &settings,
        &skip_dates,
    );

    let weekly_plans: Vec<DayPlan> = (0..7)
        .filter_map(|offset| {
            let d = today + Duration::days(offset);
            plan_for_date(
                d,
                &bootstrap.class_sessions,
                &activity_pairs,
                &commute_estimate,
                &settings,
                &skip_dates,
            )
        })
        .collect();

    let insights = generate_insights(
        &bootstrap.class_sessions,
        &weekly_plans,
        &activity_estimates,
        primary_commute,
        &commute_trials,
    );

    ComputedDashboard {
        timezone: bootstrap.user.timezone.clone(),
        today_date: today.format("%Y-%m-%d").to_string(),
        tomorrow_date: tomorrow.format("%Y-%m-%d").to_string(),
        skip_tomorrow: skip_dates.contains(&tomorrow),
        today_plan,
        next_plan: upcoming.into_iter().next(),
        weekly_plans,
        activity_estimates,
        commute_estimate,
        insights,
    }
}

fn generate_insights(
    classes: &[ClassSessionDto],
    plans: &[DayPlan],
    activities: &[ActivityEstimate],
    primary_commute: Option<&CommuteOptionDto>,
    commute_trials: &[TrialDto],
) -> Vec<Insight> {
    let mut out = Vec::new();

    if let Some(early) = plans.iter().find(|p| p.too_early) {
        let wake_hm = early.wake_at.split('T').nth(1).unwrap_or(&early.wake_at);
        out.push(Insight {
            priority: 2,
            text: format!(
                "{} kamu harus bangun {}. Cek lagi durasi rutinitas atau perjalananmu.",
                day_label_id(early.weekday_iso),
                wake_hm
            ),
        });
    }

    for act in activities {
        if act.mode == "trial" && act.estimate.trial_count >= 3 {
            let diff = act.estimate.minutes - act.manual_minutes;
            if diff.abs() >= 5 {
                let dir = if diff > 0 {
                    "lebih lama"
                } else {
                    "lebih cepat"
                };
                out.push(Insight {
                    priority: 3,
                    text: format!(
                        "{} kamu rata-rata {} menit, {} menit {} dari perkiraan awal. Sudah kami pakai.",
                        act.label,
                        act.estimate.minutes,
                        diff.abs(),
                        dir
                    ),
                });
                break;
            }
        }
    }

    if let Some(c) = primary_commute {
        let kept_commute = commute_trials.iter().filter(|t| t.status == "kept").count();
        if c.mode == "manual" && kept_commute == 0 {
            out.push(Insight {
                priority: 4,
                text: "Perjalanan belum pernah diuji. Coba jalankan uji perjalanan supaya estimasi lebih akurat."
                    .to_string(),
            });
        }
    }

    if let Some(rough) = activities
        .iter()
        .find(|a| a.mode == "trial" && (1..=2).contains(&a.estimate.trial_count))
    {
        out.push(Insight {
            priority: 5,
            text: format!(
                "{}: {} dari 3 uji. {} lagi sampai akurat.",
                rough.label,
                rough.estimate.trial_count,
                3 - rough.estimate.trial_count
            ),
        });
    }

    if let Some(heaviest) = plans
        .iter()
        .min_by_key(|p| p.wake_at.split('T').nth(1).unwrap_or("23:59").to_string())
    {
        let wake_hm = heaviest
            .wake_at
            .split('T')
            .nth(1)
            .unwrap_or(&heaviest.wake_at);
        out.push(Insight {
            priority: 6,
            text: format!(
                "Hari terberat: {}, bangun {} untuk kelas {} {}.",
                day_label_id(heaviest.weekday_iso),
                wake_hm,
                heaviest.first_class.course_name,
                heaviest.first_class.start_time
            ),
        });
    }

    let free_weekdays: Vec<&str> = (1u8..=5u8)
        .filter(|day| !classes.iter().any(|c| c.day_of_week == *day))
        .map(day_label_id)
        .collect();
    if !free_weekdays.is_empty() && !classes.is_empty() {
        out.push(Insight {
            priority: 7,
            text: format!(
                "{} tanpa kelas. Alarm tidak dipasang.",
                free_weekdays.join(", ")
            ),
        });
    }

    let total_prep: i32 = activities
        .iter()
        .filter(|a| a.enabled)
        .map(|a| a.estimate.minutes)
        .sum();
    if total_prep > 90 {
        out.push(Insight {
            priority: 8,
            text: format!(
                "Persiapan pagimu {} menit. Ada yang bisa disiapkan malam sebelumnya?",
                total_prep
            ),
        });
    }

    out.sort_by_key(|i| i.priority);
    out.truncate(3);
    out
}
