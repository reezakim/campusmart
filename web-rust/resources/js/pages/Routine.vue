<script setup lang="ts">
import { Head, router } from '@inertiajs/vue3';
import { CheckCircle2, Circle, Flame, Play, Plus, Square, Trash2 } from 'lucide-vue-next';
import { onBeforeUnmount, onMounted, ref } from 'vue';
import AccuracyChip from '@/components/AccuracyChip.vue';
import AppLayout from '@/layouts/AppLayout.vue';
import { bffRequest, type BffError } from '@/lib/bff';
import { formatDuration, formatWakeDelta, transportLabel } from '@/lib/format';
import type { BootstrapDto, ComputedDashboard, HabitsDashboardDto, TrialDto } from '@/types/campusmart';

const props = defineProps<{
  bootstrap: BootstrapDto;
  computed: ComputedDashboard;
  habitsDashboard: HabitsDashboardDto | null;
}>();

const notice = ref<string | null>(null);
const error = ref<string | null>(null);
const newActivityLabel = ref('');
const newActivityMinutes = ref(15);
const newHabitTitle = ref('');

// Timestamp-based Stopwatch (resumes cleanly after tab backgrounding using localStorage start timestamp)
const TIMER_KEY = 'campusmart_web_active_trial';
interface ActiveTimer {
  subject_type: 'activity' | 'commute';
  subject_key: string;
  label: string;
  started_at_ms: number;
}
const activeTimer = ref<ActiveTimer | null>(null);
const elapsedSec = ref(0);
let tickHandle: ReturnType<typeof setInterval> | null = null;

function syncElapsed() {
  if (!activeTimer.value) {
    elapsedSec.value = 0;
    return;
  }
  elapsedSec.value = Math.max(0, Math.floor((Date.now() - activeTimer.value.started_at_ms) / 1000));
}

function startTicker() {
  stopTicker();
  syncElapsed();
  tickHandle = setInterval(syncElapsed, 1000);
}

function stopTicker() {
  if (tickHandle) {
    clearInterval(tickHandle);
    tickHandle = null;
  }
}

function startTrial(subjectType: 'activity' | 'commute', subjectKey: string, label: string) {
  const timer: ActiveTimer = {
    subject_type: subjectType,
    subject_key: subjectKey,
    label,
    started_at_ms: Date.now(),
  };
  activeTimer.value = timer;
  window.localStorage.setItem(TIMER_KEY, JSON.stringify(timer));
  startTicker();
}

function cancelTrial() {
  activeTimer.value = null;
  window.localStorage.removeItem(TIMER_KEY);
  stopTicker();
  elapsedSec.value = 0;
}

async function finishTrial() {
  if (!activeTimer.value) return;
  const startedMs = activeTimer.value.started_at_ms;
  const endedMs = Date.now();
  const payload = {
    trials: [
      {
        client_uuid: crypto.randomUUID(),
        subject_type: activeTimer.value.subject_type,
        subject_key: activeTimer.value.subject_key,
        started_at: new Date(startedMs).toISOString(),
        ended_at: new Date(endedMs).toISOString(),
      },
    ],
  };
  cancelTrial();
  try {
    await bffRequest('POST', '/bff/trials/batch', payload);
    notice.value = 'Data uji tersimpan. Estimasi diperbarui.';
    router.reload({ only: ['bootstrap', 'computed'] });
  } catch (err) {
    error.value = (err as BffError).message;
  }
}

async function updateActivity(key: string, patch: Record<string, unknown>) {
  error.value = null;
  try {
    await bffRequest('PATCH', `/bff/routine-activities/${key}`, patch);
    router.reload({ only: ['bootstrap', 'computed'] });
  } catch (err) {
    error.value = (err as BffError).message;
  }
}

async function addCustomActivity() {
  if (!newActivityLabel.value.trim()) return;
  error.value = null;
  try {
    await bffRequest('POST', '/bff/routine-activities', {
      label: newActivityLabel.value.trim(),
      manual_minutes: Number(newActivityMinutes.value) || 15,
      mode: 'manual',
    });
    newActivityLabel.value = '';
    notice.value = 'Aktivitas baru ditambahkan.';
    router.reload({ only: ['bootstrap', 'computed'] });
  } catch (err) {
    error.value = (err as BffError).message;
  }
}

