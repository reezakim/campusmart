<script setup lang="ts">
import { Head, router } from '@inertiajs/vue3';
import { Pencil, Plus, Trash2 } from 'lucide-vue-next';
import { computed, ref } from 'vue';
import AppLayout from '@/layouts/AppLayout.vue';
import { bffRequest, type BffError } from '@/lib/bff';
import { formatClock, ISO_DAYS } from '@/lib/format';
import type { BootstrapDto, ClassSessionDto } from '@/types/campusmart';

const props = defineProps<{
  bootstrap: BootstrapDto;
}>();

const selectedDay = ref<number>(1);
const showModal = ref(false);
const editingId = ref<number | null>(null);
const courseName = ref('');
const dayOfWeek = ref(1);
const startTime = ref('07:00');
const endTime = ref('09:30');
const sks = ref<string>('');
const room = ref('');
const lecturer = ref('');
const saving = ref(false);
const error = ref<string | null>(null);
const warnings = ref<string[]>([]);

// Server-first delete confirmation dialog
const deleteTarget = ref<ClassSessionDto | null>(null);
const deleting = ref(false);
const deleteError = ref<string | null>(null);

const dayClasses = computed(() =>
  props.bootstrap.class_sessions
    .filter((c) => c.day_of_week === selectedDay.value)
    .sort((a, b) => a.start_time.localeCompare(b.start_time)),
);

function countForDay(iso: number) {
  return props.bootstrap.class_sessions.filter((c) => c.day_of_week === iso).length;
}

function openAdd() {
  editingId.value = null;
  courseName.value = '';
  dayOfWeek.value = selectedDay.value;
  startTime.value = '07:00';
  endTime.value = '09:30';
  sks.value = '';
  room.value = '';
  lecturer.value = '';
  error.value = null;
  showModal.value = true;
}

function openEdit(c: ClassSessionDto) {
  editingId.value = c.id;
  courseName.value = c.course_name;
  dayOfWeek.value = c.day_of_week;
  startTime.value = c.start_time.slice(0, 5);
  endTime.value = c.end_time.slice(0, 5);
  sks.value = c.sks ? String(c.sks) : '';
  room.value = c.room || '';
  lecturer.value = c.lecturer || '';
  error.value = null;
  showModal.value = true;
}

async function saveClass() {
  saving.value = true;
  error.value = null;
  warnings.value = [];
  try {
    const payload = {
      course_name: courseName.value.trim(),
      day_of_week: dayOfWeek.value,
      start_time: startTime.value,
      end_time: endTime.value || null,
      sks: sks.value ? Number(sks.value) : null,
      room: room.value.trim() || null,
      lecturer: lecturer.value.trim() || null,
    };
    const res = editingId.value
      ? await bffRequest<{ warnings?: string[] }>('PATCH', `/bff/class-sessions/${editingId.value}`, payload)
      : await bffRequest<{ warnings?: string[] }>('POST', '/bff/class-sessions', payload);

    if (res?.warnings?.length) warnings.value = res.warnings;
    showModal.value = false;
    selectedDay.value = dayOfWeek.value;
    router.reload({ only: ['bootstrap'] });
  } catch (err) {
    const e = err as BffError;
    error.value = (e.errors && Object.values(e.errors).flat()[0]) || e.message;
  } finally {
    saving.value = false;
  }
}

async function confirmDelete() {
  if (!deleteTarget.value || deleting.value) return;
  deleting.value = true;
  deleteError.value = null;
  try {
    await bffRequest('DELETE', `/bff/class-sessions/${deleteTarget.value.id}`);
    deleteTarget.value = null;
    router.reload({ only: ['bootstrap'] });
  } catch (err) {
    deleteError.value = (err as BffError).message;
  } finally {
    deleting.value = false;
  }
}
</script>

