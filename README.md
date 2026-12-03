# Sistem Informasi Masjid Pondok Tahfizh Plus Abu Dzar

Aplikasi web + PWA + TV Display untuk Masjid Pondok Tahfizh Plus Abu Dzar
(Rumpin, Kabupaten Bogor). Menyajikan jadwal shalat, jadwal imam/muadzin,
khatib Jumat, kajian, countdown adzan–iqamah, dan panel admin lengkap.

## Fitur

- **Web publik**: beranda, jadwal shalat 7 hari, jadwal imam & muadzin,
  khatib Jumat, kajian, serta hitung mundur adzan–iqamah.
- **TV Display** (`/tv`): 5 slide otomatis (shalat, imam, Jumat, kajian,
  nasihat), jam & tanggal, running text, countdown iqamah. Saat koneksi
  terputus, data terakhir tetap ditampilkan dengan indikator offline.
- **Mode khutbah Jumat**: TV beralih ke layar khutbah **tanpa hitung mundur
  atau sisa waktu**. Durasi dihitung di server (`endsAt` absolut), hanya satu
  sesi aktif, dapat diperpanjang tanpa mereset sesi, dan berakhir otomatis.
- **Admin panel** (`/admin`): dashboard khutbah, jadwal shalat, imam &
  muadzin, khatib Jumat, kajian, iqamah, nasihat, running text, pengaturan TV,
  pengaturan masjid, pengguna (khusus Super Admin), dan log aktivitas.
- **Jadwal kajian tetap**: kajian rutin mingguan cukup dibuat sekali (acuan
  hari dan jam), lalu tampil otomatis setiap pekan tanpa input tanggal ulang.
  Satu pertemuan dapat dipindahkan ke hari/jam lain **atau diliburkan** tanpa
  mengubah pekan lainnya, dan dapat dikembalikan ke jadwal semula. Kajian juga
  bisa dibuat sebagai **Libur** penuh (jenis kajian) bila seluruh serinya
  tidak ada.
- **Pengingat Email terjadwal**: pengingat otomatis lewat Resend ke imam dan
  khatib Jumat. Offset H- dan jam kirim WIB, serta template imam/khatib, bisa
  diubah admin; muadzin tidak menerima email. Tersedia pratinjau langsung,
  kirim manual, dan riwayat.
- **Rotasi berbasis tanggal**: urutan imam/khatib dihitung dari tanggal
  berlaku, bukan counter perangkat, dan urutannya dapat diubah dari panel
  admin (tombol naik/turun).
- **PWA**: dapat dipasang di perangkat, ikon 192/512, service worker, halaman
  offline.

## Prasyarat

- Node.js 20 atau lebih baru
- PostgreSQL 14 atau lebih baru
- npm

## Instalasi

1. Pasang dependensi:

   ```bash
   npm install
   ```

2. Siapkan environment:

   ```bash
   copy .env.example .env     # Windows
   # cp .env.example .env     # macOS/Linux
   ```

   Sesuaikan `DATABASE_URL` dengan PostgreSQL Anda. Buat `NEXTAUTH_SECRET`:

   ```bash
   node -e "console.log(require('crypto').randomBytes(32).toString('base64'))"
   ```

3. Buat database (contoh dengan `psql`). Gunakan encoding **UTF8** agar teks
   Arab/Unicode dapat disimpan:

   ```sql
   CREATE DATABASE masjid_abu_dzar WITH ENCODING 'UTF8' TEMPLATE template0;
   ```

   > Di Windows, database yang dibuat tanpa opsi encoding dapat mewarisi
   > encoding `WIN1252` dan menolak karakter Unicode. Jika sudah terlanjur
   > dibuat, buat ulang dengan perintah di atas.

4. Sinkronkan skema dan isi data awal:

   ```bash
   npm run db:push
   npm run db:seed
   ```

   Untuk migrasi berversi di produksi gunakan `npm run db:migrate`.

5. Jalankan aplikasi:

   ```bash
   npm run dev
   ```

   Buka <http://localhost:3000>.

## Menjalankan dengan Docker

Cara tercepat untuk produksi:

```bash
cp .env.example .env   # lalu isi POSTGRES_PASSWORD & NEXTAUTH_SECRET
docker compose up -d --build
```

Skema database dan seed dijalankan otomatis saat container start.
Panduan lengkap (update, backup, restore, troubleshooting) ada di
[`DEPLOYMENT.md`](./DEPLOYMENT.md).

## Akun Admin Awal

- Email: `fauzi@abudzar.sch.id`
- Password: `masjidabudzar`

> Kredensial di atas hanya dipakai saat akun pertama kali dibuat. Menjalankan
> `npm run db:seed` lagi **tidak** mereset password. Untuk mengganti email atau
> password awal, set `SEED_ADMIN_EMAIL` / `SEED_ADMIN_PASSWORD` sebelum seed.

