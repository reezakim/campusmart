<script setup lang="ts">
import { Head, router } from '@inertiajs/vue3';
import maplibregl from 'maplibre-gl';
import { ArrowUpDown, History, Navigation, Square, Trash2 } from 'lucide-vue-next';
import { computed, onBeforeUnmount, onMounted, ref, watch } from 'vue';
import AppLayout from '@/layouts/AppLayout.vue';
import { bffRequest, type BffError } from '@/lib/bff';
import { formatClock, formatDistance, formatDuration, transportLabel } from '@/lib/format';
import { decodePolyline6, haversineMeters, projectOntoPolyline, type GeoPoint } from '@/lib/polyline6';
import type { BootstrapDto, RouteOptionDto, RouteTripDto } from '@/types/campusmart';

const MAP_STYLE_URL = 'https://tiles.openfreemap.org/styles/liberty';

const props = defineProps<{
  bootstrap: BootstrapDto;
  tripHistory: RouteTripDto[];
}>();

const homePlace = props.bootstrap.places.find((p) => p.kind === 'home');
const campusPlace = props.bootstrap.places.find((p) => p.kind === 'campus');

const originLabel = ref(homePlace?.label || 'Rumah');
const originLat = ref<number | null>(homePlace?.lat ?? null);
const originLng = ref<number | null>(homePlace?.lng ?? null);

const destLabel = ref(campusPlace?.label || 'Kampus');
const destLat = ref<number | null>(campusPlace?.lat ?? null);
const destLng = ref<number | null>(campusPlace?.lng ?? null);

const transportMode = ref<'motorcycle' | 'car' | 'bicycle' | 'walking'>('motorcycle');
const departNow = ref(true);
const departTime = ref('07:00');
const planning = ref(false);
const error = ref<string | null>(null);
const notice = ref<string | null>(null);
const regionLabel = ref('');
const routes = ref<RouteOptionDto[]>([]);
const selectedIndex = ref(0);
const decodedMap = ref<Record<string, GeoPoint[]>>({});
const showHistory = ref(false);

// Active browser navigation (while tab is active ONLY)
const navigating = ref(false);
const navInstruction = ref('');
const navRemainingDist = ref(0);
const navRemainingSec = ref(0);
const navSpeedKmh = ref<number | null>(null);
const navGpsStatus = ref('Mencari GPS...');
const activeTripId = ref<number | null>(null);
const navStartedAt = ref(0);
let geoWatchId: number | null = null;
let offRouteCount = 0;

const selectedRoute = computed(() => routes.value[selectedIndex.value] ?? null);
const mapEl = ref<HTMLDivElement | null>(null);
let map: maplibregl.Map | null = null;
let mapLoaded = false;

function swapEndpoints() {
  [originLabel.value, destLabel.value] = [destLabel.value, originLabel.value];
  [originLat.value, destLat.value] = [destLat.value, originLat.value];
  [originLng.value, destLng.value] = [destLng.value, originLng.value];
}

function initMap() {
  if (!mapEl.value || map) return;
  map = new maplibregl.Map({
    container: mapEl.value,
    style: MAP_STYLE_URL,
    center: [originLng.value ?? 107.6191, originLat.value ?? -6.9175],
    zoom: 12.5,
    attributionControl: false,
  });
  map.on('load', () => {
    mapLoaded = true;
    ensureLayers();
    renderRouteLayers();
  });
}

function ensureLayers() {
  if (!map) return;
  const emptyFc: GeoJSON.FeatureCollection = { type: 'FeatureCollection', features: [] };
  if (!map.getSource('alt-routes')) {
    map.addSource('alt-routes', { type: 'geojson', data: emptyFc });
    map.addLayer({
      id: 'alt-routes-line',
      type: 'line',
      source: 'alt-routes',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': '#94A3B8', 'line-width': 4.5, 'line-opacity': 0.75 },
    });
  }
  if (!map.getSource('primary-route')) {
    map.addSource('primary-route', { type: 'geojson', data: emptyFc });
    map.addLayer({
      id: 'primary-route-line',
      type: 'line',
      source: 'primary-route',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': '#1D4ED8', 'line-width': 6.5 },
    });
  }
  if (!map.getSource('endpoints')) {
    map.addSource('endpoints', { type: 'geojson', data: emptyFc });
    map.addLayer({
      id: 'endpoints-circle',
      type: 'circle',
      source: 'endpoints',
      paint: {
        'circle-radius': 7,
        'circle-color': ['get', 'color'],
        'circle-stroke-width': 2.5,
        'circle-stroke-color': '#FFFFFF',
      },
    });
  }
}

