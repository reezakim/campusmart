export interface ProfileDto {
  university_id: number | null;
  university: string;
  faculty: string | null;
  major: string | null;
  semester: number | null;
}

export interface SettingsDto {
  arrive_early_minutes: number;
  traffic_buffer_minutes: number;
  wake_grace_minutes: number;
  wake_alarm_enabled: boolean;
  depart_alarm_enabled: boolean;
  depart_reminder_enabled: boolean;
  route_history_opt_in: boolean;
}

export interface UserDto {
  id: number;
  email: string;
  name: string;
  nickname: string | null;
  avatar_url: string | null;
  timezone: string;
  onboarding_step: string;
  profile: ProfileDto | null;
  settings: SettingsDto | null;
}

export interface PlaceDto {
  id: number;
  kind: 'home' | 'campus' | string;
  label: string;
  address: string;
  building: string | null;
  lat: number | null;
  lng: number | null;
  coordinate_source: string | null;
  university_id: number | null;
  university_campus_id: number | null;
}

export interface ClassSessionDto {
  id: number;
  course_name: string;
  day_of_week: number;
  start_time: string;
  end_time: string;
  room: string | null;
  lecturer: string | null;
  sks: number | null;
}

export interface RoutineActivityDto {
  key: string;
  label: string;
  icon: string | null;
  mode: 'manual' | 'trial' | string;
  manual_minutes: number;
  is_enabled: boolean;
  sort_order: number;
}

export interface CommuteOptionDto {
  transport: string;
  mode: 'manual' | 'trial' | string;
  manual_minutes: number;
  is_primary: boolean;
}

export interface TrialDto {
  client_uuid: string;
  subject_type: string;
  subject_key: string;
  started_at: string | null;
  ended_at: string | null;
  duration_seconds: number;
  status: string;
}

export interface BootstrapDto {
  user: UserDto;
  places: PlaceDto[];
  class_sessions: ClassSessionDto[];
  routine_activities: RoutineActivityDto[];
  commute_options: CommuteOptionDto[];
  trials: TrialDto[];
  skip_dates: string[];
}

export interface Estimate {
  minutes: number;
  source: 'manual' | 'not_tested' | 'trial_rough' | 'trial_accurate' | 'route_baseline' | 'route_historical';
  trial_count: number;
}

export interface ActivityEstimate {
  key: string;
  label: string;
  enabled: boolean;
  mode: string;
  manual_minutes: number;
  estimate: Estimate;
}

export interface DayPlan {
  date: string;
  weekday_iso: number;
  first_class: ClassSessionDto;
  wake_at: string;
  prep_start_at: string;
  depart_at: string;
  arrive_at: string;
  class_at: string;
  prep_minutes: number;
  commute_minutes: number;
  too_early: boolean;
}

export interface Insight {
  priority: number;
  text: string;
}

export interface ComputedDashboard {
  timezone: string;
  today_date: string;
  tomorrow_date: string;
  skip_tomorrow: boolean;
  today_plan: DayPlan | null;
  next_plan: DayPlan | null;
  weekly_plans: DayPlan[];
  activity_estimates: ActivityEstimate[];
  commute_estimate: Estimate;
  insights: Insight[];
}

export interface MorningHabitDto {
  id: number;
  title: string;
  sort_order: number;
  is_active: boolean;
  completed_today: boolean;
}

export interface WakeupFeedbackDto {
  id?: number;
  feedback_date: string;
  planned_wake_at: string;
  actual_wake_at: string;
  delay_minutes: number;
  note: string | null;
}

export interface HabitsDashboardDto {
  date: string;
  habits: MorningHabitDto[];
  stats: {
    current_streak: number;
    best_streak: number;
    weekly_completion_rate: number;
    weekly_days: { date: string; completed: number; total: number }[];
  };
  today_wakeup_feedback: WakeupFeedbackDto | null;
  recent_wakeup_feedbacks: WakeupFeedbackDto[];
}

export interface UniversityDto {
  id: number;
  npsn: string | null;
  name: string;
  institution_type: string | null;
  institution_group: string | null;
  province: string | null;
  regency: string | null;
  accreditation_status: string | null;
}

export interface GeocodingPlace {
  title: string;
  address: string;
  lat: number;
  lng: number;
}

export interface RouteManeuverDto {
  instruction: string;
  distance_meters: number;
  duration_seconds: number;
  type: number;
  begin_shape_index: number;
  end_shape_index: number;
  street_names: string[];
}

export interface RouteOptionDto {
  route_id: string;
  is_primary: boolean;
  route_fingerprint: string;
  transport_mode: string;
  costing_profile: string;
  distance_meters: number;
  duration_seconds: number;
  baseline_duration_seconds: number;
  average_speed_kmh: number | null;
  arrival_at: string | null;
  polyline6: string;
  maneuvers: RouteManeuverDto[];
  has_toll: boolean;
  has_highway: boolean;
  has_ferry: boolean;
  estimate_source: string;
  sample_count: number;
  historical_median_seconds: number | null;
  historical_p80_seconds: number | null;
  warnings: string[];
}

export interface RouteTripDto {
  id: number;
  transport_mode: string;
  costing_profile: string;
  origin_label: string | null;
  destination_label: string | null;
  planned_distance_meters: number;
  planned_duration_seconds: number;
  actual_duration_seconds: number | null;
  started_at: string;
  completed_at: string | null;
  status: string;
  consent_for_eta: boolean;
}
