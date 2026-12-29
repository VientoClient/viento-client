// Optional free add-ons that Viento installs from Modrinth:
// - Emotes: Emotecraft (GPL-3.0). On its own it needs the Emotecraft plugin on the game server.
// - Online Emotes (OSL-3.0, same team): shows emotes on every server through its own relay server.
//   Emotecraft 26.3+ has it built in, so Modrinth lists no build for those versions.
// - Cosmetics: Cosmetica (Apache-2.0, free capes/hats; talks to Cosmetica's own servers)
// - Skins: CustomSkinLoader (GPL-3.0) shows skins from Mojang first, then other skin sites
//   (Ely.by, TLauncher, ...) for players without a Mojang skin. Display only; login stays Microsoft.
// Nothing here is sold. Viento only removes files it added itself (.viento/extras.json).

use crate::conflicts;
use crate::download::sha1_hex;
use crate::error::{AppError, AppResult};
use crate::modrinth;
use reqwest::Client;
use std::collections::BTreeMap;
use std::path::Path;
use tauri::{AppHandle, Manager};

pub struct Extra {
    pub key: &'static str,
    pub project: &'static str,
    pub loaders: &'static [&'static str],
}

const FABRIC_QUILT: &[&str] = &["fabric", "quilt"];
const ALL: &[&str] = &["fabric", "quilt", "forge", "neoforge"];
pub const EMOTES: Extra = Extra { key: "emotes", project: "pZ2wrerK", loaders: ALL }; // Emotecraft
pub const ONLINE_EMOTES: Extra = Extra { key: "online-emotes", project: "Dc4g4seU", loaders: ALL };
pub const COSMETICS: Extra = Extra { key: "cosmetics", project: "s9hF9QGp", loaders: FABRIC_QUILT }; // Cosmetica
// CustomSkinLoader: its default load list already has Mojang first, then Ely.by and TLauncher.
// Cubes Without Borders (MIT): borderless fullscreen where the Viento HUD (which has its own) is not
// installed; an exclusive fullscreen window minimizes itself when another screen gets the focus.
pub const BORDERLESS: Extra = Extra { key: "borderless", project: "ETlrkaYF", loaders: ALL };
// Not on Forge: its module system refuses to start ("Modules customskinloader and minecraft export
// package net.minecraft.client.renderer", seen on 1.20.1 on 2026-12-17).
pub const SKINS: Extra = Extra { key: "skins", project: "idMHQ4n2", loaders: &["fabric", "quilt", "neoforge"] };

fn record_path(dir: &Path) -> std::path::PathBuf {
    dir.join(".viento").join("extras.json")
}

/// Add-ons Viento added to this profile: key -> files.
pub fn ours(dir: &Path) -> BTreeMap<String, Vec<String>> {
    load(dir)
}

