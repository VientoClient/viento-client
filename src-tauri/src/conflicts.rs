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

/// ids from a mods.toml / neoforge.mods.toml: only the [[mods]] entries, not the dependencies.
fn toml_ids(s: &str) -> Vec<String> {
    let mut out = vec![];
    let mut in_mods = false;
    for line in s.lines() {
        let t = line.trim();
        if t.starts_with('[') {
            in_mods = t == "[[mods]]";
            continue;
        }
        if in_mods && t.starts_with("modId") {
            if let Some(v) = t.split('"').nth(1) {
                out.push(v.to_lowercase());
            }
        }
    }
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
                if let Some(p) = v.get("provides").or_else(|| v.pointer("/quilt_loader/provides")).and_then(|p| p.as_array()) {
                    ids.extend(p.iter().filter_map(|x| x.as_str().or_else(|| x.get("id").and_then(|i| i.as_str()))).map(|s| s.to_lowercase()));
                }
            }
        }
    }
    for meta in ["META-INF/mods.toml", "META-INF/neoforge.mods.toml"] {
        if let Some(s) = read_entry(&mut z, meta) {
            ids.extend(toml_ids(&s));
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
    if let Some(p) = own {
        block.extend(ids_of(p));
    }
    player.iter().find(|(_, ids)| ids.iter().any(|i| block.contains(i))).map(|(f, _)| f.clone())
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
    }
}
