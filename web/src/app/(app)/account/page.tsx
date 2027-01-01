import type { Metadata } from "next";
import { cacheLife } from "next/cache";
import { Suspense } from "react";
import { deleteEverything, disconnectPhone, signOut } from "@/app/actions";
import { Submit } from "@/components/ui";
import { getAccess } from "@/lib/auth";
import { dateTime } from "@/lib/stats";

export const metadata: Metadata = { title: "Account | FocusForge" };

export default function AccountPage() {
  return (
    <div className="wrap page">
      <header><h1>Account</h1></header>
      <Suspense><Account /></Suspense>
    </div>
  );
}

async function Account() {
  "use cache: private";
  cacheLife("minutes");
  const access = await getAccess();
  if (!access) return null;
  const { user, db } = access;
  const phone = await db.phone.findFirst({ where: { userId: user.id } });
  return (
    <>
      <section className="part">
        <h2>Phone</h2>
        <div>
        {phone ? (
          <>
            <p>
              {phone.name}
              <small>{phone.lastSyncAt ? `Last sync ${dateTime(phone.lastSyncAt, phone.timeZone)}` : "Not synced yet"}</small>
            </p>
            <form action={disconnectPhone}><Submit>Disconnect</Submit></form>
          </>
        ) : <p>In the app, open Profile, then Sync.</p>}
        </div>
      </section>
      <section className="part">
        <h2>Signed in</h2>
        <div>
        <p>{user.email}</p>
        <form action={signOut}><Submit>Sign out</Submit></form>
        </div>
      </section>
      <section className="part">
        <h2>Delete online records</h2>
        <div>
        <p>Your phone keeps its own.</p>
        <details>
          <summary>Delete</summary>
          <form action={deleteEverything}><Submit className="danger">Delete everything online</Submit></form>
        </details>
        </div>
      </section>
    </>
  );
}
