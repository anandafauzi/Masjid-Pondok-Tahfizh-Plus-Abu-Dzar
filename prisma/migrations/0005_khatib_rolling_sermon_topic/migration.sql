-- Tambah kolom tema khutbah pada rotasi khatib agar admin bisa
-- mencatat tema untuk khatib yang ikut urutan rolling.
ALTER TABLE "khatib_rolling_settings"
  ADD COLUMN IF NOT EXISTS "sermonTopic" TEXT;
