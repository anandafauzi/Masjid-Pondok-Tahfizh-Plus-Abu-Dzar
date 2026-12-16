export interface WeatherInfo {
  temperature: number;
  humidity: number;
  condition: string;
  icon: string;
  locationName: string;
  /** Jam observasi Open-Meteo (HH:mm) sesuai timezone masjid. */
  observedAt?: string;
  /**
   * @deprecated Fallback angka sudah tidak dipakai. Field ini hanya untuk
   * kompatibilitas dengan klien lama yang masih mengeceknya.
   */
  isFallback?: boolean;
}

interface WeatherDescription {
  condition: string;
  icon: string;
}

export function getWeatherDescription(
  code: number,
  isDay: number = 1,
): WeatherDescription {
  switch (code) {
    case 0:
      return isDay
        ? { condition: "Cerah", icon: "☀️" }
        : { condition: "Cerah Berbintang", icon: "🌙" };
    case 1:
      return isDay
        ? { condition: "Cerah Berawan", icon: "🌤️" }
        : { condition: "Berawan Malam", icon: "☁️" };
    case 2:
      return { condition: "Sebagian Berawan", icon: "⛅" };
    case 3:
      return { condition: "Berawan Tebal", icon: "☁️" };
    case 45:
    case 48:
      return { condition: "Berkabut", icon: "🌫️" };
    case 51:
    case 53:
    case 55:
      return { condition: "Gerimis Halus", icon: "🌦️" };
    case 56:
    case 57:
      return { condition: "Gerimis Beku", icon: "🌧️" };
    case 61:
    case 63:
      return { condition: "Hujan Ringan", icon: "🌧️" };
    case 65:
      return { condition: "Hujan Lebat", icon: "🌧️" };
    case 66:
    case 67:
      return { condition: "Hujan Beku", icon: "🌧️" };
    case 71:
    case 73:
    case 75:
    case 77:
      return { condition: "Salju", icon: "❄️" };
    case 80:
    case 81:
    case 82:
      return { condition: "Hujan Lokal", icon: "🌧️" };
    case 85:
    case 86:
      return { condition: "Hujan Salju", icon: "❄️" };
    case 95:
      return { condition: "Hujan Petir", icon: "⛈️" };
    case 96:
    case 99:
      return { condition: "Hujan Petir & Es", icon: "⛈️" };
    default:
      return { condition: "Cuaca Tidak Diketahui", icon: "🌡️" };
  }
}

function isFiniteNumber(value: unknown): value is number {
  return typeof value === "number" && Number.isFinite(value);
}

/**
 * Validasi respons Open-Meteo sebelum ditampilkan di TV.
 * Mengembalikan null bila data tidak lengkap/tidak wajar, sehingga klien
 * bisa mempertahankan pembacaan terakhir yang valid alih-alih angka palsu.
 */
export function normalizeWeatherResponse(
  payload: unknown,
  locationName: string,
): WeatherInfo | null {
  if (!payload || typeof payload !== "object") return null;

  const current = (payload as { current?: unknown }).current;
  if (!current || typeof current !== "object") return null;

  const raw = current as Record<string, unknown>;
  const temperature = raw.temperature_2m;
  const humidity = raw.relative_humidity_2m;
  const code = raw.weather_code;
  const isDay = raw.is_day;
  const time = raw.time;

  if (!isFiniteNumber(temperature) || temperature < -90 || temperature > 60) {
    return null;
  }
  if (!isFiniteNumber(humidity) || humidity < 0 || humidity > 100) {
    return null;
  }
  if (!Number.isInteger(code) || (code as number) < 0 || (code as number) > 99) {
    return null;
  }
  if (isDay !== 0 && isDay !== 1) return null;
  if (typeof time !== "string" || !/^\d{4}-\d{2}-\d{2}T\d{2}:\d{2}/.test(time)) {
    return null;
  }

  const { condition, icon } = getWeatherDescription(code as number, isDay);

  return {
    temperature: Math.round(temperature),
    humidity: Math.round(humidity),
    condition,
    icon,
    locationName,
    observedAt: time.slice(11, 16),
  };
}
