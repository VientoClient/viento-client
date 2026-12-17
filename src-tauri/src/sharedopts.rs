// Shared game settings: FOV, render distance, sound, graphics, mouse, key bindings... and the Viento
// HUD layout are the same in every profile. When a game exits, its options.txt (and HUD config) is
// saved to <data>/shared; when a profile starts, the shared values are written into it.
// Key bindings are stored differently before 1.13 (LWJGL2 key codes), so 1.8-1.12 and 1.13+ keep
// separate shared files. Per-profile things (resource packs, last server...) are never shared, and
// values Viento's optimization set for weak hardware are not spread to other profiles.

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

/// Before a profile starts: write the shared settings into it. Nothing to do until a game has
/// exited once with sharing on.
pub fn import(root: &Path, profile_dir: &Path, mc: &str) {
    let (_, shared) = read_map(&shared_options(root, mc));
    if !shared.is_empty() {
        let opt = profile_dir.join("options.txt");
        let (mut lines, _) = read_map(&opt);
        for (k, v) in shared.iter().filter(|(k, _)| shareable(k)) {
            match lines.iter().position(|l| l.split_once(':').map(|(lk, _)| lk == k).unwrap_or(false)) {
                Some(i) => lines[i] = format!("{k}:{v}"),
                None => lines.push(format!("{k}:{v}")),
            }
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
}

/// After a game exits: keep its settings as the shared ones. `managed`: options Viento's
/// optimization set in this profile (key -> value it set); while they still have that value
/// they are this PC-profile's tuning, not the player's choice, so they are not spread.
pub fn export(root: &Path, profile_dir: &Path, mc: &str, managed: &BTreeMap<String, String>) {
    let (_, own) = read_map(&profile_dir.join("options.txt"));
    if own.is_empty() {
        return;
    }
    let target = shared_options(root, mc);
    let (mut lines, _) = read_map(&target);
    for (k, v) in own.iter().filter(|(k, _)| shareable(k)) {
        if managed.get(k) == Some(v) {
            continue;
        }
        match lines.iter().position(|l| l.split_once(':').map(|(lk, _)| lk == k).unwrap_or(false)) {
            Some(i) => lines[i] = format!("{k}:{v}"),
            None => lines.push(format!("{k}:{v}")),
        }
    }
    let _ = std::fs::create_dir_all(shared_dir(root));
    let _ = std::fs::write(&target, lines.join("\n") + "\n");
    let hud = profile_dir.join("config").join("viento-hud.json");
    if hud.is_file() {
        let _ = std::fs::copy(&hud, shared_dir(root).join("viento-hud.json"));
    }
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

fn merge_into(target: &Path, pairs: &BTreeMap<String, String>) {
    let (mut lines, _) = read_map(target);
    for (k, v) in pairs {
        match lines.iter().position(|l| l.split_once(':').map(|(lk, _)| lk == k).unwrap_or(false)) {
            Some(i) => lines[i] = format!("{k}:{v}"),
            None => lines.push(format!("{k}:{v}")),
        }
    }
    if let Some(d) = target.parent() {
        let _ = std::fs::create_dir_all(d);
    }
    let _ = std::fs::write(target, lines.join("\n") + "\n");
}

/// Takes another launcher's settings (key bindings, FOV, render distance, sound...) as the shared
/// settings and writes them into every existing profile of the same era (`profiles`: dir + version).
/// Returns how many profiles got them.
pub fn import_from(root: &Path, source: &Path, profiles: &[(PathBuf, String)]) -> Result<usize, String> {
    let (_, map) = read_map(source);
    if map.is_empty() {
        return Err("empty settings file".into());
    }
    let e = file_era(&map);
    let pairs: BTreeMap<String, String> = map.into_iter().filter(|(k, _)| shareable(k)).collect();
    merge_into(&shared_dir(root).join(format!("options-{e}.txt")), &pairs);
    let mut n = 0;
    for (dir, mc) in profiles {
        if era(mc) == e {
            // Keep the profile's own settings once, so the import can be undone by hand.
            let cur = dir.join("options.txt");
            let bak = dir.join("options.before-import.txt");
            if cur.is_file() && !bak.exists() {
                let _ = std::fs::copy(&cur, &bak);
            }
            merge_into(&cur, &pairs);
            n += 1;
        }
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
        assert_eq!(m["resourcePacks"], "[\"y\"]");
        assert_eq!(m["version"], "4189");
        assert_eq!(m["key_key.jump"], "key.keyboard.space");
        // 1.8 keeps its own file (different key codes).
        import(&root, &old, "1.8.9");
        assert!(!old.join("options.txt").exists());
        let _ = std::fs::remove_dir_all(&root);
    }
}
