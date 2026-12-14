<script setup lang="ts">
import { Search } from 'lucide-vue-next';
import { ref, watch } from 'vue';
import { bffRequest } from '@/lib/bff';
import type { UniversityDto } from '@/types/campusmart';

const props = defineProps<{
  modelName: string;
  modelId: number | null;
}>();

const emit = defineEmits<{
  (e: 'select', payload: { id: number | null; name: string }): void;
}>();

const query = ref(props.modelName || '');
const manualMode = ref(props.modelId === null && Boolean(props.modelName));
const loading = ref(false);
const error = ref<string | null>(null);
const results = ref<UniversityDto[]>([]);
const page = ref(1);
const lastPage = ref(1);
let timer: ReturnType<typeof setTimeout> | null = null;

watch(
  () => props.modelName,
  (val) => {
    if (val !== query.value && !results.value.length) {
      query.value = val;
    }
  },
);

async function searchUniversities(targetPage = 1) {
  const q = query.value.trim();
  if (q.length < 2) {
    results.value = [];
    error.value = null;
    return;
  }
  loading.value = true;
  error.value = null;
  try {
    const res = await bffRequest<{ data: UniversityDto[]; meta: { current_page: number; last_page: number } }>(
      'GET',
      `/bff/universities?q=${encodeURIComponent(q)}&per_page=15&page=${targetPage}`,
    );
    results.value = targetPage === 1 ? res.data : [...results.value, ...res.data];
    page.value = res.meta?.current_page ?? targetPage;
    lastPage.value = res.meta?.last_page ?? 1;
  } catch (err: unknown) {
    error.value = (err as { message?: string })?.message ?? 'Gagal mencari katalog universitas.';
  } finally {
    loading.value = false;
  }
}

function onInput(e: Event) {
  const val = (e.target as HTMLInputElement).value;
  query.value = val;
  if (manualMode.value) {
    emit('select', { id: null, name: val });
    return;
  }
  if (timer) clearTimeout(timer);
  timer = setTimeout(() => searchUniversities(1), 350);
}

function choose(uni: UniversityDto) {
  query.value = uni.name;
  results.value = [];
  manualMode.value = false;
  emit('select', { id: uni.id, name: uni.name });
}

function toggleManual() {
  manualMode.value = !manualMode.value;
  results.value = [];
  if (manualMode.value) {
    emit('select', { id: null, name: query.value.trim() });
  }
}
</script>

<template>
  <div class="space-y-2">
    <div class="flex items-center justify-between gap-2">
      <label class="text-xs font-semibold text-[#526075]">
        {{ manualMode ? 'Universitas (input manual)' : 'Cari universitas (nama atau NPSN)' }}
      </label>
      <button
        type="button"
        @click="toggleManual"
        class="text-xs font-semibold text-[#1E3A5F] hover:underline cursor-pointer"
      >
        {{ manualMode ? 'Cari dari katalog resmi' : 'Kampus tidak ketemu? Isi manual' }}
      </button>
    </div>

    <div class="relative">
      <input
        :value="query"
        @input="onInput"
        type="text"
        :placeholder="manualMode ? 'Tulis nama perguruan tinggi' : 'Ketik nama kampus atau kode NPSN (mis. 001058)...'"
        class="w-full rounded-xl border border-[#E3E0D6] bg-white px-3.5 py-2.5 pr-10 text-sm focus:border-[#1E3A5F] focus:outline-none"
      />
      <Search class="w-4 h-4 text-[#526075] absolute right-3.5 top-3" />
    </div>

    <div v-if="props.modelId" class="text-xs text-[#15803D] font-medium">
      Terhubung ke katalog resmi perguruan tinggi (ID #{{ props.modelId }})
    </div>
    <div v-if="loading" class="text-xs text-[#526075]">Mencari katalog universitas...</div>
    <div v-if="error" class="text-xs text-[#B91C1C]">{{ error }}</div>

    <div
      v-if="!manualMode && results.length > 0"
      class="max-h-60 overflow-y-auto rounded-xl border border-[#E3E0D6] bg-white divide-y divide-[#E3E0D6] shadow-sm"
    >
      <button
        v-for="uni in results"
        :key="uni.id"
        type="button"
        @click="choose(uni)"
        class="w-full text-left px-3.5 py-2.5 hover:bg-[#F6F5F0] transition cursor-pointer"
      >
        <div class="text-sm font-semibold text-[#172033]">{{ uni.name }}</div>
        <div class="text-xs text-[#526075] flex flex-wrap gap-x-2">
          <span v-if="uni.npsn">NPSN {{ uni.npsn }}</span>
          <span v-if="uni.accreditation_status">Akreditasi {{ uni.accreditation_status }}</span>
          <span v-if="uni.regency || uni.province">{{ [uni.regency, uni.province].filter(Boolean).join(', ') }}</span>
        </div>
      </button>
      <button
        v-if="page < lastPage"
        type="button"
        @click="searchUniversities(page + 1)"
        class="w-full py-2 text-xs font-semibold text-[#1E3A5F] hover:bg-[#F6F5F0] cursor-pointer"
      >
        Muat lebih banyak...
      </button>
    </div>
  </div>
</template>
