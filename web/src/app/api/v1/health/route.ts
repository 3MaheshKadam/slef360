import { connection } from "next/server";
import { getDb } from "@/lib/db";
import { checkHealth } from "@/lib/health";

export async function GET() {
  await connection(); // Always check live, never at build time.
  const db = getDb();
  const health = await checkHealth(db ? () => db.$queryRaw`SELECT 1` : null);
  return Response.json(health, {
    status: health.status === "ok" ? 200 : 503,
    headers: { "Cache-Control": "no-store" },
  });
}
