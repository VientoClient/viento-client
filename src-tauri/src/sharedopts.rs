// Shared game settings: FOV, render distance, sound, graphics, mouse, key bindings... and the Viento
// HUD layout are the same in every profile. When a game exits, its options.txt (and HUD config) is
// saved to <data>/shared; when a profile starts, the shared values are written into it.
// Key bindings are stored differently before 1.13 (LWJGL2 key codes), so 1.8-1.12 and 1.13+ keep
// separate shared files. Per-profile things (last server, tutorial...) are never shared, and
// values Viento's optimization set for weak hardware are not spread to other profiles.
// Resource pack files (.zip) are shared through <data>/shared/resourcepacks (hard links, so they
// take no extra space), and the list of enabled packs is shared for 1.13+.

use std::collections::BTreeMap;
use std::path::{Path, PathBuf};

/// options.txt keys that belong to one profile only.
const NOT_SHARED: &[&str] = &[
    "version",
    "resourcePacks",
    "incompatibleResourcePacks",
    "lastServer",
    "tutorialStep",
    "joinedFirstServer",
    "onboardAccessibility",
    "skipMultiplayerWarning",
    "skipRealms32bitWarning",
    "hideBundleTutorial",
    "hasSeenCreativeTab",
    "syncChunkWrites",
];

fn era(mc: &str) -> &'static str {
    let mut it = mc.split(|c: char| !c.is_ascii_digit()).filter(|s| !s.is_empty()).map(|s| s.parse::<u32>().unwrap_or(0));
    let (major, minor) = (it.next().unwrap_or(0), it.next().unwrap_or(0));
    if major == 1 && minor < 13 {
        "legacy"
    } else {
        "modern"
    }
}

fn shared_dir(root: &Path) -> PathBuf {
    root.join("shared")
}

fn shared_options(root: &Path, mc: &str) -> PathBuf {
    shared_dir(root).join(format!("options-{}.txt", era(mc)))
}

fn read_map(p: &Path) -> (Vec<String>, BTreeMap<String, String>) {
    let lines: Vec<String> = std::fs::read_to_string(p).map(|s| s.lines().map(String::from).collect()).unwrap_or_default();
    let map = lines.iter().filter_map(|l| l.split_once(':')).map(|(k, v)| (k.to_string(), v.to_string())).collect();
    (lines, map)
}

fn shareable(key: &str) -> bool {
    !key.is_empty() && !NOT_SHARED.contains(&key)
}

fn set_line(lines: &mut Vec<String>, k: &str, v: &str) {
    match lines.iter().position(|l| l.split_once(':').map(|(lk, _)| lk == k).unwrap_or(false)) {
        Some(i) => lines[i] = format!("{k}:{v}"),
        None => lines.push(format!("{k}:{v}")),
    }
}

fn version_of(map: &BTreeMap<String, String>) -> Option<u32> {
    map.get("version").and_then(|v| v.trim().parse().ok())
}

/// Minecraft upgrades options.txt from its "version" line. Without it the file counts as pre-1.13,
/// the key names fail to parse and EVERY setting falls back to the defaults, so a modern file must
/// always have one. 3465 = 1.20.1, used when the shared file (older Viento) did not record it.
fn ensure_version(lines: &mut Vec<String>, map: &BTreeMap<String, String>, shared: Option<u32>, modern: bool) {
    if version_of(map).is_some() {
        return;
    }
    if let Some(v) = shared.or(modern.then_some(3465)) {
        lines.retain(|l| !l.starts_with("version:"));
        lines.insert(0, format!("version:{v}"));
    }
}

