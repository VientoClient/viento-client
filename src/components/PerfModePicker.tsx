import { invoke } from "@tauri-apps/api/core";
import { Feather, Gauge, Loader2 } from "lucide-react";
import { useEffect, useState } from "react";
import { tr } from "../i18n/tr";
import { isTauri } from "../lib/accounts";
import { Onboarding } from "./Onboarding";
import { SmartOptimization, type ScanResult } from "./SmartOptimization";

export type PerfMode = "light" | "normal";

/** Two big cards to choose Light or Normal. Used on first start and in Settings. */
export function PerfModeCards({ value, onPick, busy }: { value: PerfMode | null; onPick: (m: PerfMode) => void; busy?: boolean }) {
  const card = (mode: PerfMode, Icon: typeof Gauge, title: string, text: string) => (
    <button
      disabled={busy}
      onClick={() => onPick(mode)}
      className={`flex-1 flex flex-col items-start text-left rounded-2xl p-5 border transition disabled:opacity-60 ${
        value === mode ? "border-accent bg-accent/10" : "border-line bg-panel-2 hover:border-muted/50"
      }`}
    >
      <Icon size={26} className="text-accent" />
      <div className="font-bold mt-3">{title}</div>
      <p className="text-xs text-muted mt-1 leading-relaxed">{text}</p>
    </button>
  );
  return (
    <div className="flex gap-3">
      {card("normal", Gauge, tr.perf.normal, tr.perf.normalText)}
      {card("light", Feather, tr.perf.light, tr.perf.lightText)}
    </div>
  );
}

/** First-start dialog: shown while no performance mode has been chosen. */
export function FirstRunPerf() {
  const [needed, setNeeded] = useState(false);
  const [busy, setBusy] = useState(false);
  const [suggestion, setSuggestion] = useState<PerfMode | null>(null);
  const [error, setError] = useState<string | null>(null);

  useEffect(() => {
    if (!isTauri()) return;
    invoke<{ settings: { performance_mode: string | null } }>("get_settings")
      .then((v) => setNeeded(!v.settings.performance_mode))
      .catch(() => {});
  }, []);

  if (!needed) return null;

  const suggest = (r: ScanResult) => {
    const c = r.categories;
    setSuggestion(c.weak_gpu || (c.weak_cpu && c.low_ram) ? "light" : "normal");
  };

  const pick = async (m: PerfMode) => {
    setBusy(true);
    setError(null);
    try {
      await invoke("set_performance_mode", { mode: m });
      setNeeded(false);
    } catch (e) {
      setError(String((e as { detail?: string })?.detail ?? e));
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="fixed inset-x-0 bottom-0 top-9 z-50 bg-bg">
      <Onboarding step={2} wide>
      <div className="space-y-4">
        <h2 className="text-xl font-bold">{tr.perf.firstTitle}</h2>
        <p className="text-sm text-muted">{tr.perf.firstText}</p>
        <h3 className="text-sm font-semibold">{tr.opt.firstScan}</h3>
        <SmartOptimization onScanned={suggest} />
        <h3 className="text-sm font-semibold pt-2">{tr.opt.firstMode}</h3>
        {suggestion && <p className="text-xs text-good">{suggestion === "light" ? tr.opt.suggestLight : tr.opt.suggestNormal}</p>}
        <PerfModeCards value={suggestion} onPick={pick} busy={busy} />
        {error && <p className="text-xs text-red-300 break-words">{error}</p>}
        {busy && (
          <p className="text-xs text-muted flex items-center gap-2">
            <Loader2 size={14} className="animate-spin" /> {tr.perf.applying}
          </p>
        )}
      </div>
      </Onboarding>
    </div>
  );
}
