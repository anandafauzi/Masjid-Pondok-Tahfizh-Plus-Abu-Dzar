import { TIMEZONE } from "@/lib/datetime";

const formatter = new Intl.DateTimeFormat(
  "en-u-ca-islamic-umalqura-nu-latn",
  { month: "numeric", timeZone: TIMEZONE }
);

/** true when the given instant falls in Ramadhan (Islamic month 9) in WIB. */
export function isRamadhan(date: Date = new Date()): boolean {
  const parts = formatter.formatToParts(date);
  return parts.find((part) => part.type === "month")?.value === "9";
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
