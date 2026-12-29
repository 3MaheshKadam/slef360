import { afterAll, beforeEach, describe, expect, it, vi } from "vitest";
import { getAuth } from "@/lib/auth";
import { getDb } from "@/lib/db";

vi.mock("server-only", () => ({}));

const url = process.env.TEST_DATABASE_URL;
if (url) {
  Object.assign(process.env, {
    DATABASE_URL: url, GOOGLE_CLIENT_ID: "id", GOOGLE_CLIENT_SECRET: "secret", BETTER_AUTH_SECRET: "s".repeat(40),
    BETTER_AUTH_URL: "http://localhost:3000", ALLOWED_EMAILS: "me@example.com",
  });
}

describe.skipIf(!url)("sign-in", () => {
  const db = getDb()!;
  beforeEach(async () => {
    await db.user.deleteMany();
  });
  afterAll(() => db.$disconnect());

  const signUp = async (email: string) => {
    const { internalAdapter } = await getAuth()!.$context;
    return internalAdapter.createOAuthUser(
      { email, name: "Me", emailVerified: true },
      { providerId: "google", accountId: email, accessToken: "a", refreshToken: "r", idToken: "i" },
    );
  };

  it("makes an account for an address on the list, without keeping Google's tokens", async () => {
    await signUp("me@example.com");
    expect(await db.user.findMany()).toMatchObject([{ email: "me@example.com" }]);
    expect(await db.account.findMany()).toMatchObject([{ accessToken: null, refreshToken: null, idToken: null }]);
  });

  it("refuses everyone else", async () => {
    await expect(signUp("other@example.com")).rejects.toThrow("not_allowed");
    expect(await db.user.count()).toBe(0);
  });
});