/// Before a profile starts: write the shared settings into it. Nothing to do until a game has
/// exited once with sharing on.
pub fn import(root: &Path, profile_dir: &Path, mc: &str) {
    packs_in(root, profile_dir);
    let modern = era(mc) == "modern";
    let (_, shared) = read_map(&shared_options(root, mc));
    if !shared.is_empty() {
        let opt = profile_dir.join("options.txt");
        let (mut lines, own) = read_map(&opt);
        ensure_version(&mut lines, &own, version_of(&shared), modern);
        for (k, v) in shared.iter().filter(|(k, _)| shareable(k)) {
            set_line(&mut lines, k, v);
        }
        if let (true, Some(sel)) = (modern, shared.get("resourcePacks")) {
            enable_packs(&mut lines, &own, sel, profile_dir, game_format(root, mc));
        }
        let _ = std::fs::create_dir_all(profile_dir);
        let _ = std::fs::write(&opt, lines.join("\n") + "\n");
    }
    let hud = shared_dir(root).join("viento-hud.json");
    if hud.is_file() {
        let cfg = profile_dir.join("config");
        let _ = std::fs::create_dir_all(&cfg);
        let _ = std::fs::copy(&hud, cfg.join("viento-hud.json"));
    }
    // Removed by export(). Still there at a later start = Viento was closed when that game exited.
    let _ = std::fs::create_dir_all(profile_dir.join(".viento"));
    let _ = std::fs::write(profile_dir.join(".viento").join("playing"), "");
}

/// Saves the settings of games that exited while Viento was closed (oldest first).
pub fn catch_up(root: &Path, profiles: &[(PathBuf, String)]) {
    let time = |p: PathBuf| std::fs::metadata(p).and_then(|m| m.modified()).ok();
    let mut missed: Vec<_> = profiles
        .iter()
        .filter_map(|(d, mc)| {
            let started = time(d.join(".viento").join("playing"))?;
            let saved = time(d.join("options.txt"))?;
            (saved > started).then_some((saved, d, mc))
        })
        .collect();
    missed.sort();
    for (_, d, mc) in missed {
        export(root, d, mc, &crate::perf::managed_options(d));
    }
}

/// After a game exits: keep its settings as the shared ones. `managed`: options Viento's
/// optimization set in this profile (key -> value it set); while they still have that value
/// they are this PC-profile's tuning, not the player's choice, so they are not spread.
pub fn export(root: &Path, profile_dir: &Path, mc: &str, managed: &BTreeMap<String, String>) {
    let _ = std::fs::remove_file(profile_dir.join(".viento").join("playing"));
    packs_out(root, profile_dir);
    let (_, own) = read_map(&profile_dir.join("options.txt"));
    if own.is_empty() {
        return;
    }
    let target = shared_options(root, mc);
    let (mut lines, _) = read_map(&target);
    for (k, v) in own.iter().filter(|(k, _)| shareable(k)) {
        if managed.get(k) != Some(v) {
            set_line(&mut lines, k, v);
        }
    }
    if let Some(v) = own.get("version") {
        set_line(&mut lines, "version", v);
    }
    if let (true, Some(sel)) = (era(mc) == "modern", own.get("resourcePacks")) {
        set_line(&mut lines, "resourcePacks", &to_list(&file_packs(sel)));
    }
    let _ = std::fs::create_dir_all(shared_dir(root));
    let _ = std::fs::write(&target, lines.join("\n") + "\n");
    let hud = profile_dir.join("config").join("viento-hud.json");
    if hud.is_file() {
        let _ = std::fs::copy(&hud, shared_dir(root).join("viento-hud.json"));
    }
}

// ------------------------------------------------------------ resource packs

fn parse_list(v: &str) -> Vec<String> {
    serde_json::from_str(v).unwrap_or_default()
}

fn to_list(v: &[String]) -> String {
    serde_json::to_string(v).unwrap_or_else(|_| "[]".into())
}

/// Only the player's own packs; "vanilla", "fabric", "mod_resources"... belong to the loader.
fn file_packs(v: &str) -> Vec<String> {
    parse_list(v).into_iter().filter(|p| p.starts_with("file/")).collect()
}

fn zips(dir: &Path) -> Vec<String> {
    let Ok(rd) = std::fs::read_dir(dir) else { return vec![] };
    rd.flatten()
        .filter(|e| e.path().is_file())
        .map(|e| e.file_name().to_string_lossy().into_owned())
        .filter(|n| n.to_lowercase().ends_with(".zip"))
        .collect()
}

