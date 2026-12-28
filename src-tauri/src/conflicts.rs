// Keeps Viento's automatic mods (add-ons + optimization) from clashing with mods the player added.
// A player's mod always wins: if it is the same mod (same mod id, from any site) or a known
// alternative (two borderless mods, OptiFine vs Sodium, Embeddium vs Sodium...), Viento does not
// add its own copy, and removes the copy it added earlier. Reasons are kept in .viento/skipped.json
// so the profile page can show them.

use serde::{Deserialize, Serialize};
use std::collections::BTreeMap;
use std::io::Read;
use std::path::Path;

/// Mod ids that block a Viento mod, by our key (add-on key or Modrinth slug).
/// Keys not listed fall back to the slug spelled as a mod id (ferrite-core -> ferritecore ...).
fn blockers(key: &str) -> Vec<String> {
    let list: &[&str] = match key {
        "sodium" => &["sodium", "embeddium", "rubidium", "magnesium", "optifine", "optifabric"],
        "sodium-extra" => &["sodium-extra", "sodium_extra", "embeddium", "rubidium", "magnesium", "optifine", "optifabric"],
        "iris" => &["iris", "oculus", "optifine", "optifabric"],
        "lithium" => &["lithium", "canary", "radium"],
        "c2me-fabric" => &["c2me"],
        "vmp-fabric" => &["vmp"],
        "moreculling" => &["moreculling", "optifine", "optifabric"],
        "borderless" => &["cwb", "borderlessmining", "fullscreenwindowed", "fullscreen_windowed", "windowedfullscreen"],
        "emotes" => &["emotecraft"],
        "skins" => &["customskinloader", "customskinloader-bootstrap"],
        "cosmetics" => &["cosmetica"],
        _ => &[],
    };
    let mut v: Vec<String> = list.iter().map(|s| s.to_string()).collect();
    v.push(key.to_string());
    v.push(key.replace('-', "_"));
    v.push(key.replace('-', ""));
    v
}

fn read_entry(z: &mut zip::ZipArchive<std::fs::File>, name: &str) -> Option<String> {
    let mut f = z.by_name(name).ok()?;
    let mut s = String::new();
    f.read_to_string(&mut s).ok()?;
    Some(s)
}

/// A section line of a mods.toml without its comment: "[[mods]] #mandatory" -> "[[mods]]".
fn toml_section(line: &str) -> Option<&str> {
    line.starts_with('[').then(|| line.split('#').next().unwrap_or("").trim_end())
}

/// The quoted value of a mods.toml line (both "x" and 'x' are allowed).
fn toml_value(line: &str) -> Option<&str> {
    let v = line.split_once('=')?.1.trim_start();
    let quote = v.chars().next().filter(|c| matches!(c, '"' | '\''))?;
    v[1..].split(quote).next()
}

/// ids from a mods.toml / neoforge.mods.toml: only the [[mods]] entries, not the dependencies.
fn toml_ids(s: &str) -> Vec<String> {
    let mut out = vec![];
    let mut in_mods = false;
    for line in s.lines() {
        let t = line.trim();
        if let Some(section) = toml_section(t) {
            in_mods = section == "[[mods]]";
            continue;
        }
        if in_mods && t.starts_with("modId") {
            if let Some(v) = toml_value(t) {
                out.push(v.to_lowercase());
            }
        }
    }
    out
}

/// Mods a mods.toml declares incompatible: [[dependencies.x]] entries with type="incompatible".
fn toml_breaks(s: &str) -> Vec<String> {
    let mut out = vec![];
    let (mut in_dep, mut id, mut bad) = (false, String::new(), false);
    let flush = |id: &mut String, bad: &mut bool, out: &mut Vec<String>| {
        if *bad && !id.is_empty() {
            out.push(id.to_lowercase());
        }
        id.clear();
        *bad = false;
    };
    for line in s.lines() {
        let t = line.trim();
        if t.starts_with('[') {
            flush(&mut id, &mut bad, &mut out);
            in_dep = t.starts_with("[[dependencies");
            continue;
        }
        if !in_dep {
            continue;
        }
        let val = toml_value(t).unwrap_or("");
        if t.starts_with("modId") {
            id = val.to_string();
        } else if t.starts_with("type") && val.eq_ignore_ascii_case("incompatible") {
            bad = true;
        }
    }
    flush(&mut id, &mut bad, &mut out);
    out
}

