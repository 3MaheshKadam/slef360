"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect } from "react";
import { useFormStatus } from "react-dom";

export function Submit(props: React.ComponentProps<"button">) {
  const { pending } = useFormStatus();
  return <button {...props} disabled={pending} aria-busy={pending} />;
}

/** The browser keeps each page for a few minutes. Coming back to the tab asks for what is new, without a flash. */
export function KeepFresh() {
  const router = useRouter();
  useEffect(() => {
    const check = () => {
      if (document.visibilityState === "visible") router.refresh();
    };
    document.addEventListener("visibilitychange", check);
    return () => document.removeEventListener("visibilitychange", check);
  }, [router]);
  return null;
}

const PAGES = [["/", "Progress"], ["/plan", "Plan"], ["/account", "Account"]] as const;

export function Pages() {
  const path = usePathname();
  return (
    <nav aria-label="Pages">
      {PAGES.map(([href, name]) => (
        <Link key={href} href={href} aria-current={path === href ? "page" : undefined}>{name}</Link>
      ))}
    </nav>
  );
}