/// Hard link (no extra space), or a copy when linking is not possible. Replaces another size.
fn link(from: &Path, to: &Path) -> bool {
    let len = |p: &Path| std::fs::metadata(p).map(|m| m.len()).ok();
    if to.exists() {
        if len(from) == len(to) {
            return true;
        }
        if std::fs::remove_file(to).is_err() {
            return false;
        }
    }
    std::fs::hard_link(from, to).is_ok() || std::fs::copy(from, to).is_ok()
}

fn synced_path(profile_dir: &Path) -> PathBuf {
    profile_dir.join(".viento").join("packs.json")
}

fn load_synced(profile_dir: &Path) -> Vec<String> {
    let mut names = std::fs::read_to_string(synced_path(profile_dir)).map(|s| parse_list(&s)).unwrap_or_default();
    names.retain(|n| crate::download::is_plain_name(n)); // joined to folders later
    names
}

fn save_synced(profile_dir: &Path, names: &[String]) {
    let _ = std::fs::create_dir_all(profile_dir.join(".viento"));
    let _ = std::fs::write(synced_path(profile_dir), to_list(names));
}

fn packs_in(root: &Path, profile_dir: &Path) {
    let store = shared_dir(root).join("resourcepacks");
    if !store.is_dir() {
        return;
    }
    let dir = profile_dir.join("resourcepacks");
    let _ = std::fs::create_dir_all(&dir);
    let names = zips(&store);
    // Removed in another profile (a copy stays in shared/resourcepacks-removed).
    for n in load_synced(profile_dir).iter().filter(|n| !names.contains(n)) {
        let _ = std::fs::remove_file(dir.join(n));
    }
    let done: Vec<String> = names.into_iter().filter(|n| link(&store.join(n), &dir.join(n))).collect();
    save_synced(profile_dir, &done);
}

fn packs_out(root: &Path, profile_dir: &Path) {
    let dir = profile_dir.join("resourcepacks");
    if !dir.is_dir() {
        return;
    }
    let store = shared_dir(root).join("resourcepacks");
    let _ = std::fs::create_dir_all(&store);
    let names = zips(&dir);
    for n in load_synced(profile_dir).iter().filter(|n| !names.contains(n)) {
        let bin = shared_dir(root).join("resourcepacks-removed");
        let _ = std::fs::create_dir_all(&bin);
        let _ = std::fs::rename(store.join(n), bin.join(n));
    }
    let done: Vec<String> = names.into_iter().filter(|n| link(&dir.join(n), &store.join(n))).collect();
    save_synced(profile_dir, &done);
}

fn zip_json(path: &Path, entry: &str) -> Option<serde_json::Value> {
    use std::io::Read;
    let mut z = zip::ZipArchive::new(std::fs::File::open(path).ok()?).ok()?;
    let mut s = String::new();
    z.by_name(entry).ok()?.read_to_string(&mut s).ok()?;
    serde_json::from_str(s.trim_start_matches('\u{feff}')).ok()
}

/// Resource pack format of a Minecraft version, from the version.json inside its client jar.
fn game_format(root: &Path, mc: &str) -> Option<u64> {
    let v = zip_json(&root.join("versions").join(mc).join(format!("{mc}.jar")), "version.json")?;
    let p = v.get("pack_version")?;
    p.get("resource_major").or_else(|| p.get("resource")).unwrap_or(p).as_u64()
}