fn load(dir: &Path) -> BTreeMap<String, Vec<String>> {
    let mut rec: BTreeMap<String, Vec<String>> =
        std::fs::read_to_string(record_path(dir)).ok().and_then(|s| serde_json::from_str(&s).ok()).unwrap_or_default();
    // File names are joined to the mods folder: keep plain names only.
    for files in rec.values_mut() {
        files.retain(|f| crate::download::is_plain_name(f));
    }
    rec
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn own_emotes_respect_the_player() {
        let dir = std::env::temp_dir().join(format!("viento-emotes-{}", crate::profiles::new_id()));
        let (from, p) = (dir.join("from"), dir.join("profile"));
        std::fs::create_dir_all(&from).unwrap();
        for n in ["a", "b", "c"] {
            std::fs::write(from.join(format!("{n}.json")), "1").unwrap();
        }
        let has = |n: &str| std::fs::read_to_string(p.join("emotes").join(format!("{n}.json"))).ok();
        own_emotes(&from, &p, true).unwrap();
        assert_eq!((has("a"), has("b")), (Some("1".into()), Some("1".into())));
        std::fs::remove_file(p.join("emotes/a.json")).unwrap(); // deleted by the player
        std::fs::write(p.join("emotes/b.json"), "mine").unwrap(); // changed by the player
        for n in ["a", "b", "c"] {
            std::fs::write(from.join(format!("{n}.json")), "2").unwrap(); // a new Viento version
        }
        for _ in 0..2 {
            own_emotes(&from, &p, true).unwrap();
            assert_eq!((has("a"), has("b"), has("c")), (None, Some("mine".into()), Some("2".into())));
        }
        own_emotes(&from, &p, false).unwrap();
        assert_eq!((has("b"), has("c")), (Some("mine".into()), None));
        own_emotes(&from, &p, true).unwrap(); // on again: what the player deleted stays away
        assert_eq!((has("a"), has("b"), has("c")), (None, Some("mine".into()), Some("2".into())));
        std::fs::write(from.join("d.json"), "1").unwrap();
        std::fs::write(p.join("emotes/d.json"), "own").unwrap(); // a file of the player with the same name
        own_emotes(&from, &p, true).unwrap();
        own_emotes(&from, &p, false).unwrap();
        assert_eq!(has("d"), Some("own".into()));
        let _ = std::fs::remove_dir_all(&dir);
    }

    #[test]
    fn record_keeps_plain_names_only() {
        let dir = std::env::temp_dir().join(format!("viento-extras-{}", crate::profiles::new_id()));
        std::fs::create_dir_all(dir.join(".viento")).unwrap();
        std::fs::write(record_path(&dir), r#"{"emotes":["../../x.dll","a.jar","C:\\b.jar"]}"#).unwrap();
        assert_eq!(ours(&dir)["emotes"], vec!["a.jar".to_string()]);
        let _ = std::fs::remove_dir_all(&dir);
    }
}

fn save(dir: &Path, rec: &BTreeMap<String, Vec<String>>) -> AppResult<()> {
    let p = record_path(dir);
    std::fs::create_dir_all(p.parent().unwrap()).map_err(|e| AppError::Storage(e.to_string()))?;
    std::fs::write(&p, serde_json::to_string_pretty(rec).unwrap_or_default()).map_err(|e| AppError::Storage(e.to_string()))
}

/// Emotecraft plus Online Emotes. Online Emotes cannot start without Emotecraft, so it is only
/// there while an enabled Emotecraft jar is (ours or the player's own).
pub async fn ensure_emotes(app: &AppHandle, http: &Client, dir: &Path, mc: &str, loader: &str, enabled: bool) -> AppResult<()> {
    ensure(app, http, dir, mc, loader, &EMOTES, enabled).await?;
    let has_emotes = enabled && has_mod(&dir.join("mods"), "emotecraft");
    let from = app.path().resolve("resources/emotes", tauri::path::BaseDirectory::Resource).map_err(|e| AppError::Other(e.to_string()))?;
    if let Err(e) = own_emotes(&from, dir, has_emotes) {
        eprintln!("Viento emotes: {e}"); // only extra emotes: the game starts without them
    }
    // Forge 1.18 and 1.18.1: Online Emotes needs a newer Emotecraft than the one that starts there (see `pinned`).
    let online = has_emotes && !(loader == "forge" && matches!(mc, "1.18" | "1.18.1"));
    ensure(app, http, dir, mc, loader, &ONLINE_EMOTES, online).await?;
    if loader == "forge" && mc == "1.18.2" {
        for f in ours(dir).remove(ONLINE_EMOTES.key).unwrap_or_default() {
            let jar = dir.join("mods").join(f);
            if !jar.is_file() {
                continue;
            }
            if let Err(e) = crate::emotefix::online_emotes_1_18_2(&jar) {
                eprintln!("Online Emotes on Forge 1.18.2: {e}"); // the game would not start with it
                return ensure(app, http, dir, mc, loader, &ONLINE_EMOTES, false).await;
            }
        }
    }
    Ok(())
}

/// The version to install where the newest one Modrinth lists does not start.
/// Emotecraft 2.2+ calls a Forge class that only 1.18.2 has; 2.1.2 starts on 1.18 and 1.18.1 (tested 2026-12-29).
fn pinned(extra: &Extra, mc: &str, loader: &str) -> Option<&'static str> {
    match (extra.key == EMOTES.key, loader, mc) {
        (true, "forge", "1.18" | "1.18.1") => Some("ZyU860w6"),
        // Later builds ask for a Fabric API that never came out for 1.21.7.
        (true, "fabric", "1.21.7") => Some("fGfGJHj6"),
        _ => None,
    }
}

/// Viento's own emotes (made by tools/emotes/make.py) in the profile's `emotes` folder, where Emotecraft
/// reads them. `.viento/emotes.json` keeps what was written (name -> SHA-1), so an emote the player
/// deleted or changed stays that way.
fn own_emotes(from: &Path, dir: &Path, on: bool) -> std::io::Result<()> {
    let list = dir.join(".viento").join("emotes.json");
    let old: BTreeMap<String, String> = std::fs::read(&list).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or_default();
    let sha = |p: &Path| std::fs::read(p).ok().map(|b| sha1_hex(&b));
    // Never half a file: written next to it, then renamed.
    let write = |p: &Path, bytes: &[u8]| {
        let tmp = p.with_extension("viento-tmp");
        std::fs::write(&tmp, bytes)?;
        std::fs::rename(&tmp, p)
    };
    let target = dir.join("emotes");
    let mut new = BTreeMap::new();
    if on {
        std::fs::create_dir_all(&target)?;
        for e in std::fs::read_dir(from)? {
            let e = e?;
            let name = e.file_name().to_string_lossy().into_owned();
            let bytes = std::fs::read(e.path())?;
            let file = target.join(&name);
            let (now, there) = (sha1_hex(&bytes), sha(&file));
            let ours = match old.get(&name) {
                None if file.symlink_metadata().is_err() => {
                    write(&file, &bytes)?;
                    now
                }
                // already the current one (also when the list could not be saved last time)
                _ if there.as_ref() == Some(&now) => now,
                // unchanged since we wrote it: follow our own changes
                Some(was) if there.as_ref() == Some(was) => {
                    write(&file, &bytes)?;
                    now
                }
                // deleted or changed by the player, or their own file ("" = never ours)
                was => was.cloned().unwrap_or_default(),
            };
            new.insert(name, ours);
        }
    }
    for (name, was) in &old {
        let file = target.join(name);
        if new.contains_key(name) || !crate::download::is_plain_name(name) {
            continue;
        }
        if sha(&file).as_ref() == Some(was) {
            std::fs::remove_file(&file)?;
        } else {
            new.insert(name.clone(), was.clone()); // remember the player's choice for when emotes are on again
        }
    }
    if new == old {
        return Ok(());
    }
    if new.is_empty() {
        return std::fs::remove_file(&list);
    }
    std::fs::create_dir_all(dir.join(".viento"))?;
    write(&list, &serde_json::to_vec_pretty(&new).unwrap_or_default())
}

