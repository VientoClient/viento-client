// Keeps the bundled Viento HUD mod in compatible profiles (every mod loader, see BUILDS)
// when enabled, and removes only that file when disabled or incompatible.

use crate::download;
use crate::error::{AppError, AppResult};
use crate::modrinth;
use reqwest::Client;
use std::path::Path;
use tauri::{AppHandle, Manager};

const FILE: &str = "viento-hud.jar";
const FABRIC_API: &[&str] = &["fabric-api", "fabric", "quilted_fabric_api"];
/// First and last game version (inclusive) -> build in resources/hud.
/// Built from client-mod (client-mod/release.ps1); keep in step with its build.gradle.kts.
pub const BUILDS: &[(&str, &str, &str)] = &[
    ("1.8.9", "1.8.9", "1.8.9"),
    ("1.12.2", "1.12.2", "1.12.2"),
    ("1.16.2", "1.16.5", "1.16.5"),
    ("1.17", "1.17.1", "1.17.1"),
    ("1.18", "1.18.1", "1.18.1"),
    ("1.18.2", "1.18.2", "1.18.2"),
    ("1.19", "1.19", "1.19"),
    ("1.19.1", "1.19.2", "1.19.2"),
    ("1.19.3", "1.19.3", "1.19.3"),
    ("1.19.4", "1.19.4", "1.19.4"),
    ("1.20", "1.20.1", "1.20.1"),
    ("1.20.2", "1.20.2", "1.20.2"),
    ("1.20.3", "1.20.4", "1.20.4"),
    ("1.20.5", "1.20.6", "1.20.6"),
    ("1.21", "1.21.1", "1.21.1"),
    ("1.21.2", "1.21.3", "1.21.3"),
    ("1.21.4", "1.21.4", "1.21.4"),
    ("1.21.5", "1.21.5", "1.21.5"),
    ("1.21.6", "1.21.8", "1.21.8"),
    ("1.21.9", "1.21.10", "1.21.10"),
    ("1.21.11", "1.21.11", "1.21.11"),
    ("26.1", "26.1.99", "26.1.2"),
    ("26.2", "26.2.99", "26.2"),
    ("26.3", "26.3.99", "26.3"),
    ("26.4", "26.4.99", "26.4.1"),
];

/// "1.21.4" -> [1, 21, 4]; None for snapshots and pre-releases.
fn numbers(v: &str) -> Option<Vec<u32>> {
    v.split('.').map(|p| p.parse().ok()).collect()
}

/// Which of the files of a build a loader needs (they differ in the names of the game's classes).
fn bundled_jar(mc: &str, loader: &str) -> Option<String> {
    let v = numbers(mc)?;
    let (_, _, build) = BUILDS.iter().find(|(from, to, _)| numbers(from).is_some_and(|f| f <= v) && numbers(to).is_some_and(|t| v <= t))?;
    let kind = match loader {
        "fabric" | "quilt" if v[..] >= [1, 14][..] => "",
        "forge" | "neoforge" if v[..] >= [26][..] => "",
        "forge" if v[..] <= [1, 20, 4][..] => "-forge",
        "forge" => "-moj",
        "neoforge" if v[..] >= [1, 20, 2][..] => "-moj",
        _ => return None,
    };
    Some(format!("resources/hud/{build}{kind}.jar"))
}

pub fn supported(mc: &str, loader: &str) -> bool {
    bundled_jar(mc, loader).is_some()
}

/// Versions in which the HUD brings its own borderless fullscreen (needs a Mixin hook).
pub fn has_borderless(mc: &str, loader: &str) -> bool {
    supported(mc, loader) && numbers(mc).is_some_and(|v| v[..] >= [1, 16][..])
}