/// Does the pack say it supports this format? Minecraft drops an enabled pack at start when it
/// does not and it is missing from incompatibleResourcePacks (and also the other way around).
fn pack_fits(meta: &serde_json::Value, game: u64) -> bool {
    let Some(p) = meta.get("pack") else { return false };
    let num = |v: &serde_json::Value| v.as_u64().or_else(|| v.get(0).and_then(|x| x.as_u64()));
    if let (Some(a), Some(b)) = (p.get("min_format").and_then(num), p.get("max_format").and_then(num)) {
        return (a..=b).contains(&game);
    }
    if let Some(f) = p.get("supported_formats") {
        let at = |i: usize, k: &str| f.get(i).or_else(|| f.get(k)).and_then(|x| x.as_u64());
        if let (Some(a), Some(b)) = (at(0, "min_inclusive"), at(1, "max_inclusive")) {
            return (a..=b).contains(&game);
        }
    }
    p.get("pack_format").and_then(|x| x.as_u64()) == Some(game)
}

fn enable_packs(lines: &mut Vec<String>, own: &BTreeMap<String, String>, selected: &str, profile_dir: &Path, game: Option<u64>) {
    let dir = profile_dir.join("resourcepacks");
    let packs: Vec<String> = file_packs(selected).into_iter().filter(|p| dir.join(&p[5..]).exists()).collect();
    let mut all: Vec<String> = own.get("resourcePacks").map(|v| parse_list(v)).unwrap_or_default();
    all.retain(|p| !p.starts_with("file/"));
    if all.is_empty() {
        all.push("vanilla".into());
    }
    all.extend(packs.iter().cloned());
    let bad: Vec<String> = packs
        .into_iter()
        .filter(|p| match (game, zip_json(&dir.join(&p[5..]), "pack.mcmeta")) {
            (Some(g), Some(m)) => !pack_fits(&m, g),
            _ => true,
        })
        .collect();
    set_line(lines, "resourcePacks", &to_list(&all));
    set_line(lines, "incompatibleResourcePacks", &to_list(&bad));
}

// ------------------------------------------------------------ import from other launchers

#[derive(serde::Serialize, Clone)]
pub struct Source {
    pub label: String,
    pub path: String,
    pub modified: u64,
    pub count: usize,
    /// "legacy" (1.8-1.12) | "modern"
    pub era: String,
}

/// Era of an options.txt: its data version (1.13 = 1519), or numeric key codes for files without one.
fn file_era(map: &BTreeMap<String, String>) -> &'static str {
    match map.get("version").and_then(|v| v.trim().parse::<u32>().ok()) {
        Some(v) if v < 1519 => "legacy",
        Some(_) => "modern",
        None => {
            if map.get("key_key.forward").map(|v| v.chars().all(|c| c.is_ascii_digit())).unwrap_or(false) {
                "legacy"
            } else {
                "modern"
            }
        }
    }
}

/// Game settings files of other launchers on this PC, newest first.
pub fn sources() -> Vec<Source> {
    let mut cands: Vec<(String, PathBuf)> = vec![];
    if let Some(ad) = std::env::var_os("APPDATA").map(PathBuf::from) {
        cands.push(("TLauncher / TL Legacy / Minecraft Launcher (.minecraft)".into(), ad.join(".minecraft").join("options.txt")));
        // Newer TL Legacy installs keep the game in their own folder.
        cands.push(("TL Legacy".into(), ad.join(".tlauncher").join("legacy").join("Minecraft").join("game").join("options.txt")));
    }
    for f in crate::importer::scan() {
        if !f.mods_only {
            cands.push((format!("{} - {}", f.source, f.name), PathBuf::from(&f.game_dir).join("options.txt")));
        }
    }
    let mut out: Vec<Source> = vec![];
    for (label, p) in cands {
        let ps = p.to_string_lossy().into_owned();
        if !p.is_file() || out.iter().any(|o| o.path.eq_ignore_ascii_case(&ps)) {
            continue;
        }
        let (_, map) = read_map(&p);
        if map.is_empty() {
            continue;
        }
        let modified = std::fs::metadata(&p)
            .and_then(|m| m.modified())
            .ok()
            .and_then(|t| t.duration_since(std::time::UNIX_EPOCH).ok())
            .map(|d| d.as_secs())
            .unwrap_or(0);
        out.push(Source { label, path: ps, modified, count: map.len(), era: file_era(&map).into() });
    }
    out.sort_by(|a, b| b.modified.cmp(&a.modified));
    out
}

