<script setup lang="ts">
import { computed } from 'vue';
import { formatClock } from '@/lib/format';
import type { DayPlan } from '@/types/campusmart';

const props = defineProps<{
  plan: DayPlan;
}>();

const bands = computed(() => [
  {
    label: 'Bangun',
    time: formatClock(props.plan.wake_at),
    note: props.plan.too_early ? 'Terlalu pagi, cek durasi' : '',
    bg: 'bg-[#0F1C2E] text-white',
    lead: true,
  },
  {
    label: 'Mulai siap',
    time: formatClock(props.plan.prep_start_at),
    note: `${props.plan.prep_minutes} mnt persiapan`,
    bg: 'bg-[#162942] text-white',
    lead: false,
  },
  {
    label: 'Berangkat',
    time: formatClock(props.plan.depart_at),
    note: `${props.plan.commute_minutes} mnt perjalanan`,
    bg: 'bg-[#1E3A5F] text-white',
    lead: false,
  },
  {
    label: 'Tiba',
    time: formatClock(props.plan.arrive_at),
    note: '',
    bg: 'bg-[#F4B942] text-[#172033]',
    lead: false,
  },
  {
    label: 'Kelas',
    time: formatClock(props.plan.class_at),
    note: props.plan.first_class.course_name,
    bg: 'bg-[#FCE7B2] text-[#172033]',
    lead: false,
  },
]);
</script>

<template>
  <div class="rounded-2xl overflow-hidden shadow-sm border border-[#E3E0D6]">
    <div
      v-for="band in bands"
      :key="band.label"
      :class="[band.bg, band.lead ? 'py-4' : 'py-2.5']"
      class="px-5 flex items-center justify-between gap-4"
    >
      <div class="flex items-center gap-4 min-w-0">
        <span :class="band.lead ? 'text-2xl font-extrabold tracking-tight' : 'text-lg font-bold'" class="w-24 shrink-0 tabular-nums">
          {{ band.time }}
        </span>
        <span :class="band.lead ? 'font-bold text-base' : 'font-medium text-sm'">
          {{ band.label }}
        </span>
      </div>
      <span v-if="band.note" class="text-xs opacity-80 truncate text-right">
        {{ band.note }}
      </span>
    </div>
  </div>
</template>
