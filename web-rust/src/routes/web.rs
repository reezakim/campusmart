use laravel::prelude::*;

use crate::http::handlers::{auth, bff, pages};

pub fn routes(route: &mut Router) {
    // Public auth pages & CSRF-protected auth endpoints
    route.get("/", pages::root);
    route.get("/login", auth::show_login);
    route.post("/auth/login", auth::login_email);
    route.post("/auth/register", auth::register_email);
    route.post("/auth/google", auth::login_google);
    route.post("/logout", auth::logout);

    // Inertia web app pages
    route.get("/app", pages::dashboard);
    route.get("/app/onboarding", pages::onboarding);
    route.get("/app/schedule", pages::schedule);
    route.get("/app/routine", pages::routine);
    route.get("/app/route", pages::route_planner);
    route.get("/app/alarms", pages::alarm_planner);
    route.get("/app/settings", pages::settings);

    // Typed, allowlisted, CSRF-protected BFF routes (NEVER expose Sanctum token)
    route.get("/bff/bootstrap", bff::get_bootstrap);
    route.patch("/bff/me", bff::patch_me);
    route.patch("/bff/me/onboarding", bff::patch_onboarding);
    route.patch("/bff/me/settings", bff::patch_settings);
    route.delete("/bff/me", bff::delete_account);

    route.put("/bff/places/{kind}", bff::put_place);

    route.post("/bff/class-sessions", bff::store_class);
    route.patch("/bff/class-sessions/{id}", bff::update_class);
    route.delete("/bff/class-sessions/{id}", bff::delete_class);

    route.post("/bff/routine-activities", bff::store_routine);
    route.patch("/bff/routine-activities/{key}", bff::update_routine);
    route.delete("/bff/routine-activities/{key}", bff::delete_routine);

    route.put("/bff/commute-options/{transport}", bff::put_commute);
    route.delete("/bff/commute-options/{transport}", bff::delete_commute);

    route.get("/bff/trials", bff::list_trials);
    route.post("/bff/trials/batch", bff::batch_trials);
    route.patch("/bff/trials/{uuid}", bff::patch_trial);
    route.delete("/bff/trials/{uuid}", bff::delete_trial);

    route.put("/bff/skip-dates/{date}", bff::put_skip_date);
    route.delete("/bff/skip-dates/{date}", bff::delete_skip_date);

    route.get("/bff/universities", bff::search_universities);
    route.get("/bff/universities/{id}/campuses", bff::university_campuses);

    route.get("/bff/habits", bff::get_habits);
    route.post("/bff/habits", bff::store_habit);
    route.patch("/bff/habits/{id}", bff::update_habit);
    route.delete("/bff/habits/{id}", bff::delete_habit);
    route.put("/bff/habits/{id}/check/{date}", bff::check_habit);
    route.delete("/bff/habits/{id}/check/{date}", bff::uncheck_habit);
    route.put("/bff/wakeup-feedbacks/{date}", bff::put_wakeup_feedback);

    route.post("/bff/routes/plan", bff::plan_route);
    route.get("/bff/route-trips/history", bff::route_trip_history);
    route.post("/bff/route-trips", bff::start_route_trip);
    route.post("/bff/route-trips/{id}/complete", bff::complete_route_trip);
    route.delete("/bff/route-trips/{id}", bff::delete_route_trip);
    route.delete("/bff/route-trips", bff::delete_all_route_trips);

    route.get("/bff/geocode/search", bff::photon_search);
    route.get("/bff/geocode/reverse", bff::photon_reverse);

    route.fallback(async || laravel::abort(404));
}
