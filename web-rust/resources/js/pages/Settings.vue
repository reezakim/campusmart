<script setup lang="ts">
import { Head, router } from '@inertiajs/vue3';
import { ref } from 'vue';
import MapPinPicker from '@/components/MapPinPicker.vue';
import UniversityPicker from '@/components/UniversityPicker.vue';
import AppLayout from '@/layouts/AppLayout.vue';
import { bffRequest, type BffError } from '@/lib/bff';
import { getTimeFormatPref, setTimeFormatPref, type TimeFormatPref } from '@/lib/format';
import type { BootstrapDto } from '@/types/campusmart';

const props = defineProps<{
  bootstrap: BootstrapDto;
}>();

const notice = ref<string | null>(null);
const error = ref<string | null>(null);

// Profile
const nickname = ref(props.bootstrap.user.nickname || '');
const universityId = ref<number | null>(props.bootstrap.user.profile?.university_id ?? null);
const university = ref(props.bootstrap.user.profile?.university || '');
const faculty = ref(props.bootstrap.user.profile?.faculty || '');
const major = ref(props.bootstrap.user.profile?.major || '');
const semester = ref(props.bootstrap.user.profile?.semester ? String(props.bootstrap.user.profile.semester) : '');
const timezone = ref(props.bootstrap.user.timezone || 'Asia/Jakarta');
const savingProfile = ref(false);

// Display time format (local browser pref; API stays 24h HH:mm)
const timeFormat = ref<TimeFormatPref>(getTimeFormatPref());
function updateTimeFormat(pref: TimeFormatPref) {
  timeFormat.value = pref;
  setTimeFormatPref(pref);
  notice.value = 'Format tampilan jam diperbarui.';
}

// Places
const home = props.bootstrap.places.find((p) => p.kind === 'home');
const campus = props.bootstrap.places.find((p) => p.kind === 'campus');
const homeLabel = ref(home?.label || 'Rumah');
const homeAddress = ref(home?.address || '');
const homeLat = ref<number | null>(home?.lat ?? null);
const homeLng = ref<number | null>(home?.lng ?? null);
const homeSource = ref<string | null>(home?.coordinate_source ?? null);

const campusLabel = ref(campus?.label || 'Kampus');
const campusAddress = ref(campus?.address || '');
const campusBuilding = ref(campus?.building || '');
const campusLat = ref<number | null>(campus?.lat ?? null);
const campusLng = ref<number | null>(campus?.lng ?? null);
const campusSource = ref<string | null>(campus?.coordinate_source ?? null);
const savingPlaces = ref(false);

// Settings
const settings = ref({
  arrive_early_minutes: props.bootstrap.user.settings?.arrive_early_minutes ?? 10,
  traffic_buffer_minutes: props.bootstrap.user.settings?.traffic_buffer_minutes ?? 0,
  wake_grace_minutes: props.bootstrap.user.settings?.wake_grace_minutes ?? 5,
  wake_alarm_enabled: props.bootstrap.user.settings?.wake_alarm_enabled ?? true,
  depart_alarm_enabled: props.bootstrap.user.settings?.depart_alarm_enabled ?? true,
  depart_reminder_enabled: props.bootstrap.user.settings?.depart_reminder_enabled ?? true,
  route_history_opt_in: props.bootstrap.user.settings?.route_history_opt_in ?? false,
});

// Account delete
const showDelete = ref(false);
const confirmWord = ref('');
const deletingAccount = ref(false);

async function saveProfile() {
  savingProfile.value = true;
  error.value = null;
  notice.value = null;
  try {
    await bffRequest('PATCH', '/bff/me', {
      nickname: nickname.value.trim() || null,
      timezone: timezone.value,
      profile: {
        university_id: universityId.value,
        university: university.value.trim(),
        faculty: faculty.value.trim() || null,
        major: major.value.trim() || null,
        semester: semester.value ? Number(semester.value) : null,
      },
    });
    notice.value = 'Profil tersimpan.';
    router.reload({ only: ['bootstrap'] });
  } catch (err) {
    error.value = (err as BffError).message;
  } finally {
    savingProfile.value = false;
  }
}

async function savePlaces() {
  savingPlaces.value = true;
  error.value = null;
  notice.value = null;
  try {
    await bffRequest('PUT', '/bff/places/home', {
      label: homeLabel.value.trim() || 'Rumah',
      address: homeAddress.value.trim(),
      lat: homeLat.value,
      lng: homeLng.value,
      coordinate_source: homeLat.value !== null ? homeSource.value || 'manual_pin' : null,
    });
    await bffRequest('PUT', '/bff/places/campus', {
      label: campusLabel.value.trim() || 'Kampus',
      address: campusAddress.value.trim(),
      building: campusBuilding.value.trim() || null,
      lat: campusLat.value,
      lng: campusLng.value,
      coordinate_source: campusLat.value !== null ? campusSource.value || 'manual_pin' : null,
      university_id: universityId.value,
    });
    notice.value = 'Alamat & titik peta tersimpan.';
    router.reload({ only: ['bootstrap'] });
  } catch (err) {
    error.value = (err as BffError).message;
  } finally {
    savingPlaces.value = false;
  }
}

