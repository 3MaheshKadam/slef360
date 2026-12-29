import Link from "next/link";
import { Suspense } from "react";
import { signIn } from "@/app/actions";
import { Submit } from "@/components/ui";
import type { PrismaClient } from "@/generated/prisma/client";
import { getAuth, getUser, type SignedIn } from "@/lib/auth";
import { getDb } from "@/lib/db";

export function Loading() {
  return <p className="muted" role="status">Loading</p>;
}

type Content = (props: { user: SignedIn; db: PrismaClient }) => Promise<React.ReactNode>;

/** Asks for a sign-in first, then shows [content]. */
export function Private({ content }: { content: Content }) {
  return <Suspense fallback={<Loading />}><Gate content={content} /></Suspense>;
}

async function Gate({ content: Content }: { content: Content }) {
  const user = await getUser();
  const db = getDb();
  if (!user || !db) return <SignIn />;
  return (
    <>
      <nav className="nav" aria-label="Pages">
        <Link href="/">Dashboard</Link>
        <Link href="/plan">Plan</Link>
        <Link href="/account">Account</Link>
      </nav>
      <Content user={user} db={db} />
    </>
  );
}

export function SignIn({ challenge = null, phone = null, wasRefused = false }: {
  challenge?: string | null;
  phone?: string | null;
  wasRefused?: boolean;
}) {
  if (!getAuth()) {
    return <section className="panel"><h2>Not set up yet</h2><p>The database or the Google sign-in is missing.</p></section>;
  }
  return (
    <section className="panel narrow">
      <h2>{challenge ? "Sign in to connect your phone" : "Your study records"}</h2>
      {wasRefused && <p role="alert">That sign-in did not work. Use the Google account this dashboard belongs to.</p>}
      <form action={signIn.bind(null, challenge, phone)}>
        <Submit className="primary">Sign in with Google</Submit>
      </form>
    </section>
  );
}
