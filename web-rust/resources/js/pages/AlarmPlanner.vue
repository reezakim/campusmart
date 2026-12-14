<script setup lang="ts">
import { Head } from '@inertiajs/vue3';
import { AlertTriangle, Bell, Smartphone } from 'lucide-vue-next';
import { ref } from 'vue';
import AppLayout from '@/layouts/AppLayout.vue';
import { dayName, formatClock, timezoneShort } from '@/lib/format';
import type { BootstrapDto, ComputedDashboard } from '@/types/campusmart';

const props = defineProps<{
  bootstrap: BootstrapDto;
  computed: ComputedDashboard;
}>();

const notifPermission = ref<string>(
  typeof window !== 'undefined' && 'Notification' in window ? Notification.permission : 'unsupported',
);
const testSent = ref(false);

async function requestBrowserNotif() {
  if (typeof window === 'undefined' || !('Notification' in window)) return;
  notifPermission.value = await Notification.requestPermission();
}

function sendTestNotif() {
  if (typeof window === 'undefined' || !('Notification' in window) || Notification.permission !== 'granted') return;
  new Notification('Pratinjau Pengingat CampuSmart', {
    body: 'Notifikasi browser hanya bekerja saat browser aktif. Gunakan aplikasi Android untuk alarm bangun tepat waktu.',
  });
  testSent.value = true;
}
</script>

<template>
  <Head title="Alarm Planner" />
  <AppLayout title="Alarm Planner" :user-name="props.bootstrap.user.nickname || props.bootstrap.user.name">
    <div class="space-y-6">
      <div>
        <h1 class="text-2xl font-extrabold">Alarm Planner</h1>
        <p class="text-xs text-[#526075]">
          Jadwal bangun & berangkat 7 hari ke depan ({{ timezoneShort(props.computed.timezone) }}).
        </p>
      </div>

      <!-- Honest Browser Capability Boundary -->
      <div class="rounded-2xl bg-[#FEF3C7] border border-[#F4B942] p-4 flex gap-3">
        <AlertTriangle class="w-5 h-5 text-[#B45309] shrink-0 mt-0.5" />
        <div class="space-y-1 text-xs text-[#172033]">
          <div class="font-bold text-sm text-[#B45309]">Batas Kemampuan Browser vs Aplikasi Android</div>
          <p>
            Browser <strong>tidak dapat menjamin alarm berbunyi tepat waktu</strong> saat tab ditutup, browser dimatikan, atau perangkat masuk mode tidur.
            Halaman ini berfungsi sebagai <strong>Alarm Planner</strong> dan notifikasi browser <em>best-effort</em> saat halaman terbuka.
          </p>
          <p class="flex items-center gap-1.5 font-semibold text-[#1E3A5F] pt-1">
            <Smartphone class="w-4 h-4" />
            <span>Untuk alarm tepat waktu (`AlarmManager.setAlarmClock`) yang tetap bunyi walau layar terkunci, gunakan aplikasi Android CampuSmart.</span>
          </p>
        </div>
      </div>

      <!-- Best-effort Browser Notification Preview -->
      <div class="bg-white rounded-2xl border border-[#E3E0D6] p-4 flex flex-wrap items-center justify-between gap-3">
        <div class="flex items-center gap-3">
          <Bell class="w-5 h-5 text-[#1E3A5F]" />
          <div class="text-xs">
            <div class="font-bold text-sm">Notifikasi Browser (Best-Effort)</div>
            <div class="text-[#526075]">Status izin: <strong>{{ notifPermission }}</strong></div>
          </div>
        </div>
        <div class="flex gap-2">
          <button
            v-if="notifPermission === 'default'"
            @click="requestBrowserNotif"
            class="px-3.5 py-2 rounded-xl bg-[#1E3A5F] text-white text-xs font-semibold cursor-pointer"
          >
            Aktifkan notifikasi browser
          </button>
          <button
            v-if="notifPermission === 'granted'"
            @click="sendTestNotif"
            class="px-3.5 py-2 rounded-xl border border-[#1E3A5F] text-[#1E3A5F] text-xs font-semibold cursor-pointer"
          >
            {{ testSent ? 'Pratinjau terkirim' : 'Uji notifikasi' }}
          </button>
        </div>
      </div>

      <!-- Weekly Alarm Schedule -->
      <div class="space-y-3">
        <h2 class="text-base font-bold">Rencana Alarm 7 Hari Ke Depan</h2>
        <div v-if="props.computed.weekly_plans.length === 0" class="bg-white rounded-2xl border border-[#E3E0D6] p-6 text-sm text-[#526075]">
          Tidak ada kelas terjadwal dalam 7 hari ke depan (atau seluruh hari dilewati).
        </div>
        <div v-else class="grid sm:grid-cols-2 gap-3">
          <div v-for="plan in props.computed.weekly_plans" :key="plan.date" class="bg-white rounded-2xl border border-[#E3E0D6] p-4 space-y-2">
            <div class="flex items-center justify-between text-xs">
              <span class="font-bold text-[#1E3A5F]">{{ dayName(plan.weekday_iso) }} · {{ plan.date }}</span>
              <span class="text-[#526075]">{{ plan.first_class.course_name }} ({{ formatClock(plan.class_at) }})</span>
            </div>
            <div class="grid grid-cols-2 gap-2 text-xs tabular-nums">
              <div class="rounded-xl bg-[#0F1C2E] text-white p-3">
                <div class="opacity-75">Alarm Bangun</div>
                <div class="text-lg font-extrabold">{{ formatClock(plan.wake_at) }}</div>
                <div class="text-[11px] opacity-75">
                  {{ props.bootstrap.user.settings?.wake_alarm_enabled ? 'Aktif' : 'Nonaktif' }}
                </div>
              </div>
              <div class="rounded-xl bg-[#1E3A5F] text-white p-3">
                <div class="opacity-75">Alarm Berangkat</div>
                <div class="text-lg font-extrabold">{{ formatClock(plan.depart_at) }}</div>
                <div class="text-[11px] opacity-75">
                  {{ props.bootstrap.user.settings?.depart_alarm_enabled ? 'Aktif' : 'Nonaktif' }}
                </div>
              </div>
            </div>
          </div>
        </div>
      </div>
    </div>
  </AppLayout>
</template>
