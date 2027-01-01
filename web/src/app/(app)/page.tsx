import { cacheLife } from "next/cache";
import { Suspense } from "react";
import { Columns } from "@/components/charts";
import { Dial } from "@/components/dial";
import { During, type Period, Periods, PeriodSwitch } from "@/components/periods";
import { getAccess } from "@/lib/auth";
import {
  dateTime, dayAndMonth, dayIn, duration, halfYear, isIn, month, monthName, relativeDay, shortDate, streak, week, weekday,
  type Days,
} from "@/lib/stats";
import { describeTime, KIND_NAMES, type Kind, PRODUCTIVE, TimeLog } from "@/lib/time";

export default function ProgressPage() {
  return <Suspense fallback={<section className="hero waiting" aria-busy />}><Progress /></Suspense>;
}

const PERIODS: { period: Period; of: (today: number) => Days }[] = [
  { period: "today", of: (today) => ({ first: today, last: today }) },
  { period: "week", of: week },
  { period: "month", of: month },
];

const DAYS = 14;
const MODES = { NORMAL: "Normal", DISCIPLINE: "Discipline", STRICT: "Strict" };

async function Progress() {
  "use cache: private";
  cacheLife("minutes");
  const access = await getAccess();
  if (!access) return null;
  const { db } = access;
  const userId = access.user.id;
  const [phone, settings, sessions, applications, phoneDays, due, recent] = await Promise.all([
    db.phone.findFirst({ where: { userId } }),
    db.studySettings.findUnique({ where: { userId } }),
    db.focusSession.findMany({ where: { userId }, select: { day: true, focusSeconds: true, attempts: true, time: true } }),
    db.applicationDay.findMany({ where: { userId } }),
    db.phoneDay.findMany({ where: { userId }, orderBy: { day: "desc" }, take: DAYS }),
    db.topic.findMany({ where: { userId, dueDay: { not: null } }, orderBy: { dueDay: "asc" }, take: 8 }),
    db.focusSession.findMany({ where: { userId }, orderBy: { startedAt: "desc" }, take: 8 }),
  ]);
  if (!settings) return <Empty isConnected={phone !== null} />;

  const timeZone = phone?.timeZone ?? "UTC";
  const today = dayIn(timeZone);
  const goal = settings.dailyMinutes;
  const log = new TimeLog(sessions);
  const periods = PERIODS.map(({ period, of }) => ({ period, days: of(today) }));
  const sent = (range: Days) => applications.filter((it) => isIn(it.day, range)).reduce((sum, it) => sum + it.sent, 0);
  const stopped = (days: Days) => sessions.filter((it) => isIn(it.day, days)).reduce((sum, it) => sum + it.attempts, 0);
  const lastDays = Array.from({ length: DAYS }, (_, index) => today - DAYS + 1 + index);
  const used = new Map(phoneDays.map((entry) => [entry.day, entry]));
  const weeks = halfYear(today);
  const perWeek = (values: (range: Days) => number) => weeks.map((range, index) => ({
    id: range.first,
    title: `${dayAndMonth(range.first)} to ${dayAndMonth(range.last)}`,
    tick: index > 0 && monthName(range.first) !== monthName(weeks[index - 1].first) ? monthName(range.first) : "",
    values: [values(range)],
  }));

  return (
    <Periods>
      <section className="hero" aria-label="Productive time">
        <div className="wrap">
          {periods.map(({ period, days }) => (
            <During key={period} period={period}><Done log={log} days={days} today={today} goal={goal} /></During>
          ))}
          <div className="side">
            <PeriodSwitch />
            {periods.map(({ period, days }) => (
              <During key={period} period={period}><Kinds log={log} days={days} all={periods.map((it) => it.days)} /></During>
            ))}
          </div>
        </div>
      </section>
      <div className="wrap">
        {log.isFromOldApp && (
          <p className="notice">Update the app on your phone and sync once to see where your time went.</p>
        )}
        <dl className="figures">
          <Figure value={count(streak(log.productiveSecondsByDay, goal * 60, today), "day")} name="goal streak" />
          <Figure value={each(periods, sent)} name="applications sent" />
          <Figure value={each(periods, stopped)} name="distractions stopped" />
        </dl>
        <p className="synced">
          {phone?.lastSyncAt ? `Last sync ${dateTime(phone.lastSyncAt, timeZone)}` : "No phone is connected"}
        </p>

        <section className="block">
          <h2>Last 14 days</h2>
          <Columns
            label="Productive time by day"
            series={[{ name: "Productive", color: "var(--accent)" }]}
            columns={lastDays.map((day) => ({
              id: day, title: shortDate(day), tick: weekday(day)[0], values: [log.productive({ first: day, last: day })],
            }))}
            step={60}
            format={duration}
            goal={goal}
          />
        </section>

        <section className="block">
          <h2>Last 6 months</h2>
          <Columns
            label="Productive time by week"
            caption="Productive time each week"
            series={[{ name: "Productive", color: "var(--accent)" }]}
            columns={perWeek((range) => log.productive(range))}
            step={300}
            format={duration}
          />
          <Columns
            label="Applications sent by week"
            caption="Applications sent each week"
            series={[{ name: "Applications", color: "var(--other)" }]}
            columns={perWeek(sent)}
            step={5}
            format={String}
            isLow
          />
        </section>

        <div className="pair">
          <section className="block">
            <h2>Past sessions</h2>
            {recent.length === 0 && <p className="muted">None yet</p>}
            <ul className="rows">
              {recent.map((session) => (
                <li key={session.id}>
                  <span>
                    <b>{session.topic}</b>
                    <small>{dateTime(session.startedAt, timeZone)}, {MODES[session.mode]}</small>
                    {session.time !== null && <small>{describeTime(session, duration)}</small>}
                  </span>
                  <span>{duration(session.focusSeconds / 60)}</span>
                </li>
              ))}
            </ul>
          </section>
          <section className="block">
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
        </div>

        <section className="block">
          <h2>Screen time</h2>
          <Columns
            label="Screen time by day"
            series={[
              { name: "Distracting", color: "var(--distracting)" },
              { name: "Productive", color: "var(--productive)" },
              { name: "Others", color: "var(--other)" },
            ]}
            columns={lastDays.map((day) => {
              const entry = used.get(day);
              return {
                id: day,
                title: shortDate(day),
                tick: weekday(day)[0],
                values: entry ? [entry.distractingMinutes, entry.productiveMinutes, entry.otherMinutes] : [null, null, null],
              };
            })}
            step={60}
            format={duration}
          />
        </section>
      </div>
    </Periods>
  );
}

