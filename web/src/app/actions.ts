"use server";

import { revalidatePath } from "next/cache";
import { headers } from "next/headers";
import { redirect } from "next/navigation";
import { getAuth, getUser } from "@/lib/auth";
import { getDb } from "@/lib/db";
import { saveEdit } from "@/lib/edits";
import { createLink, isChallenge } from "@/lib/phone";

/** For every change. An action can be called from outside its page, so each one checks for itself. */
async function signedIn() {
  const user = await getUser();
  const db = getDb();
  if (!user || !db) redirect("/");
  return { user, db };
}

/** Empties what the browser keeps of every page, so that none shows the time before the change. */
const refresh = () => revalidatePath("/", "layout");

export async function signIn(challenge: string | null, phone: string | null) {
  const auth = getAuth();
  if (!auth) redirect("/");
  const callbackURL = isChallenge(challenge)
    ? `/connect?${new URLSearchParams({ challenge, phone: phone ?? "" })}`
    : "/";
  const { url } = await auth.api.signInSocial({ body: { provider: "google", callbackURL }, headers: await headers() });
  if (url) redirect(url);
}

export async function signOut() {
  await getAuth()?.api.signOut({ headers: await headers() });
  refresh();
  redirect("/");
}

/** The address that hands the code to the app. */
export async function connectPhone(challenge: string, phone: string): Promise<string> {
  const { user, db } = await signedIn();
  if (!isChallenge(challenge)) redirect("/");
  const code = await createLink(db, user.id, challenge, phone.trim().slice(0, 60) || "Phone");
  return `focusforge://connect?${new URLSearchParams({ code })}`;
}

export async function disconnectPhone() {
  const { user, db } = await signedIn();
  await db.phone.deleteMany({ where: { userId: user.id } });
  refresh();
}

/** Removes the account with everything in it. The phone keeps its own records. */
export async function deleteEverything() {
  const { user, db } = await signedIn();
  await db.user.delete({ where: { id: user.id } });
  refresh();
  redirect("/");
}

export async function saveGoals(form: FormData) {
  const { user, db } = await signedIn();
  await saveEdit(db, user.id, "settings", "", {
    dailyMinutes: Math.round(Number(form.get("hours")) * 60),
    careerGoal: form.get("careerGoal"),
  });
  refresh();
}

export async function saveTopic(id: string, form: FormData) {
  const { user, db } = await signedIn();
  const fields = ["name", "notes", "resources", "exercise", "recallQuestion"];
  // Browsers send \r\n for a new line. The phone uses \n.
  const changes = Object.fromEntries(fields.map((it) => [it, String(form.get(it) ?? "").replaceAll("\r\n", "\n")]));
  await saveEdit(db, user.id, "topic", id, changes);
  refresh();
}

export async function switchRoutine(id: string, isOn: boolean) {
  const { user, db } = await signedIn();
  await saveEdit(db, user.id, "routine", id, { isOn });
  refresh();
}
