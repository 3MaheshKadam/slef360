import type { Metadata } from "next";
import { Suspense } from "react";
import { Loading, SignIn } from "@/components/shell";
import { getUser } from "@/lib/auth";
import { isChallenge } from "@/lib/phone";
import { ConnectButton } from "./connect-button";

export const metadata: Metadata = { title: "Connect | FocusForge", referrer: "no-referrer" };

export default function ConnectPage({ searchParams }: PageProps<"/connect">) {
  return <Suspense fallback={<Loading />}><Connect searchParams={searchParams} /></Suspense>;
}

async function Connect({ searchParams }: Pick<PageProps<"/connect">, "searchParams">) {
  const { challenge, phone } = await searchParams;
  if (!isChallenge(challenge)) return <p>Open this page from the app: Profile, then Sync.</p>;
  const name = typeof phone === "string" && phone ? phone.slice(0, 60) : "Phone";
  const user = await getUser();
  if (!user) return <SignIn challenge={challenge} phone={name} />;
  return (
    <section className="panel narrow">
      <h2>Connect {name}?</h2>
      <p>It will send your study records to {user.email}. Only agree if you just tapped Connect in the app.</p>
      <ConnectButton challenge={challenge} phone={name} />
    </section>
  );
}
