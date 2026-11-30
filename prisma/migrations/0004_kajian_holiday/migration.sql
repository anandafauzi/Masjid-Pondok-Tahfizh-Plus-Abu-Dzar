-- Opsi libur untuk satu pertemuan jadwal kajian mingguan.
-- Kolom/tabel kajian lain sengaja ikut dilengkapi di sini karena sebelumnya
-- hanya diterapkan lewat `prisma db push`, agar `migrate deploy` tidak drift.

DO $$ BEGIN
  CREATE TYPE "KajianType" AS ENUM ('REGULAR', 'LIBUR', 'KHUSUS');
EXCEPTION
  WHEN duplicate_object THEN NULL;
END $$;

ALTER TABLE "kajian_schedules"
  ADD COLUMN IF NOT EXISTS "isRecurring" BOOLEAN NOT NULL DEFAULT false,
  ADD COLUMN IF NOT EXISTS "recurrenceDay" INTEGER,
  ADD COLUMN IF NOT EXISTS "recurrenceUntil" DATE,
  ADD COLUMN IF NOT EXISTS "rescheduledFrom" TIMESTAMP(3),
  ADD COLUMN IF NOT EXISTS "kajianType" "KajianType" NOT NULL DEFAULT 'REGULAR',
  ADD COLUMN IF NOT EXISTS "audience" TEXT;

CREATE TABLE IF NOT EXISTS "kajian_exceptions" (
    "id" TEXT NOT NULL,
    "kajianId" TEXT NOT NULL,
    "occurrenceDate" DATE NOT NULL,
    "newStartDateTime" TIMESTAMP(3),
    "newEndDateTime" TIMESTAMP(3),
    "isHoliday" BOOLEAN NOT NULL DEFAULT false,
    "note" TEXT,
    "createdAt" TIMESTAMP(3) NOT NULL DEFAULT CURRENT_TIMESTAMP,
    "updatedAt" TIMESTAMP(3) NOT NULL,

    CONSTRAINT "kajian_exceptions_pkey" PRIMARY KEY ("id")
);

-- Database yang sudah punya tabel ini hanya perlu kolom barunya.
ALTER TABLE "kajian_exceptions"
  ADD COLUMN IF NOT EXISTS "isHoliday" BOOLEAN NOT NULL DEFAULT false;

CREATE UNIQUE INDEX IF NOT EXISTS "kajian_exceptions_kajianId_occurrenceDate_key"
  ON "kajian_exceptions"("kajianId", "occurrenceDate");
CREATE INDEX IF NOT EXISTS "kajian_exceptions_occurrenceDate_idx"
  ON "kajian_exceptions"("occurrenceDate");

DO $$
BEGIN
  IF NOT EXISTS (
    SELECT 1 FROM pg_constraint WHERE conname = 'kajian_exceptions_kajianId_fkey'
  ) THEN
    ALTER TABLE "kajian_exceptions"
      ADD CONSTRAINT "kajian_exceptions_kajianId_fkey"
      FOREIGN KEY ("kajianId") REFERENCES "kajian_schedules"("id")
      ON DELETE CASCADE ON UPDATE CASCADE;
  END IF;
END $$;
