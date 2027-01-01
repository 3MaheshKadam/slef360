import Link from "next/link";
import { Suspense } from "react";
import { Loading, SignIn } from "@/components/shell";
import { KeepFresh, Pages } from "@/components/ui";
import { getUser } from "@/lib/auth";

/** Stays in place while the pages in it change. Each page checks the user for itself too. */
export default function AppLayout({ children }: { children: React.ReactNode }) {
  return <Suspense fallback={<Loading />}><Gate>{children}</Gate></Suspense>;
}

async function Gate({ children }: { children: React.ReactNode }) {
  if (!(await getUser())) return <SignIn />;
  return (
    <>
      <KeepFresh />
      <header className="bar wrap">
        <Link href="/" className="brand">FocusForge</Link>
        <Pages />
      </header>
      <main>{children}</main>
    </>
  );
}
