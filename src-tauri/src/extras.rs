// Optional free add-ons that Viento installs from Modrinth on Fabric/Quilt profiles:
// - Emotes: Emotecraft (GPL-3.0, no account server; players with Emotecraft see each other's emotes)
// - Cosmetics: Cosmetica (Apache-2.0, free capes/hats; talks to Cosmetica's own servers)
// - Skins: CustomSkinLoader (GPL-3.0) shows skins from Mojang first, then other skin sites
//   (Ely.by, TLauncher, ...) for players without a Mojang skin. Display only; login stays Microsoft.
// Nothing here is sold. Viento only removes files it added itself (.viento/extras.json).

use crate::conflicts;
use crate::error::{AppError, AppResult};
use crate::modrinth;
use reqwest::Client;
use std::collections::BTreeMap;
use std::path::Path;
use tauri::AppHandle;

pub struct Extra {
    pub key: &'static str,
    pub project: &'static str,
    pub loaders: &'static [&'static str],
}

const FABRIC_QUILT: &[&str] = &["fabric", "quilt"];
pub const EMOTES: Extra = Extra { key: "emotes", project: "pZ2wrerK", loaders: FABRIC_QUILT }; // Emotecraft
pub const COSMETICS: Extra = Extra { key: "cosmetics", project: "s9hF9QGp", loaders: FABRIC_QUILT }; // Cosmetica
// CustomSkinLoader: its default load list already has Mojang first, then Ely.by and TLauncher.
// Cubes Without Borders (MIT): borderless fullscreen where the Viento HUD (which has its own) is not
// installed; an exclusive fullscreen window minimizes itself when another screen gets the focus.
pub const BORDERLESS: Extra = Extra { key: "borderless", project: "ETlrkaYF", loaders: &["fabric", "quilt", "forge", "neoforge"] };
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
    if modrinth::compatible_versions(http, extra.project, "mod", mc, loader).await.map(|v| v.is_empty()).unwrap_or(true) {
        return Ok(());
    }
    let names = modrinth::install(app, http, dir, "mod", mc, loader, extra.project, None).await?;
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
