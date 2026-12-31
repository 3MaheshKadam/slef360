"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useFormStatus } from "react-dom";

export function Submit(props: React.ComponentProps<"button">) {
  const { pending } = useFormStatus();
  return <button {...props} disabled={pending} aria-busy={pending} />;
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
