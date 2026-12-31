import { describe, expect, it } from "vitest";
import { isAllowedEmail } from "@/lib/allowed";
import { dayIn, duration, halfYear, month, relativeDay, streak, week } from "@/lib/stats";
import { describeTime, TimeLog } from "@/lib/time";

describe("stats", () => {
  // The same cases as StudyGoalTest.kt, so that both sides show the same streak.
  const of = (...days: [number, number][]) => streak(new Map(days), 60, 10);

  it("counts the streak like the app", () => {
    expect(of([8, 60], [9, 90], [10, 5])).toBe(2);
    expect(of([8, 60], [9, 90], [10, 60])).toBe(3);
    expect(of([7, 60], [8, 59], [9, 60])).toBe(1);
    expect(of([8, 60])).toBe(0);
    expect(of()).toBe(0);
  });

  it("uses the day where the phone is", () => {
    const evening = new Date("2026-12-28T20:00:00Z");
    expect(dayIn("Asia/Kolkata", evening) - dayIn("UTC", evening)).toBe(1);
    expect(dayIn("UTC", new Date(0))).toBe(0);
  });

  it("writes times like the app", () => {
    expect([duration(0), duration(59.9), duration(60), duration(135)]).toEqual(["0 min", "59 min", "1 h", "2 h 15 min"]);
    expect([relativeDay(9, 10), relativeDay(10, 10), relativeDay(11, 10)]).toEqual(["1 day late", "Today", "Tomorrow"]);
  });
});

describe("where the time went", () => {
  const day = (text: string) => Date.parse(text) / 86_400_000;
  const today = day("2026-12-31"); // A Thursday.
  const session = (at: number, focusSeconds: number, time: unknown) => ({ day: at, focusSeconds, time });

  it("uses the same weeks and months as the app", () => {
    expect(week(today)).toEqual({ first: day("2026-12-28"), last: day("2027-01-03") });
    expect(week(day("2026-12-28")).first).toBe(day("2026-12-28"));
    expect(week(day("2027-01-03")).first).toBe(day("2026-12-28"));
    expect(month(today)).toEqual({ first: day("2026-12-01"), last: today });
    expect(halfYear(today)).toHaveLength(26);
    expect(halfYear(today).at(-1)).toEqual(week(today));
  });

  it("counts only productive kinds, and only what was split", () => {
    const log = new TimeLog([
      session(today, 3630, { PROJECT: 1800, QUIET: 600, WASTED: 600 }),
      session(today, 1200, {}),
      session(today - 1, 905, { STUDY: 905 }),
    ]);
    const only = { first: today, last: today };
    expect([log.productive(only), log.of("QUIET", only), log.unsplit(only)]).toEqual([30, 10, 30]);
    expect(log.productiveSecondsByDay.get(today - 1)).toBe(905);
    expect(log.unsplit({ first: today - 1, last: today - 1 })).toBe(0);
    expect(log.goalSoFar(week(today), 240, today), "from the first session").toBe(480);
    expect(log.isFromOldApp).toBe(false);
    expect(new TimeLog([session(today, 60, null)])).toMatchObject({ isFromOldApp: true });
  });

  it("describes a session", () => {
    expect(describeTime(session(1, 2750, { WASTED: 600, STUDY: 1800 }), duration)).toBe("Study 30 min, Wasted 10 min, 5 min not split");
    expect(describeTime(session(1, 2750, {}), duration)).toBe("Not split yet");
  });
});

describe("isAllowedEmail", () => {
  it("lets in only who is on the list", () => {
    expect(isAllowedEmail("Me@Example.com", "you@example.com, me@example.com")).toBe(true);
    expect(isAllowedEmail("other@example.com", "me@example.com")).toBe(false);
    expect(isAllowedEmail("me@example.com", "")).toBe(false);
    expect(isAllowedEmail("", ",")).toBe(false);
  });
});
