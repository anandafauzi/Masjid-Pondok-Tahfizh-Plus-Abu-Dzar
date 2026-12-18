"use client";

import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import type { TvData } from "@/lib/public-data";
import { isPlaceholderSpeaker, kajianTypeLabel } from "@/lib/kajian-type";
import { tarawihImamLabel } from "@/lib/tarawih";
import { getPrayerMethodLabel } from "@/lib/prayer-times";
import { dateOnlyToString, todayDateOnly } from "@/lib/datetime";
import type { WeatherInfo } from "@/lib/weather";
import {
  isPrayerName,
  normalizePrayerName,
  prayerSlotOf,
  PRAYER_NAMES_ARABIC,
} from "@/utils/constants";
import {
  playCountdownBeep,
  playIqamahChime,
  unlockTvAudio,
} from "@/lib/tv-audio";
import { normalizeShalatScreenDurationMinutes } from "@/lib/tv-display-settings";
import { formatHijriDate } from "@/lib/hijri";
import { getRamadhanCountdown } from "@/lib/ramadhan";
import {
  Clock,
  WifiOff,
  BookOpen,
  CalendarOff,
  Users,
  Maximize2,
  Minimize2,
  Moon,
  Volume2,
  VolumeX,
} from "lucide-react";

const WEATHER_REFRESH_MS = 5 * 60 * 1000;

function clockString(ms: number, includeSeconds = true) {
  return new Intl.DateTimeFormat("id-ID", {
    hour: "2-digit",
    minute: "2-digit",
    ...(includeSeconds ? { second: "2-digit" } : {}),
    timeZone: "Asia/Jakarta",
  }).format(new Date(ms));
}

function dateString(ms: number) {
  return new Intl.DateTimeFormat("id-ID", {
    weekday: "long",
    day: "numeric",
    month: "long",
    year: "numeric",
    timeZone: "Asia/Jakarta",
  }).format(new Date(ms));
}

function hijriString(ms: number) {
  return formatHijriDate(ms);
}

function countdown(targetMs: number, nowMs: number) {
  const total = Math.max(0, Math.floor((targetMs - nowMs) / 1000));
  const h = Math.floor(total / 3600);
  const m = Math.floor((total % 3600) / 60);
  const s = total % 60;
  const pad = (n: number) => String(n).padStart(2, "0");
  return h > 0 ? `${pad(h)}:${pad(m)}:${pad(s)}` : `${pad(m)}:${pad(s)}`;
}

const PRAYER_LIST = [
  { key: "imsak", label: "Imsak", ar: "الإمساك" },
  { key: "fajr", label: "Shubuh", ar: "الفجر" },
  { key: "sunrise", label: "Terbit", ar: "الشروق" },
  { key: "dhuhr", label: "Dzuhur", ar: "الظهر" },
  { key: "asr", label: "Ashar", ar: "العصر" },
  { key: "maghrib", label: "Maghrib", ar: "المغرب" },
  { key: "isha", label: "Isya", ar: "العشاء" },
] as const;

const ROSTER_PRAYER_KEYS = ["fajr", "dhuhr", "asr", "maghrib", "isha"] as const;

/** Singkatan Arab diambil dari nama yang sama dengan slide waktu shalat. */
function shortArabicPrayerName(fullName: string) {
  return fullName.replace(/^ال/, "");
}

