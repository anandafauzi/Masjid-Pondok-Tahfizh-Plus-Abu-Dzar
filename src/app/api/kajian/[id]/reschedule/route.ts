import { NextRequest } from "next/server";
import { prisma } from "@/lib/prisma";
import {
  badRequest,
  getSessionUser,
  readJsonBody,
  isPrismaNotFound,
  notFound,
  ok,
  parseDateOnly,
  serverError,
  unauthorized,
} from "@/lib/api";
import { writeAudit } from "@/lib/audit";
import { revalidateAllAppPaths } from "@/lib/revalidate";
import { dateOnlyToString } from "@/lib/datetime";
import { weekdayWib, ymdWib } from "@/lib/kajian";

export const dynamic = "force-dynamic";

function durationMs(start: Date, end: Date | null): number | null {
  if (!end) return null;
  return Math.max(0, end.getTime() - start.getTime());
}

/**
 * Ubah satu pertemuan kajian tanpa mengubah jadwal pekan lainnya.
 *
 * - `isHoliday: true`: liburkan pertemuan pada tanggal tersebut.
 * - Selain itu: pindahkan pertemuan ke hari/jam lain.
 * - Kajian sekali-sekali: perpindahan mengubah baris kajian dan mencatat
 *   tanggal asli di `rescheduledFrom`; libur disimpan sebagai pengecualian
 *   agar jenis aslinya tetap dipertahankan.
 */
export async function POST(
  request: NextRequest,
  { params }: { params: Promise<{ id: string }> }
) {
  const user = await getSessionUser();
  if (!user) return unauthorized();
  try {
    const { id } = await params;
    const body = await readJsonBody(request);
    if (!body) return badRequest("Format data tidak valid");

    const existing = await prisma.kajianSchedule.findUnique({ where: { id } });
    if (!existing) return notFound("Kajian tidak ditemukan");

    const note =
      body.note !== undefined && body.note !== null && String(body.note).trim()
        ? String(body.note).trim()
        : null;
    const isHoliday = body.isHoliday === true;

    // Kajian sekali-sekali juga bisa diliburkan lewat pengecualian, sehingga
    // jenis aslinya (REGULAR/KHUSUS) tetap tersimpan saat dikembalikan.
    if (isHoliday && !existing.isRecurring) {
      const occurrenceDate = parseDateOnly(ymdWib(existing.startDateTime));
      if (!occurrenceDate) return badRequest("Tanggal kajian tidak valid");

      const item = await prisma.kajianException.upsert({
        where: {
          kajianId_occurrenceDate: { kajianId: id, occurrenceDate },
        },
        create: {
          kajianId: id,
          occurrenceDate,
          newStartDateTime: null,
          newEndDateTime: null,
          isHoliday: true,
          note,
        },
        update: {
          newStartDateTime: null,
          newEndDateTime: null,
          isHoliday: true,
          note,
        },
      });

      await writeAudit({
        adminId: user.id,
        action: "HOLIDAY_KAJIAN",
        entityType: "KajianException",
        entityId: item.id,
        changeSummary: `Meliburkan kajian "${existing.title}" pada ${dateOnlyToString(
          occurrenceDate
        )}`,
      });

      revalidateAllAppPaths();
      return ok(item, 201);
    }

    const newStart = new Date(body.newStartDateTime);
    if (
      !isHoliday &&
      (!body.newStartDateTime || Number.isNaN(newStart.getTime()))
    ) {
      return badRequest("Waktu baru tidak valid");
    }
    const explicitEnd =
      !isHoliday && body.newEndDateTime !== undefined && body.newEndDateTime !== null
        ? new Date(body.newEndDateTime)
        : null;
    if (explicitEnd && Number.isNaN(explicitEnd.getTime())) {
      return badRequest("Waktu selesai baru tidak valid");
    }

    if (!existing.isRecurring) {
      const duration = durationMs(existing.startDateTime, existing.endDateTime);
      const newEnd =
        explicitEnd ?? (duration !== null ? new Date(newStart.getTime() + duration) : null);
      if (newEnd && newEnd.getTime() < newStart.getTime()) {
        return badRequest("Waktu selesai tidak boleh sebelum waktu mulai");
      }

      // Memindahkan kajian yang sedang diliburkan juga menghapus status
      // liburnya, agar tidak ada pengecualian yang tersisa di tanggal lama.
      const oldYmd = parseDateOnly(ymdWib(existing.startDateTime));
      if (oldYmd) {
        await prisma.kajianException.deleteMany({
          where: { kajianId: id, occurrenceDate: oldYmd },
        });
      }

      const item = await prisma.kajianSchedule.update({
        where: { id },
        data: {
          startDateTime: newStart,
          endDateTime: newEnd,
          rescheduledFrom: existing.rescheduledFrom ?? existing.startDateTime,
        },
      });

      await writeAudit({
        adminId: user.id,
        action: "RESCHEDULE_KAJIAN",
        entityType: "KajianSchedule",
        entityId: item.id,
        changeSummary: `Memindahkan kajian "${item.title}" ke ${dateOnlyToString(
          newStart
        )}`,
      });

      revalidateAllAppPaths();
      return ok(item);
    }

    const occurrenceDate = parseDateOnly(body.occurrenceDate);
    if (!occurrenceDate) {
      return badRequest("Tanggal pertemuan tidak valid");
    }

    const occurrenceYmd = dateOnlyToString(occurrenceDate);
    const startYmd = ymdWib(existing.startDateTime);
    if (occurrenceYmd < startYmd) {
      return badRequest("Pertemuan berada sebelum jadwal pertama");
    }
    if (
      existing.recurrenceDay !== null &&
      weekdayWib(occurrenceDate) !== existing.recurrenceDay
    ) {
      return badRequest("Tanggal tersebut bukan jadwal pertemuan kajian ini");
    }
    if (
      existing.recurrenceUntil &&
      occurrenceYmd > dateOnlyToString(existing.recurrenceUntil)
    ) {
      return badRequest("Pertemuan berada setelah tanggal akhir pengulangan");
    }

    const duration = durationMs(existing.startDateTime, existing.endDateTime);
    const newEnd =
      explicitEnd ??
      (!isHoliday && duration !== null
        ? new Date(newStart.getTime() + duration)
        : null);
    if (!isHoliday && newEnd && newEnd.getTime() < newStart.getTime()) {
      return badRequest("Waktu selesai tidak boleh sebelum waktu mulai");
    }

    const item = await prisma.kajianException.upsert({
      where: {
        kajianId_occurrenceDate: { kajianId: id, occurrenceDate },
      },
      create: {
        kajianId: id,
        occurrenceDate,
        newStartDateTime: isHoliday ? null : newStart,
        newEndDateTime: isHoliday ? null : newEnd,
        isHoliday,
        note,
      },
      update: {
        newStartDateTime: isHoliday ? null : newStart,
        newEndDateTime: isHoliday ? null : newEnd,
        isHoliday,
        note,
      },
    });

    await writeAudit({
      adminId: user.id,
      action: isHoliday ? "HOLIDAY_KAJIAN" : "RESCHEDULE_KAJIAN",
      entityType: "KajianException",
      entityId: item.id,
      changeSummary: isHoliday
        ? `Meliburkan kajian "${existing.title}" pada ${occurrenceYmd}`
        : `Memindahkan kajian "${existing.title}" dari ${occurrenceYmd} ke ${dateOnlyToString(
            newStart
          )}`,
    });

    revalidateAllAppPaths();
    return ok(item, 201);
  } catch (error) {
    if (isPrismaNotFound(error)) {
      return notFound("Kajian tidak ditemukan");
    }
    console.error(error);
    return serverError("Gagal memindahkan jadwal kajian");
  }
}

