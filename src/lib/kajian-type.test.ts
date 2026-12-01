import { describe, expect, it } from "vitest";
import { isPlaceholderSpeaker } from "@/lib/kajian-type";

describe("isPlaceholderSpeaker", () => {
  it("menganggap nama kosong sebagai placeholder", () => {
    expect(isPlaceholderSpeaker("")).toBe(true);
    expect(isPlaceholderSpeaker("   ")).toBe(true);
    expect(isPlaceholderSpeaker(null)).toBe(true);
    expect(isPlaceholderSpeaker(undefined)).toBe(true);
  });

  it("menganggap penanda libur sebagai placeholder", () => {
    expect(isPlaceholderSpeaker("Libur")).toBe(true);
    expect(isPlaceholderSpeaker("libur")).toBe(true);
    expect(isPlaceholderSpeaker("Tidak ada kajian")).toBe(true);
    expect(isPlaceholderSpeaker("-")).toBe(true);
  });

  it("mempertahankan nama pemateri yang sebenarnya", () => {
    expect(isPlaceholderSpeaker("Ust. Ahmad")).toBe(false);
    expect(isPlaceholderSpeaker(" Ust. Ahmad ")).toBe(false);
  });
});
