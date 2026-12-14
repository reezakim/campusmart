<script setup lang="ts">
import { Head, Link } from '@inertiajs/vue3';

defineProps<{
  status?: number;
  message?: string;
}>();
</script>

<template>
  <Head title="Terjadi Masalah" />
  <div class="min-h-screen bg-[#F6F5F0] flex items-center justify-center p-6">
    <div class="max-w-md w-full bg-white rounded-2xl border border-[#E3E0D6] p-6 text-center space-y-4">
      <div class="text-4xl font-extrabold text-[#1E3A5F]">{{ status || 500 }}</div>
      <p class="text-sm text-[#526075]">
        {{ message || 'Halaman tidak ditemukan atau layanan sedang tidak tersedia.' }}
      </p>
      <div class="flex justify-center gap-3">
        <Link href="/app" class="px-4 py-2.5 rounded-xl bg-[#1E3A5F] text-white text-sm font-semibold">
          Ke Beranda
        </Link>
        <Link href="/login" class="px-4 py-2.5 rounded-xl border border-[#E3E0D6] text-sm font-semibold">
          Halaman Masuk
        </Link>
      </div>
    </div>
  </div>
</template>
