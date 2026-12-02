import { NextResponse } from "next/server";

export const dynamic = "force-dynamic";

/**
 * Endpoint pembaruan APK Android.
 *
 * CI menerbitkan GitHub Release berisi `latest.json` + `app-release.apk`.
 * Endpoint ini mengambil manifest terbaru agar aplikasi Android cukup
 * menghubungi domain masjid sendiri (bukan langsung ke API GitHub).
 */
const GITHUB_REPO = "anandafauzi/Masjid-Pondok-Tahfizh-Plus-Abu-Dzar";
const MANIFEST_URL = `https://github.com/${GITHUB_REPO}/releases/latest/download/latest.json`;
const CACHE_TTL_MS = 10 * 60 * 1000;

export interface AppUpdateManifest {
  versionCode: number;
  versionName: string;
  apkUrl: string;
  sha256: string;
  notes: string | null;
}

let cached: { at: number; manifest: AppUpdateManifest } | null = null;

function emptyManifest(): AppUpdateManifest {
  return {
    versionCode: 0,
    versionName: "",
    apkUrl: "",
    sha256: "",
    notes: null,
  };
}

function readString(value: unknown): string {
  return typeof value === "string" ? value.trim() : "";
}

function normalizeManifest(value: unknown): AppUpdateManifest {
  const data =
    value && typeof value === "object"
      ? (value as Record<string, unknown>)
      : {};
  const rawCode = data.versionCode;
  const versionCode =
    typeof rawCode === "number"
      ? Math.trunc(rawCode)
      : Math.trunc(Number(rawCode)) || 0;

  return {
    versionCode: Number.isFinite(versionCode) ? Math.max(0, versionCode) : 0,
    versionName: readString(data.versionName),
    apkUrl: readString(data.apkUrl),
    sha256: readString(data.sha256).toLowerCase(),
    notes: readString(data.notes) || null,
  };
}

export async function GET() {
  if (cached && Date.now() - cached.at < CACHE_TTL_MS) {
    return NextResponse.json(cached.manifest, {
      headers: { "Cache-Control": "public, max-age=300" },
    });
  }

  try {
    const response = await fetch(MANIFEST_URL, {
      cache: "no-store",
      redirect: "follow",
      headers: {
        Accept: "application/json",
        "User-Agent": "MasjidAbuDzarApp/1.0",
      },
    });
    if (!response.ok) {
      throw new Error(`GitHub release ${response.status}`);
    }

    const manifest = normalizeManifest(await response.json());
    if (manifest.versionCode <= 0 || !manifest.apkUrl) {
      throw new Error("Manifest pembaruan tidak lengkap");
    }
    if (!/^https:\/\//i.test(manifest.apkUrl)) {
      throw new Error("URL APK pembaruan tidak valid");
    }

    cached = { at: Date.now(), manifest };
    return NextResponse.json(manifest, {
      headers: { "Cache-Control": "public, max-age=300" },
    });
  } catch (error) {
    console.error("Gagal memuat manifest pembaruan Android", error);
    return NextResponse.json(cached?.manifest ?? emptyManifest(), {
      headers: { "Cache-Control": "no-store" },
    });
  }
}
