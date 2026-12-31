import { z } from "zod";
import { KINDS } from "@/lib/time";
import type { Phone, PrismaClient } from "@/generated/prisma/client";

/** Must match contracts/openapi.yaml. */
export const MOST_RECORDS = 500;

const id = z.uuid();
/** PostgreSQL cannot store the zero character. Very long text is cut, because refusing it would block every later sync. */
const text = z.string().transform((value) => value.replaceAll("\u0000", "").slice(0, 50_000));
const day = z.number().int().min(0).max(100_000);
const count = z.number().int().min(0).max(100_000_000);
const time = z.number().int().min(0).max(8_640_000_000_000).transform((ms) => new Date(ms));
const mode = z.enum(["NORMAL", "DISCIPLINE", "STRICT"]);
const list = <T extends z.ZodType>(item: T) => z.array(item).max(MOST_RECORDS).default([]);

export const syncRequest = z.object({
  timeZone: z.string().max(64).refine((zone) => {
    try {
      new Intl.DateTimeFormat("en", { timeZone: zone });
      return true;
    } catch {
      return false;
    }
  }).catch("UTC"),
  settings: z.object({ dailyMinutes: count, careerGoal: text }).nullish(),
  tracks: list(z.object({ id, name: text, createdAt: time })),
  topics: list(z.object({
    id, trackId: id, name: text, notes: text, resources: text, exercise: text, recallQuestion: text,
    isWeak: z.boolean(), dueDay: day.nullish().transform((value) => value ?? null),
  })),
  sessions: list(z.object({
    id, topic: text, topicId: id.nullish().transform((value) => value ?? null), mode,
    status: z.enum(["COMPLETED", "ENDED_EARLY", "REPLACED"]),
    startedAt: time, endedAt: time, day, focusSeconds: count, attempts: count,
    review: z.object({
      theoryMinutes: count, practiceMinutes: count, confidence: z.number().int().min(1).max(5),
    }).nullish(),
    time: z.partialRecord(z.enum(KINDS), count).optional(),
  })),
  routines: list(z.object({
    id, name: text, dayBits: z.number().int().min(0).max(127),
    startMinute: z.number().int().min(0).max(1439), endMinute: z.number().int().min(0).max(1439),
    mode, isOn: z.boolean(),
  })),
  days: list(z.object({
    day, productiveMinutes: count, distractingMinutes: count, otherMinutes: count,
  })),
  applications: list(z.object({ day, sent: count })),
  deleted: z.object({ tracks: list(id), topics: list(id), routines: list(id) }).partial().default({}),
  editResults: list(z.object({ id, applied: z.boolean() })),
});

export type SyncRequest = z.infer<typeof syncRequest>;

export type WaitingEdit = { id: string; target: string; targetId: string; field: string; before: unknown; after: unknown };

/** Saves what the phone sent, all of it or nothing, and returns the edits that wait for the phone. */
export async function applySync(db: PrismaClient, phone: Phone, sent: SyncRequest): Promise<WaitingEdit[]> {
  const { userId } = phone;
  const key = (recordId: string) => ({ userId_id: { userId, id: recordId } });
  const mine = (ids: string[] | undefined) => ({ userId, id: { in: ids ?? [] } });
  await db.$transaction([
    ...(sent.settings
      ? [db.studySettings.upsert({ where: { userId }, create: { userId, ...sent.settings }, update: sent.settings })]
      : []),
    ...sent.tracks.map((track) =>
      db.track.upsert({ where: key(track.id), create: { userId, ...track }, update: track })),
    ...sent.topics.map((topic) =>
      db.topic.upsert({ where: key(topic.id), create: { userId, ...topic }, update: topic })),
    ...sent.sessions.map(({ review, ...session }) => {
      const data = {
        ...session,
        theoryMinutes: review?.theoryMinutes ?? null,
        practiceMinutes: review?.practiceMinutes ?? null,
        confidence: review?.confidence ?? null,
      };
      return db.focusSession.upsert({ where: key(session.id), create: { userId, ...data }, update: data });
    }),
    ...sent.routines.map((routine) =>
      db.routine.upsert({ where: key(routine.id), create: { userId, ...routine }, update: routine })),
    ...sent.days.map((entry) =>
      db.phoneDay.upsert({ where: { userId_day: { userId, day: entry.day } }, create: { userId, ...entry }, update: entry })),
    ...sent.applications.map((entry) =>
      db.applicationDay.upsert({ where: { userId_day: { userId, day: entry.day } }, create: { userId, ...entry }, update: entry })),
    db.topic.deleteMany({ where: mine(sent.deleted.topics) }),
    db.track.deleteMany({ where: mine(sent.deleted.tracks) }),
    db.routine.deleteMany({ where: mine(sent.deleted.routines) }),
    // In the same step as the records, so the web never shows a value that is neither old nor new.
    db.edit.deleteMany({ where: mine(sent.editResults.filter((it) => it.applied).map((it) => it.id)) }),
    db.edit.updateMany({
      where: mine(sent.editResults.filter((it) => !it.applied).map((it) => it.id)), data: { refused: true },
    }),
    db.edit.deleteMany({
      where: { userId, targetId: { in: [...(sent.deleted.topics ?? []), ...(sent.deleted.routines ?? [])] } },
    }),
    db.phone.update({ where: { id: phone.id }, data: { lastSyncAt: new Date(), timeZone: sent.timeZone } }),
  ]);
  return db.edit.findMany({
    where: { userId, refused: false },
    orderBy: { createdAt: "asc" },
    take: 100,
    select: { id: true, target: true, targetId: true, field: true, before: true, after: true },
  });
}
