import { invoke } from "@tauri-apps/api/core";
import { openUrl } from "@tauri-apps/plugin-opener";
import { Archive, Eraser, Pause, Play, Loader2, Mail, Plus, RotateCcw, Search, Trash2, Upload, Users } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { SkinViewer } from "skinview3d";
import { PageHeader } from "../components/PageHeader";
import { tr } from "../i18n/tr";
import { locale } from "../i18n/language";
import { isTauri } from "../lib/accounts";

interface Cape {
  id: string;
  state: string;
  url: string;
  alias?: string | null;
}
interface Profile {
  name: string;
  skins: { url: string; state: string; variant?: string | null }[];
  capes: Cape[];
}

interface Found {
  source: string;
  name: string;
  variant: "classic" | "slim";
  skin: string;
  cape?: string | null;
}
interface Backup {
  file: string;
  path: string;
  variant: "classic" | "slim";
  time: number;
  skin: string;
}
interface Override {
  name: string;
  source: Source;
}
type Source = "mojang" | "elyby" | "tlauncher";
const SOURCES: { id: Source; label: string }[] = [
  { id: "mojang", label: "Mojang" },
  { id: "elyby", label: "Ely.by" },
  { id: "tlauncher", label: "TLauncher" },
];
const srcLabel = (s: string) => SOURCES.find((x) => x.id === s)?.label ?? s;
const fill = (t: string, v: Record<string, string>) => t.replace(/\{(\w+)\}/g, (_, k) => v[k] ?? "");

/** Front of the head (8x8 face + hat layer) drawn large, for list thumbnails. */
function Face({ src, size = 40 }: { src: string; size?: number }) {
  const ref = useRef<HTMLCanvasElement>(null);
  useEffect(() => {
    const img = new Image();
    img.onload = () => {
      const c = ref.current?.getContext("2d");
      if (!c) return;
      c.imageSmoothingEnabled = false;
      c.clearRect(0, 0, size, size);
      c.drawImage(img, 8, 8, 8, 8, 0, 0, size, size);
      c.drawImage(img, 40, 8, 8, 8, 0, 0, size, size);
    };
    img.src = src;
  }, [src, size]);
  return <canvas ref={ref} width={size} height={size} className="rounded-md bg-panel-2" style={{ imageRendering: "pixelated" }} />;
}

const SCALE = 6; // 64x64 editor shown at 384x384
const PALETTE = ["#000000", "#ffffff", "#3ec5e8", "#7c8cff", "#3ddc97", "#f5b546", "#ff6b8b", "#8b5a2b", "#c68642", "#f1c27d", "#6b7280", "#1f2937"];

function errText(e: unknown): string {
  if (e && typeof e === "object" && "code" in e && (e as { code: string }).code === "app_not_approved") return tr.skins.needApproval;
  return typeof e === "object" && e && "detail" in e ? String((e as { detail: string }).detail) : String(e);
}

