<script setup lang="ts">
import maplibregl from 'maplibre-gl';
import { LocateFixed, MapPin, Search } from 'lucide-vue-next';
import { onBeforeUnmount, onMounted, ref } from 'vue';
import { bffRequest } from '@/lib/bff';
import type { GeocodingPlace } from '@/types/campusmart';

const MAP_STYLE_URL = 'https://tiles.openfreemap.org/styles/liberty';
const DEFAULT_LAT = -6.9175;
const DEFAULT_LNG = 107.6191;

const props = defineProps<{
  label: string;
  lat: number | null;
  lng: number | null;
  source: string | null;
}>();

const emit = defineEmits<{
  (e: 'update', payload: { lat: number; lng: number; source: string; suggestedAddress?: string }): void;
  (e: 'clear'): void;
}>();

const mapEl = ref<HTMLDivElement | null>(null);
const expanded = ref(false);
const searchQuery = ref('');
const searchResults = ref<GeocodingPlace[]>([]);
const searching = ref(false);
const reversing = ref(false);
const notice = ref<string | null>(null);

const currentLat = ref<number>(props.lat ?? DEFAULT_LAT);
const currentLng = ref<number>(props.lng ?? DEFAULT_LNG);
const currentSource = ref<string>(props.source ?? 'manual_pin');

let map: maplibregl.Map | null = null;
let marker: maplibregl.Marker | null = null;

function initMap() {
  if (!mapEl.value || map) return;
  map = new maplibregl.Map({
    container: mapEl.value,
    style: MAP_STYLE_URL,
    center: [currentLng.value, currentLat.value],
    zoom: props.lat !== null ? 15 : 12,
    attributionControl: false,
  });

  marker = new maplibregl.Marker({ color: '#B91C1C', draggable: true })
    .setLngLat([currentLng.value, currentLat.value])
    .addTo(map);

  marker.on('dragend', () => {
    if (!marker) return;
    const ll = marker.getLngLat();
    currentLat.value = Number(ll.lat.toFixed(6));
    currentLng.value = Number(ll.lng.toFixed(6));
    currentSource.value = 'manual_pin';
    emit('update', { lat: currentLat.value, lng: currentLng.value, source: currentSource.value });
  });

  map.on('click', (ev) => {
    currentLat.value = Number(ev.lngLat.lat.toFixed(6));
    currentLng.value = Number(ev.lngLat.lng.toFixed(6));
    currentSource.value = 'manual_pin';
    marker?.setLngLat([currentLng.value, currentLat.value]);
    emit('update', { lat: currentLat.value, lng: currentLng.value, source: currentSource.value });
  });
}

function destroyMap() {
  marker?.remove();
  marker = null;
  map?.remove();
  map = null;
}

function toggleMap() {
  expanded.value = !expanded.value;
  if (expanded.value) {
    setTimeout(() => initMap(), 50);
  } else {
    destroyMap();
  }
}

async function runSearch() {
  if (searchQuery.value.trim().length < 3) return;
  searching.value = true;
  notice.value = null;
  try {
    const res = await bffRequest<{ data: GeocodingPlace[] }>(
      'GET',
      `/bff/geocode/search?q=${encodeURIComponent(searchQuery.value.trim())}`,
    );
    searchResults.value = res.data;
    if (res.data.length === 0) {
      notice.value = 'Alamat tidak ditemukan di Photon. Geser pin secara manual di peta.';
    }
  } catch (err: unknown) {
    notice.value = (err as { message?: string })?.message ?? 'Pencarian Photon gagal.';
  } finally {
    searching.value = false;
  }
}

function pickResult(item: GeocodingPlace) {
  currentLat.value = Number(item.lat.toFixed(6));
  currentLng.value = Number(item.lng.toFixed(6));
  currentSource.value = 'photon';
  searchResults.value = [];
  marker?.setLngLat([currentLng.value, currentLat.value]);
  map?.flyTo({ center: [currentLng.value, currentLat.value], zoom: 16 });
  emit('update', {
    lat: currentLat.value,
    lng: currentLng.value,
    source: 'photon',
    suggestedAddress: item.address,
  });
}

async function reverseAddress() {
  reversing.value = true;
  notice.value = null;
  try {
    const res = await bffRequest<{ data: GeocodingPlace | null }>(
      'GET',
      `/bff/geocode/reverse?lat=${currentLat.value}&lng=${currentLng.value}`,
    );
    if (res.data?.address) {
      emit('update', {
        lat: currentLat.value,
        lng: currentLng.value,
        source: currentSource.value,
        suggestedAddress: res.data.address,
      });
      notice.value = `Alamat ditemukan: ${res.data.address}`;
    } else {
      notice.value = 'Nama alamat tidak ditemukan, koordinat tetap tersimpan.';
    }
  } catch (err: unknown) {
    notice.value = (err as { message?: string })?.message ?? 'Gagal mengambil alamat.';
  } finally {
    reversing.value = false;
  }
}