async function saveSettings() {
  error.value = null;
  notice.value = null;
  try {
    await bffRequest('PATCH', '/bff/me/settings', settings.value);
    notice.value = 'Pengaturan alarm & ETA tersimpan.';
    router.reload({ only: ['bootstrap'] });
  } catch (err) {
    error.value = (err as BffError).message;
  }
}

async function confirmDeleteAccount() {
  if (confirmWord.value !== 'HAPUS' || deletingAccount.value) return;
  deletingAccount.value = true;
  error.value = null;
  try {
    await bffRequest('DELETE', '/bff/me', { confirm: 'HAPUS' });
    window.location.href = '/login';
  } catch (err) {
    error.value = (err as BffError).message;
    deletingAccount.value = false;
  }
}
</script>

<template>
  <Head title="Saya & Pengaturan" />
  <AppLayout title="Saya" :user-name="props.bootstrap.user.nickname || props.bootstrap.user.name">
    <div class="space-y-6">
      <h1 class="text-2xl font-extrabold">Saya & Pengaturan</h1>

      <div v-if="notice" class="rounded-xl bg-[#DCFCE7] text-[#15803D] px-4 py-3 text-sm">{{ notice }}</div>
      <div v-if="error" class="rounded-xl bg-[#FEE2E2] text-[#B91C1C] px-4 py-3 text-sm">{{ error }}</div>

      <!-- Profile -->
      <section class="bg-white rounded-2xl border border-[#E3E0D6] p-5 space-y-4">
        <h2 class="text-base font-extrabold">Profil</h2>
        <div class="grid sm:grid-cols-2 gap-3 text-xs text-[#526075]">
          <div>Nama akun: <strong class="text-[#172033]">{{ props.bootstrap.user.name }}</strong></div>
          <div>Email: <strong class="text-[#172033]">{{ props.bootstrap.user.email }}</strong></div>
        </div>
        <div class="grid sm:grid-cols-2 gap-3">
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Nama panggilan</label>
            <input v-model="nickname" type="text" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          </div>
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Zona waktu</label>
            <select v-model="timezone" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm bg-white">
              <option value="Asia/Jakarta">WIB · Asia/Jakarta</option>
              <option value="Asia/Makassar">WITA · Asia/Makassar</option>
              <option value="Asia/Jayapura">WIT · Asia/Jayapura</option>
            </select>
          </div>
        </div>
        <UniversityPicker
          :model-name="university"
          :model-id="universityId"
          @select="(v) => { universityId = v.id; university = v.name; }"
        />
        <div class="grid sm:grid-cols-3 gap-3">
          <input v-model="faculty" placeholder="Fakultas" class="rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          <input v-model="major" placeholder="Prodi" class="rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          <input v-model="semester" type="number" min="1" max="14" placeholder="Semester" class="rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
        </div>
        <button :disabled="savingProfile" @click="saveProfile" class="px-5 py-2.5 rounded-xl bg-[#1E3A5F] text-white text-sm font-bold cursor-pointer">
          {{ savingProfile ? 'Menyimpan...' : 'Simpan profil' }}
        </button>
      </section>

      <!-- Display Time Format -->
      <section class="bg-white rounded-2xl border border-[#E3E0D6] p-5 space-y-3">
        <h2 class="text-base font-extrabold">Format Jam</h2>
        <p class="text-xs text-[#526075]">Penyimpanan jadwal ke server tetap menggunakan format 24 jam.</p>
        <div class="flex flex-wrap gap-2">
          <button
            v-for="opt in ([['system', 'Ikuti sistem'], ['24h', '24 jam'], ['12h', '12 jam (AM/PM)']] as const)"
            :key="opt[0]"
            @click="updateTimeFormat(opt[0])"
            class="px-3.5 py-2 rounded-xl text-xs font-semibold border cursor-pointer"
            :class="timeFormat === opt[0] ? 'bg-[#1E3A5F] text-white border-[#1E3A5F]' : 'bg-white border-[#E3E0D6]'"
          >
            {{ opt[1] }}
          </button>
        </div>
      </section>

      <!-- Addresses & Map -->
      <section class="bg-white rounded-2xl border border-[#E3E0D6] p-5 space-y-4">
        <h2 class="text-base font-extrabold">Alamat & Peta</h2>
        <div class="grid sm:grid-cols-3 gap-3">
          <input v-model="homeLabel" placeholder="Label rumah/kos" class="rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          <input v-model="homeAddress" placeholder="Alamat rumah/kos" class="sm:col-span-2 rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
        </div>
        <MapPinPicker
          label="rumah / kos"
          :lat="homeLat"
          :lng="homeLng"
          :source="homeSource"
          @update="(p) => { homeLat = p.lat; homeLng = p.lng; homeSource = p.source; if (p.suggestedAddress && !homeAddress) homeAddress = p.suggestedAddress; }"
          @clear="() => { homeLat = null; homeLng = null; homeSource = null; }"
        />
        <div class="h-px bg-[#E3E0D6]" />
        <div class="grid sm:grid-cols-3 gap-3">
          <input v-model="campusLabel" placeholder="Label kampus" class="rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          <input v-model="campusAddress" placeholder="Alamat kampus" class="sm:col-span-2 rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
        </div>
        <input v-model="campusBuilding" placeholder="Gedung utama (opsional)" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
        <MapPinPicker
          label="kampus"
          :lat="campusLat"
          :lng="campusLng"
          :source="campusSource"
          @update="(p) => { campusLat = p.lat; campusLng = p.lng; campusSource = p.source; if (p.suggestedAddress && !campusAddress) campusAddress = p.suggestedAddress; }"
          @clear="() => { campusLat = null; campusLng = null; campusSource = null; }"
        />
        <button :disabled="savingPlaces" @click="savePlaces" class="px-5 py-2.5 rounded-xl bg-[#1E3A5F] text-white text-sm font-bold cursor-pointer">
          {{ savingPlaces ? 'Menyimpan...' : 'Simpan alamat & koordinat' }}
        </button>
      </section>

      <!-- Buffers, Alarm Toggles & Route History Opt-in -->
      <section class="bg-white rounded-2xl border border-[#E3E0D6] p-5 space-y-4">
        <h2 class="text-base font-extrabold">Buffer, Alarm & ETA Pribadi</h2>
        <div class="grid sm:grid-cols-3 gap-3">
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Datang lebih awal (mnt)</label>
            <input v-model.number="settings.arrive_early_minutes" type="number" min="0" max="60" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          </div>
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Cadangan macet (mnt)</label>
            <input v-model.number="settings.traffic_buffer_minutes" type="number" min="0" max="60" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          </div>
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Jeda bangun (mnt)</label>
            <input v-model.number="settings.wake_grace_minutes" type="number" min="0" max="60" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          </div>
        </div>
        <div class="space-y-2.5 text-sm">
          <label class="flex items-center justify-between gap-3">
            <span>Alarm bangun</span>
            <input v-model="settings.wake_alarm_enabled" type="checkbox" class="w-4 h-4 accent-[#1E3A5F]" />
          </label>
          <label class="flex items-center justify-between gap-3">
            <span>Alarm berangkat</span>
            <input v-model="settings.depart_alarm_enabled" type="checkbox" class="w-4 h-4 accent-[#1E3A5F]" />
          </label>
          <label class="flex items-center justify-between gap-3">
            <span>Pengingat 10 menit sebelum berangkat</span>
            <input v-model="settings.depart_reminder_enabled" type="checkbox" class="w-4 h-4 accent-[#1E3A5F]" />
          </label>
          <label class="flex items-center justify-between gap-3 pt-2 border-t border-[#E3E0D6]">
            <div>
              <div class="font-semibold">Simpan riwayat perjalanan untuk ETA pribadi</div>
              <div class="text-xs text-[#526075]">Hanya menyimpan ringkasan durasi & jarak (tanpa jejak GPS mentah). Aktif setelah ≥5 sampel.</div>
            </div>
            <input v-model="settings.route_history_opt_in" type="checkbox" class="w-4 h-4 accent-[#1E3A5F]" />
          </label>
        </div>
        <button @click="saveSettings" class="px-5 py-2.5 rounded-xl bg-[#1E3A5F] text-white text-sm font-bold cursor-pointer">
          Simpan pengaturan
        </button>
      </section>

      <!-- Privacy & Account Deletion -->
      <section class="bg-white rounded-2xl border border-[#E3E0D6] p-5 flex flex-wrap items-center justify-between gap-3">
        <div class="text-xs text-[#526075] space-x-3">
          <a href="/privacy" class="underline font-semibold text-[#1E3A5F]">Kebijakan Privasi</a>
          <a href="/delete-account" class="underline font-semibold text-[#1E3A5F]">Info Hapus Akun</a>
        </div>
        <button @click="showDelete = true" class="px-4 py-2 rounded-xl border border-[#B91C1C] text-[#B91C1C] text-xs font-bold cursor-pointer">
          Hapus akun permanen
        </button>
      </section>
    </div>

    <div v-if="showDelete" class="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
      <div class="bg-white rounded-2xl max-w-sm w-full p-6 space-y-4">
        <h2 class="text-lg font-extrabold text-[#B91C1C]">Hapus akun?</h2>
        <p class="text-xs text-[#526075]">
          Ketik <strong>HAPUS</strong> untuk menghapus akun dan seluruh datamu secara permanen di server.
        </p>
        <input v-model="confirmWord" type="text" placeholder="Ketik HAPUS" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm uppercase" />
        <div class="flex justify-end gap-2">
          <button @click="showDelete = false" class="px-4 py-2 rounded-xl border border-[#E3E0D6] text-sm cursor-pointer">Batal</button>
          <button
            :disabled="confirmWord !== 'HAPUS' || deletingAccount"
            @click="confirmDeleteAccount"
            class="px-4 py-2 rounded-xl bg-[#B91C1C] text-white text-sm font-bold cursor-pointer disabled:opacity-40"
          >
            {{ deletingAccount ? 'Menghapus...' : 'Hapus akun' }}
          </button>
        </div>
      </div>
    </div>
  </AppLayout>
</template>