function renderRouteLayers(userPoint?: GeoPoint) {
  if (!map || !mapLoaded) return;
  const primary = selectedRoute.value;

  const altFeatures: GeoJSON.Feature[] = routes.value
    .filter((r) => r.route_id !== primary?.route_id)
    .map((r) => {
      const pts = decodedMap.value[r.route_id] || [];
      return {
        type: 'Feature',
        properties: {},
        geometry: { type: 'LineString', coordinates: pts.map((p) => [p.lng, p.lat]) },
      };
    });
  (map.getSource('alt-routes') as maplibregl.GeoJSONSource | undefined)?.setData({
    type: 'FeatureCollection',
    features: altFeatures,
  });

  const primaryPts = primary ? decodedMap.value[primary.route_id] || [] : [];
  (map.getSource('primary-route') as maplibregl.GeoJSONSource | undefined)?.setData({
    type: 'FeatureCollection',
    features:
      primaryPts.length >= 2
        ? [
            {
              type: 'Feature',
              properties: {},
              geometry: { type: 'LineString', coordinates: primaryPts.map((p) => [p.lng, p.lat]) },
            },
          ]
        : [],
  });

  const markerFeatures: GeoJSON.Feature[] = [];
  if (originLat.value !== null && originLng.value !== null) {
    markerFeatures.push({
      type: 'Feature',
      properties: { color: '#16A34A' },
      geometry: { type: 'Point', coordinates: [originLng.value, originLat.value] },
    });
  }
  if (destLat.value !== null && destLng.value !== null) {
    markerFeatures.push({
      type: 'Feature',
      properties: { color: '#DC2626' },
      geometry: { type: 'Point', coordinates: [destLng.value, destLat.value] },
    });
  }
  if (userPoint) {
    markerFeatures.push({
      type: 'Feature',
      properties: { color: '#2563EB' },
      geometry: { type: 'Point', coordinates: [userPoint.lng, userPoint.lat] },
    });
  }
  (map.getSource('endpoints') as maplibregl.GeoJSONSource | undefined)?.setData({
    type: 'FeatureCollection',
    features: markerFeatures,
  });

  if (userPoint && navigating.value) {
    map.easeTo({ center: [userPoint.lng, userPoint.lat], zoom: 16 });
  } else if (primaryPts.length >= 2) {
    const bounds = new maplibregl.LngLatBounds();
    primaryPts.forEach((p) => bounds.extend([p.lng, p.lat]));
    map.fitBounds(bounds, { padding: 48, duration: 500 });
  }
}

watch(selectedIndex, () => renderRouteLayers());

async function planRoute() {
  if (originLat.value === null || originLng.value === null || destLat.value === null || destLng.value === null) {
    error.value = 'Lengkapi titik koordinat rumah & kampus terlebih dahulu di menu Saya → Alamat & Peta.';
    return;
  }
  planning.value = true;
  error.value = null;
  try {
    const tz = props.bootstrap.user.timezone;
    const offset = tz === 'Asia/Makassar' ? '+08:00' : tz === 'Asia/Jayapura' ? '+09:00' : '+07:00';
    const today = new Date().toISOString().slice(0, 10);
    const res = await bffRequest<{
      data: { routes: RouteOptionDto[]; region_label: string };
    }>('POST', '/bff/routes/plan', {
      origin: { lat: originLat.value, lng: originLng.value },
      destination: { lat: destLat.value, lng: destLng.value },
      transport_mode: transportMode.value,
      depart_at: departNow.value ? null : `${today}T${departTime.value}:00${offset}`,
      alternatives: 2,
    });
    routes.value = res.data.routes;
    regionLabel.value = res.data.region_label;
    selectedIndex.value = 0;
    const decoded: Record<string, GeoPoint[]> = {};
    for (const r of res.data.routes) {
      decoded[r.route_id] = decodePolyline6(r.polyline6);
    }
    decodedMap.value = decoded;
    renderRouteLayers();
  } catch (err) {
    error.value = (err as BffError).message;
  } finally {
    planning.value = false;
  }
}

