<script setup lang="ts">
import { Head, router } from '@inertiajs/vue3';
import { ref } from 'vue';
import MapPinPicker from '@/components/MapPinPicker.vue';
import SkyPlan from '@/components/SkyPlan.vue';
import UniversityPicker from '@/components/UniversityPicker.vue';
import { bffRequest, type BffError } from '@/lib/bff';
import { ISO_DAYS } from '@/lib/format';
import type { BootstrapDto, ComputedDashboard } from '@/types/campusmart';

const props = defineProps<{
  bootstrap: BootstrapDto;
  computed: ComputedDashboard;
}>();

const STEPS = ['profile', 'address', 'schedule', 'routine', 'commute', 'summary'] as const;
const currentStep = ref<string>(
  STEPS.includes(props.bootstrap.user.onboarding_step as (typeof STEPS)[number])
    ? props.bootstrap.user.onboarding_step
    : 'profile',
);
const saving = ref(false);
const error = ref<string | null>(null);

// Step 1: Profile
const nickname = ref(props.bootstrap.user.nickname || props.bootstrap.user.name || '');
const universityId = ref<number | null>(props.bootstrap.user.profile?.university_id ?? null);
const university = ref(props.bootstrap.user.profile?.university || '');
const faculty = ref(props.bootstrap.user.profile?.faculty || '');
const major = ref(props.bootstrap.user.profile?.major || '');
const semester = ref(props.bootstrap.user.profile?.semester ? String(props.bootstrap.user.profile.semester) : '1');
const timezone = ref(props.bootstrap.user.timezone || 'Asia/Jakarta');

// Step 2: Places
const homePlace = props.bootstrap.places.find((p) => p.kind === 'home');
const campusPlace = props.bootstrap.places.find((p) => p.kind === 'campus');
const homeLabel = ref(homePlace?.label || 'Kos');
const homeAddress = ref(homePlace?.address || '');
const homeLat = ref<number | null>(homePlace?.lat ?? null);
const homeLng = ref<number | null>(homePlace?.lng ?? null);
const homeSource = ref<string | null>(homePlace?.coordinate_source ?? null);

const campusLabel = ref(campusPlace?.label || 'Kampus');
const campusAddress = ref(campusPlace?.address || '');
const campusBuilding = ref(campusPlace?.building || '');
const campusLat = ref<number | null>(campusPlace?.lat ?? null);
const campusLng = ref<number | null>(campusPlace?.lng ?? null);
const campusSource = ref<string | null>(campusPlace?.coordinate_source ?? null);

// Step 3: Schedule quick add
const classes = ref([...props.bootstrap.class_sessions]);
const courseName = ref('');
const dayOfWeek = ref(1);
const startTime = ref('07:00');
const endTime = ref('09:30');
const room = ref('');

// Step 4: Routine
const activities = ref(props.bootstrap.routine_activities.map((a) => ({ ...a })));

// Step 5: Commute
const primaryCommute = props.bootstrap.commute_options.find((c) => c.is_primary) || props.bootstrap.commute_options[0];
const transport = ref(primaryCommute?.transport || 'motorcycle');
const commuteMinutes = ref(primaryCommute?.manual_minutes ?? 30);
const commuteMode = ref(primaryCommute?.mode || 'manual');

function stepIndex(s: string) {
  return Math.max(0, STEPS.indexOf(s as (typeof STEPS)[number]));
}

async function advanceStep(next: string) {
  await bffRequest('PATCH', '/bff/me/onboarding', { step: next });
  if (next === 'done') {
    router.visit('/app');
  } else {
    currentStep.value = next;
    router.reload({ only: ['bootstrap', 'computed'] });
  }
}

async function saveProfileStep() {
  saving.value = true;
  error.value = null;
  try {
    await bffRequest('PATCH', '/bff/me', {
      nickname: nickname.value.trim(),
      timezone: timezone.value,
      profile: {
        university_id: universityId.value,
        university: university.value.trim(),
        faculty: faculty.value.trim() || null,
        major: major.value.trim() || null,
        semester: semester.value ? Number(semester.value) : null,
      },
    });
    await advanceStep('address');
  } catch (err) {
    error.value = (err as BffError).message;
  } finally {
    saving.value = false;
  }
}

