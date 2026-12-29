import { Suspense } from "react";
import { DayColumns } from "@/components/charts";
import { Loading, Private, SignIn } from "@/components/shell";
import type { PrismaClient } from "@/generated/prisma/client";
import { getUser, type SignedIn } from "@/lib/auth";
import { dateTime, dayIn, duration, relativeDay, secondsByDay, streak } from "@/lib/stats";

export default function Home({ searchParams }: PageProps<"/">) {
  return (
    <Suspense fallback={<Loading />}>
      <Start searchParams={searchParams} />
    </Suspense>
  );
}

async function Start({ searchParams }: Pick<PageProps<"/">, "searchParams">) {
  const { error } = await searchParams;
  if (error && !(await getUser())) return <SignIn wasRefused />;
  return <Private content={Dashboard} />;
}

const DAYS = 14;
const MODES = { NORMAL: "Normal", DISCIPLINE: "Discipline", STRICT: "Strict" };

async function Dashboard({ user, db }: { user: SignedIn; db: PrismaClient }) {
  const userId = user.id;
  const [phone, settings, sessions, days, due, recent] = await Promise.all([
    db.phone.findFirst({ where: { userId } }),
    db.studySettings.findUnique({ where: { userId } }),
    db.focusSession.findMany({ where: { userId }, select: { day: true, focusSeconds: true, attempts: true } }),
    db.phoneDay.findMany({ where: { userId }, orderBy: { day: "desc" }, take: DAYS }),
    db.topic.findMany({ where: { userId, dueDay: { not: null } }, orderBy: { dueDay: "asc" }, take: 8 }),
    db.focusSession.findMany({ where: { userId }, orderBy: { startedAt: "desc" }, take: 8 }),
  ]);
  if (!settings) return <Empty isConnected={phone !== null} />;

  const timeZone = phone?.timeZone ?? "UTC";
  const today = dayIn(timeZone);
  const focus = secondsByDay(sessions);
  const target = settings.dailyMinutes;
  const doneToday = (focus.get(today) ?? 0) / 60;
  const range = Array.from({ length: DAYS }, (_, index) => today - DAYS + 1 + index);
  const phoneDays = new Map(days.map((entry) => [entry.day, entry]));
  const stoppedThisWeek = sessions.filter((it) => it.day > today - 7).reduce((sum, it) => sum + it.attempts, 0);

  return (
    <>
      <p className="muted">
        {phone?.lastSyncAt ? `Last sync ${dateTime(phone.lastSyncAt, timeZone)}` : "No phone is connected"}
      </p>
      <section className="tiles">
        <div className="panel">
          <h2>Today</h2>
          <p className="figure">{duration(doneToday)}</p>
          <progress value={Math.min(doneToday, target)} max={target} aria-label="Today's goal" />
          <p className="muted">of {duration(target)}</p>
        </div>
        <div className="panel">
          <h2>Streak</h2>
          <p className="figure">{count(streak(focus, target * 60, today), "day")}</p>
          <p className="muted">{settings.careerGoal}</p>
        </div>
        <div className="panel">
          <h2>Distractions stopped</h2>
          <p className="figure">{stoppedThisWeek}</p>
          <p className="muted">in 7 days</p>
        </div>
      </section>

      <section className="panel">
        <h2>Focus time</h2>
        <DayColumns
          label="Focus time by day"
          series={[{ name: "Focus", color: "var(--accent)" }]}
          columns={range.map((day) => ({ day, minutes: [(focus.get(day) ?? 0) / 60] }))}
          targetMinutes={target}
        />
      </section>

      <section className="panel">
        <h2>Phone use</h2>
        <DayColumns
          label="Phone use by day"
          series={[
            { name: "Distracting", color: "var(--distracting)" },
            { name: "Productive", color: "var(--productive)" },
            { name: "Others", color: "var(--other)" },
          ]}
          columns={range.map((day) => {
            const entry = phoneDays.get(day);
            return {
              day,
              minutes: entry
                ? [entry.distractingMinutes, entry.productiveMinutes, entry.otherMinutes]
                : [null, null, null],
            };
          })}
        />
      </section>

      <div className="pair">
        <section className="panel">
          <h2>Revisions</h2>
          {due.length === 0 && <p className="muted">None planned</p>}
          <ul className="rows">
            {due.map((topic) => (
              <li key={topic.id}>
                <span>{topic.name}</span>
                <span className={topic.dueDay! <= today ? "due" : "muted"}>{relativeDay(topic.dueDay!, today)}</span>
              </li>
            ))}
          </ul>
        </section>
        <section className="panel">
          <h2>Last sessions</h2>
          {recent.length === 0 && <p className="muted">None yet</p>}
          <ul className="rows">
            {recent.map((session) => (
              <li key={session.id}>
                <span>
                  {session.topic}
                  <small>{dateTime(session.startedAt, timeZone)}, {MODES[session.mode]}</small>
                </span>
                <span>{duration(session.focusSeconds / 60)}</span>
              </li>
            ))}
          </ul>
        </section>
      </div>
    </>
  );
}

function Empty({ isConnected }: { isConnected: boolean }) {
  return (
    <section className="panel narrow">
      <h2>{isConnected ? "Waiting for the first sync" : "Connect your phone"}</h2>
      <p>{isConnected ? "In the app, open Profile, Sync, and tap Sync now." : "In the app, open Profile, then Sync."}</p>
    </section>
  );
}

const count = (n: number, noun: string) => (n === 1 ? `1 ${noun}` : `${n} ${noun}s`);
