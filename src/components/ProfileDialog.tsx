import { invoke } from "@tauri-apps/api/core";
import { X } from "lucide-react";
import { useEffect, useState, type ReactNode } from "react";
import { tr } from "../i18n/tr";
import { ProfileIcon, profileIcons } from "./ProfileIcon";
import { isTauri } from "../lib/accounts";
import { loaderLabel, profileColors, type Loader, type Profile, type ProfileInput } from "../lib/profiles";

interface McVersion {
  id: string;
  type: string;
  mods_allowed: boolean;
  forge_only?: boolean;
}

/** Loaders that are implemented in the backend so far. */
export const SUPPORTED_LOADERS: Loader[] = ["vanilla", "fabric", "quilt", "neoforge", "forge"];

/** Mod loaders first (Fabric is the default), vanilla last. */
const LOADER_ORDER: Loader[] = ["fabric", "quilt", "neoforge", "forge", "vanilla"];

interface LoaderVersion {
  version: string;
  stable: boolean;
}

export function ProfileDialog({
  initial,
  onClose,
  onSubmit,
}: {
  initial?: Profile;
  onClose: () => void;
  onSubmit: (i: ProfileInput) => Promise<void>;
}) {
  const [name, setName] = useState(initial?.name ?? "");
  const [version, setVersion] = useState(initial?.mc_version ?? "");
  const [loader, setLoader] = useState<Loader>(initial?.loader ?? "fabric");
  const [color, setColor] = useState(initial?.color ?? profileColors[0]);
  const [icon, setIcon] = useState<string | null>(initial?.icon ?? null);
  const [hud, setHud] = useState<boolean | null>(null);
  useEffect(() => {
    setHud(null);
    if (!isTauri() || !version) return;
    let current = true;
    invoke<boolean>("hud_supported", { mc: version, loader }).then((v) => current && setHud(v)).catch(() => {});
    return () => {
      current = false;
    };
  }, [version, loader]);
  const [ramOverride, setRamOverride] = useState(initial?.ram_mb != null);
  const [ram, setRam] = useState(initial?.ram_mb ?? 4096);
  const [snapshots, setSnapshots] = useState(false);
  const [versions, setVersions] = useState<McVersion[]>([]);
  const [error, setError] = useState<string | null>(null);
  const [saving, setSaving] = useState(false);
  const [loaderVersion, setLoaderVersion] = useState<string>(initial?.loader_version ?? "");
  const [loaderVersions, setLoaderVersions] = useState<LoaderVersion[] | null>(null);
  const [loaderError, setLoaderError] = useState(false);

  // Loader versions depend on the game version.
  useEffect(() => {
    setLoaderVersions(null);
    setLoaderError(false);
    if (!isTauri() || loader === "vanilla" || !version) return;
    let current = true;
    invoke<LoaderVersion[]>("list_loader_versions", { loader, mc: version })
      .then((v) => {
        if (!current) return;
        setLoaderVersions(v);
        if (loaderVersion && !v.some((x) => x.version === loaderVersion)) setLoaderVersion("");
      })
      .catch(() => current && setLoaderError(true));
    return () => {
      current = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [loader, version]);

  const loaderUnavailable = loader !== "vanilla" && loaderVersions !== null && loaderVersions.length === 0;
  // Versions older than 1.12 are vanilla only.
  const cur = versions.find((v) => v.id === version);
  const modsAllowed = cur?.mods_allowed ?? true;
  const forgeOnly = !!cur?.forge_only; // 1.8.9 exception: Forge only
  const loaderOk = (l: Loader) => l === "vanilla" || modsAllowed || (forgeOnly && l === "forge");
  useEffect(() => {
    if (!loaderOk(loader)) setLoader("vanilla");
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [modsAllowed, forgeOnly, loader]);

  useEffect(() => {
    if (!isTauri()) return;
    let current = true;
    invoke<McVersion[]>("list_versions", { includeSnapshots: snapshots })
      .then((v) => {
        if (!current) return;
        setVersions(v);
        if (!version && v.length) setVersion(v[0].id);
      })
      .catch(() => current && setError(tr.profiles.versionsFailed));
    return () => {
      current = false;
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [snapshots]);

  // Capture phase: the profile page below also listens for Escape and must not close instead.
  useEffect(() => {
    const onKey = (e: KeyboardEvent) => {
      if (e.key !== "Escape") return;
      e.stopImmediatePropagation();
      onClose();
    };
    window.addEventListener("keydown", onKey, true);
    return () => window.removeEventListener("keydown", onKey, true);
  }, [onClose]);

  const submit = async () => {
    if (!name.trim()) return setError(tr.profiles.nameRequired);
    setSaving(true);
    setError(null);
    try {
      await onSubmit({
        name: name.trim(),
        mc_version: version,
        loader,
        loader_version: loader === "vanilla" ? null : loaderVersion || null,
        ram_mb: ramOverride ? ram : null,
        color,
        icon,
      });
      onClose();
    } catch (e) {
      setError(typeof e === "object" && e && "detail" in e ? String((e as { detail: string }).detail) : String(e));
    } finally {
      setSaving(false);
    }
  };

  return (
    <div className="fixed inset-0 z-50 bg-black/60 flex items-center justify-center p-6" onMouseDown={onClose}>
      <div
        className="w-full max-w-lg max-h-full flex flex-col rounded-2xl bg-panel border border-line shadow-2xl"
        onMouseDown={(e) => e.stopPropagation()}
      >
        <div className="flex items-center justify-between px-6 pt-5 pb-1">
          <div className="flex items-center gap-3">
            <ProfileIcon name={name || "V"} color={color} icon={icon} size={40} />
            <h2 className="text-lg font-bold">{initial ? tr.profiles.edit : tr.profiles.create}</h2>
          </div>
          <button onClick={onClose} className="text-muted hover:text-text">
            <X size={18} />
          </button>
        </div>

        <div className="p-6 space-y-5 overflow-y-auto">
          <Field label={tr.profiles.name}>
            <input
              autoFocus
              value={name}
              maxLength={64}
              onChange={(e) => setName(e.target.value)}
              placeholder={tr.profiles.namePlaceholder}
              className="w-full h-10 px-3 rounded-lg bg-panel-2 border border-line outline-none focus:border-accent/60 text-sm"
            />
          </Field>

          <Field label={tr.profiles.gameVersion}>
            <div className="flex gap-2">
              <select
                value={version}
                onChange={(e) => setVersion(e.target.value)}
                className="flex-1 h-10 px-3 rounded-lg bg-panel-2 border border-line outline-none text-sm"
              >
                {version && !versions.some((v) => v.id === version) && <option value={version}>{version}</option>}
                {versions.map((v) => (
                  <option key={v.id} value={v.id}>
                    {v.id}
                    {v.type === "snapshot" ? " (snapshot)" : ""}
                  </option>
                ))}
              </select>
              <label className="flex items-center gap-2 text-xs text-muted px-2">
                <input type="checkbox" checked={snapshots} onChange={(e) => setSnapshots(e.target.checked)} className="accent-[#3ec5e8]" />
                {tr.profiles.snapshots}
              </label>
            </div>
          </Field>

          <Field label={tr.profiles.loader}>
            <div className="grid grid-cols-5 gap-2">
              {LOADER_ORDER.map((l) => {
                const ok = SUPPORTED_LOADERS.includes(l) && loaderOk(l);
                return (
                  <button
                    key={l}
                    disabled={!ok}
                    title={ok ? "" : tr.common.soon}
                    onClick={() => setLoader(l)}
                    className={`h-10 rounded-lg text-xs border transition ${
                      loader === l ? "border-accent bg-accent/15 text-text" : "border-line bg-panel-2 text-muted hover:text-text"
                    } disabled:opacity-35 disabled:cursor-not-allowed`}
                  >
                    {loaderLabel[l]}
                  </button>
                );
              })}
            </div>
          </Field>

          {modsAllowed && loader === "vanilla" && (
            <p className="-mt-3 text-[11px] text-muted">{tr.profiles.vanillaNote}</p>
          )}
          {hud !== null && loader !== "vanilla" && (
            <p className={`-mt-3 text-[11px] ${hud ? "text-good" : "text-muted"}`}>{hud ? tr.profiles.hudYes : tr.profiles.hudNo}</p>
          )}
          {!modsAllowed && (
            <p className="-mt-3 text-[11px] text-muted">{forgeOnly ? tr.profiles.forgeOnly : tr.profiles.vanillaOnly}</p>
          )}
          {loader !== "vanilla" && (
            <Field label={tr.profiles.loaderVersion}>
              {loaderUnavailable ? (
                <p className="text-xs text-warn">{tr.profiles.loaderUnavailable}</p>
              ) : loaderError ? (
                <p className="text-xs text-red-300">{tr.profiles.versionsFailed}</p>
              ) : (
                <select
                  value={loaderVersion}
                  onChange={(e) => setLoaderVersion(e.target.value)}
                  className="w-full h-10 px-3 rounded-lg bg-panel-2 border border-line outline-none text-sm"
                >
                  <option value="">{tr.profiles.loaderLatest}</option>
                  {(loaderVersions ?? []).slice(0, 40).map((v) => (
                    <option key={v.version} value={v.version}>
                      {v.version}
                      {v.stable ? "" : " (beta)"}
                    </option>
                  ))}
                </select>
              )}
            </Field>
          )}

          <Field label={tr.profiles.look}>
            <div className="flex gap-2">
              {profileColors.map((c) => (
                <button
                  key={c}
                  onClick={() => setColor(c)}
                  className={`w-7 h-7 rounded-full border-2 ${color === c ? "border-text" : "border-transparent"}`}
                  style={{ background: c }}
                  aria-label={c}
                />
              ))}
            </div>
            <div className="flex flex-wrap gap-1.5 mt-3">
              {[null, ...Object.keys(profileIcons)].map((k) => (
                <button
                  key={k ?? "letter"}
                  aria-label={k ?? tr.profiles.name}
                  aria-pressed={icon === k}
                  onClick={() => setIcon(k)}
                  className={`rounded-[12px] p-0.5 border ${icon === k ? "border-text" : "border-transparent opacity-70 hover:opacity-100"}`}
                >
                  <ProfileIcon name={name || "V"} color={color} icon={k} size={34} />
                </button>
              ))}
            </div>
          </Field>

          <Field label={tr.profiles.ramOverride}>
            <label className="flex items-center gap-2 text-sm text-muted">
              <input type="checkbox" checked={ramOverride} onChange={(e) => setRamOverride(e.target.checked)} className="accent-[#3ec5e8]" />
              {ramOverride ? `${(ram / 1024).toFixed(1)} GB` : tr.profiles.ramGlobal}
            </label>
            {ramOverride && (
              <input
                type="range"
                min={1024}
                max={16384}
                step={512}
                value={ram}
                onChange={(e) => setRam(Number(e.target.value))}
                className="w-full mt-2 accent-[#3ec5e8]"
              />
            )}
          </Field>

          {error && <p className="text-xs text-red-300">{error}</p>}
        </div>

        <div className="flex justify-end gap-2 px-6 py-4 border-t border-line">
          <button onClick={onClose} className="h-10 px-4 rounded-lg text-sm text-muted hover:text-text">
            {tr.common.cancel}
          </button>
          <button
            disabled={saving || !version || loaderUnavailable}
            onClick={submit}
            className="h-10 px-5 rounded-lg bg-accent text-[#04202a] font-semibold text-sm hover:brightness-110 disabled:opacity-50"
          >
            {initial ? tr.common.save : tr.profiles.createShort}
          </button>
        </div>
      </div>
    </div>
  );
}

function Field({ label, children }: { label: string; children: ReactNode }) {
  return (
    <div>
      <div className="text-xs font-semibold text-muted mb-2">{label}</div>
      {children}
    </div>
  );
}