async function startBrowserNavigation() {
  const route = selectedRoute.value;
  if (!route) return;
  if (!navigator.geolocation) {
    error.value = 'Browser ini tidak mendukung Geolocation API.';
    return;
  }

  navigating.value = true;
  navStartedAt.value = Date.now();
  offRouteCount = 0;
  navInstruction.value = route.maneuvers[0]?.instruction || 'Ikuti jalur menuju tujuan';
  navRemainingDist.value = route.distance_meters;
  navRemainingSec.value = route.duration_seconds;
  navGpsStatus.value = 'Meminta izin GPS browser...';

  // Record opt-in trip summary metadata (no raw GPS track stored)
  try {
    const tripRes = await bffRequest<{ data: RouteTripDto }>('POST', '/bff/route-trips', {
      transport_mode: route.transport_mode,
      route_fingerprint: route.route_fingerprint,
      origin_label: originLabel.value,
      destination_label: destLabel.value,
      planned_distance_meters: route.distance_meters,
      planned_duration_seconds: route.duration_seconds,
      estimate_source: route.estimate_source,
      consent_for_eta: Boolean(props.bootstrap.user.settings?.route_history_opt_in),
    });
    activeTripId.value = tripRes.data.id;
  } catch {
    activeTripId.value = null;
  }

  const pts = decodedMap.value[route.route_id] || [];
  geoWatchId = navigator.geolocation.watchPosition(
    (pos) => {
      const acc = pos.coords.accuracy;
      const point: GeoPoint = { lat: pos.coords.latitude, lng: pos.coords.longitude };
      renderRouteLayers(point);

      if (acc > 50) {
        navGpsStatus.value = `Lokasi kurang akurat (±${Math.round(acc)} m)`;
        navSpeedKmh.value = null;
        return;
      }

      navGpsStatus.value = `GPS akurat (±${Math.round(acc)} m)`;
      navSpeedKmh.value =
        pos.coords.speed !== null && pos.coords.speed >= 0
          ? Math.round(pos.coords.speed * 3.6)
          : null;

      if (pts.length >= 2) {
        const proj = projectOntoPolyline(point, pts);
        navRemainingDist.value = Math.round(proj.remainingMeters);
        navRemainingSec.value = Math.round(
          (proj.remainingMeters / Math.max(1, route.distance_meters)) * route.duration_seconds,
        );

        const activeM =
          route.maneuvers.find((m) => proj.nearestIndex <= m.end_shape_index) ||
          route.maneuvers[route.maneuvers.length - 1];
        if (activeM) navInstruction.value = activeM.instruction;

        // Hysteresis: require >= 3 accurate off-route fixes before suggesting reroute
        if (proj.distanceMeters > Math.max(50, acc * 1.2)) {
          offRouteCount += 1;
          if (offRouteCount >= 3) {
            offRouteCount = 0;
            notice.value = 'Terdeteksi keluar jalur. Tekan "Cari rute" untuk memperbarui rute dari posisi terbaru.';
          }
        } else {
          offRouteCount = 0;
        }

        if (haversineMeters(point, pts[pts.length - 1]) <= 35) {
          stopBrowserNavigation(true);
        }
      }
    },
    () => {
      navGpsStatus.value = 'Izin lokasi ditolak atau GPS tidak tersedia.';
      navSpeedKmh.value = null;
    },
    { enableHighAccuracy: true, maximumAge: 5000, timeout: 10000 },
  );
}

