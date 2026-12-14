<script setup lang="ts">
import { Link, usePage } from '@inertiajs/vue3';
import {
  BellRing,
  CalendarDays,
  Compass,
  ListChecks,
  LogOut,
  Settings,
  Sun,
} from 'lucide-vue-next';
import { computed, ref } from 'vue';
import { bffRequest } from '@/lib/bff';

const props = defineProps<{
  title?: string;
  userName?: string;
}>();

const page = usePage();
const currentUrl = computed(() => page.url);
const loggingOut = ref(false);

const navItems = [
  { href: '/app', label: 'Hari ini', icon: Sun },
  { href: '/app/schedule', label: 'Jadwal', icon: CalendarDays },
  { href: '/app/route', label: 'Rute', icon: Compass },
  { href: '/app/routine', label: 'Rutinitas', icon: ListChecks },
  { href: '/app/alarms', label: 'Alarm', icon: BellRing },
  { href: '/app/settings', label: 'Saya', icon: Settings },
];

function isActive(href: string): boolean {
  if (href === '/app') return currentUrl.value === '/app' || currentUrl.value === '/app/';
  return currentUrl.value.startsWith(href);
}

async function handleLogout() {
  if (loggingOut.value) return;
  loggingOut.value = true;
  try {
    await bffRequest('POST', '/logout');
  } finally {
    window.location.href = '/login';
  }
}
</script>

<template>
  <div class="min-h-screen bg-[#F6F5F0] text-[#172033] flex flex-col lg:flex-row">
    <!-- Desktop Sidebar (>=1024px) -->
    <aside class="hidden lg:flex lg:flex-col lg:w-64 lg:fixed lg:inset-y-0 bg-[#0F1C2E] text-white border-r border-white/10">
      <div class="px-6 py-6 border-b border-white/10">
        <div class="flex items-center gap-2.5">
          <div class="w-9 h-9 rounded-xl bg-[#F4B942] text-[#0F1C2E] font-extrabold flex items-center justify-center text-lg">
            C
          </div>
          <div>
            <div class="font-bold text-base leading-tight">CampuSmart</div>
            <div class="text-xs text-white/60">Bangun tanpa panik</div>
          </div>
        </div>
      </div>

      <nav class="flex-1 px-3 py-4 space-y-1" aria-label="Navigasi utama">
        <Link
          v-for="item in navItems"
          :key="item.href"
          :href="item.href"
          class="flex items-center gap-3 px-3.5 py-2.5 rounded-xl text-sm font-medium transition-colors"
          :class="isActive(item.href) ? 'bg-[#F4B942] text-[#0F1C2E] font-bold' : 'text-white/80 hover:bg-white/10 hover:text-white'"
        >
          <component :is="item.icon" class="w-5 h-5 shrink-0" />
          <span>{{ item.label }}</span>
        </Link>
      </nav>

      <div class="p-4 border-t border-white/10 space-y-3">
        <div v-if="props.userName" class="text-xs text-white/70 truncate px-2">
          Masuk sebagai <span class="font-semibold text-white">{{ props.userName }}</span>
        </div>
        <button
          type="button"
          :disabled="loggingOut"
          @click="handleLogout"
          class="w-full flex items-center justify-center gap-2 px-3 py-2.5 rounded-xl bg-white/10 hover:bg-white/15 text-sm font-medium text-white transition cursor-pointer disabled:opacity-50"
        >
          <LogOut class="w-4 h-4" />
          <span>{{ loggingOut ? 'Keluar...' : 'Keluar' }}</span>
        </button>
      </div>
    </aside>

    <!-- Mobile/Tablet Top Bar -->
    <header class="lg:hidden sticky top-0 z-30 bg-[#0F1C2E] text-white px-4 py-3 flex items-center justify-between shadow-sm">
      <div class="flex items-center gap-2.5">
        <div class="w-8 h-8 rounded-lg bg-[#F4B942] text-[#0F1C2E] font-extrabold flex items-center justify-center text-sm">
          C
        </div>
        <div>
          <div class="font-bold text-sm leading-tight">{{ props.title || 'CampuSmart' }}</div>
          <div v-if="props.userName" class="text-[11px] text-white/70">{{ props.userName }}</div>
        </div>
      </div>
      <button
        type="button"
        @click="handleLogout"
        :disabled="loggingOut"
        class="p-2 rounded-lg text-white/80 hover:bg-white/10 min-w-[44px] min-h-[44px] flex items-center justify-center"
        aria-label="Keluar"
      >
        <LogOut class="w-5 h-5" />
      </button>
    </header>

    <!-- Main Content -->
    <main class="flex-1 lg:pl-64 pb-24 lg:pb-10">
      <div class="max-w-5xl mx-auto px-4 sm:px-6 lg:px-8 py-6">
        <slot />
      </div>
    </main>

    <!-- Mobile / Tablet Bottom Nav (<1024px) -->
    <nav
      class="lg:hidden fixed bottom-0 inset-x-0 z-30 bg-white border-t border-[#E3E0D6] grid grid-cols-6"
      aria-label="Navigasi bawah"
    >
      <Link
        v-for="item in navItems"
        :key="item.href"
        :href="item.href"
        class="flex flex-col items-center justify-center py-2 min-h-[56px] text-[11px] transition-colors"
        :class="isActive(item.href) ? 'text-[#1E3A5F] font-bold' : 'text-[#526075]'"
      >
        <component :is="item.icon" class="w-5 h-5 mb-0.5" />
        <span class="truncate">{{ item.label }}</span>
      </Link>
    </nav>
  </div>
</template>
