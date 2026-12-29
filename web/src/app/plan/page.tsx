import type { Metadata } from "next";
import { saveGoals, saveTopic, switchRoutine } from "@/app/actions";
import { Private } from "@/components/shell";
import { Submit } from "@/components/ui";
import type { PrismaClient } from "@/generated/prisma/client";
import type { SignedIn } from "@/lib/auth";
import { withEdits } from "@/lib/edits";

export const metadata: Metadata = { title: "Plan | FocusForge" };

export default function PlanPage() {
  return <Private content={Plan} />;
}

async function Plan({ user, db }: { user: SignedIn; db: PrismaClient }) {
  const userId = user.id;
  const [settings, tracks, routines, edits] = await Promise.all([
    db.studySettings.findUnique({ where: { userId } }),
    db.track.findMany({ where: { userId }, orderBy: { createdAt: "asc" }, include: { topics: { orderBy: { name: "asc" } } } }),
    db.routine.findMany({ where: { userId }, orderBy: { startMinute: "asc" } }),
    db.edit.findMany({ where: { userId } }),
  ]);
  if (!settings) return <p>Nothing here until the phone has synced once.</p>;
  const goals = withEdits(settings, "settings", "", edits);

  return (
    <>
      <p className="muted">Changes reach your phone at its next sync.</p>
      <section className="panel">
        <h2>Goals <State {...goals} /></h2>
        <form action={saveGoals} className="fields">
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
        <section className="panel">
          <h2>Routines</h2>
          <ul className="rows">
            {routines.map((saved) => {
              const { record: routine, ...state } = withEdits(saved, "routine", saved.id, edits);
              return (
                <li key={routine.id}>
                  <span>
                    {routine.name} <State {...state} />
                    <small>{time(routine.startMinute)} to {time(routine.endMinute)}</small>
                  </span>
                  <form action={switchRoutine.bind(null, routine.id, !routine.isOn)}>
                    <Submit>
                      {routine.isOn ? "Turn off" : "Turn on"}<span className="hidden"> {routine.name}</span>
                    </Submit>
                  </form>
                </li>
              );
            })}
          </ul>
        </section>
      )}

      {tracks.map((track) => (
        <section className="panel" key={track.id}>
          <h2>{track.name}</h2>
          {track.topics.length === 0 && <p className="muted">No topics yet</p>}
          {track.topics.map((saved) => {
            const { record: topic, ...state } = withEdits(saved, "topic", saved.id, edits);
            return (
              <details className="topic" key={topic.id}>
                <summary>{topic.name} {topic.isWeak && <span className="due">Weak</span>} <State {...state} /></summary>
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

function time(minute: number): string {
  return new Intl.DateTimeFormat("en-GB", { timeZone: "UTC", hour: "numeric", minute: "2-digit", hour12: true })
    .format(new Date(minute * 60_000));
}
