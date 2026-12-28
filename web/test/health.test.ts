import { describe, expect, it, vi } from "vitest";
import { checkHealth, healthSchema } from "@/lib/health";

const now = new Date("2026-12-28T10:00:00Z");

describe("checkHealth", () => {
  it("is ok without a database, because the cloud part is optional", async () => {
    const health = await checkHealth(null, now);
    expect(health).toMatchObject({ status: "ok", database: "not_configured" });
    expect(healthSchema.parse(health)).toEqual(health);
  });

  it("is ok when the database answers", async () => {
    expect(await checkHealth(async () => 1, now)).toMatchObject({ status: "ok", database: "ok" });
  });

  it("is degraded, and hides the cause, when the database fails", async () => {
    const log = vi.spyOn(console, "error").mockImplementation(() => {});
    const health = await checkHealth(async () => {
      throw new Error("password authentication failed");
    }, now);
    expect(health).toMatchObject({ status: "degraded", database: "unreachable" });
    expect(JSON.stringify(health)).not.toContain("password");
    log.mockRestore();
  });
});