async function stopBrowserNavigation(arrived = false) {
  if (geoWatchId !== null) {
    navigator.geolocation.clearWatch(geoWatchId);
    geoWatchId = null;
  }
  navigating.value = false;
  const elapsed = Math.max(1, Math.round((Date.now() - navStartedAt.value) / 1000));
  if (activeTripId.value !== null) {
    const id = activeTripId.value;
    activeTripId.value = null;
    const optIn = Boolean(props.bootstrap.user.settings?.route_history_opt_in);
    try {
      await bffRequest('POST', `/bff/route-trips/${id}/complete`, {
        status: arrived || elapsed >= 30 ? 'completed' : 'cancelled',
        actual_duration_seconds: arrived || elapsed >= 30 ? elapsed : null,
        consent_for_eta: optIn,
      });
      router.reload({ only: ['tripHistory'] });
    } catch {
      // ignore network error on teardown
    }
  }
  notice.value = arrived ? 'Kamu tiba di tujuan!' : 'Navigasi browser dihentikan.';
}

async function deleteTrip(id: number) {
  await bffRequest('DELETE', `/bff/route-trips/${id}`);
  router.reload({ only: ['tripHistory'] });
}

async function deleteAllTrips() {
  await bffRequest('DELETE', '/bff/route-trips');
  router.reload({ only: ['tripHistory'] });
}

onMounted(() => initMap());
onBeforeUnmount(() => {
  if (geoWatchId !== null) navigator.geolocation.clearWatch(geoWatchId);
  map?.remove();
  map = null;
});
</script>

