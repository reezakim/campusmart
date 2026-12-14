use std::collections::HashMap;
use std::sync::OnceLock;
use std::time::{Duration, Instant};

use reqwest::Client;
use serde::Serialize;
use serde_json::Value;
use tokio::sync::Mutex;

#[derive(Debug, Clone, Serialize)]
pub struct GeocodingPlace {
    pub title: String,
    pub address: String,
    pub lat: f64,
    pub lng: f64,
}

struct CacheEntry {
    expires_at: Instant,
    results: Vec<GeocodingPlace>,
}

struct PhotonState {
    last_request: Option<Instant>,
    cache: HashMap<String, CacheEntry>,
}

static STATE: OnceLock<Mutex<PhotonState>> = OnceLock::new();

fn state() -> &'static Mutex<PhotonState> {
    STATE.get_or_init(|| {
        Mutex::new(PhotonState {
            last_request: None,
            cache: HashMap::new(),
        })
    })
}

pub async fn search(base_url: &str, query: &str) -> Result<Vec<GeocodingPlace>, String> {
    let trimmed = query.trim();
    if trimmed.len() < 3 {
        return Ok(Vec::new());
    }
    let cache_key = format!("s:{}", trimmed.to_lowercase());
    let now = Instant::now();

    {
        let mut guard = state().lock().await;
        if let Some(entry) = guard.cache.get(&cache_key)
            && entry.expires_at > now
        {
            return Ok(entry.results.clone());
        }
        if let Some(last) = guard.last_request {
            let elapsed = now.saturating_duration_since(last);
            if elapsed < Duration::from_millis(1100) {
                tokio::time::sleep(Duration::from_millis(1100) - elapsed).await;
            }
        }
        guard.last_request = Some(Instant::now());
    }

    let client = Client::builder()
        .timeout(Duration::from_secs(8))
        .user_agent("CampuSmart-Web/2.0 (OpenStreetMap/Photon)")
        .build()
        .map_err(|_| "Layanan pencarian alamat tidak tersedia.".to_string())?;

    let url = format!("{}/api", base_url.trim_end_matches('/'));
    let resp = client
        .get(&url)
        .query(&[
            ("q", trimmed),
            ("limit", "6"),
            ("lat", "-6.9175"),
            ("lon", "107.6191"),
        ])
        .send()
        .await
        .map_err(|_| {
            "Pencarian alamat Photon sedang tidak tersedia. Kamu tetap bisa geser pin manual di peta."
                .to_string()
        })?;

    if !resp.status().is_success() {
        return Err(
            "Pencarian alamat Photon sedang sibuk. Kamu tetap bisa geser pin manual di peta."
                .to_string(),
        );
    }

    let json: Value = resp.json().await.unwrap_or(Value::Null);
    let places = parse_photon_features(&json);

    let mut guard = state().lock().await;
    if guard.cache.len() > 200 {
        guard.cache.retain(|_, v| v.expires_at > Instant::now());
    }
    guard.cache.insert(
        cache_key,
        CacheEntry {
            expires_at: Instant::now() + Duration::from_secs(900),
            results: places.clone(),
        },
    );

    Ok(places)
}

pub async fn reverse(base_url: &str, lat: f64, lng: f64) -> Result<Option<GeocodingPlace>, String> {
    if !(-90.0..=90.0).contains(&lat) || !(-180.0..=180.0).contains(&lng) {
        return Err("Koordinat tidak valid.".to_string());
    }
    let cache_key = format!("r:{:.4},{:.4}", lat, lng);
    let now = Instant::now();

    {
        let mut guard = state().lock().await;
        if let Some(entry) = guard.cache.get(&cache_key)
            && entry.expires_at > now
        {
            return Ok(entry.results.first().cloned());
        }
        if let Some(last) = guard.last_request {
            let elapsed = now.saturating_duration_since(last);
            if elapsed < Duration::from_millis(1100) {
                tokio::time::sleep(Duration::from_millis(1100) - elapsed).await;
            }
        }
        guard.last_request = Some(Instant::now());
    }

    let client = Client::builder()
        .timeout(Duration::from_secs(8))
        .user_agent("CampuSmart-Web/2.0 (OpenStreetMap/Photon)")
        .build()
        .map_err(|_| "Layanan reverse geocoding tidak tersedia.".to_string())?;

    let url = format!("{}/reverse", base_url.trim_end_matches('/'));
    let resp = client
        .get(&url)
        .query(&[("lat", format!("{lat}")), ("lon", format!("{lng}"))])
        .send()
        .await
        .map_err(|_| "Gagal mengambil nama alamat. Kamu tetap bisa simpan titiknya.".to_string())?;

    if !resp.status().is_success() {
        return Err("Gagal mengambil nama alamat. Kamu tetap bisa simpan titiknya.".to_string());
    }

    let json: Value = resp.json().await.unwrap_or(Value::Null);
    let places = parse_photon_features(&json);

    let mut guard = state().lock().await;
    guard.cache.insert(
        cache_key,
        CacheEntry {
            expires_at: Instant::now() + Duration::from_secs(900),
            results: places.clone(),
        },
    );

    Ok(places.into_iter().next())
}

fn parse_photon_features(json: &Value) -> Vec<GeocodingPlace> {
    let Some(features) = json.get("features").and_then(|v| v.as_array()) else {
        return Vec::new();
    };
    features
        .iter()
        .filter_map(|feat| {
            let coords = feat
                .get("geometry")
                .and_then(|g| g.get("coordinates"))
                .and_then(|c| c.as_array())?;
            let lng = coords.first()?.as_f64()?;
            let lat = coords.get(1)?.as_f64()?;
            let props = feat.get("properties")?;

            let name = props.get("name").and_then(|v| v.as_str()).unwrap_or("");
            let street = props.get("street").and_then(|v| v.as_str()).unwrap_or("");
            let district = props.get("district").and_then(|v| v.as_str()).unwrap_or("");
            let city = props
                .get("city")
                .or_else(|| props.get("county"))
                .and_then(|v| v.as_str())
                .unwrap_or("");
            let state = props.get("state").and_then(|v| v.as_str()).unwrap_or("");

            let title = if !name.is_empty() {
                name.to_string()
            } else if !street.is_empty() {
                street.to_string()
            } else {
                format!("{lat:.5}, {lng:.5}")
            };

            let parts: Vec<&str> = [name, street, district, city, state]
                .into_iter()
                .filter(|s| !s.is_empty())
                .collect();
            let mut dedup = Vec::new();
            for p in parts {
                if !dedup.contains(&p) {
                    dedup.push(p);
                }
            }
            let address = if dedup.is_empty() {
                title.clone()
            } else {
                dedup.join(", ")
            };

            Some(GeocodingPlace {
                title,
                address,
                lat,
                lng,
            })
        })
        .collect()
}
