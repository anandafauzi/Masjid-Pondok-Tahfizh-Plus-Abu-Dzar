import { PublicShell } from "@/components/public-shell";
import { isAppWebView } from "@/lib/app-mode";
import { EmptyState } from "@/components/ui";
import { ScheduleExportActions } from "@/components/schedule-export-actions";
import { PrintLetterhead, PrintSignatureBlock } from "@/components/print-letterhead";
import {
  getImamSchedulesBetween,
  getImamRollingActive,
  getTarawihSchedulesBetween,
  nextFriday,
} from "@/lib/schedule-data";
import { isTarawihNight } from "@/lib/ramadhan";
import { tarawihImamLabel } from "@/lib/tarawih";
import { getMosqueSettings } from "@/lib/settings";
import { resolveRolling } from "@/lib/rolling";
import {
  addDaysUTC,
  dateOnlyToString,
  formatDateOnlyLong,
  formatDateOnlyShort,
  todayDateOnly,
} from "@/lib/datetime";
import { Users, UserCheck, Mic, CalendarDays, Moon } from "lucide-react";
import { getPrayerArabicName, normalizePrayerName } from "@/utils/constants";

export const dynamic = "force-dynamic";
export const revalidate = 0;

const PRAYERS_LIST = ["Shubuh", "Dzuhur", "Ashar", "Maghrib", "Isya"];

