import { NextResponse } from "next/server";
import { getMosqueSettings, getDisplaySettings } from "@/lib/settings";
import { TIMEZONE } from "@/lib/datetime";
import { normalizeWeatherResponse } from "@/lib/weather";

// Open-Meteo memperbarui data "current" tiap 15 menit. Cache 5 menit membuat
// TV mengambil data baru maksimal 5 menit setelah sumber memperbaruinya.
export const revalidate = 300;

const FALLBACK_LAT = -6.442126;
const FALLBACK_LON = 106.640654;
const UPSTREAM_TIMEOUT_MS = 8000;

function isValidLatitude(value: number): boolean {
  return Number.isFinite(value) && value >= -90 && value <= 90;
}

function isValidLongitude(value: number): boolean {
  return Number.isFinite(value) && value >= -180 && value <= 180;
}

function unavailable(reason: string) {
  // Jangan cache respons gagal: TV harus bisa mencoba lagi segera.
  return NextResponse.json(
    { error: reason },
    { status: 503, headers: { "Cache-Control": "no-store" } },
  );
}

export async function GET() {
  const [mosque, display] = await Promise.all([
    getMosqueSettings(),
    getDisplaySettings(),
  ]);

  const theme = display.themeSettings;
  const locationName = theme?.weatherCity?.trim() || "Rumpin, Bogor";

  // Jangan pakai `||` di sini: latitude/longitude 0 adalah koordinat valid.
  const lat = isValidLatitude(mosque.latitude) ? mosque.latitude : FALLBACK_LAT;
  const lon = isValidLongitude(mosque.longitude)
    ? mosque.longitude
    : FALLBACK_LON;
  const timezone = mosque.timezone || TIMEZONE;

  const url = new URL("https://api.open-meteo.com/v1/forecast");
  url.searchParams.set("latitude", String(lat));
  url.searchParams.set("longitude", String(lon));
  url.searchParams.set(
    "current",
    "temperature_2m,relative_humidity_2m,is_day,weather_code",
  );
  url.searchParams.set("timezone", timezone);
  url.searchParams.set("temperature_unit", "celsius");
  url.searchParams.set("forecast_days", "1");

  try {
    const res = await fetch(url.toString(), {
      next: { revalidate: 300 },
      headers: { "User-Agent": "MasjidAbuDzar-TV/1.0" },
      signal: AbortSignal.timeout(UPSTREAM_TIMEOUT_MS),
    });

    if (!res.ok) {
      return unavailable(`Open-Meteo returned status ${res.status}`);
    }

    const weather = normalizeWeatherResponse(await res.json(), locationName);
    if (!weather) {
      return unavailable("Data cuaca Open-Meteo tidak lengkap atau tidak wajar");
    }

    return NextResponse.json(weather);
  } catch {
    // Tidak mengembalikan angka rekaan. Klien menyimpan pembacaan terakhir
    // yang valid sampai sumber cuaca kembali tersedia.
    return unavailable("Cuaca sementara tidak tersedia");
  }
}
