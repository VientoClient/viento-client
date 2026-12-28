import { invoke } from "@tauri-apps/api/core";
import { open as openDialog, save as saveDialog } from "@tauri-apps/plugin-dialog";
import { ChevronDown, Copy, Cpu, FolderOpen, House, KeyRound, Loader2, Package, Pencil, Pin, PinOff, Play, Plus, Search, Share2, Trash2, Upload } from "lucide-react";
import { ImportCodeDialog, ShareCodeDialog } from "../components/ShareDialogs";
import { ImportLaunchersDialog } from "../components/ImportLaunchersDialog";
import { ArrowDownToLine } from "lucide-react";
import { useState } from "react";
import { tr } from "../i18n/tr";
import { locale } from "../i18n/language";
import { Menu } from "../components/Menu";
import { PageHeader } from "../components/PageHeader";
import { ProfileDialog } from "../components/ProfileDialog";
import { ProfileDetail } from "../components/ProfileDetail";
import { ProfileIcon } from "../components/ProfileIcon";
import { useAccounts } from "../lib/accounts";
import { useGame } from "../lib/game";
import { loaderLabel, timeAgo, useProfiles, type Profile } from "../lib/profiles";

type Sort = "recent" | "name" | "version";

function stored<T>(key: string, fallback: T): T {
  try {
    return (JSON.parse(localStorage.getItem(key) ?? "null") as T) ?? fallback;
  } catch {
    return fallback;
  }
}
function store(key: string, v: unknown) {
  try {
    localStorage.setItem(key, JSON.stringify(v));
  } catch {
    /* ignore */
  }
}

