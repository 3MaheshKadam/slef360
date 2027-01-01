import "server-only";
import { betterAuth } from "better-auth";
import { prismaAdapter } from "better-auth/adapters/prisma";
import { APIError } from "better-auth/api";
import { nextCookies } from "better-auth/next-js";
import { headers } from "next/headers";
import { cache } from "react";
import { isAllowedEmail } from "@/lib/allowed";
import { getDb } from "@/lib/db";

function createAuth() {
  const db = getDb();
  const { GOOGLE_CLIENT_ID: clientId, GOOGLE_CLIENT_SECRET: clientSecret, BETTER_AUTH_SECRET: secret } = process.env;
  if (!db || !clientId || !clientSecret || !secret) return null;
  return betterAuth({
    secret,
    baseURL: process.env.BETTER_AUTH_URL,
    database: prismaAdapter(db, { provider: "postgresql" }),
    advanced: { database: { generateId: "uuid" } },
    session: { modelName: "authSession" },
    socialProviders: { google: { clientId, clientSecret, prompt: "select_account" } },
    onAPIError: { errorURL: "/refused" },
    account: { updateAccountOnSignIn: false },
    databaseHooks: {
      user: {
        create: {
          before: async (user) => {
            if (!isAllowedEmail(user.email)) throw new APIError("FORBIDDEN", { message: "not_allowed" });
          },
        },
      },
      account: {
        create: {
          // Google only has to say who it is. Its tokens are never used, so they are not kept.
          before: async (account) => ({
            data: { ...account, accessToken: null, refreshToken: null, idToken: null },
          }),
        },
      },
    },
    plugins: [nextCookies()],
  });
}

let auth: ReturnType<typeof createAuth> | undefined;

/** Null until the database and the Google sign-in are configured. */
export function getAuth() {
  auth ??= createAuth();
  return auth;
}

/** The user with the database, for a page. Null when nobody is signed in. */
export async function getAccess() {
  const user = await getUser();
  const db = getDb();
  return user && db ? { user, db } : null;
}

export type SignedIn = { id: string; name: string; email: string };

/** Every page and action asks this. Taking an address off the list also ends its access. */
export const getUser = cache(async (): Promise<SignedIn | null> => {
  const requestHeaders = await headers();
  const session = await getAuth()?.api.getSession({ headers: requestHeaders });
  if (!session || !isAllowedEmail(session.user.email)) return null;
  const { id, name, email } = session.user;
  return { id, name, email };
});
