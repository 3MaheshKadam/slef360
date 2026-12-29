import { describe, expect, it } from "vitest";
import { isAllowedEmail } from "@/lib/allowed";
import { dayIn, duration, relativeDay, streak } from "@/lib/stats";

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

describe("isAllowedEmail", () => {
  it("lets in only who is on the list", () => {
    expect(isAllowedEmail("Me@Example.com", "you@example.com, me@example.com")).toBe(true);
    expect(isAllowedEmail("other@example.com", "me@example.com")).toBe(false);
    expect(isAllowedEmail("me@example.com", "")).toBe(false);
    expect(isAllowedEmail("", ",")).toBe(false);
  });
});
