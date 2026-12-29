import { createHash, randomBytes } from "node:crypto";
import type { Phone, PrismaClient } from "@/generated/prisma/client";

/**
 * Connecting works like a sign-in in the browser. The phone opens /connect with the hash of a secret. After
 * the user agrees, the browser hands the phone a code. Only the phone that knows the secret can use it.
 */
const LINK_LASTS_MS = 5 * 60_000;

const hash = (text: string) => createHash("sha256").update(text).digest("base64url");
const secret = () => randomBytes(32).toString("base64url");

export const isChallenge = (text: unknown): text is string =>
  typeof text === "string" && /^[A-Za-z0-9_-]{43}$/.test(text);

export async function createLink(db: PrismaClient, userId: string, challenge: string, phoneName: string) {
  const code = secret();
  const now = Date.now();
  await db.phoneLink.deleteMany({ where: { OR: [{ userId }, { expiresAt: { lt: new Date(now) } }] } });
  await db.phoneLink.create({
    data: { codeHash: hash(code), userId, challenge, phoneName, expiresAt: new Date(now + LINK_LASTS_MS) },
  });
  return code;
}

/** Returns the phone's token, or null when the code is wrong, old or used. A new phone replaces the last one. */
export async function redeemLink(db: PrismaClient, code: string, verifier: string): Promise<string | null> {
  const token = secret();
  return db.$transaction(async (tx) => {
    // Deleting first means that two attempts at once cannot both succeed.
    const [link] = await tx.phoneLink.findMany({ where: { codeHash: hash(code) } });
    if (!link || (await tx.phoneLink.deleteMany({ where: { codeHash: link.codeHash } })).count === 0) return null;
    if (link.expiresAt.getTime() < Date.now() || link.challenge !== hash(verifier)) return null;
    await tx.phone.deleteMany({ where: { userId: link.userId } });
    await tx.phone.create({ data: { userId: link.userId, name: link.phoneName, tokenHash: hash(token) } });
    return token;
  });
}

export async function phoneOf(db: PrismaClient, request: Request): Promise<Phone | null> {
  const token = /^Bearer ([A-Za-z0-9_-]{43})$/.exec(request.headers.get("authorization") ?? "")?.[1];
  return token ? db.phone.findUnique({ where: { tokenHash: hash(token) } }) : null;
}
