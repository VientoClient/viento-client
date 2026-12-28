import { invoke } from "@tauri-apps/api/core";
import { ArrowRight, Download, FolderOpen, Loader2, LogIn, MoreHorizontal, Package, Pencil, Play, Plus, X } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { tr } from "../i18n/tr";
import { isTauri, useAccounts } from "../lib/accounts";
import { useGame } from "../lib/game";
import { loaderLabel, timeAgo, useProfiles, type Profile } from "../lib/profiles";
import { ProfileIcon } from "../components/ProfileIcon";
import { WindBackdrop } from "../components/WindBackdrop";
import { Menu } from "../components/Menu";
import { ProfileDialog } from "../components/ProfileDialog";
import { GameLog } from "../components/GameLog";
import { NewsPanel } from "../components/NewsPanel";

export function HomePage({ onAccounts, onProfiles }: { onAccounts: () => void; onProfiles: (openId?: string) => void }) {
  const { active } = useAccounts();
  const game = useGame();
  const { profiles, selected, select, create, update, openFolder, loading } = useProfiles();
  const busy = game.phase !== "idle";
  const [dialog, setDialog] = useState<"create" | "edit" | null>(null);
  const hero = useRef<HTMLElement>(null);
  /** Progress, errors and the log belong to one profile: do not show them under another. */
  const mine = busy || game.profileId === null || game.profileId === selected?.id;
  const [folderError, setFolderError] = useState<string | null>(null);
  const recent = profiles.filter((p) => p.id !== selected?.id).slice(0, 4);
  useEffect(() => setFolderError(null), [selected?.id]);

  return (
    <div className="min-h-full p-4 grid grid-cols-[minmax(0,1fr)_248px] min-[1080px]:grid-cols-[minmax(0,1fr)_272px] gap-4">
      <div className="min-w-0 flex flex-col gap-3.5">
      {/* Hero: grows with its content (game log, errors), the page scrolls */}
      <section ref={hero} tabIndex={-1} className="outline-none relative grow shrink-0 min-h-[270px] flex flex-col">
        {/* Clipped on its own, so the menu can open over the edge */}
        <div className="absolute inset-0 overflow-hidden rounded-[20px] border border-line">
          <WindBackdrop />
        </div>
        <div className="relative flex-1 flex flex-col justify-end p-7 gap-5">
            <div className="flex items-center gap-5 min-w-0">
              {selected && <ProfileIcon name={selected.name} color={selected.color} icon={selected.icon} size={84} />}
              <div className="min-w-0">
                <p className="text-muted text-sm">{active ? tr.home.welcomeName.replace("{name}", active.name) : tr.home.welcome}</p>
                <h1 className="text-4xl font-bold tracking-tight mt-1 truncate pb-1">{selected?.name ?? (loading ? "Viento" : tr.home.noProfile)}</h1>
                <p className="text-muted mt-1 text-sm">
                  {selected
                    ? `${selected.mc_version} · ${loaderLabel[selected.loader]} · ${selected.mod_count} ${tr.profiles.mods} · ${timeAgo(selected.last_played) ?? tr.profiles.never}`
                    : !loading && tr.home.noProfileText}
                </p>
              </div>
            </div>

          <div className="flex items-center gap-3 flex-wrap">
            {!selected && !loading ? (
              <MainButton icon={<Plus size={22} />} label={tr.profiles.create} onClick={() => setDialog("create")} />
            ) : !active ? (
              <MainButton icon={<LogIn size={21} />} label={tr.home.signIn} onClick={onAccounts} />
            ) : (
              <MainButton
                disabled={busy || !selected}
                icon={busy ? <Loader2 size={22} className="animate-spin" /> : <Play size={22} fill="currentColor" />}
                label={game.phase === "running" ? tr.home.running : game.phase === "launching" ? tr.home.launching : tr.home.play}
                onClick={() => selected && game.play(selected.id)}
              />
            )}

            {selected && (
              <>
                <SideButton icon={<Package size={18} />} label={tr.nav.mods} onClick={() => onProfiles(selected.id)} />
                <SideButton
                  icon={<FolderOpen size={18} />}
                  label={tr.home.folder}
                  onClick={() => {
                    setFolderError(null);
                    openFolder(selected.id).catch((e) => setFolderError(String((e as { detail?: string })?.detail ?? e)));
                  }}
                />
                <Menu
                  up
                  label={tr.home.more}
                  button={
                    <span className="w-14 h-14 rounded-2xl bg-panel/80 border border-line grid place-items-center hover:bg-panel-2">
                      <MoreHorizontal size={20} />
                    </span>
                  }
                  items={[
                    { icon: Pencil, label: tr.profiles.edit, run: () => setDialog("edit"), disabled: busy },
                    { icon: Download, label: tr.home.downloadOnly, title: tr.home.vanillaNote, run: () => game.install(selected.id), disabled: busy },
                  ]}
                />
              </>
            )}
          </div>

          {game.progress && (
            <div className="max-w-md">
              <div className="flex justify-between text-xs text-muted mb-1.5">
                <span>{tr.home.stages[game.progress.stage] ?? game.progress.stage}</span>
                <span>
                  {game.progress.done} / {game.progress.total}
                </span>
              </div>
              <div className="h-2 rounded-full bg-panel-2 overflow-hidden">
                <div
                  className="h-full bg-accent transition-[width] duration-200"
                  style={{ width: `${game.progress.total ? (game.progress.done / game.progress.total) * 100 : 0}%` }}
                />
              </div>
            </div>
          )}
          {mine && game.error && (
            <div
              className={`max-w-xl rounded-xl border p-3 text-xs flex gap-2 ${
                game.error.code === "app_not_approved" ? "border-warn/40 bg-warn/10 text-warn" : "border-red-500/40 bg-red-500/10 text-red-300"
              }`}
            >
              <div className="flex-1">
                <p>{tr.accounts.errors[game.error.code] ?? tr.accounts.errors.other}</p>
                <p className="opacity-60 mt-1 break-all">{game.error.detail}</p>
              </div>
              <button onClick={game.clearError}>
                <X size={14} />
              </button>
            </div>
          )}
          {folderError && <p className="text-xs text-red-300 break-all">{folderError}</p>}
          {mine && game.installedOk && <p className="text-xs text-good">{tr.home.installed}</p>}
          {mine && game.lastExit !== null && <p className="text-xs text-muted">{tr.home.exited.replace("{code}", String(game.lastExit))}</p>}
          {mine && <GameLog />}
          {!active && <p className="text-xs text-muted">{tr.home.signInHint}</p>}
        </div>
      </section>

      {/* Recent profiles */}
      {recent.length > 0 && (
        <section className="shrink-0">
          <div className="flex items-center justify-between mb-2.5 px-0.5">
            <h2 className="text-sm font-semibold text-muted">{tr.home.recent}</h2>
            <button onClick={() => onProfiles()} className="text-xs text-accent flex items-center gap-1 hover:underline">
              {tr.home.allProfiles} <ArrowRight size={13} />
            </button>
          </div>
          <div className="grid grid-cols-2 gap-3">
            {recent.map((p) => (
              <div
                key={p.id}
                className="group relative rounded-xl bg-panel border border-line hover:border-muted/40 transition"
              >
                <button
                  disabled={busy}
                  onClick={() => {
                    select(p.id);
                    hero.current?.focus({ preventScroll: true }); // this card leaves the list
                  }}
                  className="w-full text-left p-3.5 flex items-center gap-3 rounded-xl"
                >
                  <ProfileIcon name={p.name} color={p.color} icon={p.icon} size={40} />
                  <span className="min-w-0 flex-1">
                    <span className="block font-semibold text-sm truncate pr-8">{p.name}</span>
                    <span className="block text-xs text-muted mt-0.5 truncate">
                      {p.mc_version} · {loaderLabel[p.loader]}
                    </span>
                    <span className="block text-[11px] text-muted mt-0.5">{timeAgo(p.last_played) ?? tr.profiles.never}</span>
                  </span>
                </button>
                {active && (
                  <button
                    disabled={busy}
                    title={tr.home.play}
                    aria-label={`${tr.home.play}: ${p.name}`}
                    onClick={() => {
                      select(p.id);
                      game.play(p.id);
                    }}
                    className="absolute right-3 top-3 w-8 h-8 rounded-lg bg-accent text-[#04202a] grid place-items-center opacity-0 group-hover:opacity-100 focus-visible:opacity-100 transition disabled:hidden"
                  >
                    <Play size={15} fill="currentColor" />
                  </button>
                )}
              </div>
            ))}
          </div>
        </section>
      )}

      {profiles.length > 0 && (
        <button
          disabled={busy}
          onClick={() => setDialog("create")}
          className="disabled:opacity-50 shrink-0 h-11 rounded-xl border border-dashed border-line text-[13px] text-muted hover:text-text hover:border-accent/50 transition flex items-center justify-center gap-2"
        >
          <Plus size={16} /> {tr.profiles.create}
        </button>
      )}
      </div>

      <aside className="min-w-0 flex flex-col gap-3.5">
        {selected && <InGameKeys profile={selected} />}
        <NewsPanel />
      </aside>

      {dialog === "create" && <ProfileDialog onClose={() => setDialog(null)} onSubmit={create} />}
      {dialog === "edit" && selected && <ProfileDialog initial={selected} onClose={() => setDialog(null)} onSubmit={(i) => update(selected.id, i)} />}
    </div>
  );
}