/// Is an enabled mod with this id in the folder?
fn has_mod(mods: &Path, id: &str) -> bool {
    conflicts::player_mods(mods, &[]).iter().any(|(_, ids)| ids.iter().any(|i| i == id))
}

/// Installs or removes one add-on so the profile matches the setting. Failures to find a
/// compatible version are not errors: the game still starts without the add-on.
pub async fn ensure(app: &AppHandle, http: &Client, dir: &Path, mc: &str, loader: &str, extra: &Extra, enabled: bool) -> AppResult<()> {
    let mut rec = load(dir);
    let mods = dir.join("mods");
    let ours = rec.get(extra.key).cloned().unwrap_or_default();
    let present = ours.iter().any(|f| mods.join(f).is_file() || mods.join(format!("{f}.disabled")).is_file());

    if !(enabled && extra.loaders.contains(&loader)) {
        if !ours.is_empty() {
            for f in &ours {
                let _ = std::fs::remove_file(mods.join(f));
                let _ = std::fs::remove_file(mods.join(format!("{f}.disabled")));
            }
            rec.remove(extra.key);
            save(dir, &rec)?;
        }
        conflicts::set_skipped(dir, extra.key, None);
        return Ok(());
    }
    // The player's own copy or an alternative mod (e.g. another borderless mod) wins over ours.
    let player = conflicts::player_mods(&mods, &ours);
    let own = ours.first().map(|f| mods.join(f)).filter(|p| p.is_file());
    if let Some(b) = conflicts::check(dir, &player, extra.key, own.as_deref()) {
        for f in &ours {
            let _ = std::fs::remove_file(mods.join(f));
            let _ = std::fs::remove_file(mods.join(format!("{f}.disabled")));
        }
        if rec.remove(extra.key).is_some() {
            save(dir, &rec)?;
        }
        conflicts::set_skipped(dir, extra.key, Some(&b));
        return Ok(());
    }
    conflicts::set_skipped(dir, extra.key, None);
    if present {
        return Ok(()); // already there (or disabled by the player in the Mods page: respect that)
    }
    // Already installed by the player themselves? Then leave it alone.
    let installed = modrinth::list_installed(http, dir, mc, loader, false).await.unwrap_or_default();
    if installed.iter().any(|f| f.project_id.as_deref() == Some(extra.project)) {
        return Ok(());
    }
    // An Emotecraft copy Modrinth does not know would get a second one as a "missing" dependency.
    if extra.key == ONLINE_EMOTES.key && !installed.iter().any(|f| f.project_id.as_deref() == Some(EMOTES.project)) {
        return Ok(());
    }
    if modrinth::compatible_versions(http, extra.project, "mod", mc, loader).await.map(|v| v.is_empty()).unwrap_or(true) {
        return Ok(());
    }
    let names = match modrinth::install(app, http, dir, "mod", mc, loader, extra.project, pinned(extra, mc, loader)).await {
        Err(AppError::Other(m)) if m.starts_with(modrinth::NO_VERSION) => return Ok(()), // a mod it needs has no build here
        r => r?,
    };
    // Record only the add-on itself; shared dependencies (Fabric API etc.) stay.
    if let Some(main) = names.first() {
        // Same mod under another id spelling: now that the file is here, check its real ids.
        if let Some(b) = conflicts::clash(&player, extra.key, Some(&mods.join(main))) {
            let _ = std::fs::remove_file(mods.join(main));
            conflicts::set_skipped(dir, extra.key, Some(&b));
            return Ok(());
        }
        rec.insert(extra.key.to_string(), vec![main.clone()]);
        save(dir, &rec)?;
        conflicts::mark_fresh(dir, extra.key);
    }
    Ok(())
}
