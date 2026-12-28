/** Slow wind lines behind the hero and the first-start screens. */
export function WindBackdrop() {
  const lines = [
    "M-50 120 C 200 60, 420 180, 900 100",
    "M-50 200 C 260 150, 520 260, 1000 180",
    "M-50 280 C 180 240, 600 330, 1100 250",
    "M-50 360 C 300 320, 560 420, 1200 330",
  ];
  return (
    <>
      <div className="absolute inset-0 bg-[radial-gradient(ellipse_at_15%_0%,#1d4f66_0%,transparent_55%),radial-gradient(ellipse_at_90%_90%,#232a5c_0%,transparent_50%),linear-gradient(180deg,#0e151d,#0a0e13)]" />
      <svg className="absolute inset-0 w-full h-full opacity-40" viewBox="0 0 1100 450" preserveAspectRatio="none" aria-hidden>
        {lines.map((d, i) => (
          <path
            key={i}
            d={d}
            className="wind-line"
            stroke={i % 2 ? "#7c8cff" : "#3ec5e8"}
            strokeWidth={1.6}
            fill="none"
            style={{ animationDelay: `${i * 1.3}s` }}
          />
        ))}
      </svg>
    </>
  );
}
