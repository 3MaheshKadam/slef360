import { duration, shortDate, weekday } from "@/lib/stats";

type Series = { name: string; color: string };
type Column = { day: number; minutes: (number | null)[] };

/** One column for each day. Hovering or focusing it shows its values, and the table below holds them all. */
export function DayColumns({ label, series, columns, targetMinutes }: {
  label: string;
  series: Series[];
  columns: Column[];
  targetMinutes?: number;
}) {
  const total = (column: Column) => column.minutes.reduce<number>((sum, value) => sum + (value ?? 0), 0);
  const most = Math.max(60, targetMinutes ?? 0, ...columns.map(total));
  const top = Math.ceil(most / 60) * 60;
  const isKnown = (column: Column) => column.minutes.some((value) => value !== null);
  return (
    <figure className="chart" aria-label={label}>
      {series.length > 1 && (
        <ul className="legend">
          {series.map((it) => <li key={it.name}><i style={{ background: it.color }} />{it.name}</li>)}
        </ul>
      )}
      {targetMinutes !== undefined && (
        <ul className="legend"><li><i className="dash" />Goal {duration(targetMinutes)}</li></ul>
      )}
      <div className="plot">
        <span className="scale">{duration(top)}</span>
        {targetMinutes !== undefined && (
          <span className="target" style={{ bottom: `${(targetMinutes / top) * 100}%` }} />
        )}
        {columns.map((column) => (
          <div key={column.day} className="column" tabIndex={0}>
            <div className="stack">
              {column.minutes.map((value, index) => value ? (
                <i key={series[index].name} style={{ background: series[index].color, height: `${(value / top) * 100}%` }} />
              ) : null)}
            </div>
            <div className="tip">
              <b>{shortDate(column.day)}</b>
              {isKnown(column)
                ? series.map((it, index) => (
                    <span key={it.name}>{series.length > 1 && `${it.name} `}{duration(column.minutes[index] ?? 0)}</span>
                  ))
                : <span>Not recorded</span>}
            </div>
          </div>
        ))}
      </div>
      <div className="days" aria-hidden>
        {columns.map(({ day }) => <span key={day}>{weekday(day)[0]}<span className="wide">{weekday(day).slice(1)}</span></span>)}
      </div>
      <details>
        <summary>Show as a table</summary>
        <table>
          <thead><tr><th>Day</th>{series.map((it) => <th key={it.name}>{it.name}</th>)}</tr></thead>
          <tbody>
            {columns.map((column) => (
              <tr key={column.day}>
                <th>{shortDate(column.day)}</th>
                {column.minutes.map((value, index) => (
                  <td key={series[index].name}>{value === null ? "Not recorded" : duration(value)}</td>
                ))}
              </tr>
            ))}
          </tbody>
        </table>
      </details>
    </figure>
  );
}
