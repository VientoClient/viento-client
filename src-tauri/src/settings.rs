// Launcher settings (settings.json in the app config dir).

use crate::error::{AppError, AppResult};
use serde::{Deserialize, Serialize};
use std::path::{Path, PathBuf};

#[derive(Serialize, Deserialize, Clone)]
#[serde(default)]
pub struct Settings {
    /// Where versions, libraries, assets, Java runtimes and instances live.
    /// None = default (see `default_data_dir`).
    pub data_dir: Option<String>,
    pub ram_mb: u32,
    pub extra_jvm_args: String,
    /// Download speed limit in KB/s (0 = unlimited).
    pub download_limit_kbps: u32,
    /// "light" | "normal"; None until the player picks one on first start.
    pub performance_mode: Option<String>,
    /// Add the Viento HUD mod to compatible profiles.
    pub viento_hud: bool,
    /// Discord Rich Presence ("Playing 1.21.4 Fabric").
    pub discord_rpc: bool,
    /// Emotecraft + Online Emotes (relay server of the Emotecraft team).
    pub emotes: bool,
    /// Cosmetica (free capes/cosmetics, third-party servers) on Fabric/Quilt profiles.
    pub cosmetics: bool,
    /// CustomSkinLoader: show Ely.by / TLauncher skins of players without a Mojang skin.
    pub skins: bool,
    /// Same game settings (FOV, render distance, keys...) and HUD layout in every profile.
    pub shared_options: bool,
    /// Smart optimization: core optimization mods + mods/options for the PC's weak areas.
    pub optimization: bool,
    /// Last hardware scan (read locally, never sent anywhere).
    pub hardware: Option<crate::hardware::Hardware>,
    /// Weak areas, from the scan or chosen by the player.
    pub hw_categories: Option<crate::hardware::Categories>,
}

impl Default for Settings {
    fn default() -> Self {
        Settings {
            data_dir: None,
            ram_mb: 4096,
            extra_jvm_args: String::new(),
            download_limit_kbps: 0,
            performance_mode: None,
            viento_hud: true,
            discord_rpc: true,
            emotes: true,
            cosmetics: false,
            skins: true,
            shared_options: true,
            optimization: true,
            hardware: None,
            hw_categories: None,
        }
    }
}

pub fn is_ascii_path(p: &Path) -> bool {
    p.to_string_lossy().is_ascii()
}

/// Java and some mods break on non-ASCII paths (e.g. a Turkish user name),
/// so the default falls back to an ASCII folder when the app data dir is not ASCII.
pub fn default_data_dir(app_data: &Path) -> PathBuf {
    let p = app_data.join("data");
    if is_ascii_path(&p) {
        p
    } else {
        PathBuf::from(r"C:\VientoData")
    }
}

pub fn resolve_data_dir(s: &Settings, app_data: &Path) -> PathBuf {
    match s.data_dir.as_deref().map(str::trim) {
        Some(d) if !d.is_empty() => PathBuf::from(d),
        _ => default_data_dir(app_data),
    }
}

pub fn load(path: &Path) -> Settings {
    read_json(path).unwrap_or_default()
}

/// Reads a JSON file of the launcher. A missing file gives the default value. A damaged file is
/// moved to `<name>.damaged-<time>` first, so the next save cannot destroy what was in it.
/// Err = the file exists but cannot be read (e.g. locked): callers must not overwrite it
/// (`check_writable` refuses it until the next start).
pub fn read_json<T: serde::de::DeserializeOwned + Default>(path: &Path) -> AppResult<T> {
    let result = read_or_set_aside(path);
    if result.is_err() {
        UNREADABLE.lock().unwrap_or_else(|e| e.into_inner()).push(path.to_path_buf());
    }
    result
}

/// Files that exist but could not be read: what is in memory is the default, not their content.
static UNREADABLE: std::sync::Mutex<Vec<PathBuf>> = std::sync::Mutex::new(Vec::new());

/// Settings and accounts are read once at start, so saving after a failed read would lose them.
pub fn check_writable(path: &Path) -> AppResult<()> {
    if UNREADABLE.lock().unwrap_or_else(|e| e.into_inner()).iter().any(|p| p == path) {
        return Err(AppError::Storage(format!("{} could not be read at start, so it was not overwritten. Restart Viento.", path.display())));
    }
    Ok(())
}

fn read_or_set_aside<T: serde::de::DeserializeOwned + Default>(path: &Path) -> AppResult<T> {
    let mut tries = 0;
    let text = loop {
        match std::fs::read(path) {
            Ok(b) => break b,
            Err(e) if e.kind() == std::io::ErrorKind::NotFound => return Ok(T::default()),
            Err(e) if tries >= 5 => return Err(AppError::Storage(format!("{}: {e}", path.display()))),
            Err(_) => {
                tries += 1;
                std::thread::sleep(std::time::Duration::from_millis(40));
            }
        }
    };
    if let Ok(v) = serde_json::from_slice(&text) {
        return Ok(v);
    }
    let mut name = path.file_name().unwrap_or_default().to_os_string();
    name.push(format!(".damaged-{}", crate::profiles::now()));
    std::fs::rename(path, path.with_file_name(name)).map_err(|e| AppError::Storage(e.to_string()))?;
    Ok(T::default())
}

pub fn save(path: &Path, s: &Settings) -> AppResult<()> {
    check_writable(path)?;
    if let Some(dir) = path.parent() {
        std::fs::create_dir_all(dir).map_err(|e| AppError::Storage(e.to_string()))?;
    }
    let data = serde_json::to_string_pretty(s).map_err(|e| AppError::Storage(e.to_string()))?;
    // Never leave a half written file behind.
    let tmp = path.with_extension("json.tmp");
    std::fs::write(&tmp, data).map_err(|e| AppError::Storage(e.to_string()))?;
    std::fs::rename(&tmp, path).map_err(|e| AppError::Storage(e.to_string()))
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn unreadable_files_are_not_overwritten() {
        let root = std::env::temp_dir().join(format!("viento-settings-{}", std::process::id()));
        let _ = std::fs::remove_dir_all(&root);
        std::fs::create_dir_all(&root).unwrap();

        // Missing: defaults, and saving works.
        let ok = root.join("settings.json");
        let mut s = load(&ok);
        s.ram_mb = 6144;
        save(&ok, &s).unwrap();
        assert_eq!(load(&ok).ram_mb, 6144);

        // Locked by another program (no sharing): never replaced, also after the lock is gone.
        #[cfg(windows)]
        for name in ["settings.json", "accounts.json"] {
            use std::os::windows::fs::OpenOptionsExt;
            let p = root.join("locked").join(name);
            std::fs::create_dir_all(p.parent().unwrap()).unwrap();
            std::fs::write(&p, "{\"ram_mb\": 8192}").unwrap();
            let lock = std::fs::OpenOptions::new().read(true).share_mode(0).open(&p).unwrap();
            if name == "settings.json" {
                let s = load(&p);
                drop(lock);
                assert!(save(&p, &s).is_err());
            } else {
                let s = crate::accounts::load(&p);
                drop(lock);
                assert!(crate::accounts::save(&p, &s).is_err());
            }
            assert_eq!(std::fs::read_to_string(&p).unwrap(), "{\"ram_mb\": 8192}");
        }
        let _ = std::fs::remove_dir_all(&root);
    }
}
