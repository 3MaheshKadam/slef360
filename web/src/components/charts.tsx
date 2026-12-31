type Series = { name: string; color: string };

export type Column = {
  id: number;
  /** Shown when the column is pointed at, and in the table. */
  title: string;
  /** Below the column. Empty for none. */
  tick: string;
  /** One for each series. Null when nothing was recorded. */
  values: (number | null)[];
};

/** Hovering or focusing a column shows its values, and the table below holds them all. */
export function Columns({ label, caption, series, columns, step, format, goal, isLow = false }: {
  label: string;
  caption?: string;
  series: Series[];
  columns: Column[];
  /** The top of the scale is a multiple of this. */
  step: number;
  format: (value: number) => string;
  goal?: number;
  isLow?: boolean;
}) {
  const total = (column: Column) => column.values.reduce<number>((sum, value) => sum + (value ?? 0), 0);
  const top = Math.ceil(Math.max(step, goal ?? 0, ...columns.map(total)) / step) * step;
  const isKnown = (column: Column) => column.values.some((value) => value !== null);
  const place = (index: number) => (index < 3 ? "start" : index >= columns.length - 3 ? "end" : "");
  return (
    <figure className="chart" aria-label={label}>
      {caption && <figcaption>{caption}</figcaption>}
      {(series.length > 1 || goal !== undefined) && (
        <ul className="legend">
          {series.length > 1 && series.map((it) => <li key={it.name}><i style={{ background: it.color }} />{it.name}</li>)}
          {goal !== undefined && <li><i className="dash" />Goal, {format(goal)} a day</li>}
        </ul>
      )}
      <div className={isLow ? "plot low" : "plot"}>
        <span className="scale">{format(top)}</span>
        {goal !== undefined && <span className="target" style={{ bottom: `${(goal / top) * 100}%` }} />}
        {columns.map((column, position) => (
          <div key={column.id} className={`column ${place(position)}`} tabIndex={0}>
            <div className="stack">
              {column.values.map((value, index) => value ? (
                <i key={series[index].name} style={{ background: series[index].color, height: `${(value / top) * 100}%` }} />
              ) : null)}
            </div>
            <div className="tip">
              <b>{column.title}</b>
              {isKnown(column)
                ? series.map((it, index) => (
                    <span key={it.name}>{series.length > 1 && `${it.name} `}{format(column.values[index] ?? 0)}</span>
                  ))
                : <span>Not recorded</span>}
            </div>
          </div>
        ))}
      </div>
      <div className={columns.length > 14 ? "ticks weeks" : "ticks"} aria-hidden>
        {columns.map(({ id, tick }) => <span key={id}>{tick}</span>)}
      </div>
      <details>
        <summary>Show as a table</summary>
        <div className="scroll">
          <table>
            <thead><tr><th>When</th>{series.map((it) => <th key={it.name}>{it.name}</th>)}</tr></thead>
            <tbody>
              {columns.map((column) => (
                <tr key={column.id}>
                  <th>{column.title}</th>
                  {column.values.map((value, index) => (
                    <td key={series[index].name}>{value === null ? "Not recorded" : format(value)}</td>
                  ))}
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </details>
    </figure>
  );
}