/// Mod ids a jar declares (Fabric, Quilt, Forge, NeoForge, old Forge). OptiFine has no metadata,
/// so it is recognized by its classes or file name.
pub fn ids_of(jar: &Path) -> Vec<String> {
    let mut ids = vec![];
    let name = jar.file_name().map(|n| n.to_string_lossy().to_lowercase()).unwrap_or_default();
    if name.contains("optifine") {
        ids.push("optifine".into());
    }
    let Ok(file) = std::fs::File::open(jar) else { return ids };
    let Ok(mut z) = zip::ZipArchive::new(file) else { return ids };
    for meta in ["fabric.mod.json", "quilt.mod.json"] {
        if let Some(s) = read_entry(&mut z, meta) {
            if let Ok(v) = serde_json::from_str::<serde_json::Value>(&s) {
                if let Some(id) = v.get("id").or_else(|| v.pointer("/quilt_loader/id")).and_then(|i| i.as_str()) {
                    ids.push(id.to_lowercase());
                }
                // Declared incompatibilities are kept as "!id".
                if let Some(b) = v.get("breaks").and_then(|b| b.as_object()) {
                    ids.extend(b.keys().map(|k| format!("!{}", k.to_lowercase())));
                }
                if let Some(b) = v.pointer("/quilt_loader/breaks").and_then(|b| b.as_array()) {
                    ids.extend(b.iter().filter_map(|x| x.as_str().or_else(|| x.get("id").and_then(|i| i.as_str()))).map(|s| format!("!{}", s.to_lowercase())));
                }
                if let Some(p) = v.get("provides").or_else(|| v.pointer("/quilt_loader/provides")).and_then(|p| p.as_array()) {
                    ids.extend(p.iter().filter_map(|x| x.as_str().or_else(|| x.get("id").and_then(|i| i.as_str()))).map(|s| s.to_lowercase()));
                }
            }
        }
    }
    for meta in ["META-INF/mods.toml", "META-INF/neoforge.mods.toml"] {
        if let Some(s) = read_entry(&mut z, meta) {
            ids.extend(toml_ids(&s));
            ids.extend(toml_breaks(&s).into_iter().map(|b| format!("!{b}")));
        }
    }
    if let Some(s) = read_entry(&mut z, "mcmod.info") {
        for part in s.split("\"modid\"").skip(1) {
            if let Some(v) = part.split('"').nth(1) {
                ids.push(v.to_lowercase());
            }
        }
    }
    if z.index_for_name("optifine/Installer.class").is_some() || z.index_for_name("net/optifine/Config.class").is_some() {
        ids.push("optifine".into());
    }
    ids.sort();
    ids.dedup();
    ids
}

/// The player's enabled mods (every .jar in mods/ that Viento did not add), with their ids.
pub fn player_mods(mods_dir: &Path, ours: &[String]) -> Vec<(String, Vec<String>)> {
    let Ok(rd) = std::fs::read_dir(mods_dir) else { return vec![] };
    rd.flatten()
        .filter_map(|e| {
            let name = e.file_name().to_string_lossy().into_owned();
            if !name.to_lowercase().ends_with(".jar") || ours.contains(&name) {
                return None;
            }
            Some((name, ids_of(&e.path())))
        })
        .collect()
}

/// The player's mod that clashes with Viento's mod `key` (whose file, if already downloaded,
/// is `own_file`: its real ids are checked too). None = no clash.
pub fn clash(player: &[(String, Vec<String>)], key: &str, own: Option<&Path>) -> Option<String> {
    let mut block = blockers(key);
    let own_meta = own.map(ids_of).unwrap_or_default();
    let own_ids: Vec<String> = own_meta.iter().filter(|i| !i.starts_with('!')).cloned().collect();
    let own_breaks: Vec<String> = own_meta.iter().filter_map(|i| i.strip_prefix('!')).map(String::from).collect();
    // what the player's mods may declare incompatible: our real ids, or our key spellings
    let mut ours: Vec<String> = own_ids.clone();
    if ours.is_empty() {
        ours = vec![key.to_string(), key.replace('-', "_"), key.replace('-', "")];
    }
    block.extend(own_ids);
    player
        .iter()
        .find(|(_, ids)| {
            ids.iter().any(|i| {
                if let Some(b) = i.strip_prefix('!') {
                    ours.iter().any(|o| o == b)
                } else {
                    block.contains(i) || own_breaks.contains(i)
                }
            })
        })
        .map(|(f, _)| f.clone())
}

/// A profile with this many mods of the player's own is treated as a modpack: modpacks bring their
/// own tuning, so Viento adds its automatic mods only where the player turns them on.
pub const MODPACK_MODS: usize = 40;

