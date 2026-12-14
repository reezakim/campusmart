<script setup lang="ts">
import { computed } from 'vue';
import type { Estimate } from '@/types/campusmart';

const props = defineProps<{
  estimate: Estimate;
  prefix?: string;
}>();

const badge = computed(() => {
  switch (props.estimate.source) {
    case 'manual':
      return { text: 'Manual', cls: 'bg-white text-[#526075] border border-[#E3E0D6]' };
    case 'not_tested':
      return { text: 'Belum diuji', cls: 'bg-[#FEF3C7] text-[#B45309]' };
    case 'trial_rough':
      return { text: `Uji ${props.estimate.trial_count}/3`, cls: 'bg-[#FEF3C7] text-[#B45309]' };
    case 'trial_accurate':
      return { text: `Akurat (${props.estimate.trial_count} data)`, cls: 'bg-[#DCFCE7] text-[#15803D]' };
    case 'route_baseline':
      return { text: 'Estimasi rute', cls: 'bg-[#FEF3C7] text-[#B45309]' };
    case 'route_historical':
      return { text: `Riwayat rute (${props.estimate.trial_count})`, cls: 'bg-[#DCFCE7] text-[#15803D]' };
    default:
      return { text: 'Manual', cls: 'bg-white text-[#526075] border border-[#E3E0D6]' };
  }
});
</script>

<template>
  <span :class="badge.cls" class="inline-flex items-center gap-1.5 px-2.5 py-1 rounded-full text-xs font-semibold whitespace-nowrap">
    <span v-if="props.prefix">{{ props.prefix }}:</span>
    <span>{{ badge.text }}</span>
  </span>
</template>