/** Batalkan perpindahan satu pertemuan dan kembalikan ke jadwal semula. */
export async function DELETE(
  request: NextRequest,
  { params }: { params: Promise<{ id: string }> }
) {
  const user = await getSessionUser();
  if (!user) return unauthorized();
  try {
    const { id } = await params;
    const occurrenceDate = parseDateOnly(
      new URL(request.url).searchParams.get("occurrenceDate")
    );

    const existing = await prisma.kajianSchedule.findUnique({ where: { id } });
    if (!existing) return notFound("Kajian tidak ditemukan");

    if (!existing.isRecurring) {
      // Kajian sekali-sekali yang diliburkan menyimpan pengecualian bertanggal
      // waktu kajian saat ini (bukan tanggal aslinya bila pernah dipindahkan).
      const currentYmd = parseDateOnly(ymdWib(existing.startDateTime));
      if (currentYmd) {
        const deletedHoliday = await prisma.kajianException.deleteMany({
          where: { kajianId: id, occurrenceDate: currentYmd },
        });
        if (deletedHoliday.count > 0) {
          await writeAudit({
            adminId: user.id,
            action: "RESTORE_KAJIAN",
            entityType: "KajianException",
            entityId: `${id}@${dateOnlyToString(currentYmd)}`,
            changeSummary: `Mengembalikan kajian "${existing.title}" dari libur`,
          });
          revalidateAllAppPaths();
          return ok({ success: true });
        }
      }

      if (!existing.rescheduledFrom) {
        return notFound("Kajian ini tidak sedang dipindahkan atau diliburkan");
      }
      const duration = durationMs(existing.startDateTime, existing.endDateTime);
      const restoredStart = existing.rescheduledFrom;

      const item = await prisma.kajianSchedule.update({
        where: { id },
        data: {
          startDateTime: restoredStart,
          endDateTime:
            duration !== null
              ? new Date(restoredStart.getTime() + duration)
              : null,
          rescheduledFrom: null,
        },
      });

      await writeAudit({
        adminId: user.id,
        action: "RESTORE_KAJIAN",
        entityType: "KajianSchedule",
        entityId: item.id,
        changeSummary: `Mengembalikan jadwal kajian "${item.title}"`,
      });

      revalidateAllAppPaths();
      return ok(item);
    }

    if (!occurrenceDate) {
      return badRequest("Tanggal pertemuan tidak valid");
    }

    const deleted = await prisma.kajianException.deleteMany({
      where: { kajianId: id, occurrenceDate },
    });
    if (deleted.count === 0) {
      return notFound("Pertemuan ini tidak sedang dipindahkan atau diliburkan");
    }

    await writeAudit({
      adminId: user.id,
      action: "RESTORE_KAJIAN",
      entityType: "KajianException",
      entityId: `${id}@${dateOnlyToString(occurrenceDate)}`,
      changeSummary: `Mengembalikan jadwal kajian "${existing.title}" pada ${dateOnlyToString(
        occurrenceDate
      )}`,
    });

    revalidateAllAppPaths();
    return ok({ success: true });
  } catch (error) {
    if (isPrismaNotFound(error)) {
      return notFound("Kajian tidak ditemukan");
    }
    console.error(error);
    return serverError("Gagal mengembalikan jadwal kajian");
  }
}