> Segera ubah password setelah login pertama melalui menu **Pengguna**.

## Perintah Berguna

| Perintah | Keterangan |
| --- | --- |
| `npm run dev` | Jalankan mode pengembangan |
| `npm run build` | Build produksi |
| `npm start` | Jalankan hasil build |
| `npm run lint` | Jalankan ESLint |
| `npm run typecheck` | Cek tipe TypeScript |
| `npm run db:push` | Sinkronkan skema ke database (tanpa file migrasi) |
| `npm run db:migrate` | Buat & terapkan migrasi |
| `npm run db:seed` | Isi data awal |
| `npm run db:studio` | Buka Prisma Studio |

## TV Display

- Buka `/tv` di browser, lalu tekan **F11** (atau mode fullscreen) pada
  perangkat TV.
- Konten diambil dari `/api/public/tv-data` setiap 20 detik.
- Saat khutbah aktif, TV menampilkan nama khatib & tema tanpa hitung mundur.
  Setelah `endsAt`, TV kembali normal otomatis.
- Saat offline, data terakhir tetap tampil dan muncul indikator offline.

## PWA

- Service worker hanya didaftarkan pada build produksi (`npm run build`
  lalu `npm start`).
- Ikon berada di `public/icon-192.png` dan `public/icon-512.png`. Untuk
  membuat ulang ikon:

  ```bash
  node scripts/generate-icons.js
  ```

## Aplikasi Android (APK)

Folder `android/` berisi aplikasi native Jetpack Compose dan menambahkan
kemampuan native:

- Saat pertama dibuka, aplikasi meminta izin **Notifikasi** dan (di Android 12+)
  **Alarm & pengingat** agar adzan tepat waktu.
- Notifikasi *ongoing* di status bar menampilkan waktu shalat berikutnya, imam,
  muadzin, dan hitung mundur iqamah tanpa perlu membuka aplikasi.
- Saat adzan, aplikasi memutar MP3 yang dipilih di menu adzan. Jika HP dalam
  mode silent/getar atau DND, audio dilewati dan hanya notifikasi yang muncul.
- Jadwal diambil dari `/api/public/tv-data` untuk hari ini dan besok (WIB),
  sehingga notifikasi tetap punya data petugas setelah shalat terakhir.
  **Perubahan endpoint ini ikut terdeploy bersama aplikasi web.**
- **Pembaruan dalam aplikasi**: aplikasi mengecek
  `/api/public/app-update`, mengunduh APK GitHub Release langsung ke
  penyimpanan privat aplikasi (tanpa browser), memverifikasi **SHA-256**, nama
  paket, dan nomor versi, lalu membuka installer Android secara otomatis.
  File unduhan disimpan di `filesDir/updates`; bila file dihapus, aplikasi
  mengunduhnya lagi. Aplikasi memakai `REQUEST_INSTALL_PACKAGES` hanya untuk
  memasang APK resmi dari rilis masjid ini. Play Protect tetap bisa memindai
  APK non-Play, jadi build harus selalu bersih dan ditandatangani dengan
  keystore resmi.

### Merilis versi Android baru

1. Naikkan `versionCode` dan `versionName` di
   `android/app/build.gradle.kts` (mis. `44` → `45`, `2.7.16` → `2.7.17`).
2. Sesuaikan teks `notes` pada step **Prepare update manifest** di
   `.github/workflows/build-apk.yml` agar pengguna tahu isi pembaruan.
3. Commit perubahan, lalu push tag:
   ```bash
   git push origin main
   git tag android-v2.7.17
   git push origin android-v2.7.17
   ```
4. Workflow **Build Android APK** akan membangun APK signed, menghitung
   SHA-256, membuat GitHub Release, dan mengunggah `app-release.apk` +
   `latest.json` (berisi hash APK).
5. Aplikasi versi lama akan menampilkan pembaruan pada pengecekan berikutnya,
   lalu mengunduh, memverifikasi, dan membuka installer Android di dalam
   aplikasi.

Build APK debug/lokal (butuh JDK 17 dan Android SDK):

```bash
cd android
./gradlew assembleDebug          # Windows: .\gradlew.bat assembleDebug
```

Hasil: `android/app/build/outputs/apk/debug/app-debug.apk`. Untuk APK signed,
workflow CI memakai secrets keystore yang sudah dikonfigurasi.

## Pengingat Email

Pengingat otomatis dikirim kepada **imam dan khatib** sesuai jadwal yang diatur
di **Admin → Pengingat Email**: admin bebas memilih offset **H- berapa** (0 =
hari H, maksimal 30) dan **jam kirim WIB**. Alamat email diambil dari
**Admin → Data Petugas**. Muadzin tetap tampil di jadwal, aplikasi, dan layar
TV, tetapi sengaja tidak dikirimi email pengingat.

