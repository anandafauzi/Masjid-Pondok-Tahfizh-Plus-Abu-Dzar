import { describe, expect, it } from "vitest";
import { getWeatherDescription, normalizeWeatherResponse } from "@/lib/weather";

const validCurrent = {
  time: "2026-12-16T23:00",
  temperature_2m: 25.4,
  relative_humidity_2m: 99,
  is_day: 0,
  weather_code: 3,
};

describe("normalizeWeatherResponse", () => {
  it("memakai nilai observasi asli tanpa mengarang fallback", () => {
    expect(
      normalizeWeatherResponse({ current: validCurrent }, "Rumpin, Bogor"),
    ).toEqual({
      temperature: 25,
      humidity: 99,
      condition: "Berawan Tebal",
      icon: "☁️",
      locationName: "Rumpin, Bogor",
      observedAt: "23:00",
    });
  });

  it.each([
    ["suhu hilang", { temperature_2m: null }],
    ["kelembapan di luar rentang", { relative_humidity_2m: 140 }],
    ["kode cuaca tidak valid", { weather_code: 123 }],
    ["is_day tidak valid", { is_day: 2 }],
    ["waktu observasi hilang", { time: null }],
  ])("menolak data %s", (_label, patch) => {
    expect(
      normalizeWeatherResponse(
        { current: { ...validCurrent, ...patch } },
        "Rumpin, Bogor",
      ),
    ).toBeNull();
  });

  it("menolak payload tanpa current", () => {
    expect(normalizeWeatherResponse({}, "Rumpin, Bogor")).toBeNull();
    expect(normalizeWeatherResponse(null, "Rumpin, Bogor")).toBeNull();
  });
});

describe("getWeatherDescription", () => {
  it("tidak menyebut kode tidak dikenal sebagai cerah", () => {
    expect(getWeatherDescription(123).condition).toBe("Cuaca Tidak Diketahui");
  });

  it("membedakan siang dan malam untuk langit cerah", () => {
    expect(getWeatherDescription(0, 1).condition).toBe("Cerah");
    expect(getWeatherDescription(0, 0).condition).toBe("Cerah Berbintang");
  });
});
