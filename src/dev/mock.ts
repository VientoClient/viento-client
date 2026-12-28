// Example data for looking at the pages without the app (development only, never part of a build).
// ?mock = signed in, ?mock=gate / welcome / perf / empty / signedout = first-start states.
import { mockIPC, mockWindows } from "@tauri-apps/api/mocks";

const now = Math.floor(Date.now() / 1000);
const profile = (id: string, name: string, mc: string, loader: string, color: string, icon: string | null, mods: number, ago: number | null) => ({
  id,
  name,
  mc_version: mc,
  loader,
  loader_version: null,
  ram_mb: id === "b" ? 6144 : null,
  color,
  icon,
  created_at: now,
  last_played: ago === null ? null : now - ago,
  mod_count: mods,
  dir: "",
});

export function install() {
  const mode = new URLSearchParams(window.location.search).get("mock");
  const profiles =
    mode === "empty"
      ? []
      : [
          profile("a", "Main profile", "1.21.11", "fabric", "#3ec5e8", "swords", 34, 1500),
          profile("b", "Friends SMP with a very long name", "1.20.1", "forge", "#f5b546", "castle", 128, 7200),
          profile("c", "PvP 1.8", "1.8.9", "forge", "#ff6b8b", null, 6, 86400 * 3),
          profile("d", "Snapshots", "26.4.1", "vanilla", "#7c8cff", "rocket", 0, null),
          profile("e", "Building", "26.3", "neoforge", "#3ddc97", "tree", 51, 86400 * 60),
        ];
  if (mode === "welcome") localStorage.removeItem("viento.onboarded");
  mockWindows("main");
  mockIPC((cmd, args) => {
    const a = (args ?? {}) as Record<string, unknown>;
    switch (cmd) {
      case "invite_status":
        return { active: mode !== "gate", role: mode === "gate" ? null : "normal", reason: null, registry: false };
      case "viento_account_get":
        return null;
      case "list_accounts":
        return mode === "welcome" || mode === "signedout" ? [] : [{ uuid: "0", name: "Player", skin_url: null, active: true }];
      case "list_profiles":
        return profiles;
      case "get_settings":
        return {
          settings: { performance_mode: mode === "perf" ? null : "normal", viento_hud: true, data_dir: null, ram_mb: 4096, extra_jvm_args: "", download_limit_kbps: 0, emotes: true, cosmetics: false, skins: true, shared_options: true, discord_rpc: true },
          data_dir: "C:\\VientoData",
          data_dir_ascii: true,
          total_ram_mb: 16384,
        };
      case "hud_supported":
        return a.loader !== "vanilla";
      case "get_news":
        return [{ id: "1", date: "2026-12-28", title: { tr: "HUD 0.4", en: "HUD 0.4" }, body: { tr: "Forge ve NeoForge destegi.", en: "Forge and NeoForge support." } }];
      case "list_versions":
        return ["26.4.1", "26.3", "1.21.11", "1.20.1", "1.8.9"].map((id) => ({ id, type: "release", mods_allowed: id !== "1.8.9", forge_only: id === "1.8.9" }));
      case "list_loader_versions":
        return [{ version: "0.20.1", stable: true }];
      case "list_content":
        return [
          ...["Lithium", "FerriteCore", "Entity Culling", "ImmediatelyFast", "ModernFix", "Dynamic FPS", "Continuity"].map((title) => ({ file_name: `${title}.jar`, enabled: true, kind: "mod", title, version_number: "1.0", icon_url: null })),
          { file_name: "sodium.jar", enabled: true, kind: "mod", title: "Sodium", version_number: "0.8.2", icon_url: null },
          { file_name: "iris.jar", enabled: false, kind: "mod", title: "Iris Shaders", version_number: "1.9.6", icon_url: null },
        ];
      case "profile_auto_mods":
        return [];
      case "launch_game":
        return 1;
      case "analyze_crash":
        return { summary: `Example crash of profile ${a.profileId}`, problems: [], file: null };
      case "app_info":
        return { name: "Viento Client", version: "0.0.0", developer: "Yokedicibler", contact: "vientoclient@gmail.com" };
      case "list_servers":
        return [
          { id: "1", name: "Friends SMP", address: "play.example.org" },
          { id: "2", name: "Old server", address: "old.example.org:25566" },
        ];
      case "ping_server":
        return a.address === "play.example.org"
          ? { online: true, players: 12, max_players: 100, version: "1.21.11", motd: "Welcome", ping_ms: 34 }
          : { online: false, players: null, max_players: null, version: null, motd: null, ping_ms: null };
      case "mr_search_mods":
      case "mr_search":
      case "mr_search_modpacks":
      case "cf_search":
        return { total_hits: 60, hits: ["Sodium", "Iris Shaders", "Mod Menu"].map((title) => ({ project_id: title, slug: title, title, description: "Example description of a mod, long enough for two lines in the list.", author: "someone", downloads: 1234567, icon_url: null, display_categories: ["fabric", "optimization"] })) };
      case "list_world_details":
        return [{ name: "My World", size_bytes: 734003200, modified: now - 4000, path: "w" }];
      case "list_worlds":
        return ["My World"];
      case "list_backups":
        return [{ name: "My World_2026-12-28.zip", size_bytes: 334003200, modified: now - 90000, path: "b" }];
      case "options_sources":
        return [{ label: "Minecraft", path: "options.txt", modified: now - 90000, count: 130, era: "modern" }];
      case "optimization_plan":
      case "scan_hardware":
        return {
          hardware: { cpu: "Example CPU", cores: 6, threads: 12, ram_mb: 16384, gpu: "Example GPU", vram_mb: 8192, gpu_integrated: false, ping_ms: 40 },
          categories: { weak_gpu: false, weak_cpu: false, low_ram: true, slow_net: true, strong: false },
          mods: ["sodium", "lithium", "ferrite-core"],
          ram_mb: 4096,
        };
      case "list_screenshots":
      case "skin_backups":
      case "skin_overrides":
      case "mr_versions":
        return [];
      case "skin_profile":
        return { name: "Player", skins: [], capes: [] };
      default:
        return null;
    }
  }, { shouldMockEvents: true }); // import("/node_modules/.../event").emit("game-exit", 1) ends the "game"
}