pub async fn ensure(app: &AppHandle, http: &Client, profile_dir: &Path, mc: &str, loader: &str, enabled: bool, mode: &str) -> AppResult<()> {
    let target = profile_dir.join("mods").join(FILE);
    // Tell the mod which performance mode is active (Normal-only modules are locked in Light).
    let cfg = profile_dir.join("config");
    if std::fs::create_dir_all(&cfg).is_ok() {
        let _ = std::fs::write(cfg.join("viento-hud-launcher.json"), format!("{{\"mode\":\"{mode}\"}}\n"));
    }
    if !(enabled && supported(mc, loader)) {
        for p in [target.clone(), target.with_extension("jar.disabled")] {
            if p.is_file() {
                std::fs::remove_file(&p).map_err(|e| AppError::Storage(e.to_string()))?;
            }
        }
        return Ok(());
    }
    if target.with_extension("jar.disabled").is_file() {
        return Ok(()); // the player disabled it in the Mods page: respect that
    }
    let src = app
        .path()
        .resolve(bundled_jar(mc, loader).unwrap_or_default(), tauri::path::BaseDirectory::Resource)
        .map_err(|e| AppError::Other(e.to_string()))?;
    let bundled = std::fs::read(&src).map_err(|e| AppError::Storage(format!("bundled HUD mod missing: {e}")))?;
    let current = std::fs::read(&target).ok();
    if current.as_deref().map(download::sha1_hex) != Some(download::sha1_hex(&bundled)) {
        std::fs::create_dir_all(target.parent().unwrap()).map_err(|e| AppError::Storage(e.to_string()))?;
        std::fs::write(&target, &bundled).map_err(|e| AppError::Storage(e.to_string()))?;
    }
    if loader != "fabric" && loader != "quilt" {
        return Ok(());
    }
    // On Fabric and Quilt, Fabric API loads the texts and pictures of the mod.
    // Read from the jars, so a start without internet works (Quilt has its own edition of it).
    let has_api = std::fs::read_dir(profile_dir.join("mods"))
        .into_iter()
        .flatten()
        .filter_map(Result::ok)
        .map(|e| e.path())
        .filter(|p| p.extension().is_some_and(|x| x.eq_ignore_ascii_case("jar")))
        .any(|p| crate::conflicts::ids_of(&p).iter().any(|id| FABRIC_API.contains(&id.as_str())));
    if !has_api {
        modrinth::install(app, http, profile_dir, "mod", mc, loader, "fabric-api", None).await?;
    }
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn picks_the_right_build() {
        for (mc, loader, want) in [
            ("1.20", "fabric", "1.20.1"),
            ("1.20.1", "quilt", "1.20.1"),
            ("1.20.1", "forge", "1.20.1-forge"),
            ("1.20.4", "forge", "1.20.4-forge"),
            ("1.20.4", "neoforge", "1.20.4-moj"),
            ("1.20.6", "forge", "1.20.6-moj"),
            ("1.21", "neoforge", "1.21.1-moj"),
            ("1.21.7", "fabric", "1.21.8"),
            ("1.21.11", "fabric", "1.21.11"),
            ("26.1", "forge", "26.1.2"),
            ("26.4.1", "neoforge", "26.4.1"),
            ("1.16.4", "fabric", "1.16.5"),
            ("1.18", "forge", "1.18.1-forge"),
            ("1.8.9", "forge", "1.8.9-forge"),
            ("1.12.2", "forge", "1.12.2-forge"),
        ] {
            assert_eq!(bundled_jar(mc, loader), Some(format!("resources/hud/{want}.jar")), "{mc} {loader}");
        }
        for (mc, loader) in [
            ("1.21.4", "vanilla"),
            ("1.8.9", "fabric"),
            ("1.13.2", "forge"),
            ("1.20.1", "neoforge"),
            ("26.5", "fabric"),
            ("1.21.12", "fabric"),
            ("25w14a", "fabric"),
            ("1.21.6-pre1", "fabric"),
            ("", "fabric"),
        ] {
            assert_eq!(bundled_jar(mc, loader), None, "{mc} {loader}");
        }
    }

    #[test]
    fn every_build_is_bundled() {
        for (_, mc, _) in BUILDS {
            for loader in ["fabric", "forge", "neoforge"] {
                let Some(file) = bundled_jar(mc, loader) else { continue };
                let jar = Path::new(env!("CARGO_MANIFEST_DIR")).join(file);
                let size = jar.metadata().map(|m| m.len()).unwrap_or(0);
                assert!(size > 100_000, "{} missing or empty: run client-mod/release.ps1", jar.display());
                let ids = crate::conflicts::ids_of(&jar);
                assert!(ids.iter().any(|i| i.starts_with("viento")), "{}: no mod metadata, {ids:?}", jar.display());
            }
        }
    }
}
