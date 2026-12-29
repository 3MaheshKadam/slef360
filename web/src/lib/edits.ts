import { z } from "zod";
import type { Edit, Prisma, PrismaClient } from "@/generated/prisma/client";

/**
 * What may be changed on the web. Sessions are not in this list, so no edit can shorten or end one. A routine
 * is only a start signal: switching it off does not touch the session it has already started.
 */
const text = z.string().max(20_000);
const FIELDS = {
  settings: { dailyMinutes: z.number().int().min(30).max(960), careerGoal: z.string().trim().max(200) },
  topic: {
    name: z.string().trim().min(1).max(200),
    notes: text,
    resources: text,
    exercise: text,
    recallQuestion: text,
  },
  routine: { isOn: z.boolean() },
} as const;

export type EditTarget = keyof typeof FIELDS;

/** Checks the new values and returns only fields that may be edited. Throws when one is not valid. */
export function parseChanges(target: EditTarget, changes: Record<string, unknown>): Record<string, string | number | boolean> {
  return z.strictObject(FIELDS[target]).partial().parse(changes) as Record<string, string | number | boolean>;
}

/** The record as the phone last sent it. Null when the user has no such record. */
async function recordOf(db: Prisma.TransactionClient, userId: string, target: EditTarget, id: string) {
  const userId_id = { userId, id };
  switch (target) {
    case "settings":
      return db.studySettings.findUnique({ where: { userId } });
    case "topic":
      return db.topic.findUnique({ where: { userId_id } });
    case "routine":
      return db.routine.findUnique({ where: { userId_id } });
  }
}

/** Keeps the changed fields until the phone fetches them. Returns false when the record is not the user's. */
export async function saveEdit(
  db: PrismaClient, userId: string, target: EditTarget, targetId: string, changes: Record<string, unknown>,
): Promise<boolean> {
  const valid = parseChanges(target, changes);
  return db.$transaction(async (tx) => {
    const record = (await recordOf(tx, userId, target, targetId)) as Record<string, unknown> | null;
    if (!record) return false;
    for (const [field, after] of Object.entries(valid)) {
      const before = record[field] as string | number | boolean;
      // A new row with a new id, so that an answer to the old one cannot remove it.
      await tx.edit.deleteMany({ where: { userId, target, targetId, field } });
      if (after !== before) await tx.edit.create({ data: { userId, target, targetId, field, before, after } });
    }
    return true;
  });
}

/** The record with the waiting edits filled in, and the fields that wait or were refused. */
export function withEdits<T extends object>(record: T, target: EditTarget, targetId: string, edits: Edit[]) {
  const mine = edits.filter((edit) => edit.target === target && edit.targetId === targetId);
  const waiting = mine.filter((edit) => !edit.refused);
  return {
    record: { ...record, ...Object.fromEntries(waiting.map((edit) => [edit.field, edit.after])) } as T,
    isWaiting: waiting.length > 0,
    refused: mine.filter((edit) => edit.refused).map((edit) => edit.field),
  };
}