export default async function JadwalImamPage() {
  const appMode = await isAppWebView();
  const today = todayDateOnly();
  const until = addDaysUTC(today, appMode ? 6 : 13);

  const [schedules, rolling, mosque, tarawihRows] = await Promise.all([
    getImamSchedulesBetween(today, until),
    getImamRollingActive(),
    getMosqueSettings(),
    getTarawihSchedulesBetween(today, until),
  ]);

  const tarawihByDate = new Map(
    tarawihRows.map((row) => [dateOnlyToString(row.scheduleDate), row])
  );
  // Tarawih berlangsung pada malam hari, termasuk malam sebelum 1 Ramadhan.
  const tarawihForDate = (key: string) =>
    isTarawihNight(key) ? (tarawihByDate.get(key) ?? null) : null;
  const hasTarawihDates = [...tarawihByDate.keys()].some((key) =>
    isTarawihNight(key)
  );

  const grouped = new Map<string, typeof schedules>();
  for (const schedule of schedules) {
    const key = dateOnlyToString(schedule.scheduleDate);
    const list = grouped.get(key) ?? [];
    list.push(schedule);
    grouped.set(key, list);
  }

  const friday = nextFriday(today);
  const rollingImam = resolveRolling(
    rolling.map((r) => ({
      id: r.id,
      imamName: r.imamName,
      sequenceNumber: r.sequenceNumber,
      effectiveFrom: r.effectiveFrom,
      effectiveUntil: r.effectiveUntil,
      isActive: r.isActive,
      createdAt: r.createdAt,
    })),
    friday
  );

  // Sertakan tanggal yang hanya memiliki jadwal Tarawih agar tidak hilang.
  const tarawihDateKeys = [...tarawihByDate.keys()].filter((key) =>
    isTarawihNight(key)
  );
  const dates = Array.from(new Set([...grouped.keys(), ...tarawihDateKeys])).sort();
  const todayKey = dateOnlyToString(today);
  const todayTarawih = tarawihForDate(todayKey);

  // Serialized data for interactive client buttons
  const serializedSchedules = schedules.map((s) => ({
    id: s.id,
    scheduleDate: dateOnlyToString(s.scheduleDate),
    prayerName: s.prayerName,
    imamName: s.imamName,
    muadzinName: s.muadzinName,
    notes: s.notes,
  }));

  const periodText = dates.length > 0
    ? `${formatDateOnlyLong(new Date(dates[0] + "T00:00:00Z"))} s.d. ${formatDateOnlyLong(new Date(dates[dates.length - 1] + "T00:00:00Z"))}`
    : appMode
      ? "7 Hari Ke Depan"
      : "14 Hari Ke Depan";

  return (
    <PublicShell
      mosque={{
        name: mosque.mosqueName,
        logoUrl: mosque.logoUrl,
        address: mosque.address,
        mapUrl: mosque.mapUrl,
      }}
      appMode={appMode}
    >
      {/* ========================================================
          PRINT ONLY VIEW (Formatted for Standard A4 Poster Print)
          ======================================================== */}
      <div className="hidden print:block text-black">
        <PrintLetterhead
          title="JADWAL PENUGASAN IMAM & MUADZIN SHALAT FARDHU"
          subtitle={`Masjid Pondok Tahfizh Plus Abu Dzar • Periode: ${periodText}`}
          mosqueName={mosque.mosqueName}
          mosqueAddress={mosque.address}
        />

        {rollingImam && (
          <div className="mb-3 p-2 bg-amber-50 border border-black rounded text-[9pt] flex items-center justify-between">
            <span>
              <b>Imam Shubuh Jumat Pekan Ini:</b> {rollingImam.name} ({formatDateOnlyLong(friday)})
            </span>
            <span className="font-mono text-[8pt]">
              Rotasi {rollingImam.index + 1} dari {rollingImam.total}
            </span>
          </div>
        )}

        {/* High-Contrast Print Table */}
        <table className="print-table w-full border-collapse border border-black text-black">
          <thead>
            <tr className="bg-slate-200">
              <th className="border border-black p-1.5 text-center text-[9pt] w-28">Hari &amp; Tanggal</th>
              <th className="border border-black p-1.5 text-center text-[9pt]">Shubuh</th>
              <th className="border border-black p-1.5 text-center text-[9pt]">Dzuhur</th>
              <th className="border border-black p-1.5 text-center text-[9pt]">Ashar</th>
              <th className="border border-black p-1.5 text-center text-[9pt]">Maghrib</th>
              <th className="border border-black p-1.5 text-center text-[9pt]">Isya</th>
              {hasTarawihDates && (
                <th className="border border-black p-1.5 text-center text-[9pt]">Tarawih</th>
              )}
            </tr>
          </thead>
          <tbody>
            {dates.map((key) => {
              const list = grouped.get(key) ?? [];
              const dateObj = new Date(key + "T00:00:00.000Z");
              const isFriday = dateObj.getUTCDay() === 5;

              return (
                <tr key={key} className={`print-avoid-break ${isFriday ? "bg-amber-50/50" : ""}`}>
                  <td className="border border-black p-1 text-[8.5pt] font-semibold text-center align-middle">
                    <div>{formatDateOnlyShort(dateObj)}</div>
                    {isFriday && (
                      <span className="text-[7pt] text-amber-900 font-bold uppercase tracking-wider block">
                        Jumat Mubarok
                      </span>
                    )}
                  </td>
                  {PRAYERS_LIST.map((pName) => {
                    const item = list.find((s) => normalizePrayerName(s.prayerName) === pName);
                    return (
                      <td key={pName} className="border border-black p-1 text-[8pt] align-top">
                        <div className="font-bold text-black">{item?.imamName || "-"}</div>
                        <div className="text-[7.5pt] text-slate-700">Mzd: {item?.muadzinName || "-"}</div>
                      </td>
                    );
                  })}
                  {hasTarawihDates && (
                    <td className="border border-black p-1 text-[8pt] align-top">
                      <div className="font-bold text-black">
                        {(() => {
                          const tarawih = tarawihForDate(key);
                          return tarawih
                            ? tarawihImamLabel(tarawih.imamName, tarawih.imamName2)
                            : "-";
                        })()}
                      </div>
                    </td>
                  )}
                </tr>
              );
            })}
          </tbody>
        </table>

        {/* Operating Notes for Duty Officers */}
        <div className="mt-4 p-2.5 border border-black rounded text-[8pt] text-black leading-snug bg-slate-50 print-avoid-break">
          <p className="font-bold uppercase tracking-wider text-[8.5pt] mb-1">
            Tata Tertib &amp; Panduan Petugas Ibadah DKM:
          </p>
          <ol className="list-decimal pl-4 space-y-0.5">
            <li>Para Imam &amp; Muadzin diharapkan hadir di masjid minimal <b>15 menit sebelum waktu adzan</b> berkumandang.</li>
            <li>Muadzin mengumandangkan adzan tepat waktu sesuai jadwal digital shalat masjid dan memastikan mikrofon siap.</li>
            <li>Iqamah dikumandangkan sesuai durasi jeda yang telah ditetapkan DKM (10-15 menit setelah adzan).</li>
            <li>Bagi asatidzah/petugas yang berhalangan hadir karena uzur syar&apos;i, wajib memberitahukan Koordinator Ibadah maksimal H-1.</li>
          </ol>
        </div>

        <PrintSignatureBlock />
      </div>

      {/* ========================================================
          WEB SCREEN VIEW (Clean Minimalist Modern UI)
          ======================================================== */}
      <div className="print:hidden">
        {/* Page Header */}
        <div className="mb-8 rounded-3xl border border-slate-200/80 bg-white p-6 text-slate-800 shadow-sm sm:p-8">
          <div className="flex flex-col lg:flex-row lg:items-center justify-between gap-6">
            <div>
              <div className="inline-flex items-center gap-2 rounded-full bg-[#f4f7f5] px-3.5 py-1 text-xs font-semibold text-[#466553] border border-[#d2dfd6] mb-3">
                <Users className="h-3.5 w-3.5 text-[#557a64]" />
                <span>Petugas Ibadah Shalat Fardhu</span>
              </div>
              <h1 className="text-3xl font-black tracking-tight text-slate-900 sm:text-4xl">
                Jadwal Imam &amp; Muadzin
              </h1>
              <p className="mt-2 text-xs text-slate-500 sm:text-sm max-w-2xl">
                Jadwal penugasan para asatidzah dan santri tahfizh untuk memimpin shalat 5 waktu di {mosque.mosqueName}.
              </p>
            </div>

            {/* Actions: Export PDF & WhatsApp Share */}
            <div className="flex flex-col sm:flex-row items-start sm:items-center gap-3">
              <ScheduleExportActions
                type="imam"
                mosqueName={mosque.mosqueName}
                schedules={serializedSchedules}
                rollingImamName={rollingImam?.name}
              />
            </div>
          </div>
        </div>

        {/* Imam Shubuh Jumat Spotlight */}
        {rollingImam && (
          <section className="mb-8 rounded-2xl border border-[#d2dfd6] bg-[#fbfdfc] p-6 shadow-sm">
            <div className="flex items-center justify-between">
              <span className="inline-flex items-center gap-1.5 rounded-full bg-[#f4f7f5] px-3 py-1 text-xs font-bold uppercase tracking-wider text-[#395243] border border-[#d2dfd6]">
                <CalendarDays className="h-3 w-3 text-[#557a64]" />
                Imam Shubuh Jumat Pekan Ini
              </span>
              <span className="text-xs font-semibold text-slate-500">
                Rotasi {rollingImam.index + 1} dari {rollingImam.total}
              </span>
            </div>

            <div className="mt-3">
              <h2 className="text-2xl font-bold text-slate-900">
                {rollingImam.name}
              </h2>
              <p className="mt-1 text-xs text-slate-500">
                Bertugas memimpin shalat Shubuh berjamaah pada {formatDateOnlyLong(friday)}
              </p>
            </div>
          </section>
        )}

        {/* Imam Tarawih Malam Ini (malam Ramadhan) */}
        {todayTarawih && (
          <section className="mb-8 rounded-2xl border border-emerald-200 bg-emerald-50/70 p-6 shadow-sm">
            <div className="flex items-center justify-between">
              <span className="inline-flex items-center gap-1.5 rounded-full bg-white px-3 py-1 text-xs font-bold uppercase tracking-wider text-emerald-800 border border-emerald-200">
                <Moon className="h-3 w-3 text-emerald-600" />
                Imam Tarawih Malam Ini
              </span>
              <span className="text-xs font-semibold text-emerald-800/80">
                Ramadhan
              </span>
            </div>
            <div className="mt-3">
              <h2 className="text-2xl font-bold text-slate-900">
                {tarawihImamLabel(todayTarawih.imamName, todayTarawih.imamName2)}
              </h2>
              {todayTarawih.notes && (
                <p className="mt-1 text-xs text-emerald-900/80">
                  {todayTarawih.notes}
                </p>
              )}
            </div>
          </section>
        )}

        {/* Schedule Lists */}
        {dates.length === 0 ? (
          <EmptyState message="Belum ada data penugasan imam & muadzin maupun Tarawih pada sistem." />
        ) : (
          <div className="space-y-6">
            {dates.map((key) => {
              const list = grouped.get(key) ?? [];
              const hasTarawih = Boolean(tarawihForDate(key));
              const isToday = key === todayKey;
              const dateObj = new Date(key + "T00:00:00.000Z");

              return (
                <section
                  key={key}
                  className={`overflow-hidden rounded-2xl border bg-white shadow-sm transition-all ${
                    isToday
                      ? "border-[#557a64] ring-2 ring-[#557a64]/15 shadow-md"
                      : "border-slate-200/80"
                  }`}
                >
                  <div
                    className={`px-6 py-3.5 flex items-center justify-between border-b ${
                      isToday
                        ? "bg-[#466553] text-white border-[#395243]"
                        : "bg-[#f8faf9] text-slate-800 border-slate-100"
                    }`}
                  >
                    <div className="flex items-center gap-3">
                      <h3 className="font-bold text-sm sm:text-base">
                        {formatDateOnlyLong(dateObj)}
                      </h3>
                      {isToday && (
                        <span className="rounded-full bg-white px-2.5 py-0.5 text-[10px] font-bold text-[#395243] uppercase shadow-sm">
                          Hari Ini
                        </span>
                      )}
                    </div>
                    <span className="text-xs opacity-80">
                      {list.length + (hasTarawih ? 1 : 0)} Waktu Terjadwal
                    </span>
                  </div>

                  <div className="overflow-x-auto">
                    <table className="w-full text-left text-sm min-w-[500px]">
                      <thead className="bg-[#fcfdfc] text-xs font-semibold text-slate-500 border-b border-slate-100">
                        <tr>
                          <th className="px-6 py-3">Waktu Shalat</th>
                          <th className="px-6 py-3">Imam</th>
                          <th className="px-6 py-3">Muadzin</th>
                        </tr>
                      </thead>
                      <tbody className="divide-y divide-slate-100">
                        {list.map((s) => (
                          <tr
                            key={s.id}
                            className="hover:bg-[#fbfdfc] transition-colors"
                          >
                            <td className="px-6 py-3.5 font-bold text-slate-900 flex items-center gap-2">
                              <span className="font-arabic text-xs text-[#557a64]">
                                {getPrayerArabicName(s.prayerName)}
                              </span>
                              <span>{normalizePrayerName(s.prayerName)}</span>
                            </td>
                            <td className="px-6 py-3.5 text-slate-800 font-medium">
                              <div className="flex items-center gap-1.5">
                                <UserCheck className="h-4 w-4 text-[#557a64]" />
                                <span>{s.imamName}</span>
                              </div>
                            </td>
                            <td className="px-6 py-3.5 text-slate-500">
                              <div className="flex items-center gap-1.5">
                                <Mic className="h-3.5 w-3.5 text-slate-400" />
                                <span>{s.muadzinName}</span>
                              </div>
                            </td>
                          </tr>
                        ))}
                        {(() => {
                          const tarawih = tarawihForDate(key);
                          if (!tarawih) return null;
                          return (
                            <tr className="bg-emerald-50/70">
                              <td className="px-6 py-3.5 font-bold text-emerald-900 flex items-center gap-2">
                                <span className="font-arabic text-xs text-emerald-600">
                                  التراويح
                                </span>
                                <span>Tarawih</span>
                              </td>
                              <td className="px-6 py-3.5 text-slate-800 font-medium">
                                <div className="flex items-center gap-1.5">
                                  <UserCheck className="h-4 w-4 text-emerald-600" />
                                  <span>
                                    {tarawihImamLabel(
                                      tarawih.imamName,
                                      tarawih.imamName2
                                    )}
                                  </span>
                                </div>
                              </td>
                              <td className="px-6 py-3.5 text-slate-500">
                                <div className="flex items-center gap-1.5">
                                  <Mic className="h-3.5 w-3.5 text-slate-400" />
                                  <span>-</span>
                                </div>
                              </td>
                            </tr>
                          );
                        })()}
                      </tbody>
                    </table>
                  </div>
                </section>
              );
            })}
          </div>
        )}
      </div>
    </PublicShell>
  );
}
