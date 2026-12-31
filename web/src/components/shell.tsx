import Link from "next/link";
import { Suspense } from "react";
import { signIn } from "@/app/actions";
import { Dial } from "@/components/dial";
import { Pages, Submit } from "@/components/ui";
import type { PrismaClient } from "@/generated/prisma/client";
import { getAuth, getUser, type SignedIn } from "@/lib/auth";
import { getDb } from "@/lib/db";

export function Loading() {
  return <p className="loading" role="status">Loading</p>;
}

type Content = (props: { user: SignedIn; db: PrismaClient }) => Promise<React.ReactNode>;

/** Asks for a sign-in first, then shows [content]. */
export function Private({ content }: { content: Content }) {
  return <Suspense fallback={<Loading />}><Gate content={content} /></Suspense>;
}

async function Gate({ content }: { content: Content }) {
  const user = await getUser();
  const db = getDb();
  if (!user || !db) return <SignIn />;
  return (
    <>
      <header className="bar wrap">
        <Link href="/" className="brand">FocusForge</Link>
        <Pages />
      </header>
      <main>{await content({ user, db })}</main>
    </>
  );
}

/** A page with one thing to do. */
export function Front({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <main className="front">
      <div>
        <Dial part={0.7} />
        <section>
          <h1>{title}</h1>
          {children}
        </section>
      </div>
    </main>
  );
}

export function SignIn({ challenge = null, phone = null, wasRefused = false }: {
  challenge?: string | null;
  phone?: string | null;
  wasRefused?: boolean;
}) {
  if (!getAuth()) return <Front title="Not set up yet"><p>The database or the Google sign-in is missing.</p></Front>;
  return (
    <Front title={challenge ? "Connect your phone" : "FocusForge"}>
      {wasRefused
        ? <p className="alert" role="alert">That sign-in did not work. Use the Google account this dashboard belongs to.</p>
        : <p>{challenge ? "Sign in first. Then you can agree to connect it." : "See where your time went."}</p>}
      <form action={signIn.bind(null, challenge, phone)}>
        <Submit>Sign in with Google</Submit>
      </form>
    </Front>
  );
}
