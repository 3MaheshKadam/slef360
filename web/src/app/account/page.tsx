import type { Metadata } from "next";
import { deleteEverything, disconnectPhone, signOut } from "@/app/actions";
import { Private } from "@/components/shell";
import { Submit } from "@/components/ui";
import type { PrismaClient } from "@/generated/prisma/client";
import type { SignedIn } from "@/lib/auth";
import { dateTime } from "@/lib/stats";

export const metadata: Metadata = { title: "Account | FocusForge" };

export default function AccountPage() {
  return <Private content={Account} />;
}

async function Account({ user, db }: { user: SignedIn; db: PrismaClient }) {
  const phone = await db.phone.findFirst({ where: { userId: user.id } });
  return (
    <>
      <section className="panel narrow">
        <h2>Phone</h2>
        {phone ? (
          <>
            <p>
              {phone.name}
              <small>{phone.lastSyncAt ? `Last sync ${dateTime(phone.lastSyncAt, phone.timeZone)}` : "Not synced yet"}</small>
            </p>
            <form action={disconnectPhone}><Submit>Disconnect</Submit></form>
          </>
        ) : <p>In the app, open Profile, then Sync.</p>}
      </section>
      <section className="panel narrow">
        <h2>Signed in</h2>
        <p>{user.email}</p>
        <form action={signOut}><Submit>Sign out</Submit></form>
      </section>
      <section className="panel narrow">
        <h2>Delete online records</h2>
        <p>Your phone keeps its own.</p>
        <details>
          <summary>Delete</summary>
          <form action={deleteEverything}><Submit className="danger">Delete everything online</Submit></form>
        </details>
      </section>
    </>
  );
}
