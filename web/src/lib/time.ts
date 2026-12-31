import { type Days, isIn } from "@/lib/stats";

/** What the time of a session went into. The same names as TimeKind in the app. */
export const KINDS = ["STUDY", "PROJECT", "INTERVIEW", "APPLICATIONS", "QUIET", "WASTED", "OFFICE"] as const;
export type Kind = (typeof KINDS)[number];

export const PRODUCTIVE: readonly Kind[] = ["STUDY", "PROJECT", "INTERVIEW", "APPLICATIONS"];
export const KIND_NAMES: Record<Kind, string> = {
  STUDY: "Study", PROJECT: "Project", INTERVIEW: "Interview prep", APPLICATIONS: "Job applications",
  QUIET: "Quiet time", WASTED: "Wasted", OFFICE: "Office",
};

export type TimedSession = { day: number; focusSeconds: number; time: unknown };

const timeOf = (session: TimedSession) => (session.time ?? {}) as Partial<Record<Kind, number>>;

/** Where the time went, in minutes. The rules are those of TimeLog.kt, so that the phone shows the same. */
export class TimeLog {
  readonly firstDay: number | null;
  readonly productiveSecondsByDay = new Map<number, number>();
  /** The phone's app is older than splitting, so it could not say where the time went. */
  readonly isFromOldApp: boolean;

  constructor(private readonly sessions: TimedSession[]) {
    this.firstDay = sessions.reduce<number | null>((first, { day }) => Math.min(first ?? day, day), null);
    this.isFromOldApp = sessions.some((it) => it.time === null);
    for (const session of sessions) {
      const seconds = PRODUCTIVE.reduce((sum, kind) => sum + (timeOf(session)[kind] ?? 0), 0);
      this.productiveSecondsByDay.set(session.day, (this.productiveSecondsByDay.get(session.day) ?? 0) + seconds);
    }
  }

  of(kind: Kind, days: Days): number {
    return this.sum(days, (session) => timeOf(session)[kind] ?? 0);
  }

  productive(days: Days): number {
    return PRODUCTIVE.reduce((sum, kind) => sum + this.of(kind, days), 0);
  }

  /** Time that counts once the user says where it went. */
  unsplit(days: Days): number {
    return this.sum(days, unsplitSeconds);
  }

  /** The goal for the days that have come, counted from the first session. */
  goalSoFar(days: Days, dailyMinutes: number, today: number): number {
    const from = Math.max(days.first, this.firstDay ?? today);
    return Math.max(1, Math.min(days.last, today) - from + 1) * dailyMinutes;
  }

  private sum(days: Days, seconds: (session: TimedSession) => number): number {
    return this.sessions.filter((it) => isIn(it.day, days)).reduce((sum, it) => sum + seconds(it), 0) / 60;
  }
}

/** Only full minutes can be split, so a few seconds may stay over. They do not count as unsplit. */
function unsplitSeconds(session: TimedSession): number {
  const left = session.focusSeconds - Object.values(timeOf(session)).reduce((sum, it) => sum + it, 0);
  return Math.max(0, Math.floor(left / 60) * 60);
}

/** For a list of sessions: "Study 35 min, Wasted 10 min". */
export function describeTime(session: TimedSession, write: (minutes: number) => string): string {
  const parts = KINDS.flatMap((kind) => {
    const seconds = timeOf(session)[kind];
    return seconds ? [`${KIND_NAMES[kind]} ${write(seconds / 60)}`] : [];
  });
  if (parts.length === 0) return "Not split yet";
  const left = unsplitSeconds(session) / 60;
  return (left > 0 ? [...parts, `${write(left)} not split`] : parts).join(", ");
}