function locateBrowser() {
  if (!navigator.geolocation) {
    notice.value = 'Browser ini tidak mendukung geolocation.';
    return;
  }
  notice.value = 'Meminta lokasi browser...';
  navigator.geolocation.getCurrentPosition(
    (pos) => {
      currentLat.value = Number(pos.coords.latitude.toFixed(6));
      currentLng.value = Number(pos.coords.longitude.toFixed(6));
      currentSource.value = 'gps';
      marker?.setLngLat([currentLng.value, currentLat.value]);
      map?.flyTo({ center: [currentLng.value, currentLat.value], zoom: 16 });
      emit('update', { lat: currentLat.value, lng: currentLng.value, source: 'gps' });
      notice.value = `Lokasi ditemukan (±${Math.round(pos.coords.accuracy)} m).`;
    },
    () => {
      notice.value = 'Izin lokasi ditolak atau tidak tersedia. Geser pin manual di peta.';
    },
    { enableHighAccuracy: true, timeout: 10000 },
  );
}

onMounted(() => {
  if (expanded.value) initMap();
});

onBeforeUnmount(() => {
  destroyMap();
});
</script>

<template>
  <div class="rounded-xl border border-[#E3E0D6] bg-[#F6F5F0] p-3 space-y-2.5">
    <div class="flex flex-wrap items-center justify-between gap-2">
      <div class="flex items-center gap-2 text-xs">
        <MapPin class="w-4 h-4 text-[#1E3A5F]" />
        <span v-if="props.lat !== null && props.lng !== null" class="font-medium text-[#172033] tabular-nums">
          {{ props.lat.toFixed(5) }}, {{ props.lng.toFixed(5) }} ({{ props.source || 'manual_pin' }})
        </span>
        <span v-else class="text-[#526075]">Belum ada titik peta untuk {{ props.label }}</span>
      </div>
      <div class="flex items-center gap-2">
        <button
          type="button"
          @click="toggleMap"
          class="px-3 py-1.5 rounded-lg bg-[#1E3A5F] text-white text-xs font-semibold cursor-pointer"
        >
          {{ expanded ? 'Tutup peta' : 'Pilih titik di peta' }}
        </button>
        <button
          v-if="props.lat !== null"
          type="button"
          @click="emit('clear')"
          class="px-2.5 py-1.5 rounded-lg border border-[#E3E0D6] bg-white text-xs text-[#B91C1C] cursor-pointer"
        >
          Hapus titik
        </button>
      </div>
    </div>

    <div v-if="expanded" class="space-y-2.5">
      <div class="flex flex-wrap gap-2">
        <input
          v-model="searchQuery"
          @keyup.enter="runSearch"
          type="text"
          placeholder="Cari jalan / tempat via Photon (opsional)"
          class="flex-1 min-w-[200px] rounded-lg border border-[#E3E0D6] bg-white px-3 py-2 text-xs"
        />
        <button
          type="button"
          :disabled="searching"
          @click="runSearch"
          class="px-3 py-2 rounded-lg bg-[#1E3A5F] text-white text-xs font-semibold flex items-center gap-1 cursor-pointer"
        >
          <Search class="w-3.5 h-3.5" />
          <span>{{ searching ? 'Mencari...' : 'Cari' }}</span>
        </button>
        <button
          type="button"
          @click="locateBrowser"
          class="px-3 py-2 rounded-lg border border-[#E3E0D6] bg-white text-xs font-semibold text-[#1E3A5F] flex items-center gap-1 cursor-pointer"
        >
          <LocateFixed class="w-3.5 h-3.5" />
          <span>Lokasi saya</span>
        </button>
        <button
          type="button"
          :disabled="reversing"
          @click="reverseAddress"
          class="px-3 py-2 rounded-lg border border-[#E3E0D6] bg-white text-xs font-semibold text-[#172033] cursor-pointer"
        >
          {{ reversing ? 'Mengecek...' : 'Ambil alamat' }}
        </button>
      </div>

      <div v-if="searchResults.length > 0" class="rounded-lg border border-[#E3E0D6] bg-white divide-y divide-[#E3E0D6] max-h-40 overflow-y-auto">
        <button
          v-for="(item, idx) in searchResults"
          :key="idx"
          type="button"
          @click="pickResult(item)"
          class="w-full text-left px-3 py-2 hover:bg-[#F6F5F0] cursor-pointer"
        >
          <div class="text-xs font-semibold">{{ item.title }}</div>
          <div class="text-[11px] text-[#526075]">{{ item.address }}</div>
        </button>
      </div>

      <div ref="mapEl" class="w-full h-64 rounded-xl overflow-hidden border border-[#E3E0D6]" />

      <div class="flex flex-wrap items-center justify-between gap-2 text-[11px] text-[#526075]">
        <span>Klik peta atau geser pin merah untuk menyesuaikan koordinat.</span>
        <span>© OpenStreetMap contributors · OpenFreeMap · OpenMapTiles</span>
      </div>
      <div v-if="notice" class="text-xs text-[#B45309]">{{ notice }}</div>
    </div>
  </div>
</template>