/** One value for each period, of which one shows. */
function each(periods: { period: Period; days: Days }[], value: (days: Days) => number) {
  return periods.map(({ period, days }) => <During key={period} period={period}>{value(days)}</During>);
}

function Done({ log, days, today, goal }: { log: TimeLog; days: Days; today: number; goal: number }) {
  const productive = log.productive(days);
  const isToday = days.first === days.last;
  const target = isToday ? goal : log.goalSoFar(days, goal, today);
  return (
    <Dial part={productive / target}>
      <strong>{duration(productive)}</strong>
      <span className="muted">productive, of {duration(target)}{isToday ? "" : " so far"}</span>
    </Dial>
  );
}

/** Lists the same lines for [all] periods, so that nothing moves when another one is chosen. */
function Kinds({ log, days, all }: { log: TimeLog; days: Days; all: Days[] }) {
  const kinds = PRODUCTIVE.map((kind) => ({ kind, minutes: log.of(kind, days) }));
  const longest = Math.max(1, ...kinds.map((it) => it.minutes));
  const rest = [
    ...(["QUIET", "WASTED", "OFFICE"] satisfies Kind[]).map((kind) => ({ name: KIND_NAMES[kind], of: (range: Days) => log.of(kind, range) })),
    { name: "Not split yet", of: (range: Days) => log.unsplit(range) },
  ].filter((it, index) => index === 0 || all.some((range) => it.of(range) > 0));
  return (
    <ul className="kinds">
      {kinds.map(({ kind, minutes }) => (
        <li key={kind}>
          <span>{KIND_NAMES[kind]}</span>
          <span>{duration(minutes)}</span>
          <span className="meter" aria-hidden><i style={{ width: `${(minutes / longest) * 100}%` }} /></span>
        </li>
      ))}
      {rest.map(({ name, of }, index) => (
        <li key={name} className={index === 0 ? "rest first" : "rest"}><span>{name}</span><span>{duration(of(days))}</span></li>
      ))}
    </ul>
  );
}

function Figure({ value, name }: { value: React.ReactNode; name: string }) {
  return <div><dt>{name}</dt><dd>{value}</dd></div>;
}

function Empty({ isConnected }: { isConnected: boolean }) {
  return (
    <section className="hero">
      <div className="wrap">
        <Dial part={0} />
        <div>
          <h1>{isConnected ? "Waiting for the first sync" : "Connect your phone"}</h1>
          <p className="muted">
            {isConnected ? "In the app, open Profile, Sync, and tap Sync now." : "In the app, open Profile, then Sync."}
          </p>
        </div>
      </div>
    </section>
  );
}

const count = (n: number, noun: string) => (n === 1 ? `1 ${noun}` : `${n} ${noun}s`);
