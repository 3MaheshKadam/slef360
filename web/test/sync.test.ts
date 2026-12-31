import { createHash, randomUUID } from "node:crypto";
import { afterAll, beforeEach, describe, expect, it, vi } from "vitest";
import { DELETE as disconnect, POST as redeem } from "@/app/api/v1/phone/route";
import { POST as sync } from "@/app/api/v1/sync/route";
import { getDb } from "@/lib/db";
import { saveEdit, withEdits } from "@/lib/edits";
import { createLink } from "@/lib/phone";

/** Runs on a real database, which it empties: TEST_DATABASE_URL=... npm test */
const url = process.env.TEST_DATABASE_URL;
if (url) process.env.DATABASE_URL = url;

const verifier = "v".repeat(43);
const challenge = createHash("sha256").update(verifier).digest("base64url");

const post = (body: unknown, token?: string) =>
  new Request("http://localhost/api", {
    method: "POST",
    body: typeof body === "string" ? body : JSON.stringify(body),
    headers: token ? { authorization: `Bearer ${token}` } : {},
  });

describe.skipIf(!url)("sync", () => {
  const db = getDb()!;

  beforeEach(async () => {
    await db.user.deleteMany();
  });
  afterAll(() => db.$disconnect());

  const newUser = async (email: string) => (await db.user.create({ data: { email, name: email } })).id;
  async function connect(userId: string) {
    const response = await redeem(post({ code: await createLink(db, userId, challenge, "S24"), verifier }));
    return ((await response.json()) as { token: string }).token;
  }
  async function send(token: string, body: object) {
    const response = await sync(post({ timeZone: "Asia/Kolkata", ...body }, token));
    expect(response.status).toBe(200);
    return ((await response.json()) as { edits: { id: string; field: string; before: unknown; after: unknown }[] }).edits;
  }

  const track = { id: randomUUID(), name: "GenAI", createdAt: 1000 };
  const topic = {
    id: randomUUID(), trackId: track.id, name: "RAG", notes: "n", resources: "", exercise: "", recallQuestion: "",
    isWeak: false, dueDay: 20_000,
  };
  const session = {
    id: randomUUID(), topic: "RAG", topicId: topic.id, mode: "STRICT", status: "COMPLETED",
    startedAt: 1_800_000_000_000, endedAt: 1_800_000_900_000, day: 20_833, focusSeconds: 900, attempts: 2,
  };
  const routine = {
    id: randomUUID(), name: "Morning", dayBits: 127, startMinute: 360, endMinute: 480, mode: "STRICT", isOn: true,
  };
  const all = {
    settings: { dailyMinutes: 240, careerGoal: "GenAI" }, tracks: [track], topics: [topic], sessions: [session],
    routines: [routine],
    days: [{ day: 20_833, productiveMinutes: 10, distractingMinutes: 20, otherMinutes: 5 }],
  };

  it("keeps one row however often the same records arrive", async () => {
    const userId = await newUser("a@example.com");
    const token = await connect(userId);
    await send(token, all);
    await Promise.all([send(token, all), send(token, all)]);
    await send(token, { sessions: [{ ...session, review: { theoryMinutes: 5, practiceMinutes: 10, confidence: 4 } }] });
    expect(await db.focusSession.findMany({ where: { userId } })).toMatchObject([{ focusSeconds: 900, confidence: 4 }]);
    expect(await db.topic.count()).toBe(1);
    expect(await db.phoneDay.count()).toBe(1);
    expect((await db.phone.findFirst())?.lastSyncAt).not.toBeNull();
  });

  it("saves where the time went, and applications", async () => {
    const userId = await newUser("a@example.com");
    const token = await connect(userId);
    await send(token, all);
    expect(await db.focusSession.findFirst(), "an app that cannot split").toMatchObject({ time: null });
    await send(token, { sessions: [{ ...session, time: {} }], applications: [{ day: 20_833, sent: 2 }] });
    expect(await db.focusSession.findFirst()).toMatchObject({ time: {} });
    await send(token, { sessions: [{ ...session, time: { STUDY: 600, WASTED: 300 } }], applications: [{ day: 20_833, sent: 3 }] });
    expect(await db.focusSession.findFirst()).toMatchObject({ time: { STUDY: 600, WASTED: 300 } });
    expect(await db.applicationDay.findMany({ where: { userId } })).toMatchObject([{ sent: 3 }]);
  });

  it("never touches the records of someone else, even with the same ids", async () => {
    const mine = await newUser("a@example.com");
    const other = await newUser("b@example.com");
    await send(await connect(mine), all);
    const token = await connect(other);
    await send(token, { ...all, sessions: [{ ...session, topic: "Changed" }] });
    await send(token, { deleted: { tracks: [track.id], topics: [topic.id], routines: [routine.id] } });
    expect(await db.focusSession.findMany({ where: { userId: mine } })).toMatchObject([{ topic: "RAG" }]);
    expect(await db.topic.count({ where: { userId: mine } })).toBe(1);
    expect(await db.topic.count({ where: { userId: other } })).toBe(0);
    expect(await saveEdit(db, other, "topic", topic.id, { name: "X" })).toBe(false);
  });

  it("saves all of a request or nothing", async () => {
    const userId = await newUser("a@example.com");
    const token = await connect(userId);
    await expect(sync(post({ timeZone: "UTC", sessions: [session], topics: [topic] }, token))).rejects.toThrow();
    expect(await db.focusSession.count({ where: { userId } })).toBe(0);
  });

  it("holds an edit until the phone answers", async () => {
    const userId = await newUser("a@example.com");
    const token = await connect(userId);
    await send(token, all);
    await saveEdit(db, userId, "topic", topic.id, { name: "RAG 2", notes: "n" });
    await saveEdit(db, userId, "settings", "", { dailyMinutes: 300 });
    const saved = await db.topic.findFirstOrThrow({ where: { userId } });
    expect(saved.name).toBe("RAG");
    expect(withEdits(saved, "topic", saved.id, await db.edit.findMany())).toMatchObject({
      record: { name: "RAG 2" }, isWaiting: true,
    });

    const edits = await send(token, {});
    expect(edits).toMatchObject([
      { field: "name", before: "RAG", after: "RAG 2" }, { field: "dailyMinutes", before: 240, after: 300 },
    ]);
    expect(await send(token, {}), "still there when the first answer got lost").toHaveLength(2);

    await send(token, {
      topics: [{ ...topic, name: "RAG 2" }],
      editResults: [{ id: edits[0].id, applied: true }, { id: edits[1].id, applied: false }],
    });
    expect(await send(token, {})).toHaveLength(0);
    expect((await db.topic.findFirstOrThrow({ where: { userId } })).name).toBe("RAG 2");
    expect(await db.edit.findMany()).toMatchObject([{ field: "dailyMinutes", refused: true }]);
  });

  it("keeps an edit made while the phone was answering the one before", async () => {
    const userId = await newUser("a@example.com");
    const token = await connect(userId);
    await send(token, all);
    await saveEdit(db, userId, "routine", routine.id, { isOn: false });
    const [first] = await send(token, {});
    await saveEdit(db, userId, "topic", topic.id, { notes: "second" });
    expect(await send(token, { editResults: [{ id: first.id, applied: true }] })).toMatchObject([{ after: "second" }]);
  });

  it("offers no way to change a session or anything unknown", async () => {
    const userId = await newUser("a@example.com");
    const token = await connect(userId);
    await send(token, all);
    await expect(saveEdit(db, userId, "session" as never, session.id, { endedAt: 0 })).rejects.toThrow();
    await expect(saveEdit(db, userId, "routine", routine.id, { endMinute: 361 })).rejects.toThrow();
    await expect(saveEdit(db, userId, "settings", "", { dailyMinutes: 0 })).rejects.toThrow();
  });

  it("connects once per code, and only for the phone that asked", async () => {
    const userId = await newUser("a@example.com");
    const code = await createLink(db, userId, challenge, "S24");
    expect((await redeem(post({ code, verifier: "x".repeat(43) }))).status).toBe(400);
    expect((await redeem(post({ code, verifier })), (await redeem(post({ code, verifier }))).status)).toBe(400);

    const old = await connect(userId);
    const token = await connect(userId);
    expect((await sync(post({}, old))).status).toBe(401);
    await send(token, all);
    expect((await disconnect(post({}, token))).status).toBe(200);
    expect((await sync(post({}, token))).status).toBe(401);
    expect(await db.focusSession.count()).toBe(1);
  });

  it("refuses what is late, unsigned or malformed", async () => {
    vi.spyOn(console, "error").mockImplementation(() => {});
    const userId = await newUser("a@example.com");
    const code = await createLink(db, userId, challenge, "S24");
    await db.phoneLink.updateMany({ data: { expiresAt: new Date(0) } });
    expect((await redeem(post({ code, verifier }))).status).toBe(400);
    expect((await sync(post({}))).status).toBe(401);
    const token = await connect(userId);
    expect((await sync(post("not json", token))).status).toBe(400);
    expect((await sync(post({ sessions: [{ ...session, mode: "OFF" }] }, token))).status).toBe(400);
    await send(token, { settings: { dailyMinutes: 1, careerGoal: "a\u0000b" }, timeZone: "Mars/Base" });
    expect((await db.studySettings.findFirst())?.careerGoal).toBe("ab");
  });
});
