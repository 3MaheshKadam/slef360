const TICKS = 60;

/** The ring of a session in the app. Here it fills as the goal comes closer. */
export function Dial({ part, children }: { part: number; children?: React.ReactNode }) {
  const lit = part > 0 ? Math.max(1, Math.min(TICKS, Math.floor(part * TICKS))) : 0;
  return (
    <div className="dial">
      <svg viewBox="-160 -160 320 320" aria-hidden>
        {Array.from({ length: TICKS }, (_, index) => (
          <line key={index} y1={-154} y2={-132} transform={`rotate(${index * 6})`} className={index < lit ? "lit" : undefined} />
        ))}
      </svg>
      {children && <div>{children}</div>}
    </div>
  );
}