export function SkinsPage() {
  const viewRef = useRef<HTMLCanvasElement>(null);
  const editRef = useRef<HTMLCanvasElement>(null);
  const viewer = useRef<SkinViewer | null>(null);
  const [variant, setVariant] = useState<"classic" | "slim">("classic");
  const [spin, setSpin] = useState(() => localStorage.getItem("viento.skinSpin") !== "0");
  const [color, setColor] = useState("#3ec5e8");
  const [erase, setErase] = useState(false);
  const [profile, setProfile] = useState<Profile | null>(null);
  const [busy, setBusy] = useState(false);
  const [msg, setMsg] = useState<{ ok: boolean; text: string } | null>(null);
  const [findName, setFindName] = useState("");
  const [findSrc, setFindSrc] = useState<Source>("elyby");
  const [finding, setFinding] = useState(false);
  const [findMsg, setFindMsg] = useState<{ ok: boolean; text: string } | null>(null);
  const [backups, setBackups] = useState<Backup[]>([]);
  const [overrides, setOverrides] = useState<Override[]>([]);
  const [ovName, setOvName] = useState("");
  const [ovSrc, setOvSrc] = useState<Source>("elyby");
  const [ovMsg, setOvMsg] = useState<{ ok: boolean; text: string } | null>(null);

  const ctx = () => editRef.current!.getContext("2d")!;
  const refresh3d = () => viewer.current?.loadSkin(editRef.current!, { model: variant === "slim" ? "slim" : "default" });

  // Show the active cape (Mojang/Minecon/Migrator...) on the 3D model.
  const showCape = (p: Profile | null) => {
    if (!viewer.current) return;
    if (!p) {
      // Not loaded yet: show the last known cape.
      const c = localStorage.getItem("viento.capeCache");
      if (c) viewer.current.loadCape(c);
      return;
    }
    const cape = p.capes.find((c) => c.state === "ACTIVE");
    if (cape)
      invoke<string>("texture_data_url", { url: cape.url })
        .then((d) => {
          try {
            localStorage.setItem("viento.capeCache", d);
          } catch {
            /* ignore */
          }
          viewer.current?.loadCape(d);
        })
        .catch(() => viewer.current?.resetCape());
    else {
      localStorage.removeItem("viento.capeCache");
      viewer.current.resetCape();
    }
  };

  useEffect(() => showCape(profile), [profile]);

  const loadImage = async (src: string | Blob) => {
    const img = typeof src === "string" ? await new Promise<HTMLImageElement>((res, rej) => {
      const i = new Image();
      i.crossOrigin = "anonymous";
      i.onload = () => res(i);
      i.onerror = rej;
      i.src = src;
    }) : await createImageBitmap(src);
    const c = ctx();
    c.clearRect(0, 0, 64, 64);
    c.drawImage(img, 0, 0, 64, (img.height === 32 ? 32 : 64));
    refresh3d();
  };

  useEffect(() => {
    viewer.current = new SkinViewer({ canvas: viewRef.current!, width: 260, height: 360 });
    viewer.current.autoRotate = localStorage.getItem("viento.skinSpin") !== "0";
    // start with a blank Viento-colored template
    const c = ctx();
    c.fillStyle = "#c68642"; // head
    c.fillRect(0, 8, 32, 8);
    c.fillRect(8, 0, 16, 8);
    c.fillStyle = "#3ec5e8"; // body + right arm
    c.fillRect(16, 16, 40, 16);
    c.fillStyle = "#1f2937"; // right leg
    c.fillRect(0, 16, 16, 16);
    c.fillRect(16, 48, 16, 16); // left leg
    c.fillStyle = "#3ec5e8"; // left arm
    c.fillRect(32, 48, 16, 16);
    refresh3d();
    showCape(null);
    // Show the last known skin right away; the account's current one replaces it when it arrives.
    try {
      const c = JSON.parse(localStorage.getItem("viento.skinCache") ?? "null") as { variant: "classic" | "slim"; skin: string } | null;
      if (c?.skin) {
        setVariant(c.variant);
        loadImage(c.skin).catch(() => {});
      }
    } catch {
      /* ignore */
    }
    if (isTauri()) {
      invoke<Profile>("skin_profile")
        .then((p) => {
          setProfile(p);
          const active = p.skins.find((s) => s.state === "ACTIVE");
          if (active) {
            const v = active.variant?.toLowerCase() === "slim" ? "slim" : "classic";
            setVariant(v);
            invoke<string>("texture_data_url", { url: active.url })
              .then((d) => {
                try {
                  localStorage.setItem("viento.skinCache", JSON.stringify({ variant: v, skin: d }));
                } catch {
                  /* ignore */
                }
                return loadImage(d);
              })
              .catch(() => loadImage(active.url.replace(/^http:/, "https:")).catch(() => {}));
          }
        })
        .catch((e) => setMsg({ ok: false, text: errText(e) }));
    }
    return () => viewer.current?.dispose();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  useEffect(() => {
    refresh3d();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [variant]);

  useEffect(() => {
    if (viewer.current) viewer.current.autoRotate = spin;
    try {
      localStorage.setItem("viento.skinSpin", spin ? "1" : "0");
    } catch {
      /* ignore */
    }
  }, [spin]);

  useEffect(() => {
    if (!isTauri()) return;
    invoke<Backup[]>("skin_backups").then(setBackups).catch(() => {});
    invoke<Override[]>("skin_overrides").then(setOverrides).catch(() => {});
  }, []);

  const find = async () => {
    const name = findName.trim();
    if (!name) return;
    setFinding(true);
    setFindMsg(null);
    try {
      const f = await invoke<Found | null>("skin_lookup", { name, source: findSrc });
      if (!f) setFindMsg({ ok: false, text: fill(tr.skins.notFound, { name, source: srcLabel(findSrc) }) });
      else {
        setVariant(f.variant);
        await loadImage(f.skin);
        if (f.cape) viewer.current?.loadCape(f.cape);
        else viewer.current?.resetCape();
        setFindMsg({ ok: true, text: fill(tr.skins.found, { name: f.name, source: srcLabel(f.source) }) });
      }
    } catch (e) {
      setFindMsg({ ok: false, text: errText(e) });
    } finally {
      setFinding(false);
    }
  };

  const refreshBackups = () => invoke<Backup[]>("skin_backups").then(setBackups).catch(() => {});

  const restore = (b: Backup) =>
    run(async () => {
      const p = await invoke<Profile>("skin_upload", { path: b.path, variant: b.variant });
      setVariant(b.variant);
      await loadImage(b.skin);
      refreshBackups();
      return p;
    }, tr.skins.restored);

  const saveOverrides = async (list: Override[]) => {
    setOvMsg(null);
    try {
      setOverrides(await invoke<Override[]>("set_skin_overrides", { list }));
      setOvMsg({ ok: true, text: tr.skins.overrideSaved });
    } catch (e) {
      setOvMsg({ ok: false, text: errText(e) });
    }
  };

  const addOverride = () => {
    const name = ovName.trim();
    if (!/^[A-Za-z0-9_-]{1,32}$/.test(name)) return;
    setOvName("");
    saveOverrides([...overrides.filter((o) => o.name.toLowerCase() !== name.toLowerCase()), { name, source: ovSrc }]);
  };

  const sel = "h-9 px-2 rounded-lg bg-panel-2 border border-line text-sm outline-none";
  const inp = "h-9 px-3 rounded-lg bg-panel-2 border border-line text-sm outline-none focus:border-accent";

  const paint = (e: React.MouseEvent<HTMLCanvasElement>) => {
    if (e.buttons !== 1) return;
    const r = editRef.current!.getBoundingClientRect();
    const x = Math.floor(((e.clientX - r.left) / r.width) * 64);
    const y = Math.floor(((e.clientY - r.top) / r.height) * 64);
    if (x < 0 || y < 0 || x > 63 || y > 63) return;
    const c = ctx();
    if (erase) c.clearRect(x, y, 1, 1);
    else {
      c.fillStyle = color;
      c.fillRect(x, y, 1, 1);
    }
    refresh3d();
  };

  const run = async (fn: () => Promise<Profile>, okText: string) => {
    setBusy(true);
    setMsg(null);
    try {
      setProfile(await fn());
      setMsg({ ok: true, text: okText });
    } catch (e) {
      setMsg({ ok: false, text: errText(e) });
    } finally {
      setBusy(false);
    }
  };

  const upload = () =>
    run(async () => {
      const blob: Blob = await new Promise((res) => editRef.current!.toBlob((b) => res(b!), "image/png"));
      const bytes = Array.from(new Uint8Array(await blob.arrayBuffer()));
      const path = await invoke<string>("save_skin_png", { bytes, name: "viento-skin" });
      return invoke<Profile>("skin_upload", { path, variant });
    }, tr.skins.uploaded).then(refreshBackups);

  const requestMail = () =>
    openUrl(`mailto:vientoclient@gmail.com?subject=${encodeURIComponent(tr.skins.mailSubject)}&body=${encodeURIComponent(tr.skins.mailBody)}`);

  return (
    <div className="p-8">
      <PageHeader title={tr.skins.title} subtitle={tr.skins.subtitle} />
      <div className="mt-6 flex gap-6 flex-wrap">
        <div className="rounded-2xl bg-panel border border-line p-3 relative">
          <canvas ref={viewRef} />
          <button
            onClick={() => setSpin((v) => !v)}
            title={spin ? tr.skins.spinOff : tr.skins.spinOn}
            aria-label={spin ? tr.skins.spinOff : tr.skins.spinOn}
            className="absolute top-4 right-4 h-8 w-8 grid place-items-center rounded-lg bg-panel-2/90 border border-line text-muted hover:text-text"
          >
            {spin ? <Pause size={14} /> : <Play size={14} />}
          </button>
          <div className="flex gap-1 mt-2 p-1 rounded-lg bg-panel-2 border border-line">
            {(["classic", "slim"] as const).map((v) => (
              <button
                key={v}
                onClick={() => setVariant(v)}
                className={`flex-1 h-8 rounded-md text-xs ${variant === v ? "bg-accent text-[#04202a] font-semibold" : "text-muted"}`}
              >
                {v === "classic" ? tr.skins.classic : tr.skins.slim}
              </button>
            ))}
          </div>
        </div>

        <div className="space-y-3">
          <canvas
            ref={editRef}
            width={64}
            height={64}
            onMouseDown={paint}
            onMouseMove={paint}
            style={{ width: 64 * SCALE, height: 64 * SCALE, imageRendering: "pixelated" }}
            className="rounded-lg border border-line bg-[repeating-conic-gradient(#18202b_0_25%,#11171f_0_50%)] bg-[length:24px_24px] cursor-crosshair"
          />
          <div className="flex items-center gap-1.5 flex-wrap">
            {PALETTE.map((p) => (
              <button
                key={p}
                onClick={() => {
                  setColor(p);
                  setErase(false);
                }}
                className={`w-6 h-6 rounded border-2 ${color === p && !erase ? "border-text" : "border-line"}`}
                style={{ background: p }}
              />
            ))}
            <input type="color" value={color} onChange={(e) => setColor(e.target.value)} className="w-8 h-6 bg-transparent" />
            <button onClick={() => setErase((v) => !v)} className={`h-6 px-2 rounded text-xs flex items-center gap-1 ${erase ? "bg-accent text-[#04202a]" : "bg-panel-2 text-muted"}`}>
              <Eraser size={12} /> {tr.skins.eraser}
            </button>
          </div>
          <p className="text-[11px] text-muted max-w-[384px]">{tr.skins.editorHint}</p>
        </div>

        <div className="space-y-3 min-w-[240px]">
          <label className="h-10 px-4 rounded-xl bg-panel border border-line text-sm text-muted hover:text-text flex items-center gap-2 cursor-pointer">
            <Upload size={16} /> {tr.skins.openFile}
            <input type="file" accept="image/png" className="hidden" onChange={(e) => e.target.files?.[0] && loadImage(e.target.files[0])} />
          </label>
          <button disabled={busy} onClick={upload} className="w-full h-10 px-4 rounded-xl bg-accent text-[#04202a] text-sm font-semibold flex items-center gap-2 disabled:opacity-50">
            {busy ? <Loader2 size={16} className="animate-spin" /> : <Upload size={16} />} {tr.skins.apply}
          </button>
          <button disabled={busy} onClick={() => run(() => invoke<Profile>("skin_reset"), tr.skins.resetDone).then(refreshBackups)} className="w-full h-10 px-4 rounded-xl bg-panel border border-line text-sm text-muted hover:text-text flex items-center gap-2">
            <RotateCcw size={16} /> {tr.skins.reset}
          </button>
          {profile && profile.capes.length > 0 && (
            <select
              value={profile.capes.find((c) => c.state === "ACTIVE")?.id ?? ""}
              onChange={(e) => run(() => invoke<Profile>("cape_set", { capeId: e.target.value || null }), tr.skins.capeDone)}
              className="w-full h-10 px-3 rounded-xl bg-panel border border-line text-sm outline-none"
            >
              <option value="">{tr.skins.noCape}</option>
              {profile.capes.map((c) => (
                <option key={c.id} value={c.id}>
                  {c.alias ?? c.id}
                </option>
              ))}
            </select>
          )}
          <button onClick={requestMail} className="w-full h-10 px-4 rounded-xl bg-panel border border-line text-sm text-muted hover:text-text flex items-center gap-2">
            <Mail size={16} /> {tr.skins.request}
          </button>
          <p className="text-[11px] text-muted max-w-[260px]">{tr.skins.requestHint}</p>
          {msg && <p className={`text-xs ${msg.ok ? "text-good" : "text-warn"}`}>{msg.text}</p>}
        </div>
      </div>

      <div className="mt-6 grid gap-4 lg:grid-cols-2">
        <section className="rounded-2xl bg-panel border border-line p-4 space-y-3">
          <h3 className="font-semibold flex items-center gap-2"><Search size={16} /> {tr.skins.findTitle}</h3>
          <p className="text-xs text-muted">{tr.skins.findHint}</p>
          <div className="flex gap-2">
            <input value={findName} onChange={(e) => setFindName(e.target.value)} onKeyDown={(e) => e.key === "Enter" && find()} placeholder={tr.skins.findPlaceholder} maxLength={32} className={`${inp} flex-1`} />
            <select value={findSrc} onChange={(e) => setFindSrc(e.target.value as Source)} className={sel}>
              {SOURCES.map((x) => <option key={x.id} value={x.id}>{x.label}</option>)}
            </select>
            <button disabled={finding || !findName.trim()} onClick={find} className="h-9 px-4 rounded-lg bg-accent text-[#04202a] text-sm font-semibold flex items-center gap-1.5 disabled:opacity-50">
              {finding ? <Loader2 size={14} className="animate-spin" /> : <Search size={14} />} {tr.skins.find}
            </button>
          </div>
          {findMsg && <p className={`text-xs ${findMsg.ok ? "text-good" : "text-warn"}`}>{findMsg.text}</p>}
        </section>

        <section className="rounded-2xl bg-panel border border-line p-4 space-y-3">
          <div className="flex items-center justify-between">
            <h3 className="font-semibold flex items-center gap-2"><Archive size={16} /> {tr.skins.backupTitle}</h3>
            <button disabled={busy} onClick={() => invoke<Backup[]>("skin_backup_now").then(setBackups).catch((e) => setMsg({ ok: false, text: errText(e) }))} className="h-8 px-3 rounded-lg bg-panel-2 border border-line text-xs text-muted hover:text-text">
              {tr.skins.backupNow}
            </button>
          </div>
          <p className="text-xs text-muted">{tr.skins.backupHint}</p>
          {backups.length === 0 ? (
            <p className="text-xs text-muted">{tr.skins.backupEmpty}</p>
          ) : (
            <div className="max-h-56 overflow-y-auto space-y-1.5 pr-1">
              {backups.map((b) => (
                <div key={b.file} className="flex items-center gap-3 rounded-lg bg-panel-2 border border-line p-1.5">
                  <Face src={b.skin} size={36} />
                  <div className="flex-1 min-w-0 text-xs">
                    <div>{new Date(b.time * 1000).toLocaleString(locale)}</div>
                    <div className="text-muted">{b.variant === "slim" ? tr.skins.slim : tr.skins.classic}</div>
                  </div>
                  <button onClick={() => { setVariant(b.variant); loadImage(b.skin); }} className="h-7 px-2 rounded-md text-xs text-muted hover:text-text">{tr.skins.toEditor}</button>
                  <button disabled={busy} onClick={() => restore(b)} className="h-7 px-2 rounded-md bg-accent/15 text-accent text-xs">{tr.skins.restore}</button>
                  <button onClick={() => invoke<Backup[]>("skin_backup_delete", { file: b.file }).then(setBackups)} className="h-7 w-7 grid place-items-center rounded-md text-muted hover:text-warn"><Trash2 size={13} /></button>
                </div>
              ))}
            </div>
          )}
        </section>

        <section className="rounded-2xl bg-panel border border-line p-4 space-y-3 lg:col-span-2">
          <h3 className="font-semibold flex items-center gap-2"><Users size={16} /> {tr.skins.overrideTitle}</h3>
          <p className="text-xs text-muted">{tr.skins.overrideHint}</p>
          <div className="flex gap-2 max-w-xl">
            <input value={ovName} onChange={(e) => setOvName(e.target.value)} onKeyDown={(e) => e.key === "Enter" && addOverride()} placeholder={tr.skins.findPlaceholder} maxLength={32} className={`${inp} flex-1`} />
            <select value={ovSrc} onChange={(e) => setOvSrc(e.target.value as Source)} className={sel}>
              {SOURCES.map((x) => <option key={x.id} value={x.id}>{x.label}</option>)}
            </select>
            <button disabled={!/^[A-Za-z0-9_-]{1,32}$/.test(ovName.trim())} onClick={addOverride} className="h-9 px-4 rounded-lg bg-accent text-[#04202a] text-sm font-semibold flex items-center gap-1.5 disabled:opacity-50">
              <Plus size={14} /> {tr.skins.overrideAdd}
            </button>
          </div>
          {overrides.length === 0 ? (
            <p className="text-xs text-muted">{tr.skins.overrideEmpty}</p>
          ) : (
            <div className="flex flex-wrap gap-2">
              {overrides.map((o) => (
                <div key={o.name} className="flex items-center gap-2 h-9 pl-3 pr-1 rounded-lg bg-panel-2 border border-line text-sm">
                  <span className="font-medium">{o.name}</span>
                  <select value={o.source} onChange={(e) => saveOverrides(overrides.map((x) => (x.name === o.name ? { ...x, source: e.target.value as Source } : x)))} className="h-7 px-1 rounded-md bg-panel border border-line text-xs outline-none">
                    {SOURCES.map((x) => <option key={x.id} value={x.id}>{x.label}</option>)}
                  </select>
                  <button title={tr.skins.preview} onClick={() => { setFindName(o.name); setFindSrc(o.source); }} className="h-7 w-7 grid place-items-center rounded-md text-muted hover:text-text"><Search size={13} /></button>
                  <button onClick={() => saveOverrides(overrides.filter((x) => x.name !== o.name))} className="h-7 w-7 grid place-items-center rounded-md text-muted hover:text-warn"><Trash2 size={13} /></button>
                </div>
              ))}
            </div>
          )}
          {ovMsg && <p className={`text-xs ${ovMsg.ok ? "text-good" : "text-warn"}`}>{ovMsg.text}</p>}
        </section>
      </div>
    </div>
  );
}
