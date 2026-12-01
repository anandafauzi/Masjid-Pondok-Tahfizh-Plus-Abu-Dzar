"use client";

import { MonitorPlay, Moon } from "lucide-react";
import { isTarawihNight } from "@/lib/ramadhan";
import { tarawihImamLabel } from "@/lib/tarawih";

interface TarawihTvPreviewProps {
  mosqueName: string;
  /** yyyy-MM-dd, tanggal malam berlangsungnya Tarawih. */
  date: string;
  imamName: string;
  imamName2?: string | null;
  notes?: string | null;
}

const dateFormatter = new Intl.DateTimeFormat("id-ID", {
  weekday: "long",
  day: "numeric",
  month: "long",
  year: "numeric",
  timeZone: "UTC",
});

function formatNightDate(ymd: string): string {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(ymd)) return "";
  const date = new Date(`${ymd}T00:00:00.000Z`);
  if (Number.isNaN(date.getTime())) return "";
  return dateFormatter.format(date);
}

const STATUS_STYLES = {
  live: "border-emerald-300 bg-emerald-50 text-emerald-800",
  draft: "border-amber-300 bg-amber-50 text-amber-800",
  off: "border-slate-300 bg-slate-100 text-slate-600",
} as const;

/**
 * Pratinjau slide "Imam Tarawih" seperti yang tampil di layar TV.
 *
 * Tampilan sengaja disederhanakan dan diskalakan memakai satuan container
 * (`cqw`) agar proporsional di panel admin. Markup aslinya ada di
 * `src/app/tv/TvDisplay.tsx` (slide 6); perbarui keduanya bila desain TV
 * berubah.
 */
export function TarawihTvPreview({
  mosqueName,
  date,
  imamName,
  imamName2,
  notes,
}: TarawihTvPreviewProps) {
  const tarawihNight = isTarawihNight(date);
  const hasImam = imamName.trim().length > 0;
  const hasSecondImam = Boolean(imamName2?.trim());
  const nightLabel = formatNightDate(date);

  const status = !tarawihNight
    ? { tone: "off" as const, label: "Tidak tampil di TV" }
    : !hasImam
      ? { tone: "draft" as const, label: "Nama imam belum diisi" }
      : { tone: "live" as const, label: "Tampil di TV malam itu" };

  return (
    <div className="rounded-2xl border border-[#ded5c4] bg-[#fbf9f4] p-3 sm:p-4">
      <div className="mb-2.5 flex flex-wrap items-start justify-between gap-2">
        <div className="min-w-0">
          <p className="flex items-center gap-1.5 text-[11px] font-bold uppercase tracking-wider text-[#2d946e]">
            <MonitorPlay className="h-3.5 w-3.5" />
            Pratinjau Layar TV
          </p>
          {nightLabel && (
            <p className="mt-0.5 text-[11px] text-[#5c6e63]">
              Malam {nightLabel}
            </p>
          )}
        </div>
        <span
          className={`inline-flex shrink-0 items-center rounded-full border px-2.5 py-0.5 text-[10px] font-bold ${STATUS_STYLES[status.tone]}`}
        >
          {status.label}
        </span>
      </div>

      <div
        className={`relative w-full overflow-hidden rounded-xl border-2 border-emerald-500/40 bg-gradient-to-br from-[#0c1a13] via-[#0a2a1d] to-[#04120b] shadow-lg sm:rounded-2xl ${
          tarawihNight ? "" : "opacity-70"
        }`}
        style={{ aspectRatio: "16 / 9", containerType: "inline-size" }}
        aria-label="Pratinjau slide Imam Tarawih di layar TV"
        role="img"
      >
        <div
          className="pointer-events-none absolute inset-0"
          style={{
            backgroundImage:
              "radial-gradient(circle at center, rgba(52,211,153,0.12), transparent 70%)",
          }}
        />
        <div className="absolute inset-0 flex flex-col items-center justify-between p-[4%] text-center text-white">
          <div
            className="relative z-10 flex items-center gap-[0.55em] rounded-full border border-emerald-300/40 bg-emerald-400/15 px-[1em] py-[0.25em] text-emerald-200"
            style={{ fontSize: "clamp(8px, 1.5cqw, 18px)" }}
          >
            <Moon className="h-[1em] w-[1em]" />
            <span className="font-bold uppercase tracking-widest">
              Imam Tarawih Malam Ini
            </span>
          </div>

          <div className="relative z-10 flex min-h-0 flex-1 flex-col items-center justify-center overflow-hidden px-[4%]">
            <div
              className="font-arabic font-bold leading-relaxed text-[#eddcb2]"
              style={{ fontSize: "clamp(18px, 4.6cqw, 62px)" }}
            >
              التراويح
            </div>
            {hasImam ? (
              <p
                className="mt-[0.35em] max-w-full font-black tracking-tight break-words text-white"
                style={{
                  fontSize: hasSecondImam
                    ? "clamp(13px, 3.2cqw, 44px)"
                    : "clamp(16px, 4.4cqw, 56px)",
                }}
              >
                {tarawihImamLabel(imamName, imamName2)}
              </p>
            ) : (
              <p
                className="mt-[0.5em] font-semibold italic text-emerald-200/60"
                style={{ fontSize: "clamp(10px, 2.1cqw, 26px)" }}
              >
                Nama imam belum dipilih
              </p>
            )}
            {notes?.trim() ? (
              <p
                className="mt-[0.6em] max-w-[80%] font-medium text-[#b8d4c5]"
                style={{ fontSize: "clamp(9px, 1.7cqw, 20px)" }}
              >
                {notes}
              </p>
            ) : null}
          </div>

          <div
            className="relative z-10 flex w-full shrink-0 items-center justify-between gap-2 border-t border-white/10 px-[1%] pt-[1.5%] text-[#8ca898]"
            style={{ fontSize: "clamp(7px, 1.15cqw, 14px)" }}
          >
            <span className="truncate">{mosqueName}</span>
            <span className="shrink-0 font-semibold text-emerald-300">
              Ramadhan Kareem
            </span>
          </div>
        </div>
      </div>

      <p className="mt-2 text-[11px] leading-relaxed text-[#5c6e63]">
        {tarawihNight
          ? "Pratinjau mengikuti isian formulir di atas, termasuk yang belum disimpan."
          : "Tanggal ini bukan malam Tarawih menurut kalender Hijriah Umm al-Qura. Malam pertama Tarawih adalah malam sebelum 1 Ramadhan, jadi slide ini tidak akan tampil di TV pada tanggal tersebut."}
      </p>
    </div>
  );
}
