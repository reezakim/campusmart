<script setup lang="ts">
import { Head, Link, router } from '@inertiajs/vue3';
import { BellOff, Compass, Play, Sunrise } from 'lucide-vue-next';
import { computed, ref } from 'vue';
import AccuracyChip from '@/components/AccuracyChip.vue';
import SkyPlan from '@/components/SkyPlan.vue';
import AppLayout from '@/layouts/AppLayout.vue';
import { bffRequest, type BffError } from '@/lib/bff';
import { dayName, formatClock, formatWakeDelta, timezoneShort } from '@/lib/format';
import type { BootstrapDto, ComputedDashboard, HabitsDashboardDto } from '@/types/campusmart';

const props = defineProps<{
  bootstrap: BootstrapDto;
  computed: ComputedDashboard;
  habitsDashboard: HabitsDashboardDto | null;
}>();

const displayName = computed(() => props.bootstrap.user.nickname || props.bootstrap.user.name || 'kamu');
const activePlan = computed(() => props.computed.today_plan || props.computed.next_plan);
const skipBusy = ref(false);
const notice = ref<string | null>(null);
const actualWakeTime = ref(
  props.computed.today_plan?.wake_at?.split('T')[1]?.slice(0, 5) || '05:30',
);
const savingWake = ref(false);

async function toggleSkipTomorrow() {
  if (skipBusy.value) return;
  skipBusy.value = true;
  notice.value = null;
  try {
    const method = props.computed.skip_tomorrow ? 'DELETE' : 'PUT';
    await bffRequest(method, `/bff/skip-dates/${props.computed.tomorrow_date}`);
    notice.value = props.computed.skip_tomorrow
      ? 'Alarm besok diaktifkan kembali.'
      : 'Alarm besok dilewati.';
    router.reload({ only: ['bootstrap', 'computed'] });
  } catch (err) {
    notice.value = (err as BffError).message;
  } finally {
    skipBusy.value = false;
  }
}

async function submitWakeFeedback() {
  if (savingWake.value) return;
  savingWake.value = true;
  notice.value = null;
  try {
    const plannedHm = props.computed.today_plan?.wake_at?.split('T')[1]?.slice(0, 5) || '05:30';
    const offset =
      props.computed.timezone === 'Asia/Makassar'
        ? '+08:00'
        : props.computed.timezone === 'Asia/Jayapura'
          ? '+09:00'
          : '+07:00';
    await bffRequest('PUT', `/bff/wakeup-feedbacks/${props.computed.today_date}`, {
      planned_wake_at: `${props.computed.today_date}T${plannedHm}:00${offset}`,
      actual_wake_at: `${props.computed.today_date}T${actualWakeTime.value}:00${offset}`,
    });
    notice.value = 'Catatan bangun hari ini tersimpan.';
    router.reload({ only: ['habitsDashboard'] });
  } catch (err) {
    notice.value = (err as BffError).message;
  } finally {
    savingWake.value = false;
  }
}
</script>

