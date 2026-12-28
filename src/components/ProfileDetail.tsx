import { invoke } from "@tauri-apps/api/core";
import { open as openDialog } from "@tauri-apps/plugin-dialog";
import { ArrowRightLeft, FilePlus2, FolderOpen, Loader2, Package, Pencil, Play, Plus, Power, Search, Stethoscope, Trash2, X } from "lucide-react";
import { ProfileIcon } from "./ProfileIcon";
import { TransferMods } from "./TransferMods";
import { CrashAssistant } from "./CrashAssistant";
import { useCallback, useEffect, useState } from "react";
import { tr } from "../i18n/tr";
import { loaderLabel, type Profile } from "../lib/profiles";

interface Content {
  file_name: string;
  enabled: boolean;
  kind: string;
  title: string | null;
  version_number: string | null;
  icon_url: string | null;
}

/** Profile page: summary, quick actions and the installed mods/packs (toggle, remove, add). */
export function ProfileDetail({
  profile,
  onClose,
  onEdit,
  onPlay,
  onBrowseMods,
  onChanged,
}: {
  profile: Profile;
  onClose: () => void;
  onEdit: () => void;
  onPlay: () => void;
  onBrowseMods: () => void;
  onChanged: () => void;
}) {
  const [items, setItems] = useState<Content[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [busy, setBusy] = useState<string | null>(null);

  const load = useCallback(async () => {
    try {
      setItems(await invoke<Content[]>("list_content", { profileId: profile.id, withUpdates: false, world: null }));
    } catch (e) {
      setError(String((e as { detail?: string })?.detail ?? e));
      setItems([]);
    }
  }, [profile.id]);

  useEffect(() => {
    load();
  }, [load]);

  useEffect(() => {
    const onKey = (e: KeyboardEvent) => e.key === "Escape" && onClose();
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [onClose]);

  type AutoMod = { key: string; file: string | null; policy: string; skipped: string | null };
  const [autoMods, setAutoMods] = useState<AutoMod[]>([]);
  const loadAuto = useCallback(() => {
    invoke<AutoMod[]>("profile_auto_mods", { id: profile.id }).then(setAutoMods).catch(() => {});
  }, [profile.id]);
  useEffect(loadAuto, [loadAuto]);
  const setAuto = (key: string, policy: string) =>
    invoke("set_auto_mod", { id: profile.id, key, policy }).then(loadAuto).catch(() => {});
  const skipName = (k: string) => (tr.profileDetail.skipNames as Record<string, string>)[k] ?? k;

  const [crashOpen, setCrashOpen] = useState(false);
  const [transferOpen, setTransferOpen] = useState(false);
  const run = async (key: string, fn: () => Promise<unknown>) => {
    setBusy(key);
    setError(null);
    try {
      await fn();
      await load();
      onChanged();
    } catch (e) {
      setError(String((e as { detail?: string })?.detail ?? e));
    } finally {
      setBusy(null);
    }
  };

  const addFiles = () =>
    run("add", async () => {
      const picked = await openDialog({ multiple: true, filters: [{ name: "JAR", extensions: ["jar"] }] });
      if (!picked) return;
      await invoke("add_local_files", { profileId: profile.id, kind: "mod", paths: Array.isArray(picked) ? picked : [picked], world: null });
    });

  const [query, setQuery] = useState("");
  const q = (items?.length ?? 0) > 8 ? query.trim().toLowerCase() : "";
  const found = (items ?? []).filter((i) => !q || `${i.title ?? ""} ${i.file_name}`.toLowerCase().includes(q));
  const mods = found.filter((i) => i.kind === "mod");
  const packs = found.filter((i) => i.kind !== "mod");
  const modCount = (items ?? []).filter((i) => i.kind === "mod").length;
  const modded = profile.loader !== "vanilla";

  return (
    <div className="fixed inset-0 z-50 bg-black/70 flex items-center justify-center p-6" onClick={onClose}>
      <div className="w-full max-w-3xl max-h-full rounded-2xl bg-panel border border-line flex flex-col overflow-hidden"
        style={{ backgroundImage: `linear-gradient(170deg, ${profile.color}3a, transparent 170px)` }}
        onClick={(e) => e.stopPropagation()}
      >
        <div className="h-14 shrink-0" />
        <div className="px-5 -mt-8 pb-4 border-b border-line">
          <div className="flex items-end gap-3">
            <ProfileIcon name={profile.name} color={profile.color} icon={profile.icon} size={56} />
            <div className="flex-1 min-w-0 pb-1">
              <h2 className="text-lg font-bold truncate">{profile.name}</h2>
              <p className="text-xs text-muted">
                {profile.mc_version} · {loaderLabel[profile.loader]}
                {profile.loader_version ? ` ${profile.loader_version}` : ""} · {modCount} {tr.profiles.mods}
              </p>
            </div>
            <button onClick={onClose} className="h-9 w-9 rounded-lg text-muted hover:text-text hover:bg-panel-2 grid place-items-center mb-1">
              <X size={18} />
            </button>
          </div>
          <div className="flex flex-wrap gap-2 mt-4">
            <Action primary icon={Play} label={tr.home.play} onClick={onPlay} />
            <Action icon={Pencil} label={tr.profiles.edit} onClick={onEdit} />
            {modded && <Action icon={Plus} label={tr.profileDetail.addMods} onClick={onBrowseMods} />}
            {modded && <Action icon={FilePlus2} label={tr.mods.addFiles} onClick={addFiles} />}
            <Action icon={FolderOpen} label={tr.profiles.openFolder} onClick={() => invoke("open_profile_folder", { id: profile.id })} />
            {items !== null && items.length > 0 && (
              <Action icon={ArrowRightLeft} label={tr.transfer.button} onClick={() => setTransferOpen(true)} />
            )}
            <Action icon={Stethoscope} label={tr.crash.title} onClick={() => setCrashOpen(true)} />
          </div>
          {transferOpen && <TransferMods from={profile} onClose={() => setTransferOpen(false)} onDone={onChanged} />}
          {crashOpen && <CrashAssistant profileId={profile.id} since={0} exitCode={null} onClose={() => setCrashOpen(false)} />}
        </div>

        <div className="overflow-y-auto p-5 space-y-2 min-h-[200px]">
          {error && <p className="text-xs text-red-300 break-all">{error}</p>}
          {autoMods.length > 0 && (
            <div className="rounded-lg border border-line bg-panel-2 p-3 text-xs space-y-1.5">
              <p className="font-medium">{tr.profileDetail.autoTitle}</p>
              <p className="text-muted">{tr.profileDetail.autoHint}</p>
              {autoMods.map((m) => {
                const pd = tr.profileDetail;
                const why = m.skipped
                  ? m.skipped.startsWith("@")
                    ? (pd.autoReasons as Record<string, string>)[m.skipped] ?? m.skipped
                    : pd.autoBecause.replace("{file}", m.skipped)
                  : null;
                const pol = m.policy === "crash" ? "off" : m.policy;
                return (
                  <div key={m.key} className="flex items-center gap-2">
                    <div className="flex-1 min-w-0">
                      <span>{skipName(m.key)}</span>{" "}
                      <span className={why ? "text-amber-300" : "text-muted"}>
                        · {m.file && !why ? pd.autoInstalled : why ?? pd.autoNotInstalled}
                      </span>
                    </div>
                    <select
                      value={pol}
                      onChange={(e) => setAuto(m.key, e.target.value)}
                      className="bg-panel border border-line rounded px-1.5 py-0.5"
                    >
                      {(["auto", "on", "off"] as const).map((k) => (
                        <option key={k} value={k}>
                          {(pd.autoPolicy as Record<string, string>)[k]}
                        </option>
                      ))}
                    </select>
                  </div>
                );
              })}
            </div>
          )}
          {items === null && <Loader2 size={18} className="animate-spin text-muted" />}
          {(items?.length ?? 0) > 8 && (
            <label className="h-9 px-3 rounded-lg bg-panel-2 border border-line flex items-center gap-2 focus-within:border-accent/60">
              <Search size={14} className="text-muted" />
              <input
                value={query}
                onChange={(e) => setQuery(e.target.value)}
                placeholder={tr.profileDetail.filter}
                className="flex-1 bg-transparent outline-none text-sm"
              />
            </label>
          )}
          {items !== null && !q && mods.length === 0 && (
            <p className="text-sm text-muted">{modded ? tr.profileDetail.noMods : tr.profileDetail.vanilla}</p>
          )}
          {mods.map((i) => (
            <Row key={i.file_name} item={i} busy={busy === i.file_name} run={run} profileId={profile.id} />
          ))}
          {packs.length > 0 && <p className="text-xs text-muted pt-3">{tr.profileDetail.packs}</p>}
          {packs.map((i) => (
            <Row key={i.file_name} item={i} busy={busy === i.file_name} run={run} profileId={profile.id} />
          ))}
        </div>
      </div>
    </div>
  );
}

function Row({
  item: i,
  busy,
  run,
  profileId,
}: {
  item: Content;
  busy: boolean;
  run: (key: string, fn: () => Promise<unknown>) => void;
  profileId: string;
}) {
  return (
    <div className={`flex items-center gap-3 p-2.5 rounded-xl bg-panel-2/60 border border-line ${i.enabled ? "" : "opacity-50"}`}>
      {i.icon_url ? (
        <img src={i.icon_url} alt="" className="w-9 h-9 rounded-lg object-cover" />
      ) : (
        <div className="w-9 h-9 rounded-lg bg-panel grid place-items-center text-muted">
          <Package size={16} />
        </div>
      )}
      <div className="flex-1 min-w-0">
        <div className="text-sm truncate">{i.title ?? i.file_name}</div>
        <div className="text-[11px] text-muted truncate">{i.version_number ?? i.file_name}</div>
      </div>
      {busy && <Loader2 size={15} className="animate-spin text-muted" />}
      <button
        title={i.enabled ? tr.profileDetail.disable : tr.profileDetail.enable}
        onClick={() => run(i.file_name, () => invoke("set_content_enabled", { profileId, kind: i.kind, fileName: i.file_name, enabled: !i.enabled, world: null }))}
        className={`h-8 w-8 grid place-items-center rounded-lg hover:bg-panel ${i.enabled ? "text-good" : "text-muted"}`}
      >
        <Power size={15} />
      </button>
      <button
        title={tr.profileDetail.remove}
        onClick={() => run(i.file_name, () => invoke("remove_content", { profileId, kind: i.kind, fileName: i.file_name, world: null }))}
        className="h-8 w-8 grid place-items-center rounded-lg text-muted hover:text-red-300 hover:bg-panel"
      >
        <Trash2 size={15} />
      </button>
    </div>
  );
}

function Action({ icon: Icon, label, onClick, primary }: { icon: typeof Play; label: string; onClick: () => void; primary?: boolean }) {
  return (
    <button
      onClick={onClick}
      className={`h-9 px-3 rounded-lg text-sm flex items-center gap-2 ${
        primary ? "bg-accent text-[#04202a] font-semibold" : "bg-panel-2 border border-line text-muted hover:text-text"
      }`}
    >
      <Icon size={15} fill={primary ? "currentColor" : "none"} /> {label}
    </button>
  );
}
