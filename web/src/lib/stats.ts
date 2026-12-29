/** Days are counted from 1970-01-01 in the phone's time zone, as in the app. */
export function dayIn(timeZone: string, now = new Date()): number {
  const parts = new Intl.DateTimeFormat("en-CA", { timeZone, year: "numeric", month: "2-digit", day: "2-digit" });
  return Date.parse(`${parts.format(now)}T00:00:00Z`) / 86_400_000;
}

/** The same rule as StudyGoal.kt: today adds to the streak once it is reached, and does not break it before. */
export function streak(secondsByDay: Map<number, number>, targetSeconds: number, today: number): number {
  const reached = (day: number) => (secondsByDay.get(day) ?? 0) >= targetSeconds;
  let day = reached(today) ? today : today - 1;
  let days = 0;
  while (day >= 0 && reached(day)) {
    days++;
    day--;
  }
  return days;
}

export function secondsByDay(sessions: { day: number; focusSeconds: number }[]): Map<number, number> {
  const days = new Map<number, number>();
  for (const { day, focusSeconds } of sessions) days.set(day, (days.get(day) ?? 0) + focusSeconds);
  return days;
}

export function duration(minutes: number): string {
  const whole = Math.floor(minutes);
  if (whole < 60) return `${whole} min`;
  return whole % 60 === 0 ? `${whole / 60} h` : `${Math.floor(whole / 60)} h ${whole % 60} min`;
}

const dayFormat = (options: Intl.DateTimeFormatOptions) => (day: number) =>
  new Intl.DateTimeFormat("en-GB", { ...options, timeZone: "UTC" }).format(new Date(day * 86_400_000));

export const weekday = dayFormat({ weekday: "short" });
export const shortDate = dayFormat({ weekday: "short", day: "numeric", month: "short" });

export function relativeDay(day: number, today: number): string {
  if (day < today) return today - day === 1 ? "1 day late" : `${today - day} days late`;
  if (day === today) return "Today";
  return day === today + 1 ? "Tomorrow" : shortDate(day);
}

export function dateTime(at: Date, timeZone: string): string {
  return new Intl.DateTimeFormat("en-GB", {
    timeZone, weekday: "short", day: "numeric", month: "short", hour: "numeric", minute: "2-digit", hour12: true,
  }).format(at);
}
