const HIJRI_MONTHS_ID = [
  "Muharram",
  "Safar",
  "Rabiulawal",
  "Rabiulakhir",
  "Jumadilawal",
  "Jumadilakhir",
  "Rajab",
  "Sya'ban",
  "Ramadhan",
  "Syawal",
  "Zulkaidah",
  "Zulhijjah",
] as const;

// Coba Umm al-Qura dulu (sesuai metode yang sudah dipakai), lalu fallback ke
// kalender islamic umum jika engine Intl tidak mengenal umalqura.
const HIJRI_CALENDARS = ["islamic-umalqura", "islamic"] as const;

function parseHijriNumber(value: string | undefined): number {
  if (!value) return NaN;
  // Normalisasi digit Arab/Arab-Ext jika muncul, lalu ambil digit latin.
  const latin = value
    .replace(/[\u0660-\u0669]/g, (d) => String(d.charCodeAt(0) - 0x0660))
    .replace(/[\u06F0-\u06F9]/g, (d) => String(d.charCodeAt(0) - 0x06f0));
  const match = latin.match(/\d+/);
  return match ? Number(match[0]) : NaN;
}

function formatHijriWithCalendar(ms: number, calendar: string): string {
  const fmt = new Intl.DateTimeFormat(`en-u-ca-${calendar}-nu-latn`, {
    day: "numeric",
    month: "numeric",
    year: "numeric",
    timeZone: "Asia/Jakarta",
  });

  const resolved = fmt.resolvedOptions().calendar ?? "";
  if (!resolved.startsWith("islamic")) return "";

  const parts = fmt.formatToParts(new Date(ms));
  const day = parseHijriNumber(parts.find((p) => p.type === "day")?.value);
  // Beberapa engine memakai "month", sebagian lain bisa memberi nilai non-numeric;
  // kita hanya menerima angka bulan 1-12 agar tidak tercampur nama bulan Masehi.
  const month = parseHijriNumber(parts.find((p) => p.type === "month")?.value);
  const yearPart =
    parts.find((p) => p.type === "year") ??
    parts.find((p) => (p.type as string) === "relatedYear");
  const year = parseHijriNumber(yearPart?.value);

  if (
    !Number.isFinite(day) ||
    !Number.isFinite(month) ||
    !Number.isFinite(year) ||
    day < 1 ||
    day > 30 ||
    month < 1 ||
    month > 12 ||
    year < 1
  ) {
    return "";
  }

  const monthName = HIJRI_MONTHS_ID[month - 1];
  if (!monthName) return "";

  return `${day} ${monthName} ${year} H`;
}

/** Format tanggal Hijriah (Umm al-Qura) untuk wilayah Indonesia. */
export function formatHijriDate(ms: number): string {
  try {
    for (const calendar of HIJRI_CALENDARS) {
      const result = formatHijriWithCalendar(ms, calendar);
      if (result) return result;
    }
    return "";
  } catch {
    return "";
  }
}