export function ProfilesPage({ onPlay, onBrowseMods, openId = null }: { onPlay: () => void; onBrowseMods: () => void; openId?: string | null }) {
  const { profiles, create, update, remove, duplicate, openFolder, select, loading, reload } = useProfiles();
  const [dialog, setDialog] = useState<{ mode: "create" } | { mode: "edit"; profile: Profile } | null>(null);
  const [confirmDelete, setConfirmDelete] = useState<Profile | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [notice, setNotice] = useState<string | null>(null);
  const [importing, setImporting] = useState(false);
  const [sharing, setSharing] = useState<Profile | null>(null);
  const [detailId, setDetailId] = useState<string | null>(openId);
  const [importingCode, setImportingCode] = useState(false);
  const [importingLaunchers, setImportingLaunchers] = useState(false);

  const [query, setQuery] = useState("");
  const [sort, setSortState] = useState<Sort>(() => stored<Sort>("viento.profileSort", "recent"));
  const [pinned, setPinned] = useState<string[]>(() => stored<string[]>("viento.pinnedProfiles", []));
  const { active } = useAccounts();
  const game = useGame();

  /** Starts the game right away; without an account the Home page says what is missing. */
  const start = (id: string) => {
    if (game.phase !== "idle") return; // Home shows the selected profile: do not switch it under a running game
    select(id);
    if (active) game.play(id);
    onPlay();
  };
  const togglePin = (id: string) => {
    const next = pinned.includes(id) ? pinned.filter((x) => x !== id) : [...pinned, id];
    setPinned(next);
    store("viento.pinnedProfiles", next);
  };
  // Both spellings of I: "iris" must find "Iris", "isik" typed in Turkish its own letters.
  const fold = (s: string) => s.toLocaleLowerCase("tr").replace(/\u0131/g, "i");
  const q = profiles.length > 1 ? fold(query.trim()) : "";
  const shown = profiles
    .filter((p) => !q || fold(`${p.name} ${p.mc_version} ${loaderLabel[p.loader]}`).includes(q))
    .sort(
      (a, b) =>
        Number(pinned.includes(b.id)) - Number(pinned.includes(a.id)) ||
        (sort === "name"
          ? a.name.localeCompare(b.name, locale)
          : sort === "version"
            ? b.mc_version.localeCompare(a.mc_version, "en", { numeric: true })
            : 0), // the backend already sorts by last played
    );

  const importPack = async () => {
    const path = await openDialog({ multiple: false, filters: [{ name: "Modrinth modpack", extensions: ["mrpack"] }] });
    if (!path || Array.isArray(path)) return;
    setImporting(true);
    await guard(async () => {
      const id = await invoke<string>("import_mrpack", { path });
      await reload();
      select(id);
      setNotice(tr.profiles.imported);
    });
    setImporting(false);
  };

  const exportPack = async (p: Profile) => {
    const dest = await saveDialog({
      defaultPath: `${p.name.replace(/[\\/:*?"<>|]/g, "_")}.mrpack`,
      filters: [{ name: "Modrinth modpack", extensions: ["mrpack"] }],
    });
    if (!dest) return;
    await guard(async () => {
      await invoke("export_mrpack", { profileId: p.id, dest });
      setNotice(tr.profiles.exported.replace("{path}", dest));
    });
  };

  const guard = async (fn: () => Promise<void>) => {
    setError(null);
    setNotice(null);
    try {
      await fn();
    } catch (e) {
      setError(typeof e === "object" && e && "detail" in e ? String((e as { detail: string }).detail) : String(e));
    }
  };

  return (
    <div className="p-8">
      <PageHeader
        title={tr.profiles.title}
        subtitle={tr.profiles.subtitle}
        action={
          <div className="flex gap-2">
            <Menu
              button={
                <span className="h-10 px-4 rounded-xl bg-panel border border-line text-sm flex items-center gap-2 text-muted hover:text-text">
                  {importing ? <Loader2 size={16} className="animate-spin" /> : <ArrowDownToLine size={16} />} {tr.profiles.import}
                  <ChevronDown size={14} />
                </span>
              }
              items={[
                { icon: ArrowDownToLine, label: tr.importer.menu, run: () => setImportingLaunchers(true) },
                { icon: KeyRound, label: tr.share.importMenu, run: () => setImportingCode(true) },
                { icon: Upload, label: tr.profiles.importPackShort, run: importPack, disabled: importing },
              ]}
            />
            <button
              onClick={() => setDialog({ mode: "create" })}
              className="h-10 px-4 rounded-xl bg-accent text-[#04202a] font-semibold text-sm flex items-center gap-2 hover:brightness-110"
            >
              <Plus size={17} /> {tr.profiles.create}
            </button>
          </div>
        }
      />
      {error && <p className="mt-4 text-xs text-red-300">{error}</p>}
      {notice && <p className="mt-4 text-xs text-good">{notice}</p>}
      {!loading && profiles.length === 0 && <p className="mt-6 text-sm text-muted">{tr.profiles.empty}</p>}

      {profiles.length > 1 && (
        <div className="flex items-center gap-3 mt-6">
          <label className="flex-1 max-w-sm h-10 px-3 rounded-xl bg-panel border border-line flex items-center gap-2 focus-within:border-accent/60">
            <Search size={15} className="text-muted shrink-0" />
            <input
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder={tr.profiles.search}
              className="flex-1 min-w-0 bg-transparent outline-none text-sm"
            />
          </label>
          <div className="flex rounded-xl bg-panel border border-line p-1 text-xs" role="group" aria-label={tr.profiles.sort}>
            {(
              [
                ["recent", tr.profiles.sortRecent],
                ["name", tr.profiles.sortName],
                ["version", tr.profiles.sortVersion],
              ] as const
            ).map(([k, label]) => (
              <button
                key={k}
                aria-pressed={sort === k}
                onClick={() => {
                  setSortState(k);
                  store("viento.profileSort", k);
                }}
                className={`h-8 px-3 rounded-lg ${sort === k ? "bg-panel-2 text-text" : "text-muted hover:text-text"}`}
              >
                {label}
              </button>
            ))}
          </div>
        </div>
      )}
      {q && shown.length === 0 && <p className="mt-6 text-sm text-muted">{tr.profiles.noMatch.replace("{q}", query.trim())}</p>}

      <div className="grid grid-cols-[repeat(auto-fill,minmax(270px,1fr))] gap-4 mt-4">
        {shown.map((p) => {
          const pin = pinned.includes(p.id);
          return (
            <div
              key={p.id}
              onClick={() => setDetailId(p.id)}
              className="group rounded-2xl bg-panel border border-line hover:border-muted/40 transition relative cursor-pointer flex flex-col"
            >
              <div
                className="absolute inset-0 rounded-2xl pointer-events-none"
                style={{ background: `linear-gradient(165deg, ${p.color}2b, transparent 55%)` }}
              />
              <div className="relative p-4 flex-1 flex flex-col">
                <div className="flex items-start gap-3">
                  <ProfileIcon name={p.name} color={p.color} icon={p.icon} size={48} />
                  <div className="min-w-0 flex-1 pt-0.5">
                    <button className="block max-w-full font-semibold truncate text-left" title={p.name}>
                      {p.name}
                    </button>
                    <div className="text-xs text-muted mt-0.5">
                      {p.mc_version} · {loaderLabel[p.loader]}
                    </div>
                  </div>
                  <div className="flex items-center -mr-1" onClick={(e) => e.stopPropagation()}>
                    {pin && <Pin size={14} className="text-accent" fill="currentColor" />}
                    <Menu
                      label={tr.home.more}
                      items={[
                        { icon: House, label: tr.profiles.showOnHome, disabled: game.phase !== "idle", run: () => (select(p.id), onPlay()) },
                        { icon: pin ? PinOff : Pin, label: pin ? tr.profiles.unpin : tr.profiles.pin, run: () => togglePin(p.id) },
                        { icon: Pencil, label: tr.profiles.edit, run: () => setDialog({ mode: "edit", profile: p }) },
                        { icon: Copy, label: tr.profiles.duplicate, run: () => guard(() => duplicate(p.id, `${p.name} (2)`)) },
                        { icon: FolderOpen, label: tr.profiles.openFolder, run: () => guard(() => openFolder(p.id)) },
                        { icon: KeyRound, label: tr.share.menu, run: () => setSharing(p) },
                        { icon: Share2, label: tr.profiles.exportPack, run: () => exportPack(p) },
                        { icon: Trash2, label: tr.profiles.delete, danger: true, run: () => setConfirmDelete(p) },
                      ]}
                    />
                  </div>
                </div>
                <div className="flex items-center gap-3 mt-4 text-xs text-muted">
                  <span className="flex items-center gap-1.5">
                    <Package size={13} /> {p.mod_count} {tr.profiles.mods}
                  </span>
                  {p.ram_mb && (
                    <span className="flex items-center gap-1.5">
                      <Cpu size={13} /> {(p.ram_mb / 1024).toFixed(1)} GB
                    </span>
                  )}
                </div>
                <div className="flex items-center justify-between mt-3 pt-3 border-t border-line">
                  <span className="text-xs text-muted">{timeAgo(p.last_played) ?? tr.profiles.never}</span>
                  <button
                    onClick={(e) => {
                      e.stopPropagation();
                      start(p.id);
                    }}
                    disabled={game.phase !== "idle"}
                    className="disabled:opacity-50 disabled:pointer-events-none h-9 px-4 rounded-lg bg-accent/15 text-accent text-xs font-bold flex items-center gap-1.5 hover:bg-accent hover:text-[#04202a] transition"
                  >
                    <Play size={13} fill="currentColor" /> {tr.home.play}
                  </button>
                </div>
              </div>
            </div>
          );
        })}
        {!q && !loading && (
          <button
            onClick={() => setDialog({ mode: "create" })}
            className="min-h-[164px] rounded-2xl border border-dashed border-line text-muted hover:text-text hover:border-accent/50 transition grid place-items-center"
          >
            <span className="flex flex-col items-center gap-1.5">
              <Plus size={22} className="text-accent" />
              <span className="text-sm font-semibold">{tr.profiles.create}</span>
              <span className="text-xs text-muted">{tr.profiles.newHint}</span>
            </span>
          </button>
        )}
      </div>

      {detailId && profiles.find((x) => x.id === detailId) && (
        <ProfileDetail
          profile={profiles.find((x) => x.id === detailId)!}
          onClose={() => setDetailId(null)}
          onEdit={() => setDialog({ mode: "edit", profile: profiles.find((x) => x.id === detailId)! })}
          onPlay={() => start(detailId)}
          onBrowseMods={() => {
            select(detailId);
            onBrowseMods();
          }}
          onChanged={() => reload()}
        />
      )}
      {sharing && <ShareCodeDialog profile={sharing} onClose={() => setSharing(null)} />}
      {importingLaunchers && <ImportLaunchersDialog onClose={() => setImportingLaunchers(false)} onDone={() => reload()} />}
      {importingCode && (
        <ImportCodeDialog
          onClose={() => setImportingCode(false)}
          onDone={async (id) => {
            setImportingCode(false);
            await reload();
            select(id);
            setNotice(tr.share.imported);
          }}
        />
      )}
      {dialog?.mode === "create" && <ProfileDialog onClose={() => setDialog(null)} onSubmit={create} />}
      {dialog?.mode === "edit" && (
        <ProfileDialog initial={dialog.profile} onClose={() => setDialog(null)} onSubmit={(i) => update(dialog.profile.id, i)} />
      )}
      {confirmDelete && (
        <DeleteDialog
          profile={confirmDelete}
          onClose={() => setConfirmDelete(null)}
          onConfirm={(files) => guard(() => remove(confirmDelete.id, files)).then(() => setConfirmDelete(null))}
        />
      )}
    </div>
  );
}

