export type TimeFormatPref = 'system' | '24h' | '12h';

const PREF_KEY = 'campusmart_time_format';

export function getTimeFormatPref(): TimeFormatPref {
  if (typeof window === 'undefined') return 'system';
  const raw = window.localStorage.getItem(PREF_KEY);
  if (raw === '24h' || raw === '12h' || raw === 'system') return raw;
  return 'system';
}

export function setTimeFormatPref(pref: TimeFormatPref): void {
  if (typeof window !== 'undefined') {
    window.localStorage.setItem(PREF_KEY, pref);
  }
}

export function resolveUse24Hour(pref: TimeFormatPref = getTimeFormatPref()): boolean {
  if (pref === '24h') return true;
  if (pref === '12h') return false;
  try {
    const resolved = new Intl.DateTimeFormat(undefined, { hour: 'numeric' }).resolvedOptions();
    return resolved.hourCycle === 'h23' || resolved.hourCycle === 'h24' || !resolved.hour12;
  } catch {
    return true;
  }
}

export function formatClock(hhmmOrIso: string, pref: TimeFormatPref = getTimeFormatPref()): string {
  const hm = hhmmOrIso.includes('T') ? hhmmOrIso.split('T')[1].slice(0, 5) : hhmmOrIso.slice(0, 5);
  const [hStr, mStr] = hm.split(':');
  const h = Number(hStr);
  const m = Number(mStr);
  if (Number.isNaN(h) || Number.isNaN(m)) return hm;
  if (resolveUse24Hour(pref)) {
    return `${String(h).padStart(2, '0')}:${String(m).padStart(2, '0')}`;
  }
  const suffix = h >= 12 ? 'PM' : 'AM';
  const h12 = h % 12 === 0 ? 12 : h % 12;
  return `${h12}:${String(m).padStart(2, '0')} ${suffix}`;
}

export function timezoneShort(tz: string): string {
  if (tz === 'Asia/Makassar') return 'WITA';
  if (tz === 'Asia/Jayapura') return 'WIT';
  return 'WIB';
}

export const ISO_DAYS: { iso: number; short: string; full: string }[] = [
  { iso: 1, short: 'Sen', full: 'Senin' },
  { iso: 2, short: 'Sel', full: 'Selasa' },
  { iso: 3, short: 'Rab', full: 'Rabu' },
  { iso: 4, short: 'Kam', full: 'Kamis' },
  { iso: 5, short: 'Jum', full: 'Jumat' },
  { iso: 6, short: 'Sab', full: 'Sabtu' },
  { iso: 7, short: 'Min', full: 'Minggu' },
];

export function dayName(iso: number): string {
  return ISO_DAYS.find((d) => d.iso === iso)?.full ?? 'Hari';
}

export function formatDistance(meters: number): string {
  if (meters < 1000) return `${Math.round(meters)} m`;
  return `${(meters / 1000).toFixed(1)} km`;
}

export function formatDuration(seconds: number): string {
  const totalMin = Math.max(1, Math.round(seconds / 60));
  const h = Math.floor(totalMin / 60);
  const m = totalMin % 60;
  if (h > 0 && m > 0) return `${h} j ${m} mnt`;
  if (h > 0) return `${h} j`;
  return `${totalMin} mnt`;
}

export function formatWakeDelta(delayMinutes: number): string {
  if (delayMinutes === 0) return 'Tepat waktu';
  if (delayMinutes < 0) return `${Math.abs(delayMinutes)} mnt lebih awal`;
  return `Telat ${delayMinutes} mnt`;
}

export function transportLabel(key: string): string {
  const map: Record<string, string> = {
    motorcycle: 'Motor',
    car: 'Mobil',
    bicycle: 'Sepeda',
    walking: 'Jalan kaki',
    walk: 'Jalan kaki',
    public_transport: 'Transportasi umum',
    ojol: 'Ojol',
    krl: 'KRL / Kereta',
  };
  return map[key] ?? key;
}
