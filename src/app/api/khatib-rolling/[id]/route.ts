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
  parseIntOr,
  serverError,
  unauthorized,
} from "@/lib/api";
import { writeAudit } from "@/lib/audit";
import { isValidEffectiveRange } from "@/lib/rolling";
import { revalidateAllAppPaths } from "@/lib/revalidate";

export const dynamic = "force-dynamic";

export async function PUT(
  request: NextRequest,
  { params }: { params: Promise<{ id: string }> }
) {
  const user = await getSessionUser();
  if (!user) return unauthorized();
  try {
    const { id } = await params;
    const body = await readJsonBody(request);
    if (!body) return badRequest("Format data tidak valid");

    const khatibName =
      body.khatibName !== undefined ? String(body.khatibName).trim() : undefined;
    if (khatibName !== undefined && !khatibName) {
      return badRequest("Nama khatib wajib diisi");
    }

    const sermonTopic =
      body.sermonTopic !== undefined
        ? body.sermonTopic != null && String(body.sermonTopic).trim()
          ? String(body.sermonTopic).trim()
          : null
        : undefined;

    let effectiveFrom: Date | undefined;
    if (body.effectiveFrom !== undefined) {
      const parsed = parseDateOnly(body.effectiveFrom);
      if (!parsed) return badRequest("Tanggal berlaku tidak valid");
      effectiveFrom = parsed;
    }

    let effectiveUntil: Date | null | undefined;
    if (body.effectiveUntil !== undefined) {
      if (body.effectiveUntil === null) {
        effectiveUntil = null;
      } else {
        const parsed = parseDateOnly(body.effectiveUntil);
        if (!parsed) return badRequest("Tanggal berlaku sampai tidak valid");
        effectiveUntil = parsed;
      }
    }

    const existing = await prisma.khatibRollingSetting.findUnique({
      where: { id },
    });
    if (!existing) return notFound("Khatib rolling tidak ditemukan");

    const nextFrom = effectiveFrom ?? existing.effectiveFrom;
    const nextUntil =
      effectiveUntil !== undefined ? effectiveUntil : existing.effectiveUntil;
    if (!isValidEffectiveRange(nextFrom, nextUntil)) {
      return badRequest(
        "Tanggal berlaku sampai tidak boleh sebelum tanggal mulai"
      );
    }

    const item = await prisma.khatibRollingSetting.update({
      where: { id },
      data: {
        khatibName,
        sermonTopic,
        sequenceNumber:
          body.sequenceNumber !== undefined
            ? parseIntOr(body.sequenceNumber, 1)
            : undefined,
        effectiveFrom,
        effectiveUntil,
        isActive:
          body.isActive !== undefined ? Boolean(body.isActive) : undefined,
      },
    });
    await writeAudit({
      adminId: user.id,
      action: "UPDATE_KHATIB_ROLLING",
      entityType: "KhatibRollingSetting",
      entityId: item.id,
      changeSummary: "Memperbarui khatib rolling",
    });
    revalidateAllAppPaths();
    return ok(item);
  } catch (error) {
    if (isPrismaNotFound(error)) {
      return notFound("Khatib rolling tidak ditemukan");
    }
    console.error(error);
    return serverError("Gagal memperbarui khatib rolling");
  }
}

export async function DELETE(
  _request: NextRequest,
  { params }: { params: Promise<{ id: string }> }
) {
  const user = await getSessionUser();
  if (!user) return unauthorized();
  try {
    const { id } = await params;
    await prisma.khatibRollingSetting.delete({ where: { id } });
    await writeAudit({
      adminId: user.id,
      action: "DELETE_KHATIB_ROLLING",
      entityType: "KhatibRollingSetting",
      entityId: id,
      changeSummary: "Menghapus khatib rolling",
    });
    revalidateAllAppPaths();
    return ok({ success: true });
  } catch (error) {
    if (isPrismaNotFound(error)) {
      return notFound("Khatib rolling tidak ditemukan");
    }
    console.error(error);
    return serverError("Gagal menghapus khatib rolling");
  }
}