Pengiriman memakai **Resend** lewat API resminya. Gateway WhatsApp/SMS pihak
ketiga tidak dipakai. Paket gratis Resend menyediakan 3.000 email/bulan dan
100 email/hari, cukup untuk kebutuhan pengingat masjid.

1. Isi alamat email setiap petugas di menu **Data Petugas**.
2. Siapkan Resend:
   - Buat akun di <https://resend.com>, lalu buat **API key** dengan izin kirim
     email.
   - Verifikasi domain masjid di **Domains**. Ikuti petunjuk Resend untuk
     menambahkan record **SPF**, **DKIM**, dan **DMARC** agar email tidak masuk
     spam.
   - Gunakan alamat dari domain yang sudah diverifikasi sebagai `EMAIL_FROM`.
     Alamat `onboarding@resend.dev` hanya bisa mengirim ke email pemilik akun,
     jadi jangan dipakai untuk produksi.
3. Isi `.env`:

   ```env
   RESEND_API_KEY="re_..."
   EMAIL_FROM="pengingat@domain-masjid.example"
   CRON_SECRET="string-acak-panjang"
   ```

   Tidak perlu message template atau proses persetujuan pesan. Panduan Resend:
   <https://resend.com/docs>.
4. Di **Admin → Pengingat Email**, atur offset H-, jam kirim WIB, dan dua
   template pesan yang terpisah (**Imam** dan **Khatib**). Variabel yang bisa
   dipakai: `{nama}`, `{masjid}`, `{tanggal}`, `{tugas}`, `{daftar_tugas}`.
   Pratinjau pesan berubah seketika saat kolom template diedit, sebelum tombol
   **Simpan pengaturan** ditekan. Jika seseorang memiliki tugas imam sekaligus
   khatib, template **khatib** yang dipakai.
5. Pratinjau penerima, kirim manual, dan lihat riwayat di halaman yang sama.
   Tombol kirim hanya aktif bila `RESEND_API_KEY` dan `EMAIL_FROM` sudah terisi.
6. Pengiriman tetap otomatis lewat cron harian
   `/api/cron/h-1-reminders` (header `Authorization: Bearer <CRON_SECRET>`).
   Vercel Cron berjalan dalam UTC; pada paket **Hobby** cron harian hanya bisa
   dipicu sekali per hari dan bisa meleset sampai sekitar ±1 jam. Endpoint
   menghitung target dari jam WIB yang disimpan admin: bila invoke datang
   sebelum jam itu, pengingat yang jatuh tempo sebelumnya dikirim pada invoke
   terdekat. Untuk presisi menit, gunakan scheduler eksternal atau Vercel Pro.

Pengiriman bersifat idempoten: satu penerima hanya menerima satu email per
tanggal tugas (semua tugasnya digabung), dan riwayat disimpan di tabel
`reminder_logs` dengan provider `email`. Pengiriman ulang hanya dilakukan lewat
tombol **Kirim ulang** di panel admin. `vercel.json` memakai jadwal harian
pukul 09.00 UTC (16.00 WIB) sebagai jadwal cron dasar; jam pengiriman yang
dipilih admin tetap dipakai untuk menentukan tanggal target.

Uji tanpa mengirim email:

```bash
curl -H "Authorization: Bearer $CRON_SECRET" \
  "http://localhost:3000/api/cron/h-1-reminders?dryRun=1"
```

## Catatan Teknis

- Zona waktu aplikasi: **Asia/Jakarta (WIB)**. Perhitungan waktu shalat
  menggunakan library `adhan` dengan metode default **MWL** dan Ashar
  **Standar**. Metode, koordinat, dan koreksi menit dapat diubah di
  **Admin → Pengaturan Masjid**. Nama, alamat, dan tautan peta masjid pada
  halaman publik juga dibaca langsung dari pengaturan tersebut.
- Semua tanggal `@db.Date` disimpan pada tengah malam UTC agar tidak bergeser
  oleh zona waktu.
- Autentikasi memakai NextAuth v5 (Credentials + JWT). Proteksi admin
  dilakukan di server melalui `auth()` pada layout `/admin`.
- Service worker ditulis manual (tanpa `next-pwa`), sehingga tidak
  mengganggu build Next.js.
- Endpoint `/api/health` dapat dipakai untuk memantau koneksi database
  (`200` = terhubung, `503` = database tidak tersedia).

## Struktur Singkat

```
prisma/
  schema.prisma      # skema database
  seed.js            # data awal
public/              # manifest, ikon, service worker, offline.html
scripts/
  generate-icons.js  # generator ikon PWA
src/
  app/
    (publik)         # /, /jadwal-*, /kajian, /adzan-iqamah, /tv
    admin/           # panel admin
    api/             # route handler (admin + publik)
    auth/login/      # halaman login
  components/        # UI, shell, provider
  lib/               # waktu, prayer-times, iqamah, rolling, khutbah, data
```