<template>
  <Head title="Jadwal" />
  <AppLayout title="Jadwal" :user-name="props.bootstrap.user.nickname || props.bootstrap.user.name">
    <div class="space-y-5">
      <div class="flex items-center justify-between gap-3">
        <div>
          <h1 class="text-2xl font-extrabold">Jadwal Kuliah</h1>
          <p class="text-xs text-[#526075]">Kelas pertama tiap hari menjadi acuan jam bangun & alarm.</p>
        </div>
        <button @click="openAdd" class="inline-flex items-center gap-1.5 px-4 py-2.5 rounded-xl bg-[#1E3A5F] text-white text-sm font-semibold cursor-pointer">
          <Plus class="w-4 h-4" />
          <span>Tambah kelas</span>
        </button>
      </div>

      <div v-if="warnings.length > 0" class="rounded-xl bg-[#FEF3C7] text-[#B45309] p-3.5 text-sm space-y-1">
        <div v-for="(w, i) in warnings" :key="i">{{ w }}</div>
      </div>

      <!-- ISO 7-Day Strip -->
      <div class="grid grid-cols-7 gap-1.5">
        <button
          v-for="d in ISO_DAYS"
          :key="d.iso"
          type="button"
          @click="selectedDay = d.iso"
          class="py-2.5 rounded-xl text-center transition cursor-pointer border"
          :class="
            selectedDay === d.iso
              ? 'bg-[#1E3A5F] text-white border-[#1E3A5F] font-bold'
              : countForDay(d.iso) > 0
                ? 'bg-white text-[#172033] border-[#E3E0D6]'
                : 'bg-[#F6F5F0] text-[#526075]/60 border-[#E3E0D6]'
          "
        >
          <div class="text-xs">{{ d.short }}</div>
          <div class="text-[11px] opacity-80">{{ countForDay(d.iso) }}</div>
        </button>
      </div>

      <!-- Class List -->
      <div v-if="dayClasses.length > 0" class="space-y-3">
        <div
          v-for="(c, idx) in dayClasses"
          :key="c.id"
          class="bg-white rounded-2xl p-4 flex items-center justify-between gap-4"
          :class="idx === 0 ? 'border-2 border-[#1E3A5F]' : 'border border-[#E3E0D6]'"
        >
          <div class="flex items-center gap-4 min-w-0">
            <div class="w-20 shrink-0 tabular-nums">
              <div class="text-base font-extrabold">{{ formatClock(c.start_time) }}</div>
              <div class="text-xs text-[#526075]">{{ formatClock(c.end_time) }}</div>
            </div>
            <div class="min-w-0">
              <div class="font-bold text-sm truncate">{{ c.course_name }}</div>
              <div class="text-xs text-[#526075]">
                {{ c.room || 'Ruang belum diisi' }}
                <span v-if="c.sks"> · {{ c.sks }} SKS</span>
              </div>
              <div v-if="idx === 0" class="text-[11px] font-semibold text-[#1E3A5F] mt-0.5">
                Kelas pertama · dasar alarm hari ini
              </div>
            </div>
          </div>
          <div class="flex items-center gap-1 shrink-0">
            <button @click="openEdit(c)" class="p-2 rounded-lg hover:bg-[#F6F5F0] cursor-pointer" aria-label="Edit kelas">
              <Pencil class="w-4 h-4 text-[#1E3A5F]" />
            </button>
            <button @click="deleteTarget = c; deleteError = null" class="p-2 rounded-lg hover:bg-[#FEE2E2] cursor-pointer" aria-label="Hapus kelas">
              <Trash2 class="w-4 h-4 text-[#B91C1C]" />
            </button>
          </div>
        </div>
      </div>

      <div v-else class="bg-white rounded-2xl border border-[#E3E0D6] p-8 text-center space-y-3">
        <p class="text-sm text-[#526075]">
          Belum ada kelas hari {{ ISO_DAYS.find((d) => d.iso === selectedDay)?.full }}.
        </p>
        <button @click="openAdd" class="px-4 py-2 rounded-xl border border-[#1E3A5F] text-[#1E3A5F] text-sm font-semibold cursor-pointer">
          Tambah kelas
        </button>
      </div>
    </div>

    <!-- Add/Edit Modal -->
    <div v-if="showModal" class="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
      <div class="bg-white rounded-2xl max-w-md w-full p-6 space-y-4">
        <h2 class="text-lg font-extrabold">{{ editingId ? 'Ubah kelas' : 'Tambah kelas' }}</h2>
        <div v-if="error" class="rounded-xl bg-[#FEE2E2] text-[#B91C1C] px-3 py-2 text-xs">{{ error }}</div>
        <form @submit.prevent="saveClass" class="space-y-3">
          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Nama mata kuliah</label>
            <input v-model="courseName" required type="text" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
          </div>
          <div class="grid grid-cols-2 gap-3">
            <div>
              <label class="block text-xs font-semibold text-[#526075] mb-1">Hari (ISO)</label>
              <select v-model="dayOfWeek" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm bg-white">
                <option v-for="d in ISO_DAYS" :key="d.iso" :value="d.iso">{{ d.full }}</option>
              </select>
            </div>
            <div>
              <label class="block text-xs font-semibold text-[#526075] mb-1">SKS (opsional)</label>
              <input v-model="sks" type="number" min="1" max="8" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
            </div>
          </div>
          <div class="grid grid-cols-2 gap-3">
            <div>
              <label class="block text-xs font-semibold text-[#526075] mb-1">Jam mulai</label>
              <input v-model="startTime" required type="time" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
            </div>
            <div>
              <label class="block text-xs font-semibold text-[#526075] mb-1">Jam selesai</label>
              <input v-model="endTime" type="time" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
            </div>
          </div>
          <div class="grid grid-cols-2 gap-3">
            <div>
              <label class="block text-xs font-semibold text-[#526075] mb-1">Ruang</label>
              <input v-model="room" type="text" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
            </div>
            <div>
              <label class="block text-xs font-semibold text-[#526075] mb-1">Dosen</label>
              <input v-model="lecturer" type="text" class="w-full rounded-xl border border-[#E3E0D6] px-3 py-2 text-sm" />
            </div>
          </div>
          <div class="flex justify-end gap-2 pt-2">
            <button type="button" :disabled="saving" @click="showModal = false" class="px-4 py-2 rounded-xl border border-[#E3E0D6] text-sm cursor-pointer">Batal</button>
            <button type="submit" :disabled="saving" class="px-4 py-2 rounded-xl bg-[#1E3A5F] text-white text-sm font-bold cursor-pointer">
              {{ saving ? 'Menyimpan...' : 'Simpan kelas' }}
            </button>
          </div>
        </form>
      </div>
    </div>

    <!-- Server-first Delete Dialog -->
    <div v-if="deleteTarget" class="fixed inset-0 z-50 bg-black/50 flex items-center justify-center p-4">
      <div class="bg-white rounded-2xl max-w-sm w-full p-6 space-y-4">
        <h2 class="text-lg font-extrabold">Hapus kelas?</h2>
        <p class="text-sm text-[#526075]">
          Kelas <strong>{{ deleteTarget.course_name }}</strong> akan dihapus dari jadwal dan server.
        </p>
        <div v-if="deleteError" class="rounded-xl bg-[#FEE2E2] text-[#B91C1C] px-3 py-2 text-xs">{{ deleteError }}</div>
        <div class="flex justify-end gap-2">
          <button type="button" :disabled="deleting" @click="deleteTarget = null" class="px-4 py-2 rounded-xl border border-[#E3E0D6] text-sm cursor-pointer">Batal</button>
          <button type="button" :disabled="deleting" @click="confirmDelete" class="px-4 py-2 rounded-xl bg-[#B91C1C] text-white text-sm font-bold cursor-pointer">
            {{ deleting ? 'Menghapus...' : 'Hapus' }}
          </button>
        </div>
      </div>
    </div>
  </AppLayout>
</template>
