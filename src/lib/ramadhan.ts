import { TIMEZONE } from "@/lib/datetime";

const formatter = new Intl.DateTimeFormat(
  "en-u-ca-islamic-umalqura-nu-latn",
  { month: "numeric", timeZone: TIMEZONE }
);

const hijriDayMonthFormatter = new Intl.DateTimeFormat(
  "en-u-ca-islamic-umalqura-nu-latn",
  { day: "numeric", month: "numeric", timeZone: TIMEZONE }
);

const ymdFormatter = new Intl.DateTimeFormat("en-CA", {
  year: "numeric",
  month: "2-digit",
  day: "2-digit",
  timeZone: TIMEZONE,
});

/** Tanggal yyyy-MM-dd di zona waktu Asia/Jakarta. */
export function ymdInTz(date: Date = new Date()): string {
  return ymdFormatter.format(date);
}

/** true when the given instant falls in Ramadhan (Islamic month 9) in WIB. */
export function isRamadhan(date: Date = new Date()): boolean {
  const parts = formatter.formatToParts(date);
  return parts.find((part) => part.type === "month")?.value === "9";
}

export type RamadhanCountdown =
  | { status: "before"; days: number; firstDay: string }
  | { status: "during"; day: number };

/**
 * Hitung mundur Ramadhan berbasis kalender Hijriah Umm al-Qura (WIB).
 * - before: jumlah hari menuju 1 Ramadhan.
 * - during: hari ke-N Ramadhan.
 */
export function getRamadhanCountdown(ms: number): RamadhanCountdown | null {
  try {
    const date = new Date(ms);
    const ymd = ymdInTz(date);
    if (!/^\d{4}-\d{2}-\d{2}$/.test(ymd)) return null;

    if (isRamadhanDate(ymd)) {
      const parts = hijriDayMonthFormatter.formatToParts(date);
      const day = Number(parts.find((p) => p.type === "day")?.value);
      if (!Number.isFinite(day) || day < 1) return null;
      return { status: "during", day };
    }

    const window = findTarawihWindow(ymd, 370);
    if (!window) return null;

    // Hari pertama Ramadhan adalah hari setelah malam Tarawih pertama.
    const firstDay = shiftDate(window.start, 1);
    const todayUtc = new Date(`${ymd}T00:00:00Z`).getTime();
    const firstUtc = new Date(`${firstDay}T00:00:00Z`).getTime();
    const days = Math.round((firstUtc - todayUtc) / 86400000);
    if (days < 0) return null;
    return { status: "before", days, firstDay };
  } catch {
    return null;
  }
}

/** true when a yyyy-MM-dd calendar date falls in Ramadhan in WIB. */
export function isRamadhanDate(ymd: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(ymd)) return false;
  const date = new Date(`${ymd}T12:00:00+07:00`);
  if (Number.isNaN(date.getTime()) || date.toISOString().slice(0, 10) !== ymd) {
    return false;
  }
  return isRamadhan(date);
}

/**
 * true when the evening of `ymd` is a Tarawih night.
 *
 * Dalam kalender Hijriah malam mendahului siang, sehingga malam Tarawih
 * pertama jatuh pada sore hari terakhir Sya'ban, bukan pada tanggal 1
 * Ramadhan. Malam terakhir Tarawih adalah malam sebelum hari terakhir puasa;
 * malam Idul Fitri tidak dihitung karena hari berikutnya bukan Ramadhan.
 */
export function isTarawihNight(ymd: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(ymd)) return false;
  const next = new Date(`${ymd}T00:00:00.000Z`);
  // Tolak tanggal yang "digulung" JavaScript, mis. 2026-02-31 menjadi 3 Maret.
  if (Number.isNaN(next.getTime()) || next.toISOString().slice(0, 10) !== ymd) {
    return false;
  }
  next.setUTCDate(next.getUTCDate() + 1);
  return isRamadhanDate(next.toISOString().slice(0, 10));
}

/** Geser tanggal yyyy-MM-dd sebanyak `days` hari (aritmetika UTC). */
function shiftDate(ymd: string, days: number): string {
  const date = new Date(`${ymd}T00:00:00.000Z`);
  date.setUTCDate(date.getUTCDate() + days);
  return date.toISOString().slice(0, 10);
}

/**
 * Rentang malam Tarawih untuk Ramadhan yang sedang berlangsung atau terdekat.
 *
 * `ymd` boleh tanggal di tengah Ramadhan, malam pertama, atau sebelum
 * Ramadhan (dicari hingga `lookAheadDays` hari ke depan). Mengembalikan null
 * bila tidak ada malam Tarawih dalam rentang pencarian tersebut.
 */
export function findTarawihWindow(
  ymd: string,
  lookAheadDays = 45
): { start: string; end: string } | null {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(ymd)) return null;

  let anchor: string | null = isTarawihNight(ymd) ? ymd : null;
  for (let offset = 1; !anchor && offset <= lookAheadDays; offset += 1) {
    const candidate = shiftDate(ymd, offset);
    if (isTarawihNight(candidate)) anchor = candidate;
  }
  if (!anchor) return null;

  let start = anchor;
  for (let i = 0; i < 60; i += 1) {
    const prev = shiftDate(start, -1);
    if (!isTarawihNight(prev)) break;
    start = prev;
  }

  let end = anchor;
  for (let i = 0; i < 60; i += 1) {
    const next = shiftDate(end, 1);
    if (!isTarawihNight(next)) break;
    end = next;
  }

  return { start, end };
}