async function removeActivity(key: string) {
  error.value = null;
  try {
    await bffRequest('DELETE', `/bff/routine-activities/${key}`);
    router.reload({ only: ['bootstrap', 'computed'] });
  } catch (err) {
    error.value = (err as BffError).message;
  }
}

async function updateCommute(transport: string, mode: string, manualMinutes: number, isPrimary: boolean) {
  error.value = null;
  try {
    await bffRequest('PUT', `/bff/commute-options/${transport}`, {
      mode,
      manual_minutes: Number(manualMinutes),
      is_primary: isPrimary,
    });
    router.reload({ only: ['bootstrap', 'computed'] });
  } catch (err) {
    error.value = (err as BffError).message;
  }
}

async function toggleTrialStatus(t: TrialDto) {
  try {
    const nextStatus = t.status === 'kept' ? 'discarded' : 'kept';
    await bffRequest('PATCH', `/bff/trials/${t.client_uuid}`, { status: nextStatus });
    router.reload({ only: ['bootstrap', 'computed'] });
  } catch (err) {
    error.value = (err as BffError).message;
  }
}

async function deleteTrial(uuid: string) {
  try {
    await bffRequest('DELETE', `/bff/trials/${uuid}`);
    router.reload({ only: ['bootstrap', 'computed'] });
  } catch (err) {
    error.value = (err as BffError).message;
  }
}

// Morning Habits (separate from alarm calculation)
async function toggleHabit(id: number, completed: boolean) {
  const date = props.computed.today_date;
  try {
    await bffRequest(completed ? 'DELETE' : 'PUT', `/bff/habits/${id}/check/${date}`);
    router.reload({ only: ['habitsDashboard'] });
  } catch (err) {
    error.value = (err as BffError).message;
  }
}

async function addHabit() {
  if (!newHabitTitle.value.trim()) return;
  try {
    await bffRequest('POST', '/bff/habits', { title: newHabitTitle.value.trim() });
    newHabitTitle.value = '';
    router.reload({ only: ['habitsDashboard'] });
  } catch (err) {
    error.value = (err as BffError).message;
  }
}

async function deleteHabit(id: number) {
  try {
    await bffRequest('DELETE', `/bff/habits/${id}`);
    router.reload({ only: ['habitsDashboard'] });
  } catch (err) {
    error.value = (err as BffError).message;
  }
}