fn policy_path(dir: &Path) -> std::path::PathBuf {
    dir.join(".viento").join("auto.json")
}

/// Per profile choice for each automatic mod: "on" (forced), "off" (player), "crash" (Viento took
/// it out after the game crashed while starting). Missing = automatic.
pub fn policy(dir: &Path) -> BTreeMap<String, String> {
    std::fs::read_to_string(policy_path(dir)).ok().and_then(|s| serde_json::from_str(&s).ok()).unwrap_or_default()
}

pub fn set_policy(dir: &Path, key: &str, state: Option<&str>) {
    let mut m = policy(dir);
    match state {
        Some(v) => m.insert(key.to_string(), v.to_string()),
        None => m.remove(key),
    };
    let p = policy_path(dir);
    let _ = std::fs::create_dir_all(p.parent().unwrap());
    let _ = std::fs::write(&p, serde_json::to_string_pretty(&m).unwrap_or_default());
}

/// Why Viento's mod `key` must not be in this profile, or None. Reasons starting with '@' are
/// Viento's own (@user, @crash, @modpack); anything else is the player's mod file that wins.
pub fn check(dir: &Path, player: &[(String, Vec<String>)], key: &str, own: Option<&Path>) -> Option<String> {
    let pol = policy(dir);
    match pol.get(key).map(String::as_str) {
        Some("off") => return Some("@user".into()),
        Some("crash") => return Some("@crash".into()),
        Some("on") => {}
        _ => {
            // Viento's other automatic mods are in the list too (they can clash), but do not make a modpack.
            let auto: Vec<String> = crate::extras::ours(dir).into_values().flatten().chain(crate::perf::ours(dir).into_values()).collect();
            if player.iter().filter(|(f, _)| !auto.contains(f)).count() >= MODPACK_MODS {
                return Some("@modpack".into());
            }
        }
    }
    clash(player, key, own)
}

fn fresh_path(dir: &Path) -> std::path::PathBuf {
    dir.join(".viento").join("fresh.json")
}

/// Remembers that Viento just added `key`: if the next start crashes, it is taken out again.
pub fn mark_fresh(dir: &Path, key: &str) {
    let p = fresh_path(dir);
    let mut v: Vec<String> = std::fs::read_to_string(&p).ok().and_then(|s| serde_json::from_str(&s).ok()).unwrap_or_default();
    if !v.iter().any(|k| k == key) {
        v.push(key.to_string());
        let _ = std::fs::create_dir_all(p.parent().unwrap());
        let _ = std::fs::write(&p, serde_json::to_string(&v).unwrap_or_default());
    }
}

/// After the game exits. Started fine (reached the sound engine = main menu) -> the newly added
/// mods are trusted. Crashed while starting -> every mod Viento added since the last good start is
/// turned off for this profile ("crash"), so the next start runs without them. Returns those keys.
pub fn after_exit(dir: &Path, code: i32, game_dir: &Path) -> Vec<String> {
    let p = fresh_path(dir);
    let fresh: Vec<String> = std::fs::read_to_string(&p).ok().and_then(|s| serde_json::from_str(&s).ok()).unwrap_or_default();
    if fresh.is_empty() {
        return vec![];
    }
    let log = std::fs::read_to_string(game_dir.join("logs").join("latest.log")).unwrap_or_default();
    let started = log.contains("Sound engine started") || log.contains("Created: 1024x");
    let rb = dir.join(".viento").join("rolledback.json");
    if started || code == 0 {
        let _ = std::fs::remove_file(&p);
        let _ = std::fs::remove_file(&rb);
        return vec![];
    }
    let pol = policy(dir);
    let mut out = vec![];
    for k in fresh {
        if pol.get(&k).map(String::as_str) != Some("on") {
            set_policy(dir, &k, Some("crash"));
            out.push(k);
        }
    }
    let _ = std::fs::remove_file(&p);
    if !out.is_empty() {
        let _ = std::fs::write(&rb, serde_json::to_string(&out).unwrap_or_default());
    }
    out
}

/// Mods Viento took out after the last start crashed (for the Crash Assistant), if any.
pub fn rolled_back(dir: &Path) -> Vec<String> {
    std::fs::read_to_string(dir.join(".viento").join("rolledback.json")).ok().and_then(|s| serde_json::from_str(&s).ok()).unwrap_or_default()
}

#[derive(Serialize, Deserialize, Clone)]
pub struct Skipped {
    pub key: String,
    /// the player's mod file that made Viento skip its own
    pub because: String,
}

fn skipped_path(dir: &Path) -> std::path::PathBuf {
    dir.join(".viento").join("skipped.json")
}

