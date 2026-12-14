<script setup lang="ts">
import { Head } from '@inertiajs/vue3';
import { onMounted, ref } from 'vue';
import { bffRequest, type BffError } from '@/lib/bff';

const props = defineProps<{
  googleWebClientId?: string;
}>();

const mode = ref<'login' | 'register'>('login');
const name = ref('');
const email = ref('');
const password = ref('');
const passwordConfirmation = ref('');
const loading = ref(false);
const error = ref<string | null>(null);
const googleBtnEl = ref<HTMLDivElement | null>(null);

async function submitEmail() {
  if (loading.value) return;
  error.value = null;
  loading.value = true;
  try {
    const endpoint = mode.value === 'login' ? '/auth/login' : '/auth/register';
    const payload =
      mode.value === 'login'
        ? { email: email.value.trim(), password: password.value }
        : {
            name: name.value.trim(),
            email: email.value.trim(),
            password: password.value,
            password_confirmation: passwordConfirmation.value,
          };
    const res = await bffRequest<{ ok: boolean; redirect: string }>('POST', endpoint, payload);
    window.location.href = res.redirect || '/app';
  } catch (err) {
    const e = err as BffError;
    const firstFieldErr = e.errors ? Object.values(e.errors).flat()[0] : null;
    error.value = firstFieldErr || e.message || 'Gagal masuk. Periksa data kamu.';
  } finally {
    loading.value = false;
  }
}

async function handleGoogleCredential(idToken: string) {
  loading.value = true;
  error.value = null;
  try {
    const res = await bffRequest<{ ok: boolean; redirect: string }>('POST', '/auth/google', {
      id_token: idToken,
    });
    window.location.href = res.redirect || '/app';
  } catch (err) {
    const e = err as BffError;
    error.value = e.message || 'Login Google gagal.';
  } finally {
    loading.value = false;
  }
}

onMounted(() => {
  if (!props.googleWebClientId || typeof window === 'undefined') return;
  const script = document.createElement('script');
  script.src = 'https://accounts.google.com/gsi/client';
  script.async = true;
  script.defer = true;
  script.onload = () => {
    const g = (window as unknown as {
      google?: {
        accounts?: {
          id?: {
            initialize: (cfg: unknown) => void;
            renderButton: (el: HTMLElement, opts: unknown) => void;
          };
        };
      };
    }).google;
    if (!g?.accounts?.id || !googleBtnEl.value) return;
    g.accounts.id.initialize({
      client_id: props.googleWebClientId,
      callback: (resp: { credential?: string }) => {
        if (resp.credential) handleGoogleCredential(resp.credential);
      },
    });
    g.accounts.id.renderButton(googleBtnEl.value, {
      theme: 'outline',
      size: 'large',
      width: 340,
      text: 'signin_with',
    });
  };
  document.head.appendChild(script);
});
</script>

<template>
  <Head title="Masuk" />
  <div class="min-h-screen bg-gradient-to-b from-[#0F1C2E] via-[#1E3A5F] to-[#F4B942] flex items-center justify-center p-4">
    <div class="w-full max-w-md space-y-5">
      <div class="text-center text-white space-y-2">
        <div class="inline-flex items-center justify-center w-12 h-12 rounded-2xl bg-[#F4B942] text-[#0F1C2E] font-extrabold text-xl shadow">
          C
        </div>
        <h1 class="text-3xl font-extrabold tracking-tight">Bangun tanpa panik.</h1>
        <p class="text-sm text-white/85">
          CampuSmart menghitung jam bangun dan berangkatmu dari jadwal, rutinitas, dan perjalanan.
        </p>
      </div>

      <div class="bg-white rounded-2xl shadow-xl p-6 space-y-4">
        <div class="grid grid-cols-2 bg-[#F6F5F0] p-1 rounded-xl">
          <button
            type="button"
            @click="mode = 'login'; error = null"
            class="py-2 rounded-lg text-sm font-semibold transition cursor-pointer"
            :class="mode === 'login' ? 'bg-[#1E3A5F] text-white' : 'text-[#526075]'"
          >
            Masuk
          </button>
          <button
            type="button"
            @click="mode = 'register'; error = null"
            class="py-2 rounded-lg text-sm font-semibold transition cursor-pointer"
            :class="mode === 'register' ? 'bg-[#1E3A5F] text-white' : 'text-[#526075]'"
          >
            Daftar
          </button>
        </div>

        <div v-if="error" class="rounded-xl bg-[#FEE2E2] text-[#B91C1C] px-3.5 py-2.5 text-xs font-medium">
          {{ error }}
        </div>

        <form @submit.prevent="submitEmail" class="space-y-3">
          <div v-if="mode === 'register'">
            <label class="block text-xs font-semibold text-[#526075] mb-1">Nama lengkap</label>
            <input
              v-model="name"
              type="text"
              required
              minlength="2"
              maxlength="80"
              placeholder="Contoh: Dina Pratiwi"
              class="w-full rounded-xl border border-[#E3E0D6] px-3.5 py-2.5 text-sm focus:border-[#1E3A5F] focus:outline-none"
            />
          </div>

          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">Email</label>
            <input
              v-model="email"
              type="email"
              required
              placeholder="nama@email.com"
              class="w-full rounded-xl border border-[#E3E0D6] px-3.5 py-2.5 text-sm focus:border-[#1E3A5F] focus:outline-none"
            />
          </div>

          <div>
            <label class="block text-xs font-semibold text-[#526075] mb-1">
              {{ mode === 'register' ? 'Kata sandi (min. 8 karakter)' : 'Kata sandi' }}
            </label>
            <input
              v-model="password"
              type="password"
              required
              :minlength="mode === 'register' ? 8 : 1"
              class="w-full rounded-xl border border-[#E3E0D6] px-3.5 py-2.5 text-sm focus:border-[#1E3A5F] focus:outline-none"
            />
          </div>

          <div v-if="mode === 'register'">
            <label class="block text-xs font-semibold text-[#526075] mb-1">Ulangi kata sandi</label>
            <input
              v-model="passwordConfirmation"
              type="password"
              required
              minlength="8"
              class="w-full rounded-xl border border-[#E3E0D6] px-3.5 py-2.5 text-sm focus:border-[#1E3A5F] focus:outline-none"
            />
          </div>

          <button
            type="submit"
            :disabled="loading"
            class="w-full py-3 rounded-xl bg-[#1E3A5F] hover:bg-[#162942] text-white text-sm font-bold transition cursor-pointer disabled:opacity-50"
          >
            {{ loading ? 'Memproses...' : mode === 'login' ? 'Masuk' : 'Daftar & mulai' }}
          </button>
        </form>

        <div v-if="props.googleWebClientId" class="space-y-3 pt-1">
          <div class="flex items-center gap-3 text-xs text-[#526075]">
            <div class="flex-1 h-px bg-[#E3E0D6]" />
            <span>atau</span>
            <div class="flex-1 h-px bg-[#E3E0D6]" />
          </div>
          <div ref="googleBtnEl" class="flex justify-center" />
        </div>
      </div>

      <p class="text-center text-xs text-white/85 px-4">
        Dengan masuk, kamu setuju data dipakai untuk menghitung rencana pagi.
        <a href="/privacy" class="underline font-semibold">Kebijakan Privasi</a> ·
        <a href="/delete-account" class="underline font-semibold">Hapus Akun</a>
      </p>
    </div>
  </div>
</template>
