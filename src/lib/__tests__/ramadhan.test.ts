import { describe, expect, it } from "vitest";
import {
  findTarawihWindow,
  isRamadhan,
  isRamadhanDate,
  isTarawihNight,
} from "@/lib/ramadhan";

describe("deteksi Ramadhan (Hijriah Umm al-Qura, WIB)", () => {
  it("mengenali tanggal di bulan Ramadhan", () => {
    expect(isRamadhanDate("2026-03-19")).toBe(true);
    expect(isRamadhanDate("2027-02-18")).toBe(true);
    expect(isRamadhan(new Date("2027-02-18T04:00:00.000Z"))).toBe(true);
  });

  it("tidak menganggap bulan sebelum/sesudah Ramadhan sebagai Ramadhan", () => {
    expect(isRamadhanDate("2026-02-17")).toBe(false);
    expect(isRamadhanDate("2026-11-18")).toBe(false);
    expect(isRamadhanDate("2027-03-19")).toBe(false);
  });

  it("menolak tanggal yang tidak valid", () => {
    expect(isRamadhanDate("")).toBe(false);
    expect(isRamadhanDate("18-11-2026")).toBe(false);
    expect(isRamadhanDate("2026-02-31")).toBe(false);
  });
});

describe("malam Tarawih (malam mendahului siang)", () => {
  it("malam pertama jatuh sebelum tanggal 1 Ramadhan", () => {
    // 1 Ramadhan 1447 = 18 Feb 2026, sehingga malam Tarawih pertama = 17 Feb.
    expect(isRamadhanDate("2026-02-18")).toBe(true);
    expect(isTarawihNight("2026-02-17")).toBe(true);
    expect(isTarawihNight("2026-02-16")).toBe(false);
  });

  it("malam terakhir bukan malam Idul Fitri", () => {
    // Hari terakhir puasa 1447 = 19 Mar 2026, malam terakhir Tarawih = 18 Mar.
    expect(isRamadhanDate("2026-03-19")).toBe(true);
    expect(isTarawihNight("2026-03-18")).toBe(true);
    expect(isTarawihNight("2026-03-19")).toBe(false);
  });

  it("menolak tanggal yang tidak valid", () => {
    expect(isTarawihNight("")).toBe(false);
    expect(isTarawihNight("18-11-2026")).toBe(false);
    expect(isTarawihNight("2026-02-31")).toBe(false);
  });
});

describe("rentang malam Tarawih sebulan", () => {
  it("mengambil seluruh malam Ramadhan dari tengah bulan", () => {
    expect(findTarawihWindow("2026-03-01")).toEqual({
      start: "2026-02-17",
      end: "2026-03-18",
    });
    expect(findTarawihWindow("2026-02-17")).toEqual({
      start: "2026-02-17",
      end: "2026-03-18",
    });
  });

  it("mencari Ramadhan terdekat bila belum masuk bulan Ramadhan", () => {
    expect(findTarawihWindow("2026-02-16")).toEqual({
      start: "2026-02-17",
      end: "2026-03-18",
    });
    expect(findTarawihWindow("2027-01-10")).toEqual({
      start: "2027-02-07",
      end: "2027-03-07",
    });
  });

  it("mengembalikan null bila tidak ada malam Tarawih dalam rentang pencarian", () => {
    expect(findTarawihWindow("2026-12-02")).toBeNull();
    expect(findTarawihWindow("")).toBeNull();
  });
});