function MainButton({ icon, label, onClick, disabled }: { icon: React.ReactNode; label: string; onClick: () => void; disabled?: boolean }) {
  return (
    <button
      disabled={disabled}
      onClick={onClick}
      className="h-14 pl-7 pr-9 rounded-2xl bg-accent text-[#04202a] font-extrabold text-lg tracking-wide flex items-center gap-3 shadow-[0_8px_30px_-6px_#3ec5e880] hover:brightness-110 active:scale-[0.98] transition disabled:opacity-60 disabled:cursor-wait"
    >
      {icon}
      {label}
    </button>
  );
}

function SideButton({ icon, label, onClick }: { icon: React.ReactNode; label: string; onClick: () => void }) {
  return (
    <button onClick={onClick} className="h-14 px-4 rounded-2xl bg-panel/80 border border-line text-sm flex items-center gap-2.5 hover:bg-panel-2">
      {icon}
      {label}
    </button>
  );
}

/** What the keys do once the game is open, or why the HUD is missing in this profile. */
function InGameKeys({ profile }: { profile: Profile }) {
  const [state, setState] = useState<"on" | "off" | "none" | null>(null);
  useEffect(() => {
    setState(null);
    if (!isTauri()) return;
    let current = true;
    Promise.all([
      invoke<boolean>("hud_supported", { mc: profile.mc_version, loader: profile.loader }),
      invoke<{ settings: { viento_hud?: boolean } }>("get_settings"),
    ])
      .then(([ok, v]) => current && setState(!ok ? "none" : v.settings.viento_hud === false ? "off" : "on"))
      .catch(() => {});
    return () => {
      current = false;
    };
  }, [profile.mc_version, profile.loader]);
  if (!state) return null;
  const t = tr.home;
  const keys = [
    [t.keyShift, t.keyMenu],
    ["C", t.keyZoom],
    ...(profile.mc_version === "1.8.9" ? [] : [["F2", t.keyShot]]),
  ];
  return (
    <div className="shrink-0 rounded-2xl bg-panel border border-line p-4">
      <h2 className="text-sm font-semibold">{t.inGame}</h2>
      <p className={`text-[11px] mt-0.5 ${state === "on" ? "text-good" : "text-muted"}`}>
        {state === "on" ? t.hudOn : state === "off" ? t.hudOff : t.hudNone}
      </p>
      {state === "on" && (
        <div className="mt-3 grid grid-cols-[auto_1fr] items-center gap-x-3 gap-y-2 text-xs text-muted">
          {keys.map(([k, text]) => (
            <Key key={k} k={k} text={text} />
          ))}
        </div>
      )}
    </div>
  );
}

function Key({ k, text }: { k: string; text: string }) {
  return (
    <>
      <kbd className="justify-self-start">{k}</kbd>
      <span>{text}</span>
    </>
  );
}
