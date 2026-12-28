import { z } from "zod";

export const healthSchema = z.object({
  status: z.enum(["ok", "degraded"]),
  service: z.literal("focusforge-web"),
  database: z.enum(["ok", "not_configured", "unreachable"]),
  time: z.iso.datetime(),
});

export type Health = z.infer<typeof healthSchema>;

/** `ping` is null when no database is configured. */
export async function checkHealth(
  ping: (() => Promise<unknown>) | null,
  now: Date = new Date(),
): Promise<Health> {
  let database: Health["database"] = "not_configured";
  if (ping) {
    try {
      await ping();
      database = "ok";
    } catch (error) {
      console.error("Health check could not reach the database", error);
      database = "unreachable";
    }
  }
  return {
    status: database === "unreachable" ? "degraded" : "ok",
    service: "focusforge-web",
    database,
    time: now.toISOString(),
  };
}
