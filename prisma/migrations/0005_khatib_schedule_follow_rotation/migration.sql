-- Izinkan jadwal khatib per-tanggal menyimpan tema/catatan tanpa
-- mengganti khatib hasil rotasi (followRotation = true).
ALTER TABLE "khatib_schedules"
  ADD COLUMN IF NOT EXISTS "followRotation" BOOLEAN NOT NULL DEFAULT false;
