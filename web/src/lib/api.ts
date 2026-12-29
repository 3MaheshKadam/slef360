import type { Phone, PrismaClient } from "@/generated/prisma/client";
import { getDb } from "@/lib/db";
import { phoneOf } from "@/lib/phone";

/** Larger than a full request of ordinary records, and below what the host accepts. */
const MOST_BYTES = 4_000_000;

const NO_STORE = { "Cache-Control": "no-store" };

export const answer = (body: unknown, status = 200) => Response.json(body, { status, headers: NO_STORE });
export const problem = (status: number, error: string) => answer({ error }, status);

/** Null when it is not JSON or is too large. */
export async function readJson(request: Request): Promise<unknown> {
  const body = await request.text();
  if (body.length > MOST_BYTES) return null;
  try {
    return JSON.parse(body);
  } catch {
    return null;
  }
}

/** Runs [handle] for the connected phone that sent the request. */
export async function forPhone(
  request: Request,
  handle: (db: PrismaClient, phone: Phone) => Promise<Response>,
): Promise<Response> {
  const db = getDb();
  if (!db) return problem(503, "not_configured");
  const phone = await phoneOf(db, request);
  return phone ? handle(db, phone) : problem(401, "not_connected");
}