<template>
  <Head title="Rute & Navigasi" />
  <AppLayout title="Rute" :user-name="props.bootstrap.user.nickname || props.bootstrap.user.name">
    <div class="space-y-4">
      <div class="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h1 class="text-2xl font-extrabold">Rute & ETA Pribadi</h1>
          <p class="text-xs text-[#526075]">
            Routing self-hosted Valhalla {{ regionLabel ? `· Cakupan: ${regionLabel}` : '' }} · Tanpa data macet live.
          </p>
        </div>
        <button
          type="button"
          @click="showHistory = !showHistory"
          class="inline-flex items-center gap-1.5 px-3.5 py-2 rounded-xl bg-white border border-[#E3E0D6] text-xs font-semibold cursor-pointer"
        >
          <History class="w-4 h-4 text-[#1E3A5F]" />
          <span>Riwayat ({{ props.tripHistory.length }})</span>
        </button>
      </div>

      <div v-if="notice" class="rounded-xl bg-[#DCFCE7] text-[#15803D] px-4 py-2.5 text-xs font-medium">{{ notice }}</div>
      <div v-if="error" class="rounded-xl bg-[#FEE2E2] text-[#B91C1C] px-4 py-2.5 text-xs font-medium">{{ error }}</div>

      <div class="grid lg:grid-cols-12 gap-5">
        <!-- Map Panel -->
        <div class="lg:col-span-7 space-y-2">
          <div ref="mapEl" class="w-full h-80 lg:h-[480px] rounded-2xl overflow-hidden border border-[#E3E0D6] bg-[#E3E0D6]" />
          <div class="flex flex-wrap items-center justify-between text-[11px] text-[#526075] px-1">
            <span>© OpenStreetMap contributors · OpenFreeMap · OpenMapTiles</span>
            <span>Navigasi browser hanya aktif saat halaman ini terbuka.</span>
          </div>
        </div>

        <!-- Planner / Active Nav Panel -->
        <div class="lg:col-span-5 space-y-4">
          <div v-if="navigating" class="bg-[#0F1C2E] text-white rounded-2xl p-5 space-y-4">
            <div class="flex items-center justify-between">
              <span class="text-xs font-bold uppercase text-[#F4B942]">Navigasi Browser Aktif</span>
              <span class="text-xs bg-white/10 px-2.5 py-1 rounded-full">{{ navGpsStatus }}</span>
            </div>
            <div class="text-lg font-extrabold">{{ navInstruction }}</div>
            <div class="grid grid-cols-2 gap-3 text-sm">
              <div class="bg-white/10 rounded-xl p-3">
                <div class="text-xs opacity-75">Sisa jarak</div>
                <div class="text-lg font-bold">{{ formatDistance(navRemainingDist) }}</div>
              </div>
              <div class="bg-white/10 rounded-xl p-3">
                <div class="text-xs opacity-75">Sisa waktu</div>
                <div class="text-lg font-bold">{{ formatDuration(navRemainingSec) }}</div>
              </div>
            </div>
            <div v-if="navSpeedKmh !== null" class="text-sm font-semibold">
              Kecepatan GPS: {{ navSpeedKmh }} km/j
            </div>
            <button @click="stopBrowserNavigation(false)" class="w-full py-3 rounded-xl bg-[#B91C1C] text-white font-bold text-sm flex items-center justify-center gap-2 cursor-pointer">
              <Square class="w-4 h-4" />
              <span>Akhiri navigasi</span>
            </button>
          </div>

          <div v-else class="bg-white rounded-2xl border border-[#E3E0D6] p-4 space-y-3">
            <div class="flex items-center gap-2">
              <div class="flex-1 space-y-2 text-xs">
                <div class="rounded-xl bg-[#F6F5F0] px-3 py-2">
                  <div class="text-[#526075]">Dari · <strong>{{ originLabel }}</strong></div>
                  <div class="tabular-nums font-medium">
                    {{ originLat !== null && originLng !== null ? `${originLat.toFixed(5)}, ${originLng.toFixed(5)}` : 'Belum ada koordinat' }}
                  </div>
                </div>
                <div class="rounded-xl bg-[#F6F5F0] px-3 py-2">
                  <div class="text-[#526075]">Ke · <strong>{{ destLabel }}</strong></div>
                  <div class="tabular-nums font-medium">
                    {{ destLat !== null && destLng !== null ? `${destLat.toFixed(5)}, ${destLng.toFixed(5)}` : 'Belum ada koordinat' }}
                  </div>
                </div>
              </div>
              <button @click="swapEndpoints" class="p-2.5 rounded-xl border border-[#E3E0D6] hover:bg-[#F6F5F0] cursor-pointer" aria-label="Tukar titik">
                <ArrowUpDown class="w-4 h-4 text-[#1E3A5F]" />
              </button>
            </div>

            <div class="grid grid-cols-4 gap-1.5">
              <button
                v-for="m in (['motorcycle', 'car', 'bicycle', 'walking'] as const)"
                :key="m"
                type="button"
                @click="transportMode = m"
                class="py-2 rounded-xl text-xs font-semibold border cursor-pointer"
                :class="transportMode === m ? 'bg-[#1E3A5F] text-white border-[#1E3A5F]' : 'bg-white border-[#E3E0D6]'"
              >
                {{ transportLabel(m) }}
              </button>
            </div>

            <div class="flex items-center gap-2">
              <button
                type="button"
                @click="departNow = true"
                class="px-3 py-1.5 rounded-lg text-xs font-semibold border cursor-pointer"
                :class="departNow ? 'bg-[#1E3A5F] text-white border-[#1E3A5F]' : 'bg-white border-[#E3E0D6]'"
              >
                Sekarang
              </button>
              <button
                type="button"
                @click="departNow = false"
                class="px-3 py-1.5 rounded-lg text-xs font-semibold border cursor-pointer"
                :class="!departNow ? 'bg-[#1E3A5F] text-white border-[#1E3A5F]' : 'bg-white border-[#E3E0D6]'"
              >
                Pilih jam
              </button>
              <input v-if="!departNow" v-model="departTime" type="time" class="rounded-lg border border-[#E3E0D6] px-2.5 py-1 text-xs" />
            </div>

            <button
              type="button"
              :disabled="planning"
              @click="planRoute"
              class="w-full py-2.5 rounded-xl bg-[#1E3A5F] text-white text-sm font-bold cursor-pointer disabled:opacity-50"
            >
              {{ planning ? 'Mencari rute...' : 'Cari rute' }}
            </button>
          </div>

          <!-- Route Cards -->
          <div v-if="routes.length > 0 && !navigating" class="space-y-2.5">
            <button
              v-for="(r, idx) in routes"
              :key="r.route_id"
              type="button"
              @click="selectedIndex = idx"
              class="w-full text-left bg-white rounded-2xl p-4 space-y-1.5 cursor-pointer"
              :class="selectedIndex === idx ? 'border-2 border-[#1E3A5F]' : 'border border-[#E3E0D6]'"
            >
              <div class="flex items-center justify-between gap-2">
                <span class="text-base font-extrabold">
                  {{ formatDuration(r.duration_seconds) }} · {{ formatDistance(r.distance_meters) }}
                </span>
                <span
                  class="px-2.5 py-0.5 rounded-full text-[11px] font-semibold"
                  :class="r.estimate_source === 'historical_personal' ? 'bg-[#DCFCE7] text-[#15803D]' : 'bg-[#FEF3C7] text-[#B45309]'"
                >
                  {{ r.estimate_source === 'historical_personal' ? `Riwayat rute (${r.sample_count})` : 'Estimasi rute' }}
                </span>
              </div>
              <div class="text-xs text-[#526075] flex flex-wrap gap-x-3">
                <span v-if="r.arrival_at">Tiba {{ formatClock(r.arrival_at) }}</span>
                <span v-if="r.average_speed_kmh">Kecepatan rata-rata estimasi: {{ r.average_speed_kmh }} km/j</span>
              </div>
              <div class="flex flex-wrap gap-1.5 text-[11px]">
                <span v-if="r.has_toll" class="px-2 py-0.5 rounded bg-[#F6F5F0]">Ada tol</span>
                <span v-if="r.has_highway" class="px-2 py-0.5 rounded bg-[#F6F5F0]">Jalan utama</span>
                <span v-if="r.has_ferry" class="px-2 py-0.5 rounded bg-[#F6F5F0]">Feri</span>
              </div>
              <div v-for="(w, wi) in r.warnings" :key="wi" class="text-[11px] text-[#B45309]">{{ w }}</div>
            </button>

            <button
              type="button"
              @click="startBrowserNavigation"
              class="w-full py-3 rounded-xl bg-[#0F1C2E] text-white font-bold text-sm flex items-center justify-center gap-2 cursor-pointer"
            >
              <Navigation class="w-4 h-4 text-[#F4B942]" />
              <span>Mulai navigasi (halaman aktif)</span>
            </button>
          </div>
        </div>
      </div>

      <!-- Trip History Drawer -->
      <section v-if="showHistory" class="bg-white rounded-2xl border border-[#E3E0D6] p-5 space-y-3">
        <div class="flex items-center justify-between">
          <div>
            <h2 class="text-base font-extrabold">Riwayat Perjalanan Rute</h2>
            <p class="text-xs text-[#526075]">Hanya menyimpan ringkasan durasi & jarak (tanpa jejak GPS mentah). ETA pribadi aktif setelah ≥5 perjalanan opt-in.</p>
          </div>
          <button
            v-if="props.tripHistory.length > 0"
            @click="deleteAllTrips"
            class="text-xs font-bold text-[#B91C1C] cursor-pointer"
          >
            Hapus semua
          </button>
        </div>
        <div v-if="props.tripHistory.length === 0" class="text-xs text-[#526075]">Belum ada riwayat perjalanan tersimpan.</div>
        <div v-else class="divide-y divide-[#E3E0D6]">
          <div v-for="trip in props.tripHistory" :key="trip.id" class="py-2.5 flex items-center justify-between gap-3 text-xs">
            <div>
              <div class="font-bold">{{ trip.origin_label || 'Asal' }} → {{ trip.destination_label || 'Tujuan' }}</div>
              <div class="text-[#526075]">
                {{ transportLabel(trip.transport_mode) }} · {{ formatDistance(trip.planned_distance_meters) }} ·
                Aktual: {{ trip.actual_duration_seconds ? formatDuration(trip.actual_duration_seconds) : 'Belum selesai' }}
              </div>
            </div>
            <button @click="deleteTrip(trip.id)" class="p-1.5 text-[#B91C1C] cursor-pointer" aria-label="Hapus">
              <Trash2 class="w-4 h-4" />
            </button>
          </div>
        </div>
      </section>
    </div>
  </AppLayout>
</template>
