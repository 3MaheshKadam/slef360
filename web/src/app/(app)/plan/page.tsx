import type { Metadata } from "next";
import { cacheLife } from "next/cache";
import { Suspense } from "react";
import { saveGoals, saveTopic, switchRoutine } from "@/app/actions";
import { Submit } from "@/components/ui";
import { getAccess } from "@/lib/auth";
import { withEdits } from "@/lib/edits";

export const metadata: Metadata = { title: "Plan | FocusForge" };

export default function PlanPage() {
  return (
    <div className="wrap page">
      <header>
        <h1>Plan</h1>
        <p className="muted">Changes reach your phone at its next sync.</p>
      </header>
      <Suspense><Plan /></Suspense>
    </div>
  );
}

async function Plan() {
  "use cache: private";
  cacheLife("minutes");
  const access = await getAccess();
  if (!access) return null;
  const { user, db } = access;
  const userId = user.id;
  const [settings, tracks, routines, edits] = await Promise.all([
    db.studySettings.findUnique({ where: { userId } }),
    db.track.findMany({ where: { userId }, orderBy: { createdAt: "asc" }, include: { topics: { orderBy: { name: "asc" } } } }),
    db.routine.findMany({ where: { userId }, orderBy: { startMinute: "asc" } }),
    db.edit.findMany({ where: { userId } }),
  ]);
  if (!settings) {
    return <p className="muted">Nothing here until the phone has synced once.</p>;
  }
  const goals = withEdits(settings, "settings", "", edits);
  const shownRoutines = routines.map((saved) => withEdits(saved, "routine", saved.id, edits));

  return (
    <>
      <section className="part">
        <h2>Goals</h2>
        <form action={saveGoals} className="fields">
          <State {...goals} />
          <label>
            Hours a day
            <input name="hours" type="number" min="0.5" max="16" step="any" required
              defaultValue={goals.record.dailyMinutes / 60} />
          </label>
          <label>
            Career goal
            <input name="careerGoal" maxLength={200} defaultValue={goals.record.careerGoal} />
          </label>
          <Submit className="primary">Save goals</Submit>
        </form>
      </section>

      {routines.length > 0 && (
        <section className="part">
          <h2>Routines</h2>
          <div>
          <DayStrip routines={shownRoutines.map((it) => it.record)} />
          <ul className="rows">
            {shownRoutines.map(({ record: routine, ...state }) => {
              return (
                <li key={routine.id}>
                  <span>
                    <b>{routine.name}</b>
                    <small>{time(routine.startMinute)} to {time(routine.endMinute)}, {daysOf(routine.dayBits)}</small>
                    <State {...state} />
                  </span>
                  <form action={switchRoutine.bind(null, routine.id, !routine.isOn)}>
                    <Submit className="toggle" role="switch" aria-checked={routine.isOn} aria-label={routine.name} />
                  </form>
                </li>
              );
            })}
          </ul>
          </div>
        </section>
      )}

      {tracks.map((track) => (
        <section className="part" key={track.id}>
          <h2>{track.name}</h2>
          <div>
          {track.topics.length === 0 && <p className="muted">No topics yet</p>}
          {track.topics.map((saved) => {
            const { record: topic, ...state } = withEdits(saved, "topic", saved.id, edits);
            return (
              <details className="topic" key={topic.id}>
                <summary><span>{topic.name} {topic.isWeak && <span className="due">Weak</span>} <State {...state} /></span></summary>
                <form action={saveTopic.bind(null, topic.id)} className="fields">
                  <label>Name<input name="name" required maxLength={200} defaultValue={topic.name} /></label>
                  <label>Notes<textarea name="notes" rows={6} maxLength={20000} defaultValue={topic.notes} /></label>
                  <label>Links, one per line<textarea name="resources" rows={3} maxLength={20000} defaultValue={topic.resources} /></label>
                  <label>Exercise<textarea name="exercise" rows={2} maxLength={20000} defaultValue={topic.exercise} /></label>
                  <label>Recall question<textarea name="recallQuestion" rows={2} maxLength={20000} defaultValue={topic.recallQuestion} /></label>
                  <Submit className="primary">Save topic</Submit>
                </form>
              </details>
            );
          })}
          </div>
        </section>
      ))}
    </>
  );
}

function State({ isWaiting, refused }: { isWaiting: boolean; refused: string[] }) {
  if (isWaiting) return <span className="state">Waiting for your phone</span>;
  if (refused.length > 0) return <span className="state">Also changed on the phone, which kept its version</span>;
  return null;
}

const DAY_MINUTES = 24 * 60;

/** The day as in the app, with a bar for each routine. One that goes past midnight has two. */
function DayStrip({ routines }: { routines: { id: string; startMinute: number; endMinute: number; isOn: boolean }[] }) {
  const bars = routines.flatMap(({ id, startMinute: start, endMinute: end, isOn }) =>
    (end > start ? [[start, end]] : [[start, DAY_MINUTES], [0, end]]).map(([from, to]) => ({ key: `${id}${from}`, from, to, isOn })));
  return (
    <div aria-hidden>
      <div className="day">
        {bars.map(({ key, from, to, isOn }) => (
          <i key={key} className={isOn ? undefined : "off"}
            style={{ left: `${(from / DAY_MINUTES) * 100}%`, width: `${((to - from) / DAY_MINUTES) * 100}%` }} />
        ))}
      </div>
      <div className="hours"><span>12 am</span><span>6 am</span><span>12 pm</span><span>6 pm</span><span>12 am</span></div>
    </div>
  );
}

/** Monday is bit 0. */
function daysOf(bits: number): string {
  if (bits === 127) return "every day";
  return ["Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"].filter((_, index) => bits & (1 << index)).join(", ");
}

function time(minute: number): string {
  return new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", hour: "numeric", minute: "2-digit", hour12: true })
    .format(new Date(minute * 60_000));
}