function DeleteDialog({ profile, onClose, onConfirm }: { profile: Profile; onClose: () => void; onConfirm: (deleteFiles: boolean) => void }) {
  const [files, setFiles] = useState(false);
  return (
    <div className="fixed inset-0 z-50 bg-black/60 grid place-items-center p-6" onMouseDown={onClose}>
      <div className="w-full max-w-md rounded-2xl bg-panel border border-line p-6 space-y-4" onMouseDown={(e) => e.stopPropagation()}>
        <h2 className="text-lg font-bold break-words">{tr.profiles.deleteTitle.replace("{name}", profile.name)}</h2>
        <p className="text-sm text-muted">{tr.profiles.deleteText}</p>
        <label className="flex items-start gap-2 text-sm">
          <input type="checkbox" checked={files} onChange={(e) => setFiles(e.target.checked)} className="mt-1 accent-[#ff6b8b]" />
          <span>
            {tr.profiles.deleteFiles}
            <span className="block text-xs text-red-300 mt-0.5">{tr.profiles.deleteFilesWarn}</span>
          </span>
        </label>
        <div className="flex justify-end gap-2 pt-2">
          <button onClick={onClose} className="h-10 px-4 rounded-lg text-sm text-muted hover:text-text">
            {tr.common.cancel}
          </button>
          <button onClick={() => onConfirm(files)} className="h-10 px-5 rounded-lg bg-red-500/80 text-white text-sm font-semibold hover:bg-red-500">
            {tr.profiles.delete}
          </button>
        </div>
      </div>
    </div>
  );
}