function cleanKhatibName(name?: string | null): string {
  if (!name) return "Belum Ditentukan";
  return (
    name
      .replace(/^(?:urutan\s*)?#\s*\d+\s*[-:–—]*\s*/i, "")
      .replace(/\s*\(?(?:urutan\s*)?#\s*\d+\)?$/i, "")
      .trim() || "Belum Ditentukan"
  );
}

export function TvDisplay({
  initialData = null,
  previewMode = false,
}: {
  initialData?: TvData | null;
  /** Dipakai halaman pratinjau admin: data tidak di-refetch dari server. */
  previewMode?: boolean;
}) {
  const [data, setData] = useState<TvData | null>(initialData);
  const [offset, setOffset] = useState(0);
  // Nilai awal clock memakai waktu server agar render SSR dan hidrasi klien
  // identik (mencegah hydration mismatch), lalu di-update tiap detik.
  const [now, setNow] = useState(() =>
    initialData ? new Date(initialData.serverTime).getTime() : Date.now()
  );
  const [slide, setSlide] = useState(0);
  const [adviceIndex, setAdviceIndex] = useState(0);
  const [connected, setConnected] = useState(true);
  const [loadFailed, setLoadFailed] = useState(false);
  const [audioUnlocked, setAudioUnlocked] = useState(false);
  const [weather, setWeather] = useState<WeatherInfo | null>(null);

  // TV Controls & Wake Lock State
  const [wakeLockActive, setWakeLockActive] = useState(false);
  const [isFullscreen, setIsFullscreen] = useState(false);
  const [isMouseIdle, setIsMouseIdle] = useState(false);
  const [audioMuted, setAudioMuted] = useState(false);

  // Audio Beep Tracker Refs
  const lastBeepSecRef = useRef<number | null>(null);
  const lastChimeKeyRef = useRef<string | null>(null);
  const requestSeqRef = useRef(0);
  const abortRef = useRef<AbortController | null>(null);
  const failedLoadsRef = useRef(0);
  // Nasihat berganti satu per satu setiap kali slide 4 diputar ulang.
  const adviceVisitRef = useRef(0);
  const adviceLengthRef = useRef(0);

  const load = useCallback(async () => {
    // Polling dan perubahan visibility bisa tumpang tindih. Batalkan request
    // lama dan abaikan responsnya agar tidak menimpa state yang lebih baru.
    abortRef.current?.abort();
    const controller = new AbortController();
    abortRef.current = controller;
    const seq = ++requestSeqRef.current;
    const timeout = setTimeout(() => controller.abort(), 15000);
    try {
      const res = await fetch("/api/public/tv-data", {
        cache: "no-store",
        signal: controller.signal,
      });
      if (!res.ok) throw new Error("bad status");
      const d = (await res.json()) as TvData;
      if (seq !== requestSeqRef.current) return;
      setData((prev) => {
        let nextData = d;
        // Jangan timpa data petugas yang valid dengan array kosong bila
        // terjadi kegagalan query sementara di server.
        if (
          prev?.imamToday &&
          prev.imamToday.length > 0 &&
          (!d.imamToday || d.imamToday.length === 0) &&
          prev.today === d.today
        ) {
          nextData = { ...nextData, imamToday: prev.imamToday };
        }
        if (
          prev?.imamTomorrowSubuh &&
          !d.imamTomorrowSubuh &&
          prev.today === d.today
        ) {
          nextData = {
            ...nextData,
            imamTomorrowSubuh: prev.imamTomorrowSubuh,
          };
        }
        if (
          prev?.imamTomorrow &&
          prev.imamTomorrow.length > 0 &&
          (!d.imamTomorrow || d.imamTomorrow.length === 0) &&
          prev.today === d.today
        ) {
          nextData = { ...nextData, imamTomorrow: prev.imamTomorrow };
        }
        try {
          localStorage.setItem("masjid_tv_cached_data", JSON.stringify(nextData));
        } catch {
          // ignore
        }
        return nextData;
      });
      setOffset(new Date(d.serverTime).getTime() - Date.now());
      setConnected(true);
      failedLoadsRef.current = 0;
      setLoadFailed(false);
    } catch {
      if (seq !== requestSeqRef.current) return;
      failedLoadsRef.current += 1;
      setConnected(false);
      if (failedLoadsRef.current >= 3) setLoadFailed(true);
    } finally {
      clearTimeout(timeout);
    }
  }, []);

  useEffect(() => {
    if (initialData) {
      // Halaman pratinjau mengirim data baru tiap kali fase/form diubah.
      // Tanpa sinkronisasi ini, TvDisplay tetap memakai data render pertama.
      setData(initialData);
      setOffset(new Date(initialData.serverTime).getTime() - Date.now());
    } else {
      // Fallback offline hanya dipakai bila data masih tanggal hari ini.
      try {
        const cached = localStorage.getItem("masjid_tv_cached_data");
        if (cached) {
          const parsed = JSON.parse(cached) as TvData;
          if (
            parsed &&
            parsed.prayerTimes &&
            parsed.today === dateOnlyToString(todayDateOnly())
          ) {
            setData(parsed);
          } else {
            localStorage.removeItem("masjid_tv_cached_data");
          }
        }
      } catch {
        // Non-fatal
      }
    }

    if (previewMode) return;

    load();

    // Data publik jarang berubah. Polling 60 detik + berhenti saat tab
    // tersembunyi membuat TV jauh lebih ringan.
    const poll = setInterval(() => {
      if (typeof document !== "undefined" && document.visibilityState === "hidden") {
        return;
      }
      load();
    }, 60000);

    const handleVisibility = () => {
      if (document.visibilityState === "visible") load();
    };
    document.addEventListener("visibilitychange", handleVisibility);

    return () => {
      abortRef.current?.abort();
      clearInterval(poll);
      document.removeEventListener("visibilitychange", handleVisibility);
    };
  }, [load, initialData, previewMode]);

  useEffect(() => {
    const clock = setInterval(() => setNow(Date.now()), 1000);
    return () => clearInterval(clock);
  }, []);

  // Weather fetch: refresh tiap 5 menit. Response gagal diabaikan supaya
  // pembacaan terakhir yang valid tetap tampil, bukan angka rekaan.
  useEffect(() => {
    let active = true;
    const controller = new AbortController();

    const fetchWeather = async () => {
      try {
        const res = await fetch("/api/public/weather", {
          cache: "no-store",
          signal: controller.signal,
        });
        if (!res.ok) return;

        const w: WeatherInfo = await res.json();
        if (active && typeof w?.temperature === "number") setWeather(w);
      } catch {
        // Non-fatal: pertahankan data cuaca terakhir yang valid.
      }
    };

    fetchWeather();
    const wTimer = setInterval(fetchWeather, WEATHER_REFRESH_MS);
    return () => {
      active = false;
      controller.abort();
      clearInterval(wTimer);
    };
  }, []);

  // 1. Screen Wake Lock API (Anti-Sleep TV Display)
  useEffect(() => {
    if (previewMode) return;
    // eslint-disable-next-line @typescript-eslint/no-explicit-any
    let wakeLockSentinel: any = null;

    const requestLock = async () => {
      if (typeof window === "undefined" || !("wakeLock" in navigator)) return;
      // Visibility bisa berubah berulang kali; jangan menumpuk sentinel.
      if (wakeLockSentinel) return;
      try {
        // eslint-disable-next-line @typescript-eslint/no-explicit-any
        wakeLockSentinel = await (navigator as any).wakeLock.request("screen");
        setWakeLockActive(true);
        wakeLockSentinel.addEventListener("release", () => {
          wakeLockSentinel = null;
          setWakeLockActive(false);
        });
      } catch {
        setWakeLockActive(false);
      }
    };

    requestLock();

    const handleVisibility = () => {
      if (document.visibilityState === "visible") {
        requestLock();
      }
    };

    document.addEventListener("visibilitychange", handleVisibility);
    return () => {
      document.removeEventListener("visibilitychange", handleVisibility);
      if (wakeLockSentinel) {
        wakeLockSentinel.release().catch(() => { });
      }
    };
  }, [previewMode]);

  // 2. Mouse Idle Detection & Fullscreen Listener
  useEffect(() => {
    let idleTimer: NodeJS.Timeout;

    const handleActivity = (event: Event) => {
      unlockTvAudio();
      // mousemove bukan "user activation" di browser; klik/sentuh/new keyboard baru menjamin
      // AudioContext boleh di-resume.
      if (event.type !== "mousemove") setAudioUnlocked(true);
      setIsMouseIdle(false);
      clearTimeout(idleTimer);
      idleTimer = setTimeout(() => {
        setIsMouseIdle(true);
      }, 4000);
    };

    window.addEventListener("mousemove", handleActivity);
    window.addEventListener("touchstart", handleActivity, { passive: true });
    window.addEventListener("click", handleActivity);
    idleTimer = setTimeout(() => setIsMouseIdle(true), 4000);

    const handleFullscreenChange = () => {
      setIsFullscreen(Boolean(document.fullscreenElement));
    };
    document.addEventListener("fullscreenchange", handleFullscreenChange);

    return () => {
      window.removeEventListener("mousemove", handleActivity);
      window.removeEventListener("touchstart", handleActivity);
      window.removeEventListener("click", handleActivity);
      document.removeEventListener("fullscreenchange", handleFullscreenChange);
      clearTimeout(idleTimer);
    };
  }, []);

  const toggleFullscreen = () => {
    unlockTvAudio();
    if (!document.fullscreenElement) {
      document.documentElement.requestFullscreen().catch(() => { });
    } else {
      document.exitFullscreen().catch(() => { });
    }
  };

  const serverNow = now + offset;
  const ramadhanCountdown = getRamadhanCountdown(serverNow);
  const ramadhanLabel = ramadhanCountdown
    ? ramadhanCountdown.status === "during"
      ? `Hari ke-${ramadhanCountdown.day} Ramadhan`
      : ramadhanCountdown.days === 0
        ? "Ramadhan dimulai hari ini"
        : `${ramadhanCountdown.days} hari menuju Ramadhan`
    : null;

  const isFriday = useMemo(() => {
    if (!data) return false;
    if (typeof data.isFriday === "boolean") return data.isFriday;
    return data.today === data.jumat?.fridayDate;
  }, [data]);

  // Otomatis aktifkan mode Khutbah Jumat 40 menit di TV sesuai jadwal waktu sholat Dzuhur Jumat
  const autoFridayKhutbah = useMemo(() => {
    if (!data || !isFriday) return null;
    const isHolidayFriday =
      Boolean(data.jumat?.isHoliday) && data.jumat?.fridayDate === data.today;
    // Jumat libur: jangan aktifkan mode khutbah otomatis (kecuali ada sesi manual dari DB).
    if (isHolidayFriday && !data.khutbah) return null;

    const dhuhrEvent = data.iqamahEvents?.find((e) => e.key === "dhuhr");
    let dhuhrStartMs: number;
    if (dhuhrEvent?.adhanTarget) {
      dhuhrStartMs = new Date(dhuhrEvent.adhanTarget).getTime();
    } else if (data.prayerTimes?.dhuhr) {
      const [h, m] = data.prayerTimes.dhuhr.split(":").map((v) => parseInt(v, 10));
      // Tentukan waktu Dzuhur WIB (+07:00) secara deterministik tanpa bergantung timezone lokal browser
      const nowWib = new Date(serverNow + 7 * 3600 * 1000);
      const ymd = nowWib.toISOString().slice(0, 10);
      const pad = (n: number) => String(n).padStart(2, "0");
      dhuhrStartMs = new Date(`${ymd}T${pad(h)}:${pad(m)}:00+07:00`).getTime();
    } else {
      return null;
    }

    const dhuhrEndMs = data.khutbah
      ? new Date(data.khutbah.endsAt).getTime()
      : dhuhrStartMs + 40 * 60 * 1000;
    const isActive = serverNow >= dhuhrStartMs && serverNow < dhuhrEndMs;

    return {
      isActive,
      startsAt: dhuhrStartMs,
      endsAt: dhuhrEndMs,
      khatibName: data.khutbah?.khatibName || data.jumat?.khatibName || "Khatib Jumat",
      sermonTopic: data.khutbah?.sermonTopic || data.jumat?.sermonTopic || null,
    };
  }, [data, isFriday, serverNow]);

  // Sesi Khutbah yang aktif (baik manual dari database maupun otomatis 40 menit di jadwal shalat)
  const activeKhutbah = useMemo(() => {
    if (data?.khutbah) {
      const endsAtMs = new Date(data.khutbah.endsAt).getTime();
      const startedAtMs = new Date(data.khutbah.startedAt).getTime();
      if (serverNow >= startedAtMs && serverNow < endsAtMs) {
        return {
          khatibName: data.khutbah.khatibName,
          sermonTopic: data.khutbah.sermonTopic,
        };
      }
    }
    if (autoFridayKhutbah?.isActive) {
      return {
        khatibName: autoFridayKhutbah.khatibName,
        sermonTopic: autoFridayKhutbah.sermonTopic,
      };
    }
    return null;
  }, [data, autoFridayKhutbah, serverNow]);

  const khutbahVisible = !!activeKhutbah;

  const interval = (data?.display.slideIntervalSeconds ?? 12) * 1000;

  // 5 daily prayers roster so Petugas slide is always structured & symmetrical
  const displayImamList = useMemo(() => {
    const isTomorrowMode = Boolean(data?.nextPrayer?.tomorrow);
    // Setelah Isya selesai (nextPrayer.tomorrow === true), tampilkan seluruh
    // jadwal petugas besok agar slide Petugas tidak kosong atau hanya Shubuh.
    const list = isTomorrowMode
      ? (data?.imamTomorrow && data.imamTomorrow.length > 0 ? data.imamTomorrow : [])
      : (data?.imamToday && data.imamToday.length > 0 ? data.imamToday : []);
    return ROSTER_PRAYER_KEYS.map((key) => {
      const prayer = PRAYER_LIST.find((item) => item.key === key)!;
      const pName = prayer.label;
      const found = list.find(
        (item) => normalizePrayerName(item.prayerName) === pName
      );
      const base = {
        id: key,
        prayerName: pName,
        arabic: prayer.ar,
        arabicShort: shortArabicPrayerName(prayer.ar),
        imamName: "Asatidzah Pondok",
        muadzinName: "Santri Bertugas",
      };

      if (found && (found.imamName || found.muadzinName)) {
        return {
          ...base,
          imamName:
            found.imamName?.trim() && found.imamName !== "Belum Ditentukan"
              ? found.imamName
              : base.imamName,
          muadzinName:
            found.muadzinName?.trim() && found.muadzinName !== "-"
              ? found.muadzinName
              : base.muadzinName,
        };
      }

      return base;
    });
  }, [data]);

  // Menentukan shalat fardhu berikutnya antara Shubuh s/d Isya
  const upcomingPrayerName = useMemo(() => {
    const slot = prayerSlotOf(data?.nextPrayer?.key);
    const k = data?.nextPrayer?.key?.toLowerCase() ?? "";
    if (slot === "fajr") return "Shubuh";
    if (k === "syuruq" || k === "dhuha" || slot === "sunrise") return "Dzuhur";
    if (slot === "dhuhr") return "Dzuhur";
    if (slot === "asr") return "Ashar";
    if (slot === "maghrib") return "Maghrib";
    if (slot === "isha") return "Isya";
    return "Shubuh";
  }, [data?.nextPrayer?.key]);

  // Petugas (Imam & Muadzin) yang bertugas pada shalat yang akan datang
  const upcomingPetugas = useMemo(() => {
    const isTomorrowMode = Boolean(data?.nextPrayer?.tomorrow);
    const list = isTomorrowMode
      ? (data?.imamTomorrow && data.imamTomorrow.length > 0 ? data.imamTomorrow : [])
      : (data?.imamToday ?? []);
    const found = list.find((item) =>
      prayerSlotOf(item.prayerName) === prayerSlotOf(upcomingPrayerName)
    ) ?? (isTomorrowMode && isPrayerName(upcomingPrayerName, "fajr")
      ? data?.imamTomorrowSubuh ?? null
      : null);
    return {
      imam:
        found?.imamName?.trim() && found.imamName !== "Belum Ditentukan"
          ? found.imamName
          : "Asatidzah Pondok",
      muadzin:
        found?.muadzinName?.trim() && found.muadzinName !== "-"
          ? found.muadzinName
          : "Santri Bertugas",
    };
  }, [
    data?.imamToday,
    data?.imamTomorrow,
    data?.imamTomorrowSubuh,
    data?.nextPrayer?.tomorrow,
    upcomingPrayerName,
  ]);

  const hasSpecialAnnouncement = Boolean(
    data?.display?.themeSettings?.specialAnnouncement?.enabled
  );
  const hasTarawih = Boolean(data?.tarawihToday);
  const tarawihImamText = data?.tarawihToday
    ? tarawihImamLabel(
        data.tarawihToday.imamName,
        data.tarawihToday.imamName2
      )
    : "";

  // Available slides (0: Jadwal, 1: Iqamah, 2: Petugas, 3: Jumat,
  // 4: Nasihat, 5: Pengumuman Khusus, 6: Imam Tarawih pada malam Ramadhan)
  const availableSlides = useMemo(() => {
    const s = [0, 1, 2, 3, 4];
    if (hasSpecialAnnouncement) {
      s.push(5);
    }
    if (hasTarawih) {
      s.push(6);
    }
    return s;
  }, [hasSpecialAnnouncement, hasTarawih]);

  useEffect(() => {
    if (availableSlides.length === 0) return;
    if (!availableSlides.includes(slide)) setSlide(availableSlides[0]);
  }, [availableSlides, slide]);

  // Keyboard navigation for TV Display (Remote / Keyboard)
  useEffect(() => {
    const handleKeyDown = (e: KeyboardEvent) => {
      unlockTvAudio();
      setAudioUnlocked(true);
      if (e.key === "ArrowRight" || e.key === " ") {
        e.preventDefault();
        setSlide((cur) => {
          const idx = availableSlides.indexOf(cur);
          return availableSlides[(idx + 1) % availableSlides.length];
        });
      } else if (e.key === "ArrowLeft") {
        e.preventDefault();
        setSlide((cur) => {
          const idx = availableSlides.indexOf(cur);
          return availableSlides[(idx - 1 + availableSlides.length) % availableSlides.length];
        });
      } else if (e.key.toLowerCase() === "m") {
        setAudioMuted((prev) => !prev);
      }
    };

    window.addEventListener("keydown", handleKeyDown);
    return () => window.removeEventListener("keydown", handleKeyDown);
  }, [availableSlides]);

  useEffect(() => {
    if (!data?.display.autoRotateEnabled || khutbahVisible) return;
    const timer = setInterval(() => {
      setSlide((current) => {
        if (availableSlides.length === 0) return current;
        const idx = availableSlides.indexOf(current);
        return availableSlides[(idx + 1) % availableSlides.length];
      });
    }, interval);
    return () => clearInterval(timer);
  }, [data?.display.autoRotateEnabled, interval, khutbahVisible, availableSlides]);

  useEffect(() => {
    adviceLengthRef.current = data?.advice.length ?? 0;
  }, [data?.advice.length]);

  useEffect(() => {
    if (slide !== 4) return;
    const visit = adviceVisitRef.current;
    adviceVisitRef.current += 1;
    // Kunjungan pertama memakai nasihat pertama; kunjungan berikutnya bergantian.
    if (visit > 0 && adviceLengthRef.current > 1) {
      setAdviceIndex((i) => (i + 1) % adviceLengthRef.current);
    }
  }, [slide]);

  const iqamahActive = useMemo(() => {
    if (khutbahVisible) return null;
    const next = data?.nextIqamah;
    if (!next) return null;
    if (isFriday && autoFridayKhutbah?.isActive && isPrayerName(next.label, "dhuhr")) return null;
    const adhan = new Date(next.adhanTarget).getTime();
    const iqamah = new Date(next.iqamahTarget).getTime();
    if (adhan <= serverNow && iqamah > serverNow) return next;
    return null;
  }, [data, serverNow, khutbahVisible, isFriday, autoFridayKhutbah]);

  const prayerTimeReached = useMemo((): { event: NonNullable<TvData["iqamahEvents"]>[number] } | null => {
    if (khutbahVisible) return null;
    if (!data?.nextPrayer) return null;
    if (isFriday && autoFridayKhutbah?.isActive && data.nextPrayer.key === "dhuhr") return null;
    const target = new Date(data.nextPrayer.target).getTime();
    if (target <= serverNow && !iqamahActive) {
      const ev = data.iqamahEvents?.find((e) => e.key === data.nextPrayer.key);
      if (ev) {
        if (isFriday && autoFridayKhutbah?.isActive && ev.key === "dhuhr") return null;
        const iq = new Date(ev.iqamahTarget).getTime();
        if (iq > serverNow) return { event: ev };
      }
    }
    return null;
  }, [data, serverNow, iqamahActive, khutbahVisible, isFriday, autoFridayKhutbah]);

  // 3. Beep Countdown Synthesizer (Hening saat Khutbah Jumat berlangsung)
  useEffect(() => {
    if (khutbahVisible) {
      lastBeepSecRef.current = null;
      return;
    }
    const activeEv = iqamahActive ?? prayerTimeReached?.event;
    if (
      !activeEv ||
      (isFriday && autoFridayKhutbah?.isActive && isPrayerName(activeEv.label, "dhuhr"))
    ) {
      lastBeepSecRef.current = null;
      return;
    }

    const iqTarget = new Date(activeEv.iqamahTarget).getTime();
    const remainingSec = Math.floor((iqTarget - serverNow) / 1000);

    if (remainingSec <= 10 && remainingSec >= 1) {
      if (lastBeepSecRef.current !== remainingSec) {
        lastBeepSecRef.current = remainingSec;
        if (!audioMuted) {
          playCountdownBeep(remainingSec === 1 ? 1046 : 880, 0.12, 0.25);
        }
      }
    } else if (remainingSec === 0) {
      const chimeKey = `${activeEv.label}-${iqTarget}`;
      if (lastChimeKeyRef.current !== chimeKey) {
        lastChimeKeyRef.current = chimeKey;
        if (!audioMuted) {
          playIqamahChime(0.35);
        }
      }
    }
  }, [iqamahActive, prayerTimeReached, serverNow, audioMuted, khutbahVisible, isFriday, autoFridayKhutbah?.isActive]);

  // 4. Shalat Mode Computation (satu layar terang sejak iqamah sampai durasi habis)
  const activeShalatMode = useMemo(() => {
    if (khutbahVisible || !data?.iqamahEvents) return null;

    const durationMinutes = normalizeShalatScreenDurationMinutes(
      data.display.themeSettings?.shalatScreenDurationMinutes,
    );
    const durationMs = durationMinutes * 60_000;

    const isHolidayFriday =
      Boolean(data.jumat?.isHoliday) && data.jumat?.fridayDate === data.today;

    for (const ev of data.iqamahEvents) {
      if (isFriday && !isHolidayFriday && ev.key === "dhuhr") continue; // Di hari Jumat (bukan libur), Dzuhur digantikan Khutbah Jumat 40 menit
      const iqTarget = new Date(ev.iqamahTarget).getTime();
      const endShalatMs = iqTarget + durationMs;

      if (serverNow >= iqTarget && serverNow < endShalatMs) {
        const elapsedMs = serverNow - iqTarget;
        const imamInfo = data.imamToday.find(
          (s) => prayerSlotOf(s.prayerName) === prayerSlotOf(ev.label)
        );

        return {
          key: ev.key,
          label: ev.label,
          durationMinutes,
          isAligningShaf: elapsedMs < 60_000,
          imamName: imamInfo?.imamName ?? "Asatidz Pondok Tahfizh Abu Dzar",
          muadzinName: imamInfo?.muadzinName ?? null,
        };
      }
    }

    return null;
  }, [data, serverNow, isFriday, khutbahVisible]);

  // Floating Controls for TV Screen (WakeLock & Fullscreen)
  const renderFloatingControls = () => (
    <aside
      aria-label="Kontrol Layar TV"
      className={`absolute bottom-4 right-4 z-50 flex items-center gap-2 rounded-2xl border border-white/10 bg-[#0c1f16]/90 p-1.5 text-white backdrop-blur-md shadow-2xl transition-opacity duration-300 ${isMouseIdle ? "opacity-0 pointer-events-none" : "opacity-100"
        }`}
    >
      {/* WakeLock Anti-Sleep Status */}
      <div
        className="flex items-center gap-1.5 rounded-xl bg-white/5 px-2.5 py-1.5 text-[11px] font-semibold text-[#c1d1c7]"
        title={
          wakeLockActive
            ? "Screen Wake Lock aktif: Layar TV tidak akan mati/screensaver"
            : "Layar TV normal"
        }
      >
        <span
          className={`h-2 w-2 rounded-full ${wakeLockActive ? "bg-emerald-400 animate-pulse" : "bg-slate-500"
            }`}
        />
        <span className="hidden sm:inline">
          {wakeLockActive ? "Layar TV Anti-Mati" : "Layar Normal"}
        </span>
      </div>

      {!audioUnlocked && (
        <button
          type="button"
          onClick={() => {
            unlockTvAudio();
            setAudioUnlocked(true);
          }}
          className="rounded-xl bg-emerald-500/20 px-2.5 py-1.5 text-[11px] font-bold text-emerald-200 hover:bg-emerald-500/30"
        >
          Aktifkan Suara
        </button>
      )}

      {/* Audio Mute/Unmute Beep */}
      <button
        type="button"
        onClick={() => {
          unlockTvAudio();
          setAudioUnlocked(true);
          setAudioMuted(!audioMuted);
        }}
        className={`rounded-xl p-2 transition-colors ${audioMuted
            ? "bg-rose-500/20 text-rose-300 hover:bg-rose-500/30"
            : "bg-white/10 text-white hover:bg-white/20"
          }`}
        title={audioMuted ? "Aktifkan Nada Beep Iqamah" : "Senyapkan Nada Beep"}
      >
        {audioMuted ? <VolumeX className="h-4 w-4" /> : <Volume2 className="h-4 w-4" />}
      </button>

      {/* Fullscreen Button */}
      <button
        type="button"
        onClick={toggleFullscreen}
        className="flex items-center gap-1 rounded-xl bg-[#2d946e] px-3 py-1.5 text-xs font-bold text-white shadow-sm hover:bg-[#35a87e] active:scale-95 transition-all"
        title={isFullscreen ? "Keluar Layar Penuh (Esc)" : "Layar Penuh (F11)"}
      >
        {isFullscreen ? (
          <>
            <Minimize2 className="h-3.5 w-3.5" />
            <span className="hidden sm:inline">Normal</span>
          </>
        ) : (
          <>
            <Maximize2 className="h-3.5 w-3.5" />
            <span className="hidden sm:inline">Layar Penuh</span>
          </>
        )}
      </button>
    </aside>
  );

  if (!data) {
    return (
      <div suppressHydrationWarning className="flex h-dvh max-h-screen w-screen max-w-full items-center justify-center overflow-hidden bg-[#faf7f2] text-[#19261f] bg-islamic-pattern">
        <div className="relative text-center">
          <div className="mx-auto mb-6 flex h-24 w-24 items-center justify-center rounded-3xl bg-[#2d946e]/10 text-6xl ring-2 ring-[#2d946e]/30 animate-pulse">
            🕌
          </div>
          <h2 className="text-2xl font-black tracking-tight text-[#19261f] md:text-3xl">
            Sistem Informasi Layar TV Masjid
          </h2>
          <p className="mt-2 text-base text-[#2d946e] font-semibold font-mono">
            {loadFailed
              ? "Gagal menghubungi server. Periksa jaringan lalu coba lagi."
              : "Menghubungkan & Mengambil Data..."}
          </p>
          {loadFailed && (
            <button
              type="button"
              onClick={() => void load()}
              className="mt-5 rounded-xl bg-[#2d946e] px-5 py-2.5 text-sm font-bold text-white hover:bg-[#237a58]"
            >
              Coba Lagi
            </button>
          )}
        </div>
      </div>
    );
  }

  const tickerText = data.runningTexts.map((r) => r.content).join("     •     ");
  const tickerContent =
    tickerText ||
    "Selamat Datang di Masjid Pondok Tahfizh Plus Abu Dzar - Rumpin, Kabupaten Bogor";
  const tickerSpeed = Math.max(10, data.display.tickerSpeed || 50);
  // Total jarak gerak dari luar kanan (100vw ~1920px) hingga keluar penuh di kiri.
  const totalDistancePx = 1920 + Math.max(600, tickerContent.length * 10);
  const pxPerSecond = (tickerSpeed / 50) * 85;
  const tickerDuration = Math.max(16, Math.round(totalDistancePx / pxPerSecond));

  const activeIqamahEvent = iqamahActive ?? prayerTimeReached?.event;
  const isPrayerOverlayVisible = (() => {
    if (khutbahVisible || !activeIqamahEvent) return false;
    if (
      isFriday &&
      autoFridayKhutbah?.isActive &&
      isPrayerName(activeIqamahEvent.label, "dhuhr")
    ) {
      return false;
    }
    return new Date(activeIqamahEvent.iqamahTarget).getTime() > serverNow;
  })();

  // KHUTBAH JUMAT FULLSCREEN MODE (Tampil hening dan khusyuk tanpa countdown / hitung mundur)
  if (khutbahVisible && activeKhutbah) {
    return (
      <div suppressHydrationWarning className="relative flex h-dvh max-h-screen w-screen max-w-full flex-col overflow-hidden bg-gradient-to-br from-[#faf7f2] via-[#eaf6f0] to-[#faf7f2] text-[#19261f] bg-islamic-pattern">
        <div className="pointer-events-none absolute inset-0 bg-radial-gradient from-[#3eb489]/15 via-transparent to-transparent" />

        <div className="relative z-10 flex flex-1 flex-col items-center justify-center px-4 py-6 text-center sm:px-10">
          {/* Mosque Header */}
          <div className="mb-4 flex max-w-full items-center gap-2 rounded-full border border-[#2d946e]/30 bg-[#2d946e]/10 px-4 py-2 text-sm font-bold tracking-widest text-[#1e6149] uppercase sm:mb-6 sm:gap-3 sm:px-6 sm:text-lg">
            <span>🕌</span>
            <span className="truncate">{data.mosque.name}</span>
          </div>

          <div className="my-4 w-full max-w-4xl rounded-3xl border border-[#ded5c4] bg-[#fdfbf7] p-5 shadow-2xl sm:my-6 sm:p-10">
            <span className="mb-3 inline-block rounded-full bg-[#faf4e6] px-3 py-1 text-xs font-bold tracking-widest text-[#7c6630] border border-[#ecd8a6] uppercase sm:mb-6 sm:px-4 sm:text-sm">
              Shalat Jumat
            </span>
            <h1 className="text-4xl font-black tracking-tight text-[#19261f] sm:text-5xl md:text-7xl">
              KHUTBAH JUMAT
            </h1>
            <p className="mt-2 text-xl font-bold text-[#2d946e] sm:mt-3 sm:text-2xl md:text-3xl">
              Sedang Berlangsung
            </p>

            <div className="mx-auto my-4 h-px w-32 bg-gradient-to-r from-transparent via-[#8a6820]/40 to-transparent sm:my-8 sm:w-48" />

            <div className="space-y-3 sm:space-y-4">
              <div>
                <p className="text-xs font-bold uppercase tracking-wider text-[#5c6e63] sm:text-sm">
                  Khatib
                </p>
                <p className="mt-1 text-2xl font-bold text-[#19261f] sm:text-3xl md:text-4xl">
                  {activeKhutbah.khatibName}
                </p>
              </div>

              {activeKhutbah.sermonTopic && activeKhutbah.sermonTopic.trim() !== "" && (
                <div className="pt-1 sm:pt-2">
                  <p className="text-xs font-bold uppercase tracking-wider text-[#5c6e63] sm:text-sm">
                    Tema Khutbah
                  </p>
                  <p className="mt-1 text-xl font-bold text-[#8a6820] sm:text-2xl md:text-3xl">
                    “{activeKhutbah.sermonTopic}”
                  </p>
                </div>
              )}
            </div>
          </div>

          <div className="mt-3 rounded-xl bg-white border border-[#ded5c4] px-4 py-2 text-sm font-semibold text-[#5c6e63] shadow-sm sm:mt-4 sm:px-8 sm:py-3 sm:text-lg">
            Mari dengarkan khutbah dengan khusyuk dan tidak berbicara.
          </div>
        </div>

        <footer className="flex flex-col items-center justify-between gap-1 border-t border-[#ded5c4] bg-[#fbf9f4]/95 px-4 py-3 text-sm text-[#5a685e] sm:flex-row sm:px-8 sm:py-4 sm:text-base">
          <span suppressHydrationWarning>{dateString(serverNow)}</span>
          <span suppressHydrationWarning className="font-mono text-lg font-bold text-[#1e6149] sm:text-xl">
            {clockString(serverNow)} WIB
          </span>
        </footer>

        {renderFloatingControls()}
      </div>
    );
  }

  // MODE SHALAT BERLANGSUNG — satu layar terang yang sama sejak iqamah sampai
  // durasi pengaturan admin berakhir. Tidak ada peredupan bertahap lagi.
  if (activeShalatMode) {
    return (
      <div
        suppressHydrationWarning
        className={`relative flex h-dvh max-h-screen w-screen max-w-full flex-col items-center justify-center overflow-hidden bg-[#08130e] p-6 text-center text-white select-none animate-fade-in sm:p-12 ${isMouseIdle ? "cursor-none" : ""
          }`}
      >
        <div
          aria-hidden="true"
          className="pointer-events-none absolute inset-0 bg-radial-gradient from-[#2d946e]/20 via-transparent to-transparent"
        />

        <div className="relative z-10 flex w-full max-w-5xl flex-col items-center gap-2.5 text-center sm:gap-4">
          <div className="inline-flex items-center gap-2 rounded-full border border-amber-400/40 bg-amber-400/10 px-4 py-1.5 text-xs font-bold uppercase tracking-widest text-amber-300 sm:text-sm">
            <span>🕌</span>
            <span>
              {activeShalatMode.isAligningShaf
                ? "SHALAT BERJAMAAH SEGERA DIMULAI"
                : "SHALAT BERJAMAAH SEDANG BERLANGSUNG"}
            </span>
          </div>

          <div className="font-arabic text-3xl font-bold leading-relaxed text-[#eddcb2] sm:text-5xl">
            سَوُّوا صُفُوفَكُمْ فَإِنَّ تَسْوِيَةَ الصُّفُوفِ مِنْ تَمَامِ الصَّلَاةِ
          </div>

          <h1 className="text-4xl font-black tracking-tight text-white sm:text-6xl md:text-7xl">
            {activeShalatMode.isAligningShaf
              ? "Luruskan & Rapatkan Shaf"
              : `Shalat ${activeShalatMode.label} Berjamaah`}
          </h1>

          <p className="text-lg font-medium text-[#c1d1c7] sm:text-2xl">
            Imam:{" "}
            <strong className="font-extrabold text-white">
              {activeShalatMode.imamName}
            </strong>
            {activeShalatMode.muadzinName
              ? ` • Muadzin: ${activeShalatMode.muadzinName}`
              : ""}
          </p>

          {activeShalatMode.isAligningShaf && (
            <div className="mt-1 flex items-center gap-3 rounded-2xl border border-rose-500/30 bg-rose-500/10 px-6 py-3 text-sm font-semibold text-rose-200 sm:mt-2 sm:text-lg">
              <span className="text-xl">📴</span>
              <span>
                Harap nonaktifkan atau senyapkan nada dering handphone Anda
              </span>
            </div>
          )}
        </div>

        <div className="absolute bottom-4 right-6 z-10 font-mono text-xs text-[#c1d1c7]">
          {clockString(serverNow, false)} WIB
        </div>

        {renderFloatingControls()}
      </div>
    );
  }

  // STANDARD TV DISPLAY MODE
  return (
    <div
      suppressHydrationWarning
      className={`relative flex h-dvh max-h-screen w-screen max-w-full flex-col overflow-hidden bg-[#faf7f2] text-[#19261f] bg-islamic-pattern select-none ${isMouseIdle ? "cursor-none" : ""
        }`}
    >
      {/* Background ambient lighting */}
      <div className="pointer-events-none absolute -left-40 top-0 h-96 w-96 rounded-full bg-[#3eb489]/15 blur-[120px]" />
      <div className="pointer-events-none absolute -right-40 bottom-0 h-96 w-96 rounded-full bg-[#c5a059]/10 blur-[120px]" />

      {/* Top Header Bar — disembunyikan saat countdown menuju iqamah supaya
          halaman benar-benar satu layar penuh: tanpa logo, nama masjid,
          cuaca, dan jam. */}
      {!isPrayerOverlayVisible && (
        <header className="relative z-10 flex shrink-0 items-center justify-between gap-2 border-b border-[#ded5c4] bg-[#fbf9f4] px-3 py-1.5 sm:px-6 sm:py-2 lg:px-8 lg:py-2.5">
        {/* Left: Mosque branding */}
        <div className="flex min-w-0 items-center gap-2 sm:gap-3">
          {/* eslint-disable-next-line @next/next/no-img-element */}
          <img
            src={data.mosque.logoUrl || "/logo-masjid.png"}
            alt={data.mosque.name}
            className="h-9 w-9 shrink-0 object-contain sm:h-12 sm:w-12"
          />
          <div className="min-w-0">
            <div className="flex items-center gap-2">
              <h1 className="truncate text-base font-black tracking-tight text-[#19261f] sm:text-xl lg:text-2xl">
                {data.mosque.name}
              </h1>
            </div>
            <p className="hidden truncate text-[11px] text-[#5a685e] sm:block lg:text-xs">
              {data.mosque.address ?? "Rumpin, Kabupaten Bogor, Jawa Barat"}
            </p>
          </div>
        </div>

        {/* Right: Weather, Real-time clock & dual calendar */}
        <div className="flex shrink-0 items-center gap-2 text-right sm:gap-4 lg:gap-5">
          {/* Weather Widget */}
          {weather && data.display.themeSettings?.showWeather !== false && (
            <div className="hidden md:flex items-center gap-2 rounded-xl border border-[#ded5c4] bg-[#f7f2e8]/90 px-3 py-1 text-xs shadow-xs">
              <span className="text-xl leading-none">{weather.icon}</span>
              <div className="flex flex-col text-left leading-tight">
                <div className="flex items-center gap-1 font-bold text-[#19261f]">
                  <span>{weather.temperature}°C</span>
                  <span className="text-[10px] font-normal text-[#5a685e] hidden xl:inline">
                    ({weather.condition}
                    {weather.observedAt ? ` • ${weather.observedAt}` : ""})
                  </span>
                </div>
                <span className="text-[9px] text-[#5a685e] font-medium truncate max-w-[120px]">
                  {weather.isFallback ? "Perkiraan" : weather.locationName}
                </span>
              </div>
            </div>
          )}

          <div className="hidden sm:block">
            {data.display.showHijriDate && (
              <div suppressHydrationWarning className="flex items-center justify-end gap-1 text-[11px] font-semibold text-[#8a6820] sm:text-xs">
                <span>🌙</span>
                <span suppressHydrationWarning>{hijriString(serverNow)}</span>
              </div>
            )}
            <div suppressHydrationWarning className="text-[11px] text-[#5a685e] font-medium sm:text-xs">
              {dateString(serverNow)}
            </div>
            {ramadhanLabel && (
              <div suppressHydrationWarning className="mt-1 ml-auto w-fit rounded-lg border border-[#2d946e]/35 bg-[#eaf6f0] px-2 py-0.5 text-[10px] font-bold text-[#1e6149] sm:text-[11px]">
                {ramadhanLabel}
              </div>
            )}
          </div>

          <div className="rounded-xl border border-[#3eb489]/40 bg-[#eaf6f0] px-2.5 py-1 backdrop-blur ring-1 ring-[#bde5d2] sm:px-4 sm:py-1.5">
            <div
              suppressHydrationWarning
              className="font-mono text-lg font-black tracking-tight text-[#1e6149] sm:text-2xl lg:text-3xl"
            >
              {clockString(serverNow)}
            </div>
            <div className="hidden text-center text-[9px] font-bold uppercase tracking-widest text-[#257659] sm:block">
              WIB
            </div>
          </div>
        </div>
        </header>
      )}

      {/* Main Presentation Stage */}
      <main className="relative z-10 min-h-0 flex-1 overflow-hidden p-2 sm:p-3 md:p-4 lg:p-5 flex flex-col justify-center">
        {/* IQAMAH OVERLAY COUNTDOWN (When between Adzan and Iqamah) */}
        {(() => {
          if (khutbahVisible) return null;
          const activeEv = activeIqamahEvent;
          if (!activeEv) return null;
          if (isFriday && autoFridayKhutbah?.isActive && isPrayerName(activeEv.label, "dhuhr")) return null;
          const iqTarget = new Date(activeEv.iqamahTarget).getTime();
          if (iqTarget <= serverNow) return null;

          const adhanTarget = new Date(activeEv.adhanTarget).getTime();
          const isEnteringPrayerTime =
            serverNow >= adhanTarget && serverNow < adhanTarget + 10_000;

          if (isEnteringPrayerTime) {
            return (
              <div
                suppressHydrationWarning
                className="absolute inset-0 z-30 overflow-hidden bg-[#0d1e15] text-center animate-fade-in select-none"
              >
                <div className="pointer-events-none absolute inset-0 bg-radial-gradient from-[#2d946e]/30 via-transparent to-transparent" />

                <div className="relative z-10 flex h-full flex-col items-center justify-center p-4 sm:p-8">
                  <div className="flex w-full max-w-4xl flex-col items-center">
                    <div className="mb-4 inline-flex items-center gap-2 rounded-full border border-amber-400/50 bg-amber-400/10 px-5 py-2 text-xs font-bold uppercase tracking-widest text-amber-300 sm:text-base animate-pulse">
                      <span>WAKTU SHALAT TIBA</span>
                    </div>

                    <h1 className="text-4xl font-black text-white sm:text-6xl md:text-7xl tracking-tight">
                      Telah masuk waktu sholat {activeEv.label}...
                    </h1>
                  </div>
                </div>
              </div>
            );
          }

          const secLeft = Math.max(0, Math.floor((iqTarget - serverNow) / 1000));
          const isFinalCountdown = secLeft <= 10;
          const activeSlot = prayerSlotOf(activeEv.label);
          const imamInfo = data.imamToday.find(
            (s) =>
              activeSlot !== null && prayerSlotOf(s.prayerName) === activeSlot
          );
          const imamName = imamInfo?.imamName ?? "Asatidzah Pondok";

          return (
            <div
              suppressHydrationWarning
              className="absolute inset-0 z-30 overflow-hidden bg-[#11231a] text-center animate-fade-in select-none"
            >
              <div className="flex h-full flex-col items-center justify-center gap-2 p-3 sm:gap-3 sm:p-6 lg:p-8">
                <div
                  className={`rounded-full px-4 py-1.5 text-sm font-bold tracking-widest uppercase transition-all sm:px-6 sm:py-2 sm:text-lg ${isFinalCountdown
                      ? "bg-amber-400 text-slate-950 ring-4 ring-amber-400/50 animate-pulse font-black"
                      : "bg-[#c5a059]/20 text-[#eddcb2] border border-[#c5a059]/30"
                    }`}
                >
                  {isFinalCountdown
                    ? `PERSIAPAN IQAMAH • ${secLeft} DETIK LAGI`
                    : "MENUJU IQAMAH"}
                </div>

                <div className="font-arabic text-3xl text-[#eddcb2] sm:text-4xl">
                  حَيَّ عَلَى الصَّلَاةِ
                </div>
                <h2 className="text-5xl font-black text-white md:text-8xl tracking-tight sm:text-6xl">
                  {activeEv.label}
                </h2>
                <p className="text-lg text-[#b8ccc0] font-medium sm:text-2xl md:text-3xl">
                  Adzan {activeEv.adhanTime} • Waktu Iqamah {activeEv.iqamahTime}
                </p>

                {/* Imam yang bertugas */}
                <div className="inline-flex items-center gap-2 rounded-2xl bg-[#1e6149]/40 border border-[#3eb489]/40 px-5 py-2 text-sm sm:text-lg text-white shadow-sm">
                  <span className="text-[#a5e4cb] font-semibold">Imam Shalat:</span>
                  <span className="font-extrabold text-amber-300">{imamName}</span>
                </div>

                <div
                  className={`mt-1 rounded-3xl border px-5 py-4 shadow-2xl transition-all sm:mt-2 sm:px-12 sm:py-6 ${isFinalCountdown
                      ? "border-amber-400 bg-amber-500/20 ring-4 ring-amber-400/60 animate-bounce"
                      : "border-[#c5a059]/40 bg-[#0a1811]/70 ring-2 ring-[#c5a059]/30"
                    }`}
                >
                  <span className="mb-2 block text-[10px] uppercase tracking-widest text-[#9db3a6] sm:text-xs">
                    Sisa Waktu Menuju Iqamah
                  </span>
                  <span
                    suppressHydrationWarning
                    className={`font-mono text-6xl font-black md:text-9xl sm:text-8xl tracking-tight ${isFinalCountdown ? "text-amber-300" : "text-[#eddcb2]"
                      }`}
                  >
                    {countdown(iqTarget, serverNow)}
                  </span>
                </div>

                <div className="max-w-2xl rounded-2xl bg-[#1e6149]/50 border border-[#3eb489]/30 px-4 py-3 text-base font-semibold text-[#a5e4cb] sm:px-8 sm:py-4 sm:text-xl">
                  Harap merapatkan &amp; meluruskan shaf, serta menonaktifkan nada dering handphone.
                </div>
              </div>
            </div>
          );
        })()}

        {/* SLIDE 0: MASTER PRAYER TIMES + SPOTLIGHT CARD */}
        {slide === 0 && (
          <div className="w-full max-w-7xl mx-auto h-full min-h-0 flex flex-col justify-center animate-fade-in overflow-hidden">
            <div className="grid h-full min-h-0 gap-2 sm:gap-4 lg:grid-cols-12 lg:gap-6 items-stretch overflow-hidden">
              {/* Left Column: 7 Prayers Master Cards (No Slide Title) */}
              <div className="lg:col-span-7 h-full min-h-0 flex flex-col justify-between rounded-2xl sm:rounded-3xl border border-[#ded5c4] bg-white/95 p-3 sm:p-5 shadow-xl overflow-hidden">
                <div className="flex-1 flex flex-col justify-between gap-1.5 sm:gap-2 min-h-0 overflow-hidden">
                  {PRAYER_LIST.map(({ key, label, ar }) => {
                    const isNext =
                      !data.nextPrayer.tomorrow && key === data.nextPrayer.key;
                    const activeGlow = data.display.themeSettings?.activePrayerGlow !== false;
                    const time = data.prayerTimes[key];

                    return (
                      <div
                        key={key}
                        className={`flex items-center justify-between gap-3 rounded-xl sm:rounded-2xl px-3 py-1.5 sm:px-5 sm:py-2.5 transition-all flex-1 min-h-0 ${isNext
                            ? activeGlow
                              ? "border-2 border-[#2d946e] bg-gradient-to-r from-[#e7f7ef] via-[#f4faf6] to-white shadow-lg ring-4 ring-[#2d946e]/20"
                              : "border border-[#3eb489] bg-gradient-to-r from-[#eef8f3] to-white shadow-md ring-2 ring-[#3eb489]/30"
                            : "border border-[#ded5c4]/60 bg-[#fbf9f4] hover:bg-white"
                          }`}
                      >
                        <div className="flex min-w-0 items-center gap-3 sm:gap-4">
                          <span className="w-10 shrink-0 font-arabic text-base sm:text-xl text-[#8a6820]">
                            {ar}
                          </span>
                          <div className="flex items-center gap-2">
                            <span className="text-sm font-black text-[#19261f] sm:text-xl lg:text-2xl">
                              {label}
                            </span>
                            {isNext && (
                              <span className="rounded-full bg-[#2d946e] px-2 py-0.5 text-[8px] font-bold uppercase text-white shadow sm:text-[10px]">
                                Berikutnya
                              </span>
                            )}
                          </div>
                        </div>

                        <div className="shrink-0 font-mono text-lg font-black text-[#19261f] sm:text-2xl lg:text-3xl">
                          <span className={isNext ? "text-[#1e6149]" : "text-[#19261f]"}>
                            {time}
                          </span>
                          <span className="ml-1 text-[10px] font-normal text-[#6d7c71] sm:text-xs">
                            WIB
                          </span>
                        </div>
                      </div>
                    );
                  })}
                </div>
              </div>

              {/* Right Column: Next Prayer Spotlight + Imam Info */}
              <div className="lg:col-span-5 h-full min-h-0 flex flex-col justify-between gap-2 sm:gap-4 overflow-hidden">
                {/* Next Prayer Glowing Card */}
                <div className="flex-1 min-h-0 flex flex-col justify-between rounded-2xl sm:rounded-3xl border border-[#bde5d2] bg-gradient-to-br from-[#eef8f3] via-[#f7fbf8] to-[#e8f6ef] p-4 sm:p-5 text-[#19261f] shadow-xl overflow-hidden">
                  <div>
                    <div className="flex items-center justify-between">
                      <span className="text-xs font-bold uppercase tracking-wider text-[#7c6630]">
                        Menuju Waktu Shalat
                      </span>
                      {data.nextPrayer.tomorrow && (
                        <span className="rounded-full bg-[#2d946e]/15 px-2.5 py-0.5 text-[9px] font-bold uppercase tracking-wider text-[#1e6149] border border-[#2d946e]/30 sm:text-xs">
                          Besok
                        </span>
                      )}
                    </div>

                    <div className="mt-1.5 flex items-baseline justify-between gap-2">
                      <h2 className="text-2xl font-black tracking-tight text-[#19261f] sm:text-4xl lg:text-5xl">
                        {data.nextPrayer.label}
                      </h2>
                      <span className="font-arabic text-2xl text-[#8a6820] sm:text-3xl lg:text-4xl">
                        {PRAYER_NAMES_ARABIC[data.nextPrayer.key as keyof typeof PRAYER_NAMES_ARABIC] ?? ""}
                      </span>
                    </div>

                    <div className="mt-1 font-mono text-4xl font-black text-[#2d946e] sm:text-6xl lg:text-7xl">
                      {data.nextPrayer.time}
                      <span className="ml-1 text-xs font-semibold text-[#5c6e63] sm:text-sm">WIB</span>
                    </div>
                  </div>

                  <div className="mt-3 rounded-2xl border border-[#ecd8a6] bg-[#faf4e6] p-3 sm:p-4 shadow-inner">
                    <span className="mb-1 block text-[10px] font-bold uppercase tracking-wider text-[#7c6630] sm:text-xs">
                      Hitung Mundur Adzan
                    </span>
                    <div suppressHydrationWarning className="font-mono text-3xl font-black text-[#8a6820] sm:text-4xl lg:text-5xl">
                      {countdown(
                        new Date(data.nextPrayer.target).getTime(),
                        serverNow
                      )}
                    </div>
                  </div>
                </div>

                {/* Petugas Shalat Yang Akan Datang (Shubuh-Isya) */}
                <div className="rounded-2xl sm:rounded-3xl border border-[#ded5c4] bg-white/95 p-3.5 sm:p-5 shadow-xl flex flex-col justify-between text-[#19261f] shrink-0 overflow-hidden">
                  <div className="flex items-center justify-between gap-2 border-b border-[#ded5c4] pb-2">
                    <div className="flex items-center gap-2 text-xs font-bold text-[#19261f] sm:text-sm">
                      <Users className="h-4 w-4 text-[#2d946e]" />
                      <span>
                        Petugas Shalat {upcomingPrayerName}
                        {data.nextPrayer.tomorrow ? " (Besok)" : ""}
                      </span>
                    </div>
                    <span className="text-[10px] font-bold text-[#1e6149] bg-[#eaf6f0] px-2.5 py-0.5 rounded-full border border-[#bde5d2]">
                      Shalat Berikutnya
                    </span>
                  </div>

                  <div className="mt-3 space-y-2.5">
                    <div className="flex items-center justify-between rounded-xl bg-[#fbf9f4] border border-[#ded5c4]/60 px-3.5 py-2.5">
                      <span className="text-xs font-bold uppercase tracking-wider text-[#8a6820]">
                        Imam:
                      </span>
                      <span className="text-sm sm:text-base lg:text-lg font-black text-[#19261f]">
                        {upcomingPetugas.imam}
                      </span>
                    </div>

                    <div className="flex items-center justify-between rounded-xl bg-[#fbf9f4] border border-[#ded5c4]/60 px-3.5 py-2.5">
                      <span className="text-xs font-bold uppercase tracking-wider text-[#5a685e]">
                        Muadzin:
                      </span>
                      <span className="text-sm sm:text-base lg:text-lg font-bold text-[#1e6149]">
                        {upcomingPetugas.muadzin}
                      </span>
                    </div>
                  </div>
                </div>
              </div>
            </div>
          </div>
        )}

        {/* SLIDE 1: PRAYER & IQAMAH MATRIX (No Slide Title) */}
        {slide === 1 && (
          <div className="w-full max-w-7xl mx-auto h-full min-h-0 flex flex-col justify-center animate-fade-in overflow-hidden">
            <div className="w-full h-full min-h-0 rounded-2xl sm:rounded-3xl border border-[#ded5c4] bg-white/95 p-3 sm:p-5 shadow-xl flex flex-col justify-between overflow-hidden">
              {/* Symmetrical Table Header */}
              <div className="shrink-0 mb-2.5 grid grid-cols-12 gap-2 sm:gap-4 rounded-xl border border-[#ded5c4] bg-[#f4eee2] px-4 py-2.5 sm:px-6 sm:py-3 text-xs sm:text-sm font-bold uppercase tracking-wider text-[#7c6630]">
                <div className="col-span-3 flex items-center gap-2">
                  <Clock className="h-4 w-4 text-[#8a6820]" />
                  <span>Waktu Shalat</span>
                </div>
                <div className="col-span-3 text-center border-l border-[#ded5c4] pl-2">
                  <span>Waktu Adzan</span>
                </div>
                <div className="col-span-3 text-center border-l border-[#ded5c4] pl-2">
                  <span>Waktu Iqamah</span>
                </div>
                <div className="col-span-3 text-center border-l border-[#ded5c4] pl-2">
                  <span>Jeda Tunggu</span>
                </div>
              </div>

              {/* Rows */}
              <div className="flex-1 flex flex-col justify-between gap-1.5 sm:gap-2.5 min-h-0 overflow-hidden">
                {(isFriday
                  ? data.iqamahEvents.filter((e) => e.key !== "dhuhr")
                  : data.iqamahEvents
                ).map((e) => (
                  <div
                    key={e.key}
                    className="grid grid-cols-12 gap-2 sm:gap-4 items-center flex-1 min-h-0 rounded-xl sm:rounded-2xl border border-[#ded5c4] bg-[#fbf9f4] px-4 py-2 sm:px-6 sm:py-3 hover:bg-white transition-colors shadow-sm"
                  >
                    <div className="col-span-3 flex items-center gap-3 min-w-0">
                      <span className="w-10 sm:w-14 shrink-0 font-arabic text-base sm:text-xl text-[#8a6820]">
                        {PRAYER_NAMES_ARABIC[e.key as keyof typeof PRAYER_NAMES_ARABIC] ?? ""}
                      </span>
                      <div className="min-w-0 font-black text-sm sm:text-lg lg:text-xl text-[#19261f]">
                        {e.label}
                      </div>
                    </div>

                    <div className="col-span-3 text-center border-l border-[#ded5c4]/70 pl-2">
                      <span className="font-mono text-base sm:text-xl lg:text-2xl font-bold text-[#19261f]">
                        {e.adhanTime}
                      </span>
                      <span className="ml-1 text-xs text-[#6d7c71]">WIB</span>
                    </div>

                    <div className="col-span-3 text-center border-l border-[#ded5c4]/70 pl-2">
                      <span className="font-mono text-base sm:text-xl lg:text-2xl font-black text-[#1e6149]">
                        {e.iqamahTime}
                      </span>
                      <span className="ml-1 text-xs text-[#2d946e]">WIB</span>
                    </div>

                    <div className="col-span-3 text-center border-l border-[#ded5c4]/70 pl-2">
                      <span className="inline-block rounded-md bg-[#eaf6f0] px-2.5 py-1 font-mono text-xs sm:text-sm font-bold text-[#1e6149] border border-[#bde5d2]">
                        {e.mode === "FIXED_TIME"
                          ? (e.fixedIqamahTime ? `Pukul ${e.fixedIqamahTime} WIB` : "Waktu Tetap")
                          : `${e.delayMinutes ?? (Math.max(0, Math.round((new Date(e.iqamahTarget).getTime() - new Date(e.adhanTarget).getTime()) / 60000)) || 10)} Menit`}
                      </span>
                    </div>
                  </div>
                ))}
              </div>

              {data.nextPrayer.tomorrow && (
                <div className="shrink-0 mb-2 rounded-xl border border-[#bde5d2] bg-[#eef8f3] px-3 py-1.5 text-center text-xs font-semibold text-[#1e6149]">
                  Petugas Shubuh Besok: {upcomingPetugas.imam} • Muadzin:{" "}
                  {upcomingPetugas.muadzin}
                </div>
              )}

              {/* Footer */}
              <div className="shrink-0 flex items-center justify-between text-xs text-[#5a685e] border-t border-[#ded5c4]/60 pt-2 px-1">
                <span>Pondok Tahfizh Plus Abu Dzar • Rumpin, Bogor</span>
                <span className="font-semibold text-[#1e6149]">
                  Metode {getPrayerMethodLabel(data.mosque.calculationMethod)}
                </span>
              </div>
            </div>
          </div>
        )}

        {/* SLIDE 2: IMAM & MUADZIN ROSTER (No Slide Title, 100% Symmetrical) */}
        {slide === 2 && (
          <div className="w-full max-w-7xl mx-auto h-full min-h-0 flex flex-col justify-center animate-fade-in overflow-hidden">
            <div className="w-full h-full min-h-0 rounded-2xl sm:rounded-3xl border border-[#ded5c4] bg-white/95 p-3 sm:p-5 shadow-xl flex flex-col justify-between overflow-hidden">
              {/* Symmetrical Table Header */}
              <div className="shrink-0 mb-2.5 grid grid-cols-12 gap-2 sm:gap-4 rounded-xl border border-[#ded5c4] bg-[#f4eee2] px-4 py-2.5 sm:px-6 sm:py-3 text-xs sm:text-sm font-bold uppercase tracking-wider text-[#7c6630]">
                <div className="col-span-3 flex items-center gap-2">
                  <Clock className="h-4 w-4 text-[#8a6820]" />
                  <span>Waktu Shalat</span>
                </div>
                <div className="col-span-5 flex items-center gap-2 border-l border-[#ded5c4] pl-3 sm:pl-4">
                  <Users className="h-4 w-4 text-[#2d946e]" />
                  <span>Imam Rawatib</span>
                </div>
                <div className="col-span-4 flex items-center gap-2 border-l border-[#ded5c4] pl-3 sm:pl-4">
                  <Volume2 className="h-4 w-4 text-[#457c6b]" />
                  <span>Muadzin / Bilal</span>
                </div>
              </div>

              {/* Symmetrical Table Rows */}
              <div className="flex-1 flex flex-col justify-between gap-1.5 sm:gap-2.5 min-h-0 overflow-hidden">
                {displayImamList.map((s) => (
                  <div
                    key={s.id}
                    className="grid grid-cols-12 gap-2 sm:gap-4 items-center flex-1 min-h-0 rounded-xl sm:rounded-2xl border border-[#ded5c4] bg-[#fbf9f4] px-4 py-2 sm:px-6 sm:py-3 hover:bg-white transition-colors shadow-sm"
                  >
                    {/* Col 1: Waktu Shalat */}
                    <div className="col-span-3 flex items-center gap-3 min-w-0">
                      <div
                        title={s.arabic}
                        aria-label={s.arabic}
                        className="flex h-9 w-9 sm:h-11 sm:w-11 shrink-0 items-center justify-center rounded-xl bg-[#c5a059]/20 font-arabic text-sm sm:text-lg font-bold text-[#8a6820] shadow-inner"
                      >
                        {s.arabicShort}
                      </div>
                      <div className="min-w-0">
                        <div className="text-sm sm:text-lg lg:text-xl font-black text-[#19261f] leading-tight">
                          {normalizePrayerName(s.prayerName)}
                        </div>
                        <div className="text-[10px] sm:text-xs text-[#748479]">
                          Shalat Fardhu
                        </div>
                      </div>
                    </div>

                    {/* Col 2: Imam Rawatib */}
                    <div className="col-span-5 flex items-center border-l border-[#ded5c4]/70 pl-3 sm:pl-4 min-w-0">
                      <p className="w-full min-w-0 text-sm sm:text-base lg:text-lg font-bold text-[#19261f] leading-snug break-words">
                        {s.imamName || "Asatidzah Pondok"}
                      </p>
                    </div>

                    {/* Col 3: Muadzin / Bilal */}
                    <div className="col-span-4 flex items-center border-l border-[#ded5c4]/70 pl-3 sm:pl-4 min-w-0">
                      <p className="w-full min-w-0 text-sm sm:text-base lg:text-lg font-bold text-[#1e6149] leading-snug break-words">
                        {s.muadzinName || "Santri Bertugas"}
                      </p>
                    </div>
                  </div>
                ))}
              </div>

              {/* Footer */}
              <div className="shrink-0 flex items-center justify-between text-xs text-[#5a685e] border-t border-[#ded5c4]/60 pt-2 px-1">
                <span>* Jadwal petugas shalat fardhu berjamaah</span>
                <span className="font-semibold text-[#1e6149]">
                  {data.nextPrayer.tomorrow ? "Jadwal Besok · " : ""}Pondok Tahfizh Plus Abu Dzar
                </span>
              </div>
            </div>
          </div>
        )}

        {/* SLIDE 3: FRIDAY KHUTBAH & KAJIAN (No Slide Title) */}
        {slide === 3 && (
          <div className="w-full max-w-7xl mx-auto h-full min-h-0 flex flex-col justify-center animate-fade-in overflow-hidden">
            <div className="grid h-full min-h-0 gap-2 sm:gap-4 lg:grid-cols-2 lg:gap-6 items-stretch overflow-hidden">
              {/* Left: Friday Khatib */}
              <div className="h-full min-h-0 flex flex-col justify-between rounded-2xl sm:rounded-3xl border border-[#ded3be] bg-gradient-to-br from-[#fdfbf7] via-[#f7f2e5] to-[#f4ebe1] p-4 sm:p-6 shadow-xl overflow-hidden">
                <div>
                  <div className="flex items-center justify-between border-b border-[#ded3be] pb-2">
                    <span className="text-xs sm:text-sm font-bold text-[#8a6820]">
                      {new Intl.DateTimeFormat("id-ID", {
                        dateStyle: "full",
                        timeZone: "Asia/Jakarta",
                      }).format(new Date(data.jumat.fridayDate + "T00:00:00+07:00"))}
                    </span>
                    <span className="rounded-full bg-[#c5a059] px-2.5 py-0.5 text-[10px] font-bold uppercase text-white shadow-sm">
                      Jumat Mendatang
                    </span>
                  </div>

                  <div className="mt-4 sm:mt-5">
                    <p className="text-[10px] sm:text-xs font-bold uppercase tracking-wider text-[#8a6820]">
                      Khatib Jumat
                    </p>
                    <h3 className="mt-1 text-2xl sm:text-3xl lg:text-4xl font-black text-[#19261f] break-words leading-tight">
                      {cleanKhatibName(data.jumat.khatibName)}
                    </h3>
                  </div>

                  {data.jumat.sermonTopic && data.jumat.sermonTopic.trim() !== "" && (
                    <div className="mt-4 rounded-2xl bg-white/80 p-3 sm:p-4 border border-[#ded3be]">
                      <p className="text-[10px] sm:text-xs font-bold uppercase tracking-wider text-[#8a6820]">
                        Tema Khutbah
                      </p>
                      <p className="mt-1 text-sm sm:text-base lg:text-lg font-semibold text-[#19261f] break-words">
                        “{data.jumat.sermonTopic}”
                      </p>
                    </div>
                  )}
                </div>

                <div className="mt-3 rounded-2xl border border-[#c5a059] bg-[#faf4e6] px-4 py-3 shadow-sm">
                  <div className="flex items-center gap-2 text-[10px] sm:text-xs font-bold uppercase tracking-wider text-[#8a6820]">
                    <span className="inline-block h-2 w-2 shrink-0 rounded-full bg-[#c5a059]" />
                    Imam Shubuh Jumat
                  </div>
                  <p className="mt-1 text-base sm:text-xl lg:text-2xl font-black text-[#19261f] leading-tight break-words">
                    {data.jumat.imamSubuh || "Belum Ditentukan"}
                  </p>
                </div>
              </div>

              {/* Right: Upcoming Kajian */}
              <div className="h-full min-h-0 flex flex-col justify-between rounded-2xl sm:rounded-3xl border border-[#bde5d2] bg-gradient-to-br from-[#f8fdfb] via-[#edf7f3] to-[#e4f3ec] p-4 sm:p-6 shadow-xl overflow-hidden">
                <div className="overflow-hidden flex flex-col">
                  <div className="flex items-center justify-between gap-2 border-b border-[#bde5d2] pb-2 shrink-0">
                    <div className="flex items-center gap-2 text-sm sm:text-base font-bold text-[#19261f]">
                      <BookOpen className="h-4 w-4 text-[#2d946e]" />
                      <span>Kajian &amp; Majelis Taklim</span>
                    </div>
                    <span
                      className={`rounded-full px-2.5 py-0.5 text-[10px] font-bold text-white shadow-sm ${
                        data.kajian.length > 0 &&
                        data.kajian.every((k) => k.kajianType === "LIBUR")
                          ? "bg-amber-600"
                          : "bg-[#2d946e]"
                      }`}
                    >
                      {data.kajian.length > 0 &&
                      data.kajian.every((k) => k.kajianType === "LIBUR")
                        ? "Libur"
                        : "Terbuka"}
                    </span>
                  </div>

                  {data.kajian.length === 0 ? (
                    <div className="my-auto py-8 text-center text-[#5a685e]">
                      <p className="text-sm font-medium sm:text-base">
                        Kajian rutin tafsir dan tahsin diselenggarakan setiap pekan.
                      </p>
                      <p className="mt-1 text-xs text-[#748479]">
                        Ikuti pengumuman takmir untuk jadwal kajian tematik terbaru.
                      </p>
                    </div>
                  ) : (
                    <div className="mt-3 space-y-2.5 overflow-hidden">
                      {data.kajian.slice(0, 3).map((k) => (
                        <div
                          key={k.id}
                          className="rounded-xl border border-[#bde5d2] bg-white/80 p-2.5 sm:p-3"
                        >
                          <h4 className="text-xs sm:text-sm lg:text-base font-bold text-[#19261f] break-words">
                            {k.title}
                          </h4>
                          {k.kajianType !== "REGULAR" && (
                            <span
                              className={`mt-1 inline-block rounded-full px-2 py-0.5 text-[10px] font-bold uppercase ${
                                k.kajianType === "LIBUR"
                                  ? "bg-amber-100 text-amber-800"
                                  : "bg-emerald-100 text-emerald-800"
                              }`}
                            >
                              {kajianTypeLabel(k.kajianType)}
                            </span>
                          )}
                          <p className="mt-0.5 text-xs font-semibold text-[#257659]">
                            {k.kajianType === "KHUSUS" && k.audience
                              ? `Untuk: ${k.audience}`
                              : isPlaceholderSpeaker(k.speakerName)
                                ? "Pemateri belum dijadwalkan"
                                : k.speakerName}
                          </p>
                          {k.bookOrTopic && (
                            <p className="mt-0.5 text-[10px] sm:text-xs text-[#425349] break-words">
                              {k.bookOrTopic}
                            </p>
                          )}
                          {k.kajianType === "LIBUR" && (
                            <p className="mt-1 inline-flex items-center gap-1 text-[10px] font-bold text-amber-800">
                              <CalendarOff className="h-3 w-3" />
                              Kajian diliburkan
                            </p>
                          )}
                          <p className="mt-0.5 text-[10px] sm:text-xs text-[#5a685e]">
                            {new Intl.DateTimeFormat("id-ID", {
                              dateStyle: "medium",
                              timeStyle: "short",
                              timeZone: "Asia/Jakarta",
                            }).format(new Date(k.startDateTime))}{" "}
                            • {k.location}
                          </p>
                        </div>
                      ))}
                    </div>
                  )}
                </div>

                <div className="mt-2 text-center text-xs text-[#5a685e] shrink-0">
                  Informasi kajian: Hubungi Pengurus Takmir Masjid Abu Dzar
                </div>
              </div>
            </div>
          </div>
        )}

        {/* SLIDE 4: ISLAMIC ADVICE & HADITH (No Slide Title) */}
        {slide === 4 && (
          <div className="w-full max-w-7xl mx-auto h-full min-h-0 flex flex-col justify-center animate-fade-in overflow-hidden">
            <div className="w-full h-full min-h-0 rounded-2xl sm:rounded-3xl border border-[#ded5c4] bg-gradient-to-br from-[#fdfbf7] via-[#f7f3ea] to-[#f1eae0] p-6 sm:p-10 lg:p-12 text-center text-[#19261f] shadow-xl flex flex-col items-center justify-between overflow-hidden">
              <div className="flex-1 min-h-0 flex flex-col items-center justify-center my-auto max-w-4xl mx-auto px-4 overflow-hidden">
                {data.advice.length === 0 ? (
                  <div className="space-y-4 sm:space-y-6">
                    <p className="font-arabic text-2xl sm:text-4xl lg:text-5xl text-[#8a6820] leading-relaxed font-bold">
                      إِنَّ الصَّلَاةَ تَنْهَىٰ عَنِ الْفَحْشَاءِ وَالْمُنكَرِ
                    </p>
                    <p className="text-lg sm:text-2xl lg:text-3xl font-bold text-[#19261f] leading-relaxed break-words">
                      “Sesungguhnya shalat itu mencegah dari perbuatan-perbuatan keji dan mungkar.”
                    </p>
                    <p className="text-xs sm:text-sm font-bold uppercase tracking-wider text-[#2d946e]">
                      QS. Al-Ankabut: 45
                    </p>
                  </div>
                ) : (
                  <div key={adviceIndex} className="animate-fade-in space-y-4 sm:space-y-6">
                    <p className="text-lg sm:text-2xl lg:text-3xl font-bold leading-relaxed text-[#19261f] break-words">
                      “{data.advice[adviceIndex % data.advice.length].content}”
                    </p>
                    <p className="text-sm sm:text-base font-bold text-[#8a6820]">
                      {data.advice[adviceIndex % data.advice.length].sourceReference ||
                        data.advice[adviceIndex % data.advice.length].authorOrSource ||
                        "Hadits Shahih"}
                    </p>
                  </div>
                )}
              </div>

              <div className="shrink-0 w-full flex items-center justify-between text-xs text-[#5a685e] border-t border-[#ded5c4]/60 pt-2 px-1">
                <span>Pondok Tahfizh Plus Abu Dzar</span>
                <span className="text-[#8a6820] font-semibold">Tausiyah Harian</span>
              </div>
            </div>
          </div>
        )}

        {/* SLIDE 5: SPECIAL ANNOUNCEMENT (DUKA CITA / TABLIGH AKBAR / TARAWIH / UMUM) */}
        {slide === 5 && hasSpecialAnnouncement && (() => {
          const ann = data.display.themeSettings?.specialAnnouncement;
          if (!ann || !ann.enabled) return null;

          if (ann.type === "duka") {
            return (
              <div className="w-full max-w-7xl mx-auto h-full min-h-0 flex flex-col justify-center animate-fade-in overflow-hidden">
                <div className="w-full h-full min-h-0 rounded-2xl sm:rounded-3xl border-2 border-amber-500/40 bg-gradient-to-br from-[#0c1a13] via-[#08130d] to-[#040a07] p-6 sm:p-10 lg:p-12 text-center text-white shadow-2xl flex flex-col items-center justify-between overflow-hidden relative">
                  <div className="pointer-events-none absolute inset-0 bg-radial-gradient from-amber-500/10 via-transparent to-transparent" />

                  {/* Arabic Kaligrafi */}
                  <div className="relative z-10 font-arabic text-3xl sm:text-5xl lg:text-6xl text-[#eddcb2] leading-relaxed font-bold tracking-wide">
                    إِنَّا لِلَّٰهِ وَإِنَّا إِلَيْهِ رَاجِعُونَ
                  </div>

                  <div className="relative z-10 flex-1 min-h-0 flex flex-col items-center justify-center my-auto max-w-4xl mx-auto px-4 overflow-hidden">
                    <span className="inline-block rounded-full bg-amber-400/15 border border-amber-400/40 px-4 py-1 text-xs sm:text-sm font-bold uppercase tracking-widest text-amber-300">
                      {ann.subtitle || "BERITA DUKA CITA"}
                    </span>

                    {ann.personName && (
                      <h2 className="mt-3 text-3xl sm:text-5xl lg:text-6xl font-black text-white tracking-tight break-words">
                        {ann.personName}
                      </h2>
                    )}

                    {ann.details && (
                      <div className="mt-4 max-w-3xl rounded-2xl bg-white/5 border border-white/10 p-4 sm:p-6 backdrop-blur-md">
                        <p className="whitespace-pre-line break-words text-base sm:text-xl lg:text-2xl font-medium text-slate-200 leading-relaxed">
                          {ann.details}
                        </p>
                      </div>
                    )}

                    {ann.notes && (
                      <p className="mt-4 text-xs sm:text-base italic text-[#b8d4c5] max-w-2xl">
                        &ldquo;{ann.notes}&rdquo;
                      </p>
                    )}
                  </div>

                  <div className="relative z-10 shrink-0 w-full flex items-center justify-between text-xs text-[#8ca898] border-t border-white/10 pt-2 px-1">
                    <span>{data.mosque.name}</span>
                    <span className="text-amber-300 font-semibold">Semoga Husnul Khatimah</span>
                  </div>
                </div>
              </div>
            );
          }

          if (ann.type === "kajian") {
            return (
              <div className="w-full max-w-7xl mx-auto h-full min-h-0 flex flex-col justify-center animate-fade-in overflow-hidden">
                <div className="w-full h-full min-h-0 rounded-2xl sm:rounded-3xl border-2 border-[#2d946e]/40 bg-gradient-to-br from-[#fdfbf7] via-[#f3f9f5] to-[#e8f5ee] p-6 sm:p-10 lg:p-12 text-center text-[#19261f] shadow-2xl flex flex-col items-center justify-between overflow-hidden">
                  <div className="flex-1 min-h-0 flex flex-col items-center justify-center my-auto max-w-4xl mx-auto px-4 overflow-hidden">
                    <span className="inline-block rounded-full bg-[#2d946e] px-4 py-1 text-xs sm:text-sm font-bold uppercase tracking-widest text-white shadow-md">
                      {ann.subtitle || "TABLIGH AKBAR & KAJIAN SPESIAL"}
                    </span>

                    <h2 className="mt-3 text-3xl sm:text-5xl lg:text-6xl font-black text-[#19261f] tracking-tight">
                      {ann.title}
                    </h2>

                    {ann.personName && (
                      <p className="mt-3 text-xl sm:text-3xl lg:text-4xl font-extrabold text-[#1e6149]">
                        Bersama: {ann.personName}
                      </p>
                    )}

                    {ann.details && (
                      <div className="mt-4 max-w-3xl rounded-2xl bg-white border border-[#ded5c4] p-4 sm:p-6 shadow-sm">
                        <p className="whitespace-pre-line break-words text-sm sm:text-lg lg:text-xl font-semibold text-[#3a4c41] leading-relaxed">
                          {ann.details}
                        </p>
                      </div>
                    )}

                    {ann.notes && (
                      <p className="mt-3 text-xs sm:text-sm font-medium text-[#5a685e]">
                        {ann.notes}
                      </p>
                    )}
                  </div>

                  <div className="shrink-0 w-full flex items-center justify-between text-xs text-[#5a685e] border-t border-[#ded5c4] pt-2 px-1">
                    <span>{data.mosque.name}</span>
                    <span className="text-[#2d946e] font-bold">Terbuka Untuk Umum</span>
                  </div>
                </div>
              </div>
            );
          }

          // Umum / Buka Puasa
          return (
            <div className="w-full max-w-7xl mx-auto h-full min-h-0 flex flex-col justify-center animate-fade-in overflow-hidden">
              <div className="w-full h-full min-h-0 rounded-2xl sm:rounded-3xl border-2 border-teal-500/40 bg-gradient-to-br from-[#fcfbf9] via-[#edf7f4] to-[#e4f3ee] p-6 sm:p-10 lg:p-12 text-center text-[#19261f] shadow-2xl flex flex-col items-center justify-between overflow-hidden">
                <div className="flex-1 min-h-0 flex flex-col items-center justify-center my-auto max-w-4xl mx-auto px-4 overflow-hidden">
                  <span className="inline-block rounded-full bg-teal-700 px-4 py-1 text-xs sm:text-sm font-bold uppercase tracking-widest text-white shadow-md">
                    {ann.subtitle || "PENGUMUMAN DKM"}
                  </span>

                  <h2 className="mt-3 text-3xl sm:text-5xl lg:text-6xl font-black text-[#19261f] tracking-tight">
                    {ann.title}
                  </h2>

                  {ann.personName && (
                    <p className="mt-2 text-xl sm:text-2xl lg:text-3xl font-bold text-[#1e6149]">
                      {ann.personName}
                    </p>
                  )}

                  {ann.details && (
                    <div className="mt-4 max-w-3xl rounded-2xl bg-white border border-[#ded5c4] p-4 sm:p-6 shadow-sm">
                      <p className="whitespace-pre-line break-words text-sm sm:text-lg lg:text-xl font-semibold text-[#3a4c41] leading-relaxed">
                        {ann.details}
                      </p>
                    </div>
                  )}

                  {ann.notes && (
                    <p className="mt-3 text-xs sm:text-sm font-medium text-[#5a685e]">
                      {ann.notes}
                    </p>
                  )}
                </div>

                <div className="shrink-0 w-full flex items-center justify-between text-xs text-[#5a685e] border-t border-[#ded5c4] pt-2 px-1">
                  <span>{data.mosque.name}</span>
                  <span className="text-teal-700 font-bold">Pengurus DKM</span>
                </div>
              </div>
            </div>
          );
        })()}

        {/* SLIDE 6: IMAM TARAWIH (MALAM RAMADHAN) */}
        {slide === 6 && hasTarawih && data?.tarawihToday && (
          <div className="w-full max-w-7xl mx-auto h-full min-h-0 flex flex-col justify-center animate-fade-in overflow-hidden">
            <div className="w-full h-full min-h-0 rounded-2xl sm:rounded-3xl border-2 border-emerald-400/40 bg-gradient-to-br from-[#0c1a13] via-[#0a2a1d] to-[#04120b] p-6 sm:p-10 lg:p-12 text-center text-white shadow-2xl flex flex-col items-center justify-between overflow-hidden relative">
              <div className="pointer-events-none absolute inset-0 bg-radial-gradient from-emerald-400/10 via-transparent to-transparent" />

              <div className="relative z-10 flex items-center gap-2 rounded-full bg-emerald-400/15 border border-emerald-300/40 px-4 py-1 text-xs sm:text-sm font-bold uppercase tracking-widest text-emerald-200">
                <Moon className="h-4 w-4" />
                <span>Imam Tarawih Malam Ini</span>
              </div>

              <div className="relative z-10 flex-1 min-h-0 flex flex-col items-center justify-center my-auto max-w-4xl mx-auto px-4 overflow-hidden">
                <div className="font-arabic text-3xl sm:text-5xl lg:text-6xl text-[#eddcb2] font-bold leading-relaxed">
                  التراويح
                </div>
                <h2
                  className={`mt-4 font-black tracking-tight text-white break-words ${
                    data.tarawihToday.imamName2
                      ? "text-3xl sm:text-5xl lg:text-6xl"
                      : "text-4xl sm:text-6xl lg:text-7xl"
                  }`}
                >
                  {tarawihImamText}
                </h2>
                {data.tarawihToday.notes && (
                  <p className="mt-4 max-w-2xl text-sm sm:text-lg lg:text-xl font-medium text-[#b8d4c5]">
                    {data.tarawihToday.notes}
                  </p>
                )}
              </div>

              <div className="relative z-10 shrink-0 w-full flex items-center justify-between text-xs text-[#8ca898] border-t border-white/10 pt-2 px-1">
                <span>{data.mosque.name}</span>
                <span className="text-emerald-300 font-semibold">
                  Ramadhan Kareem
                </span>
              </div>
            </div>
          </div>
        )}
      </main>

      {/* Bottom Running Text Ticker */}
      {data.display.tickerEnabled && !isPrayerOverlayVisible && (
        <footer className="relative z-10 shrink-0 overflow-hidden border-t border-[#ded5c4] bg-[#fbf9f4] py-1.5 sm:py-2 text-[#19261f]">
          <div className="flex items-center w-full">
            <div className="z-10 flex shrink-0 items-center bg-[#2d946e] px-2.5 py-0.5 text-[9px] font-bold uppercase text-white shadow-sm sm:px-3 sm:py-1 sm:text-xs">
              <span>INFO MASJID</span>
            </div>
            <div className="flex-1 overflow-hidden min-w-0 relative flex items-center">
              <div
                key={tickerContent}
                className="flex min-w-max animate-marquee-tv"
                style={{ animationDuration: `${tickerDuration}s` }}
              >
                <span className="shrink-0 whitespace-nowrap pl-4">{tickerContent}</span>
                <span aria-hidden="true" className="shrink-0 whitespace-nowrap pl-4">
                  {tickerContent}
                </span>
              </div>
            </div>
          </div>
        </footer>
      )}

      {/* Offline Status Warning Indicator */}
      {!connected && (
        <div className="absolute bottom-16 right-3 z-40 flex max-w-[calc(100%-1.5rem)] items-center gap-2 rounded-xl bg-red-600/90 px-3 py-2 text-[10px] font-bold text-white shadow-2xl backdrop-blur sm:bottom-14 sm:right-6 sm:px-4 sm:py-2.5 sm:text-xs">
          <WifiOff className="h-4 w-4 shrink-0" />
          <span>Koneksi Offline — Menampilkan Data Tersimpan</span>
          {loadFailed && (
            <button
              type="button"
              onClick={() => void load()}
              className="rounded-lg bg-white/20 px-2 py-1 font-bold hover:bg-white/30"
            >
              Coba Lagi
            </button>
          )}
        </div>
      )}

      {/* Floating Controls (WakeLock, Mute, Fullscreen) */}
      {renderFloatingControls()}
    </div>
  );
}