function formatClockStopwatch(sec: number) {
  const m = Math.floor(sec / 60);
  const s = sec % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

onMounted(() => {
  const saved = window.localStorage.getItem(TIMER_KEY);
  if (saved) {
    try {
      activeTimer.value = JSON.parse(saved) as ActiveTimer;
      startTicker();
    } catch {
      window.localStorage.removeItem(TIMER_KEY);
    }
  }
});

onBeforeUnmount(() => stopTicker());
</script>

<template>
  <Head title="Rutinitas & Habit" />
  <AppLayout title="Rutinitas" :user-name="props.bootstrap.user.nickname || props.bootstrap.user.name">
    <div class="space-y-6">
      <div>
        <h1 class="text-2xl font-extrabold">Rutinitas, Uji & Kebiasaan Pagi</h1>
        <p class="text-xs text-[#526075]">
          Aktivitas persiapan & perjalanan memengaruhi perhitungan jam bangun; Morning Habit Tracker terpisah untuk konsistensi harian.
        </p>
      </div>

      <div v-if="notice" class="rounded-xl bg-[#DCFCE7] text-[#15803D] px-4 py-3 text-sm">{{ notice }}</div>
      <div v-if="error" class="rounded-xl bg-[#FEE2E2] text-[#B91C1C] px-4 py-3 text-sm">{{ error }}</div>

      <!-- Active Stopwatch Banner -->
      <div v-if="activeTimer" class="rounded-2xl bg-[#0F1C2E] text-white p-5 flex flex-wrap items-center justify-between gap-4">
        <div>
          <div class="text-xs uppercase tracking-wider text-[#F4B942] font-bold">Stopwatch Uji Berjalan</div>
          <div class="text-lg font-bold">{{ activeTimer.label }}</div>
          <div class="text-4xl font-extrabold tabular-nums mt-1">{{ formatClockStopwatch(elapsedSec) }}</div>
          <p class="text-[11px] text-white/70 mt-1">
            Durasi dihitung dari timestamp mulai (tetap akurat jika pindah tab; browser tidak menjamin alarm latar).
          </p>
        </div>
        <div class="flex gap-2">
          <button @click="finishTrial" class="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-[#F4B942] text-[#0F1C2E] font-bold text-sm cursor-pointer">
            <Square class="w-4 h-4" />
            <span>Selesai & simpan</span>
          </button>
          <button @click="cancelTrial" class="px-4 py-2.5 rounded-xl bg-white/10 text-white text-sm cursor-pointer">
            Batalkan
          </button>
        </div>
      </div>

      <div class="grid lg:grid-cols-2 gap-6">
        <!-- Section 1: Morning Prep Activities (Affects Alarm) -->
        <section class="bg-white rounded-2xl border border-[#E3E0D6] p-5 space-y-4">
          <h2 class="text-base font-extrabold">Aktivitas Persiapan (Memengaruhi Alarm)</h2>
          <div class="space-y-3">
            <div
              v-for="act in props.bootstrap.routine_activities"
              :key="act.key"
              class="rounded-xl border border-[#E3E0D6] p-3.5 space-y-2.5"
            >
              <div class="flex items-center justify-between gap-2">
                <label class="flex items-center gap-2 text-sm font-bold">
                  <input
                    type="checkbox"
                    :checked="act.is_enabled"
                    @change="updateActivity(act.key, { is_enabled: !act.is_enabled })"
                    class="w-4 h-4 accent-[#1E3A5F]"
                  />
                  <span>{{ act.label }}</span>
                </label>
                <div class="flex items-center gap-2">
                  <AccuracyChip
                    v-if="props.computed.activity_estimates.find((a) => a.key === act.key)"
                    :estimate="props.computed.activity_estimates.find((a) => a.key === act.key)!.estimate"
                  />
                  <button
                    v-if="!['shower', 'breakfast', 'dress'].includes(act.key)"
                    @click="removeActivity(act.key)"
                    class="p-1 text-[#B91C1C] cursor-pointer"
                    aria-label="Hapus aktivitas"
                  >
                    <Trash2 class="w-4 h-4" />
                  </button>
                </div>
              </div>
              <div class="flex flex-wrap items-center justify-between gap-2">
                <div class="flex items-center gap-2">
                  <select
                    :value="act.mode"
                    @change="(e) => updateActivity(act.key, { mode: (e.target as HTMLSelectElement).value })"
                    class="rounded-lg border border-[#E3E0D6] px-2.5 py-1.5 text-xs bg-white"
                  >
                    <option value="manual">Manual</option>
                    <option value="trial">Uji</option>
                  </select>
                  <input
                    type="number"
                    min="0"
                    max="180"
                    :value="act.manual_minutes"
                    @change="(e) => updateActivity(act.key, { manual_minutes: Number((e.target as HTMLInputElement).value) })"
                    class="w-20 rounded-lg border border-[#E3E0D6] px-2.5 py-1.5 text-xs text-right"
                  />
                  <span class="text-xs text-[#526075]">mnt</span>
                </div>
                <button
                  type="button"
                  :disabled="Boolean(activeTimer)"
                  @click="startTrial('activity', act.key, act.label)"
                  class="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-[#1E3A5F] text-white text-xs font-semibold cursor-pointer disabled:opacity-40"
                >
                  <Play class="w-3.5 h-3.5" />
                  <span>Uji sekarang</span>
                </button>
              </div>
            </div>
          </div>

          <form @submit.prevent="addCustomActivity" class="flex flex-wrap gap-2 pt-2 border-t border-[#E3E0D6]">
            <input
              v-model="newActivityLabel"
              type="text"
              placeholder="Tambah aktivitas (mis. Sholat Subuh)"
              class="flex-1 min-w-[160px] rounded-xl border border-[#E3E0D6] px-3 py-2 text-xs"
            />
            <input v-model.number="newActivityMinutes" type="number" min="1" max="180" class="w-16 rounded-xl border border-[#E3E0D6] px-2 py-2 text-xs text-right" />
            <button type="submit" class="px-3.5 py-2 rounded-xl bg-[#0F1C2E] text-white text-xs font-semibold cursor-pointer">
              + Tambah
            </button>
          </form>
        </section>

        <!-- Section 2: Commute Options -->
        <section class="bg-white rounded-2xl border border-[#E3E0D6] p-5 space-y-4">
          <h2 class="text-base font-extrabold">Moda Perjalanan</h2>
          <div class="space-y-3">
            <div
              v-for="opt in props.bootstrap.commute_options"
              :key="opt.transport"
              class="rounded-xl p-3.5 space-y-2"
              :class="opt.is_primary ? 'border-2 border-[#1E3A5F]' : 'border border-[#E3E0D6]'"
            >
              <div class="flex items-center justify-between gap-2">
                <div class="font-bold text-sm">
                  {{ transportLabel(opt.transport) }}
                  <span v-if="opt.is_primary" class="ml-1.5 text-[11px] px-2 py-0.5 rounded-full bg-[#DCFCE7] text-[#15803D]">Utama</span>
                </div>
                <button
                  v-if="!opt.is_primary"
                  @click="updateCommute(opt.transport, opt.mode, opt.manual_minutes, true)"
                  class="text-xs font-semibold text-[#1E3A5F] hover:underline cursor-pointer"
                >
                  Jadikan utama
                </button>
              </div>
              <div class="flex flex-wrap items-center justify-between gap-2">
                <div class="flex items-center gap-2">
                  <select
                    :value="opt.mode"
                    @change="(e) => updateCommute(opt.transport, (e.target as HTMLSelectElement).value, opt.manual_minutes, opt.is_primary)"
                    class="rounded-lg border border-[#E3E0D6] px-2.5 py-1.5 text-xs bg-white"
                  >
                    <option value="manual">Manual</option>
                    <option value="trial">Uji</option>
                  </select>
                  <input
                    type="number"
                    min="1"
                    max="240"
                    :value="opt.manual_minutes"
                    @change="(e) => updateCommute(opt.transport, opt.mode, Number((e.target as HTMLInputElement).value), opt.is_primary)"
                    class="w-20 rounded-lg border border-[#E3E0D6] px-2.5 py-1.5 text-xs text-right"
                  />
                  <span class="text-xs text-[#526075]">mnt</span>
                </div>
                <button
                  type="button"
                  :disabled="Boolean(activeTimer)"
                  @click="startTrial('commute', opt.transport, `Perjalanan (${transportLabel(opt.transport)})`)"
                  class="inline-flex items-center gap-1 px-3 py-1.5 rounded-lg bg-[#1E3A5F] text-white text-xs font-semibold cursor-pointer disabled:opacity-40"
                >
                  <Play class="w-3.5 h-3.5" />
                  <span>Uji perjalanan</span>
                </button>
              </div>
            </div>
          </div>

          <div class="flex flex-wrap gap-1.5 pt-2 border-t border-[#E3E0D6]">
            <button
              v-for="m in ['motorcycle', 'car', 'public_transport', 'bicycle', 'walk'].filter((k) => !props.bootstrap.commute_options.some((o) => o.transport === k))"
              :key="m"
              @click="updateCommute(m, 'manual', 30, false)"
              class="px-2.5 py-1 rounded-lg border border-[#E3E0D6] text-xs hover:bg-[#F6F5F0] cursor-pointer"
            >
              + {{ transportLabel(m) }}
            </button>
          </div>
        </section>
      </div>

      <!-- Section 3: Morning Habit Tracker (Separate from Alarm) -->
      <section class="bg-white rounded-2xl border border-[#E3E0D6] p-5 space-y-4">
        <div class="flex flex-wrap items-center justify-between gap-3">
          <div>
            <h2 class="text-base font-extrabold">Morning Habit Tracker</h2>
            <p class="text-xs text-[#526075]">Kebiasaan harian (tidak mengubah perhitungan jam bangun/alarm).</p>
          </div>
          <div v-if="props.habitsDashboard" class="flex items-center gap-3 text-xs font-bold">
            <span class="inline-flex items-center gap-1 px-3 py-1.5 rounded-full bg-[#FEF3C7] text-[#B45309]">
              <Flame class="w-4 h-4" />
              Streak {{ props.habitsDashboard.stats.current_streak }} hari
            </span>
            <span class="px-3 py-1.5 rounded-full bg-[#DCFCE7] text-[#15803D]">
              Mingguan {{ props.habitsDashboard.stats.weekly_completion_rate }}%
            </span>
          </div>
        </div>

        <div v-if="props.habitsDashboard" class="grid sm:grid-cols-2 gap-2.5">
          <div
            v-for="h in props.habitsDashboard.habits"
            :key="h.id"
            class="flex items-center justify-between gap-2 rounded-xl border border-[#E3E0D6] px-3.5 py-2.5"
          >
            <button
              type="button"
              @click="toggleHabit(h.id, h.completed_today)"
              class="flex items-center gap-2.5 text-left flex-1 cursor-pointer"
            >
              <CheckCircle2 v-if="h.completed_today" class="w-5 h-5 text-[#15803D] shrink-0" />
              <Circle v-else class="w-5 h-5 text-[#526075] shrink-0" />
              <span class="text-sm font-medium" :class="h.completed_today ? 'line-through text-[#526075]' : ''">
                {{ h.title }}
              </span>
            </button>
            <button @click="deleteHabit(h.id)" class="p-1 text-[#B91C1C] cursor-pointer" aria-label="Hapus kebiasaan">
              <Trash2 class="w-4 h-4" />
            </button>
          </div>
        </div>

        <form @submit.prevent="addHabit" class="flex gap-2">
          <input v-model="newHabitTitle" type="text" placeholder="Tambah kebiasaan pagi (mis. Minum air 1 gelas)" class="flex-1 rounded-xl border border-[#E3E0D6] px-3.5 py-2 text-sm" />
          <button type="submit" class="inline-flex items-center gap-1 px-4 py-2 rounded-xl bg-[#1E3A5F] text-white text-sm font-semibold cursor-pointer">
            <Plus class="w-4 h-4" />
            <span>Tambah</span>
          </button>
        </form>

        <div v-if="props.habitsDashboard?.recent_wakeup_feedbacks?.length" class="pt-3 border-t border-[#E3E0D6] space-y-2">
          <div class="text-xs font-bold text-[#526075]">Riwayat Wake-up Feedback</div>
          <div class="flex flex-wrap gap-2">
            <div
              v-for="fb in props.habitsDashboard.recent_wakeup_feedbacks"
              :key="fb.feedback_date"
              class="px-3 py-1.5 rounded-xl bg-[#F6F5F0] text-xs"
            >
              <strong>{{ fb.feedback_date }}</strong> · {{ formatWakeDelta(fb.delay_minutes) }}
            </div>
          </div>
        </div>
      </section>

      <!-- Section 4: Trial History -->
      <section class="bg-white rounded-2xl border border-[#E3E0D6] p-5 space-y-3">
        <h2 class="text-base font-extrabold">Riwayat Uji Terbaru ({{ props.bootstrap.trials.length }})</h2>
        <div v-if="props.bootstrap.trials.length === 0" class="text-xs text-[#526075]">Belum ada data uji.</div>
        <div v-else class="divide-y divide-[#E3E0D6]">
          <div v-for="t in props.bootstrap.trials.slice(0, 15)" :key="t.client_uuid" class="py-2.5 flex items-center justify-between gap-3 text-xs">
            <div>
              <span class="font-bold">{{ t.subject_key }}</span> ({{ t.subject_type }}) ·
              <strong>{{ formatDuration(t.duration_seconds) }}</strong>
              <span class="ml-1.5 px-2 py-0.5 rounded-full" :class="t.status === 'kept' ? 'bg-[#DCFCE7] text-[#15803D]' : 'bg-[#F6F5F0] text-[#526075]'">
                {{ t.status }}
              </span>
            </div>
            <div class="flex items-center gap-2">
              <button @click="toggleTrialStatus(t)" class="text-[#1E3A5F] font-semibold hover:underline cursor-pointer">
                {{ t.status === 'kept' ? 'Abaikan' : 'Pakai lagi' }}
              </button>
              <button @click="deleteTrial(t.client_uuid)" class="text-[#B91C1C] cursor-pointer">Hapus</button>
            </div>
          </div>
        </div>
      </section>
    </div>
  </AppLayout>
</template>