<template>
  <Head title="Hari ini" />
  <AppLayout title="Hari ini" :user-name="displayName">
    <div class="space-y-6">
      <div class="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 class="text-2xl sm:text-3xl font-extrabold tracking-tight">Selamat pagi, {{ displayName }}</h1>
          <p class="text-sm text-[#526075] mt-1">
            {{ props.computed.today_date }} · {{ timezoneShort(props.computed.timezone) }}
          </p>
        </div>
        <div class="flex flex-wrap gap-2">
          <Link href="/app/routine" class="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-[#1E3A5F] text-white text-sm font-semibold">
            <Play class="w-4 h-4" />
            <span>Mulai uji</span>
          </Link>
          <Link href="/app/route" class="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-white border border-[#E3E0D6] text-sm font-semibold">
            <Compass class="w-4 h-4 text-[#1E3A5F]" />
            <span>Cek rute</span>
          </Link>
        </div>
      </div>

      <div v-if="notice" class="rounded-xl bg-[#DCFCE7] text-[#15803D] px-4 py-3 text-sm font-medium">
        {{ notice }}
      </div>

      <!-- Main Plan Board -->
      <div v-if="activePlan" class="grid lg:grid-cols-3 gap-6">
        <div class="lg:col-span-2 space-y-4">
          <p class="text-sm text-[#526075]">
            <template v-if="props.computed.today_plan">
              Kelas pertama <strong>{{ activePlan.first_class.course_name }}</strong> pukul
              <strong>{{ formatClock(activePlan.class_at) }}</strong>. Berangkat
              <strong>{{ formatClock(activePlan.depart_at) }}</strong>.
            </template>
            <template v-else>
              Hari ini bebas kelas. Rencana berikutnya: <strong>{{ dayName(activePlan.weekday_iso) }}</strong> ·
              <strong>{{ activePlan.first_class.course_name }}</strong> pukul
              <strong>{{ formatClock(activePlan.class_at) }}</strong>.
            </template>
          </p>

          <SkyPlan :plan="activePlan" />

          <div class="flex flex-wrap gap-2">
            <AccuracyChip :estimate="props.computed.commute_estimate" prefix="Perjalanan" />
            <AccuracyChip
              v-for="act in props.computed.activity_estimates"
              :key="act.key"
              :estimate="act.estimate"
              :prefix="act.label"
            />
          </div>
        </div>

        <!-- Side Controls -->
        <div class="space-y-4">
          <div class="bg-white rounded-2xl border border-[#E3E0D6] p-4 flex items-center justify-between gap-3">
            <div>
              <div class="text-sm font-bold flex items-center gap-1.5">
                <BellOff class="w-4 h-4 text-[#1E3A5F]" />
                <span>Lewati alarm besok</span>
              </div>
              <p class="text-xs text-[#526075]">Tanggal {{ props.computed.tomorrow_date }} ({{ timezoneShort(props.computed.timezone) }})</p>
            </div>
            <button
              type="button"
              :disabled="skipBusy"
              @click="toggleSkipTomorrow"
              class="px-3.5 py-2 rounded-xl text-xs font-bold cursor-pointer transition"
              :class="props.computed.skip_tomorrow ? 'bg-[#B91C1C] text-white' : 'bg-[#F6F5F0] text-[#172033] border border-[#E3E0D6]'"
            >
              {{ props.computed.skip_tomorrow ? 'Dilewati' : 'Aktif' }}
            </button>
          </div>

          <div class="bg-white rounded-2xl border border-[#E3E0D6] p-4 space-y-3">
            <div class="flex items-center justify-between">
              <div class="text-sm font-bold flex items-center gap-1.5">
                <Sunrise class="w-4 h-4 text-[#F4B942]" />
                <span>Kebiasaan & Bangun</span>
              </div>
              <Link href="/app/routine" class="text-xs font-semibold text-[#1E3A5F] hover:underline">Kelola</Link>
            </div>
            <p v-if="props.habitsDashboard" class="text-xs text-[#526075]">
              {{ props.habitsDashboard.habits.filter((h) => h.is_active && h.completed_today).length }}/{{
                props.habitsDashboard.habits.filter((h) => h.is_active).length
              }}
              kebiasaan selesai · Streak <strong>{{ props.habitsDashboard.stats.current_streak }} hari</strong>
            </p>
            <div v-if="props.habitsDashboard?.today_wakeup_feedback" class="text-xs font-semibold text-[#15803D]">
              Bangun hari ini: {{ formatWakeDelta(props.habitsDashboard.today_wakeup_feedback.delay_minutes) }}
            </div>
            <form @submit.prevent="submitWakeFeedback" class="flex items-center gap-2">
              <input v-model="actualWakeTime" type="time" class="flex-1 rounded-xl border border-[#E3E0D6] px-3 py-2 text-xs" />
              <button type="submit" :disabled="savingWake" class="px-3 py-2 rounded-xl bg-[#1E3A5F] text-white text-xs font-semibold cursor-pointer">
                Catat bangun
              </button>
            </form>
          </div>

          <!-- Insights -->
          <div v-if="props.computed.insights.length > 0" class="space-y-2.5">
            <h2 class="text-xs font-bold uppercase tracking-wider text-[#526075]">Insight</h2>
            <div
              v-for="item in props.computed.insights"
              :key="item.priority + item.text"
              class="bg-white rounded-xl border border-[#E3E0D6] border-l-4 border-l-[#F4B942] p-3.5 text-sm"
            >
              {{ item.text }}
            </div>
          </div>
        </div>
      </div>

      <div v-else class="bg-white rounded-2xl border border-[#E3E0D6] p-8 text-center space-y-3">
        <p class="text-sm text-[#526075]">Belum ada jadwal kuliah. Tambah kelas pertamamu supaya alarm & rencana pagi bisa dihitung.</p>
        <Link href="/app/schedule" class="inline-block px-4 py-2.5 rounded-xl bg-[#1E3A5F] text-white text-sm font-semibold">
          Tambah kelas
        </Link>
      </div>

      <!-- Weekly Preview -->
      <div v-if="props.computed.weekly_plans.length > 0" class="space-y-3">
        <h2 class="text-base font-bold">Ringkasan 7 hari ke depan</h2>
        <div class="grid sm:grid-cols-2 lg:grid-cols-3 gap-3">
          <div
            v-for="plan in props.computed.weekly_plans"
            :key="plan.date"
            class="bg-white rounded-xl border border-[#E3E0D6] p-4 space-y-1"
          >
            <div class="flex items-center justify-between text-xs text-[#526075]">
              <span class="font-bold text-[#172033]">{{ dayName(plan.weekday_iso) }} · {{ plan.date }}</span>
              <span v-if="plan.too_early" class="text-[#B91C1C] font-semibold">Terlalu pagi</span>
            </div>
            <div class="text-sm font-semibold truncate">{{ plan.first_class.course_name }} ({{ formatClock(plan.class_at) }})</div>
            <div class="text-xs text-[#526075] tabular-nums">
              Bangun <strong>{{ formatClock(plan.wake_at) }}</strong> · Berangkat <strong>{{ formatClock(plan.depart_at) }}</strong>
            </div>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>
