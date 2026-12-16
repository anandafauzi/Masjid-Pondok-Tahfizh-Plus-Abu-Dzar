import { redirect } from "next/navigation";
import { isAppWebView } from "@/lib/app-mode";
import { AdzanIqamahAppPage } from "./adzan-iqamah-app";

export const dynamic = "force-dynamic";
export const revalidate = 0;

export default async function AdzanIqamahPage() {
  const appMode = await isAppWebView();
  // Halaman Adzan–Iqamah hanya dipertahankan untuk aplikasi Android.
  // Pengunjung website dialihkan ke beranda; backend/API tidak diubah.
  if (!appMode) redirect("/");
  return <AdzanIqamahAppPage />;
}