async function saveAddressStep() {
  saving.value = true;
  error.value = null;
  try {
    await bffRequest('PUT', '/bff/places/home', {
      label: homeLabel.value.trim() || 'Kos',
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
    await advanceStep('schedule');
  } catch (err) {
    error.value = (err as BffError).message;
  } finally {
    saving.value = false;
  }
}

async function addClassItem() {
  saving.value = true;
  error.value = null;
  try {
    const res = await bffRequest<{ data: BootstrapDto['class_sessions'][number] }>('POST', '/bff/class-sessions', {
      course_name: courseName.value.trim(),
      day_of_week: dayOfWeek.value,
      start_time: startTime.value,
      end_time: endTime.value,
      room: room.value.trim() || null,
    });
    classes.value.push(res.data);
    courseName.value = '';
    room.value = '';
  } catch (err) {
    error.value = (err as BffError).message;
  } finally {
    saving.value = false;
  }
}

async function nextFromSchedule() {
  if (classes.value.length === 0) {
    error.value = 'Tambahkan minimal 1 kelas terlebih dahulu.';
    return;
  }
  saving.value = true;
  error.value = null;
  try {
    await advanceStep('routine');
  } catch (err) {
    error.value = (err as BffError).message;
  } finally {
    saving.value = false;
  }
}

async function saveRoutineStep() {
  saving.value = true;
  error.value = null;
  try {
    for (const act of activities.value) {
      await bffRequest('PATCH', `/bff/routine-activities/${act.key}`, {
        mode: act.mode,
        manual_minutes: Number(act.manual_minutes),
        is_enabled: act.is_enabled,
      });
    }
    await advanceStep('commute');
  } catch (err) {
    error.value = (err as BffError).message;
  } finally {
    saving.value = false;
  }
}

async function saveCommuteStep() {
  saving.value = true;
  error.value = null;
  try {
    await bffRequest('PUT', `/bff/commute-options/${transport.value}`, {
      mode: commuteMode.value,
      manual_minutes: Number(commuteMinutes.value),
      is_primary: true,
    });
    await advanceStep('summary');
  } catch (err) {
    error.value = (err as BffError).message;
  } finally {
    saving.value = false;
  }
}

async function finishOnboarding() {
  saving.value = true;
  error.value = null;
  try {
    await advanceStep('done');
  } catch (err) {
    error.value = (err as BffError).message;
  } finally {
    saving.value = false;
  }
}
</script>

<template>
  <Head title="Onboarding" />
  <div class="min-h-screen bg-[#F6F5F0] py-8 px-4">
    <div class="max-w-2xl mx-auto space-y-6">
      <div class="space-y-2">
        <div class="text-xs font-bold uppercase tracking-wider text-[#1E3A5F]">
          Langkah {{ stepIndex(currentStep) + 1 }} dari {{ STEPS.length }}
        </div>
        <div class="grid grid-cols-6 gap-1.5">
          <div
            v-for="(s, idx) in STEPS"
            :key="s"
            class="h-1.5 rounded-full"
            :class="idx <= stepIndex(currentStep) ? 'bg-[#1E3A5F]' : 'bg-[#E3E0D6]'"
          />
        </div>
      </div>

      <div v-if="error" class="rounded-xl bg-[#FEE2E2] text-[#B91C1C] px-4 py-3 text-sm font-medium">
        {{ error }}
      </div>

      <!-- STEP 1: PROFILE -->
      <div v-if="currentStep === 'profile'" class="bg-white rounded-2xl border border-[#E3E0D6] p-6 space-y-4">
        <h1 class="text-2xl font-extrabold">Kenalan dulu</h1>
        <div>
          <label class="block text-xs font-semibold text-[#526075] mb-1">Nama panggilan</label>
          <input v-model="nickname" type="text" class="w-full rounded-xl border border-[#E3E0D6] px-3.5 py-2.5 text-sm" />
        </div>
        <UniversityPicker
          :model-name="university"
          :model-id="universityId"
          @select="(v) => { universityId = v.id; university = v.name; }"
        />
        <div class="grid sm:grid-cols-3 gap-3">
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Fakultas (opsional)</label>
            <input v-model="faculty" type="text" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          </div>
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Prodi (opsional)</label>
            <input v-model="major" type="text" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          </div>
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Semester</label>
            <input v-model="semester" type="number" min="1" max="14" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          </div>
        </div>
        <div>
          <label class="block text-xs font-semibold text-[#526075] mb-1">Zona waktu</label>
          <select v-model="timezone" class="w-full rounded-xl border border-[#E3E0D6] px-3.5 py-2.5 text-sm bg-white">
            <option value="Asia/Jakarta">WIB · Asia/Jakarta</option>
            <option value="Asia/Makassar">WITA · Asia/Makassar</option>
            <option value="Asia/Jayapura">WIT · Asia/Jayapura</option>
          </select>
        </div>
        <button :disabled="saving" @click="saveProfileStep" class="w-full py-3 rounded-xl bg-[#1E3A5F] text-white font-bold text-sm cursor-pointer">
          {{ saving ? 'Menyimpan...' : 'Lanjut ke Alamat' }}
        </button>
      </div>

      <!-- STEP 2: ADDRESS -->
      <div v-else-if="currentStep === 'address'" class="bg-white rounded-2xl border border-[#E3E0D6] p-6 space-y-4">
        <h1 class="text-2xl font-extrabold">Kamu berangkat dari mana?</h1>
        <div class="grid sm:grid-cols-3 gap-3">
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Label rumah / kos</label>
            <input v-model="homeLabel" type="text" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          </div>
          <div class="sm:col-span-2">
            <label class="block text-xs font-semibold text-[#526075] mb-1">Alamat rumah / kos</label>
            <input v-model="homeAddress" type="text" placeholder="Minimal 5 karakter" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          </div>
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
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Label kampus</label>
            <input v-model="campusLabel" type="text" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          </div>
          <div class="sm:col-span-2">
            <label class="block text-xs font-semibold text-[#526075] mb-1">Alamat kampus</label>
            <input v-model="campusAddress" type="text" placeholder="Minimal 5 karakter" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          </div>
        </div>
        <div>
          <label class="block text-xs font-semibold text-[#526075] mb-1">Gedung utama (opsional)</label>
          <input v-model="campusBuilding" type="text" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
        </div>
        <MapPinPicker
          label="kampus"
          :lat="campusLat"
          :lng="campusLng"
          :source="campusSource"
          @update="(p) => { campusLat = p.lat; campusLng = p.lng; campusSource = p.source; if (p.suggestedAddress && !campusAddress) campusAddress = p.suggestedAddress; }"
          @clear="() => { campusLat = null; campusLng = null; campusSource = null; }"
        />

        <div class="flex gap-3">
          <button type="button" @click="currentStep = 'profile'" class="px-5 py-3 rounded-xl border border-[#E3E0D6] text-sm font-semibold cursor-pointer">Kembali</button>
          <button :disabled="saving" @click="saveAddressStep" class="flex-1 py-3 rounded-xl bg-[#1E3A5F] text-white font-bold text-sm cursor-pointer">
            {{ saving ? 'Menyimpan...' : 'Lanjut ke Jadwal' }}
          </button>
        </div>
      </div>

      <!-- STEP 3: SCHEDULE -->
      <div v-else-if="currentStep === 'schedule'" class="bg-white rounded-2xl border border-[#E3E0D6] p-6 space-y-4">
        <h1 class="text-2xl font-extrabold">Jadwal kuliahmu</h1>
        <p class="text-xs text-[#526075]">Tambahkan minimal 1 kelas supaya CampuSmart bisa menghitung jam bangunmu.</p>

        <form @submit.prevent="addClassItem" class="grid sm:grid-cols-2 gap-3 bg-[#F6F5F0] p-4 rounded-xl">
          <div class="sm:col-span-2">
            <label class="block text-xs font-semibold text-[#526075] mb-1">Nama mata kuliah</label>
            <input v-model="courseName" required type="text" placeholder="Contoh: Struktur Data" class="w-full rounded-xl border border-[#E3E0D6] bg-white px-3 py-2 text-sm" />
          </div>
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Hari</label>
            <select v-model="dayOfWeek" class="w-full rounded-xl border border-[#E3E0D6] bg-white px-3 py-2 text-sm">
              <option v-for="d in ISO_DAYS" :key="d.iso" :value="d.iso">{{ d.full }}</option>
            </select>
          </div>
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Ruangan (opsional)</label>
            <input v-model="room" type="text" placeholder="C-204" class="w-full rounded-xl border border-[#E3E0D6] bg-white px-3 py-2 text-sm" />
          </div>
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Jam mulai</label>
            <input v-model="startTime" type="time" required class="w-full rounded-xl border border-[#E3E0D6] bg-white px-3 py-2 text-sm" />
          </div>
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Jam selesai</label>
            <input v-model="endTime" type="time" required class="w-full rounded-xl border border-[#E3E0D6] bg-white px-3 py-2 text-sm" />
          </div>
          <button type="submit" :disabled="saving" class="sm:col-span-2 py-2.5 rounded-xl bg-[#0F1C2E] text-white text-sm font-semibold cursor-pointer">
            + Tambah kelas
          </button>
        </form>

        <div v-if="classes.length > 0" class="space-y-2">
          <div v-for="c in classes" :key="c.id" class="flex items-center justify-between px-4 py-2.5 rounded-xl border border-[#E3E0D6]">
            <div>
              <div class="text-sm font-bold">{{ c.course_name }}</div>
              <div class="text-xs text-[#526075]">{{ ISO_DAYS.find((d) => d.iso === c.day_of_week)?.full }} · {{ c.start_time }}–{{ c.end_time }}</div>
            </div>
          </div>
        </div>

        <div class="flex gap-3">
          <button type="button" @click="currentStep = 'address'" class="px-5 py-3 rounded-xl border border-[#E3E0D6] text-sm font-semibold cursor-pointer">Kembali</button>
          <button :disabled="saving || classes.length === 0" @click="nextFromSchedule" class="flex-1 py-3 rounded-xl bg-[#1E3A5F] text-white font-bold text-sm cursor-pointer disabled:opacity-50">
            Lanjut ke Rutinitas
          </button>
        </div>
      </div>

      <!-- STEP 4: ROUTINE -->
      <div v-else-if="currentStep === 'routine'" class="bg-white rounded-2xl border border-[#E3E0D6] p-6 space-y-4">
        <h1 class="text-2xl font-extrabold">Berapa lama persiapan pagimu?</h1>
        <div class="space-y-3">
          <div v-for="act in activities" :key="act.key" class="flex flex-wrap items-center justify-between gap-3 p-3.5 rounded-xl border border-[#E3E0D6]">
            <label class="flex items-center gap-2.5 text-sm font-semibold">
              <input v-model="act.is_enabled" type="checkbox" class="w-4 h-4 accent-[#1E3A5F]" />
              <span>{{ act.label }}</span>
            </label>
            <div class="flex items-center gap-2">
              <select v-model="act.mode" class="rounded-lg border border-[#E3E0D6] px-2.5 py-1.5 text-xs bg-white">
                <option value="manual">Manual</option>
                <option value="trial">Mode Uji</option>
              </select>
              <input v-model.number="act.manual_minutes" type="number" min="0" max="180" class="w-20 rounded-lg border border-[#E3E0D6] px-2.5 py-1.5 text-sm text-right" />
              <span class="text-xs text-[#526075]">mnt</span>
            </div>
          </div>
        </div>
        <div class="flex gap-3">
          <button type="button" @click="currentStep = 'schedule'" class="px-5 py-3 rounded-xl border border-[#E3E0D6] text-sm font-semibold cursor-pointer">Kembali</button>
          <button :disabled="saving" @click="saveRoutineStep" class="flex-1 py-3 rounded-xl bg-[#1E3A5F] text-white font-bold text-sm cursor-pointer">
            Lanjut ke Perjalanan
          </button>
        </div>
      </div>

      <!-- STEP 5: COMMUTE -->
      <div v-else-if="currentStep === 'commute'" class="bg-white rounded-2xl border border-[#E3E0D6] p-6 space-y-4">
        <h1 class="text-2xl font-extrabold">Bagaimana kamu ke kampus?</h1>
        <div class="grid sm:grid-cols-2 gap-3">
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Moda utama</label>
            <select v-model="transport" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2.5 text-sm bg-white">
              <option value="motorcycle">Motor</option>
              <option value="car">Mobil</option>
              <option value="public_transport">Transportasi umum</option>
              <option value="bicycle">Sepeda</option>
              <option value="walk">Jalan kaki</option>
            </select>
          </div>
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Perkiraan durasi (menit)</label>
            <input v-model.number="commuteMinutes" type="number" min="1" max="240" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2.5 text-sm" />
          </div>
        </div>
        <div class="flex gap-3">
          <button type="button" @click="currentStep = 'routine'" class="px-5 py-3 rounded-xl border border-[#E3E0D6] text-sm font-semibold cursor-pointer">Kembali</button>
          <button :disabled="saving" @click="saveCommuteStep" class="flex-1 py-3 rounded-xl bg-[#1E3A5F] text-white font-bold text-sm cursor-pointer">
            Lihat Rencana Pagi
          </button>
        </div>
      </div>

      <!-- STEP 6: SUMMARY -->
      <div v-else class="bg-white rounded-2xl border border-[#E3E0D6] p-6 space-y-4">
        <h1 class="text-2xl font-extrabold">Rencana pagimu siap!</h1>
        <SkyPlan v-if="props.computed.next_plan" :plan="props.computed.next_plan" />
        <div v-else class="text-sm text-[#526075]">Rencana akan muncul setelah jadwal terisi.</div>
        <div class="rounded-xl bg-[#FEF3C7] text-[#B45309] p-3.5 text-xs">
          Di browser, CampuSmart menyajikan <strong>Alarm Planner</strong> & notifikasi best-effort saat tab terbuka. Untuk alarm native yang tetap bunyi saat HP terkunci, gunakan aplikasi Android CampuSmart.
        </div>
        <button :disabled="saving" @click="finishOnboarding" class="w-full py-3 rounded-xl bg-[#1E3A5F] text-white font-bold text-sm cursor-pointer">
          {{ saving ? 'Menyelesaikan...' : 'Selesai & Masuk Beranda' }}
        </button>
      </div>
    </div>
  </div>
</template>