pub fn skipped(dir: &Path) -> Vec<Skipped> {
    let m: BTreeMap<String, String> = std::fs::read_to_string(skipped_path(dir)).ok().and_then(|s| serde_json::from_str(&s).ok()).unwrap_or_default();
    m.into_iter().map(|(key, because)| Skipped { key, because }).collect()
}

/// Records (Some) or clears (None) why Viento's mod `key` is not installed in this profile.
pub fn set_skipped(dir: &Path, key: &str, because: Option<&str>) {
    let p = skipped_path(dir);
    let mut m: BTreeMap<String, String> = std::fs::read_to_string(&p).ok().and_then(|s| serde_json::from_str(&s).ok()).unwrap_or_default();
    let changed = match because {
        Some(b) => m.insert(key.to_string(), b.to_string()).as_deref() != Some(b),
        None => m.remove(key).is_some(),
    };
    if changed {
        let _ = std::fs::create_dir_all(p.parent().unwrap());
        let _ = std::fs::write(&p, serde_json::to_string_pretty(&m).unwrap_or_default());
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn toml_reads_only_mod_entries() {
        let s = "[[mods]]\nmodId=\"embeddium\"\n[[dependencies.embeddium]]\nmodId=\"neoforge\"\n[[mods]]\nmodId = \"sodium\"\n";
        assert_eq!(toml_ids(s), vec!["embeddium", "sodium"]);
        // written like Emotecraft's own file
        let s = "[[mods]] #mandatory\n# The modid\nmodId='emotecraft' #x\n[[dependencies.emotecraft]] #y\nmodId=\"grimac\"\ntype=\"incompatible\"\n";
        assert_eq!(toml_ids(s), vec!["emotecraft"]);
        assert_eq!(toml_breaks(s), vec!["grimac"]);
    }

    #[test]
    fn alternatives_block() {
        let player = vec![("OptiFine_1.21.4.jar".to_string(), vec!["optifine".to_string()])];
        assert!(clash(&player, "sodium", None).is_some());
        assert!(clash(&player, "iris", None).is_some());
        assert!(clash(&player, "lithium", None).is_none());
        let player = vec![("borderless.jar".to_string(), vec!["borderlessmining".to_string()])];
        assert_eq!(clash(&player, "borderless", None).as_deref(), Some("borderless.jar"));
        let player = vec![("ferrite.jar".to_string(), vec!["ferritecore".to_string()])];
        assert!(clash(&player, "ferrite-core", None).is_some());
        let player = vec![("pack.jar".to_string(), vec!["somepack".to_string(), "!lithium".to_string()])];
        assert!(clash(&player, "lithium", None).is_some());
        assert!(clash(&player, "sodium", None).is_none());
    }

    #[test]
    fn crash_while_starting_rolls_back() {
        let d = std::env::temp_dir().join(format!("viento-rb-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&d);
        std::fs::create_dir_all(d.join("logs")).unwrap();
        mark_fresh(&d, "skins");
        mark_fresh(&d, "lithium");
        set_policy(&d, "lithium", Some("on"));
        std::fs::write(d.join("logs/latest.log"), "loading mods...").unwrap();
        assert_eq!(after_exit(&d, 1, &d), vec!["skins"]);
        assert_eq!(rolled_back(&d), vec!["skins"]);
        assert_eq!(check(&d, &[], "skins", None).as_deref(), Some("@crash"));
        // a good start clears the notice and trusts new mods
        mark_fresh(&d, "sodium");
        std::fs::write(d.join("logs/latest.log"), "Sound engine started").unwrap();
        assert!(after_exit(&d, 1, &d).is_empty());
        assert!(rolled_back(&d).is_empty());
        let many: Vec<(String, Vec<String>)> = (0..MODPACK_MODS).map(|i| (format!("m{i}.jar"), vec![format!("m{i}")])).collect();
        assert_eq!(check(&d, &many, "sodium", None).as_deref(), Some("@modpack"));
        set_policy(&d, "sodium", Some("on"));
        assert!(check(&d, &many, "sodium", None).is_none());
        let _ = std::fs::remove_dir_all(&d);
    }

    #[test]
    fn toml_incompatible() {
        let s = "[[mods]]\nmodId=\"a\"\n[[dependencies.a]]\nmodId=\"forge\"\ntype=\"required\"\n[[dependencies.a]]\n  modId = \"rubidium\"\n  type = \"incompatible\"\n";
        assert_eq!(toml_breaks(s), vec!["rubidium"]);
    }
}
