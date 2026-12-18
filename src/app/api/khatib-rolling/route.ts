import { NextRequest } from "next/server";
import { prisma } from "@/lib/prisma";
import {
  badRequest,
  getSessionUser,
  readJsonBody,
  ok,
  parseDateOnly,
  parseIntOr,
  serverError,
  unauthorized,
} from "@/lib/api";
import { writeAudit } from "@/lib/audit";
import { todayDateOnly } from "@/lib/datetime";
import { isValidEffectiveRange } from "@/lib/rolling";
import { revalidateAllAppPaths } from "@/lib/revalidate";

export const dynamic = "force-dynamic";

export async function GET() {
  const user = await getSessionUser();
  if (!user) return unauthorized();
  try {
    const items = await prisma.khatibRollingSetting.findMany({
      orderBy: [
        { sequenceNumber: "asc" },
        { createdAt: "asc" },
        { id: "asc" },
      ],
    });
    return ok(items);
  } catch (error) {
    console.error(error);
    return serverError();
  }
}

export async function POST(request: NextRequest) {
  const user = await getSessionUser();
  if (!user) return unauthorized();
  try {
    const body = await readJsonBody(request);
    if (!body) return badRequest("Format data tidak valid");
    if (!body.khatibName || !String(body.khatibName).trim()) {
      return badRequest("Nama khatib wajib diisi");
    }
    const parsedFrom = body.effectiveFrom
      ? parseDateOnly(body.effectiveFrom)
      : null;
    if (body.effectiveFrom && !parsedFrom) {
      return badRequest("Tanggal berlaku tidak valid");
    }
    const parsedUntil = body.effectiveUntil
      ? parseDateOnly(body.effectiveUntil)
      : null;
    if (body.effectiveUntil && !parsedUntil) {
      return badRequest("Tanggal berlaku sampai tidak valid");
    }

    const effectiveFrom = parsedFrom ?? todayDateOnly();
    if (!isValidEffectiveRange(effectiveFrom, parsedUntil)) {
      return badRequest(
        "Tanggal berlaku sampai tidak boleh sebelum tanggal mulai"
      );
    }
    const last = await prisma.khatibRollingSetting.findFirst({
      orderBy: { sequenceNumber: "desc" },
      select: { sequenceNumber: true },
    });
    const nextSequence = (last?.sequenceNumber ?? 0) + 1;

    const sermonTopic =
      body.sermonTopic != null && String(body.sermonTopic).trim()
        ? String(body.sermonTopic).trim()
        : null;

    const item = await prisma.khatibRollingSetting.create({
      data: {
        khatibName: String(body.khatibName).trim(),
        sermonTopic,
        sequenceNumber:
          body.sequenceNumber !== undefined
            ? parseIntOr(body.sequenceNumber, nextSequence)
            : nextSequence,
        effectiveFrom,
        effectiveUntil: parsedUntil,
        isActive: body.isActive !== undefined ? Boolean(body.isActive) : true,
      },
    });

    await writeAudit({
      adminId: user.id,
      action: "CREATE_KHATIB_ROLLING",
      entityType: "KhatibRollingSetting",
      entityId: item.id,
      changeSummary: `Menambah khatib rolling ${item.khatibName}`,
    });

    revalidateAllAppPaths();

    return ok(item, 201);
  } catch (error) {
    console.error(error);
    return serverError("Gagal menambah khatib rolling");
  }
}
