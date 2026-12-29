import { z } from "zod";
import { answer, forPhone, problem, readJson } from "@/lib/api";
import { getDb } from "@/lib/db";
import { redeemLink } from "@/lib/phone";

const linkRequest = z.object({ code: z.string().max(100), verifier: z.string().min(43).max(128) });

/** Exchanges the code from /connect for the phone's token. */
export async function POST(request: Request) {
  const db = getDb();
  if (!db) return problem(503, "not_configured");
  const sent = linkRequest.safeParse(await readJson(request));
  if (!sent.success) return problem(400, "invalid_request");
  const token = await redeemLink(db, sent.data.code, sent.data.verifier);
  return token ? answer({ token }) : problem(400, "code_not_valid");
}

/** Disconnects the phone. The study records stay. */
export const DELETE = (request: Request) =>
  forPhone(request, async (db, phone) => {
    await db.phone.deleteMany({ where: { id: phone.id } });
    return answer({});
  });