/// Takes another launcher's settings (key bindings, FOV, render distance, sound...) and its resource
/// packs as the shared ones and writes them into every existing profile (settings: same era only).
/// `profiles`: dir + version. Returns how many profiles got the settings.
pub fn import_from(root: &Path, source: &Path, profiles: &[(PathBuf, String)]) -> Result<usize, String> {
    let (_, map) = read_map(source);
    if map.is_empty() {
        return Err("empty settings file".into());
    }
    let e = file_era(&map);
    let store = shared_dir(root).join("resourcepacks");
    std::fs::create_dir_all(&store).map_err(|e| e.to_string())?;
    if let Some(from) = source.parent().map(|p| p.join("resourcepacks")) {
        for n in zips(&from) {
            // A copy, not a link: the other launcher's folder stays independent.
            if !store.join(&n).exists() {
                std::fs::copy(from.join(&n), store.join(&n)).map_err(|e| format!("{n}: {e}"))?;
            }
        }
    }
    // The other launcher's file replaces the shared one; key bindings it does not know stay.
    let target = shared_dir(root).join(format!("options-{e}.txt"));
    let (old, _) = read_map(&target);
    let mut lines: Vec<String> = old.into_iter().filter(|l| l.starts_with("key_")).collect();
    for (k, v) in map.iter().filter(|(k, _)| shareable(k)) {
        set_line(&mut lines, k, v);
    }
    ensure_version(&mut lines, &BTreeMap::new(), version_of(&map), e == "modern");
    if let (true, Some(sel)) = (e == "modern", map.get("resourcePacks")) {
        set_line(&mut lines, "resourcePacks", &to_list(&file_packs(sel)));
    }
    std::fs::write(&target, lines.join("\n") + "\n").map_err(|e| e.to_string())?;
    let mut n = 0;
    for (dir, mc) in profiles {
        if era(mc) == e {
            // Keep the profile's own settings once, so the import can be undone by hand.
            let cur = dir.join("options.txt");
            let bak = dir.join("options.before-import.txt");
            if cur.is_file() && !bak.exists() {
                let _ = std::fs::copy(&cur, &bak);
            }
            // Start from the imported file's version, so Minecraft upgrades all of it together.
            let (own, _) = read_map(&cur);
            let keep: Vec<String> = own.into_iter().filter(|l| l.starts_with("key_") || l.starts_with("resourcePacks:")).collect();
            let _ = std::fs::create_dir_all(dir);
            std::fs::write(&cur, keep.join("\n") + "\n").map_err(|e| e.to_string())?;
            n += 1;
        }
        import(root, dir, mc);
        let _ = std::fs::remove_file(dir.join(".viento").join("playing"));
    }
    Ok(n)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn shares_between_profiles_but_not_packs_or_tuning() {
        let root = std::env::temp_dir().join(format!("viento-shared-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        let a = root.join("a");
        let b = root.join("b");
        let old = root.join("old");
        std::fs::create_dir_all(&a).unwrap();
        std::fs::write(a.join("options.txt"), "version:3955\nfov:0.5\nrenderDistance:8\nresourcePacks:[\"x\"]\nkey_key.jump:key.keyboard.space\n").unwrap();
        std::fs::create_dir_all(&b).unwrap();
        std::fs::write(b.join("options.txt"), "version:4189\nfov:0.0\nrenderDistance:16\nresourcePacks:[\"y\"]\n").unwrap();
        // renderDistance 8 in profile a was set by Viento's optimization: not shared.
        let managed: BTreeMap<String, String> = [("renderDistance".to_string(), "8".to_string())].into();
        export(&root, &a, "1.21.4", &managed);
        import(&root, &b, "26.3");
        let (_, m) = read_map(&b.join("options.txt"));
        assert_eq!(m["fov"], "0.5");
        assert_eq!(m["renderDistance"], "16");
        assert_eq!(m["resourcePacks"], "[\"y\"]"); // loader packs stay per profile
        assert_eq!(m["version"], "4189");
        assert_eq!(m["key_key.jump"], "key.keyboard.space");
        // 1.8 keeps its own file (different key codes).
        import(&root, &old, "1.8.9");
        assert!(!old.join("options.txt").exists());
        let _ = std::fs::remove_dir_all(&root);
    }

    #[test]
    fn new_profile_gets_version_and_packs() {
        let root = std::env::temp_dir().join(format!("viento-packs-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        let (a, b, tl) = (root.join("a"), root.join("b"), root.join("tl"));
        std::fs::create_dir_all(tl.join("resourcepacks")).unwrap();
        std::fs::write(tl.join("resourcepacks/X.zip"), "x").unwrap();
        std::fs::write(tl.join("options.txt"), "version:3465\nfov:0.125\nresourcePacks:[\"vanilla\",\"file/X.zip\"]\nkey_key.drop:key.keyboard.r\n").unwrap();
        let list = [(a.clone(), "1.20.1".to_string()), (b.clone(), "1.21.11".to_string())];
        assert_eq!(import_from(&root, &tl.join("options.txt"), &list), Ok(2));
        // A file without this line resets every setting in the game.
        let (l, m) = read_map(&b.join("options.txt"));
        assert_eq!(l[0], "version:3465");
        assert_eq!(m["resourcePacks"], "[\"vanilla\",\"file/X.zip\"]");
        assert_eq!(m["incompatibleResourcePacks"], "[\"file/X.zip\"]");
        assert!(b.join("resourcepacks/X.zip").is_file());
        // Changed in one profile while Viento was closed, pack swapped -> the other one follows.
        import(&root, &b, "1.21.11");
        std::thread::sleep(std::time::Duration::from_millis(30));
        std::fs::write(b.join("options.txt"), "version:4671\nfov:0.9\nresourcePacks:[\"fabric\",\"file/Y.zip\"]\n").unwrap();
        std::fs::remove_file(b.join("resourcepacks/X.zip")).unwrap();
        std::fs::write(b.join("resourcepacks/Y.zip"), "yy").unwrap();
        catch_up(&root, &list);
        import(&root, &a, "1.20.1");
        let (_, m) = read_map(&a.join("options.txt"));
        assert_eq!((m["fov"].as_str(), m["version"].as_str()), ("0.9", "3465"));
        assert_eq!(m["resourcePacks"], "[\"vanilla\",\"file/Y.zip\"]");
        assert!(a.join("resourcepacks/Y.zip").is_file() && !a.join("resourcepacks/X.zip").exists());
        assert!(root.join("shared/resourcepacks-removed/X.zip").is_file());
        assert!(tl.join("resourcepacks/X.zip").is_file());
        let _ = std::fs::remove_dir_all(&root);
    }

    #[test]
    fn synced_names_must_be_plain() {
        let dir = std::env::temp_dir().join(format!("viento-synced-{}", std::process::id()));
        std::fs::create_dir_all(dir.join(".viento")).unwrap();
        std::fs::write(synced_path(&dir), r#"["../../x.zip","ok.zip","a\\b.zip"]"#).unwrap();
        assert_eq!(load_synced(&dir), vec!["ok.zip".to_string()]);
        let _ = std::fs::remove_dir_all(&dir);
    }

    #[test]
    fn pack_formats() {
        let j = |s: &str| serde_json::from_str::<serde_json::Value>(s).unwrap();
        assert!(pack_fits(&j(r#"{"pack":{"pack_format":15}}"#), 15));
        assert!(!pack_fits(&j(r#"{"pack":{"pack_format":15}}"#), 75));
        assert!(pack_fits(&j(r#"{"pack":{"pack_format":15,"supported_formats":[15,99]}}"#), 75));
        assert!(pack_fits(&j(r#"{"pack":{"pack_format":15,"supported_formats":{"min_inclusive":15,"max_inclusive":80}}}"#), 75));
        assert!(pack_fits(&j(r#"{"pack":{"min_format":[69,0],"max_format":75}}"#), 75));
    }
}
