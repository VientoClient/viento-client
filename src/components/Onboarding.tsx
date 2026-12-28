import { Check, Gauge, Layers, LayoutDashboard } from "lucide-react";
import type { ReactNode } from "react";
import { tr } from "../i18n/tr";
import { Logo } from "./TitleBar";
import { WindBackdrop } from "./WindBackdrop";

/** Shared look of the first-start screens: what Viento is at the left, the current step at the right. */
export function Onboarding({ step, children, wide }: { step: 0 | 1 | 2; children: ReactNode; wide?: boolean }) {
  const t = tr.invite;
  const steps = [t.stepCode, t.stepAccount, t.stepSpeed];
  const features = [
    { icon: LayoutDashboard, title: t.f1, text: t.f1b },
    { icon: Layers, title: t.f2, text: t.f2b },
    { icon: Gauge, title: t.f3, text: t.f3b },
  ];
  return (
    <div className="relative h-full overflow-hidden">
      <WindBackdrop />
      <div className="relative h-full overflow-y-auto">
        <div className={`min-h-full mx-auto px-10 py-8 flex items-center gap-14 ${wide ? "max-w-6xl" : "max-w-5xl"}`}>
          <div className={`flex-1 min-w-0 ${wide ? "hidden min-[1100px]:block" : ""}`}>
            <div className="w-16 h-16 rounded-2xl bg-bg/80 border border-line grid place-items-center">
              <Logo size={38} />
            </div>
            <h1 className="text-4xl font-bold tracking-tight mt-5">Viento Client</h1>
            <p className="text-muted mt-2 max-w-sm">{t.pitch}</p>
            <ul className="mt-8 space-y-4">
              {features.map((f) => (
                <li key={f.title} className="flex gap-3">
                  <f.icon size={20} className="text-accent shrink-0 mt-0.5" />
                  <span>
                    <span className="block text-sm font-semibold">{f.title}</span>
                    <span className="block text-xs text-muted mt-0.5">{f.text}</span>
                  </span>
                </li>
              ))}
            </ul>
          </div>
          <div className={`w-full shrink-0 ${wide ? "max-w-2xl mx-auto" : "max-w-[420px]"}`}>
            <ol className="flex items-center gap-2 mb-4 text-xs">
              {steps.map((s, i) => (
                <li key={s} aria-current={i === step ? "step" : undefined} className="flex items-center gap-2">
                  {i > 0 && <span className={`w-6 h-px ${i <= step ? "bg-accent" : "bg-line"}`} />}
                  <span
                    className={`w-5 h-5 rounded-full grid place-items-center text-[11px] font-bold ${
                      i < step ? "bg-accent text-[#04202a]" : i === step ? "border border-accent text-accent" : "border border-line text-muted"
                    }`}
                  >
                    {i < step ? <Check size={12} strokeWidth={3} /> : i + 1}
                  </span>
                  <span className={i === step ? "font-semibold" : "text-muted"}>{s}</span>
                </li>
              ))}
            </ol>
            <div className="rounded-2xl bg-panel/95 border border-line p-6 shadow-2xl">{children}</div>
          </div>
        </div>
      </div>
    </div>
  );
}
