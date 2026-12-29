"use client";

import { useState, useTransition } from "react";
import { connectPhone } from "@/app/actions";

/** Browsers open an app only from a tap, so the second step is a link the user taps. */
export function ConnectButton({ challenge, phone }: { challenge: string; phone: string }) {
  const [address, setAddress] = useState<string>();
  const [isWorking, start] = useTransition();
  if (address) return <a className="primary" href={address}>Return to FocusForge</a>;
  return (
    <button
      className="primary"
      disabled={isWorking}
      onClick={() => start(async () => setAddress(await connectPhone(challenge, phone)))}
    >
      Connect
    </button>
  );
}
