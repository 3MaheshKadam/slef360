import type { Metadata } from "next";
import { Suspense } from "react";
import { Front, Loading, SignIn } from "@/components/shell";
import { getUser } from "@/lib/auth";
import { isChallenge } from "@/lib/phone";
import { ConnectButton } from "./connect-button";

export const metadata: Metadata = { title: "Connect | FocusForge", referrer: "no-referrer" };

export default function ConnectPage({ searchParams }: PageProps<"/connect">) {
  return <Suspense fallback={<Loading />}><Connect searchParams={searchParams} /></Suspense>;
}

async function Connect({ searchParams }: Pick<PageProps<"/connect">, "searchParams">) {
  const { challenge, phone } = await searchParams;
  if (!isChallenge(challenge)) return <Front title="Connect your phone"><p>Open this page from the app: Profile, then Sync.</p></Front>;
  const name = typeof phone === "string" && phone ? phone.slice(0, 60) : "Phone";
  const user = await getUser();
  if (!user) return <SignIn challenge={challenge} phone={name} />;
  return (
    <Front title={`Connect ${name}?`}>
      <p>It will send your study records to {user.email}. Only agree if you just tapped Connect in the app.</p>
      <ConnectButton challenge={challenge} phone={name} />
    </Front>
  );
}
