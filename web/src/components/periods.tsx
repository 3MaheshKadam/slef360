"use client";

import { createContext, useContext, useState } from "react";

const PERIODS = { today: "Today", week: "Week", month: "Month" };
export type Period = keyof typeof PERIODS;

const Chosen = createContext<{ period: Period; choose: (period: Period) => void } | null>(null);

/** The page holds all three periods already, so that changing between them needs no answer from the server. */
export function Periods({ children }: { children: React.ReactNode }) {
  const [period, choose] = useState<Period>("week");
  return <Chosen value={{ period, choose }}>{children}</Chosen>;
}

export function PeriodSwitch() {
  const { period, choose } = useContext(Chosen)!;
  return (
    <div className="switch" role="group" aria-label="Period">
      {(Object.keys(PERIODS) as Period[]).map((key) => (
        <button key={key} type="button" aria-pressed={key === period} onClick={() => choose(key)}>{PERIODS[key]}</button>
      ))}
    </div>
  );
}

export function During({ period, children }: { period: Period; children: React.ReactNode }) {
  return useContext(Chosen)!.period === period ? children : null;
}
