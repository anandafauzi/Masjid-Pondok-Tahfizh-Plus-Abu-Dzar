import { describe, expect, it } from "vitest";
import { render, screen } from "@testing-library/react";
import { TarawihTvPreview } from "@/components/admin/tarawih-tv-preview";

describe("pratinjau layar TV Imam Tarawih", () => {
  it("menampilkan nama imam dan catatan pada malam Tarawih", () => {
    // Malam sebelum 1 Ramadhan 1447 (18 Feb 2026).
    render(
      <TarawihTvPreview
        mosqueName="Masjid Uji"
        date="2026-02-17"
        imamName="Ust. Ahmad"
        imamName2="Ust. Bilal"
        notes="Tarawih 20 rakaat"
      />
    );

    expect(screen.getByText("Tampil di TV malam itu")).toBeTruthy();
    expect(screen.getByText("Ust. Ahmad & Ust. Bilal")).toBeTruthy();
    expect(screen.getByText("Tarawih 20 rakaat")).toBeTruthy();
    expect(screen.getByText("Ramadhan Kareem")).toBeTruthy();
    expect(screen.getByText("Masjid Uji")).toBeTruthy();
  });

  it("memberi tahu bahwa tanggal di luar malam Tarawih tidak tampil", () => {
    render(
      <TarawihTvPreview
        mosqueName="Masjid Uji"
        date="2026-11-18"
        imamName="Ust. Ahmad"
      />
    );

    expect(screen.getByText("Tidak tampil di TV")).toBeTruthy();
    expect(screen.getByText(/bukan malam Tarawih/i)).toBeTruthy();
  });

  it("memakai placeholder saat nama imam belum diisi", () => {
    render(
      <TarawihTvPreview
        mosqueName="Masjid Uji"
        date="2026-02-17"
        imamName=""
      />
    );

    expect(screen.getByText("Nama imam belum diisi")).toBeTruthy();
    expect(screen.getByText("Nama imam belum dipilih")).toBeTruthy();
  });
});
