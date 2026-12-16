// Official skin/cape management through Minecraft Services (signed-in, game-owning accounts only).

use crate::error::{AppError, AppResult};
use reqwest::Client;
use serde::{Deserialize, Serialize};
use std::path::Path;

const API: &str = "https://api.minecraftservices.com/minecraft/profile";

#[derive(Serialize, Deserialize, Clone)]
pub struct Skin {
    pub id: String,
    pub state: String,
    pub url: String,
    #[serde(default)]
    pub variant: Option<String>,
}

#[derive(Serialize, Deserialize, Clone)]
pub struct Cape {
    pub id: String,
    pub state: String,
    pub url: String,
    #[serde(default)]
    pub alias: Option<String>,
}

#[derive(Serialize, Deserialize)]
pub struct Profile {
    pub id: String,
    pub name: String,
    #[serde(default)]
    pub skins: Vec<Skin>,
    #[serde(default)]
    pub capes: Vec<Cape>,
}

async fn parse(r: reqwest::Response) -> AppResult<Profile> {
    let status = r.status();
    if status.as_u16() == 401 || status.as_u16() == 403 {
        return Err(AppError::AppNotApproved);
    }
    if !status.is_success() {
        let body = r.text().await.unwrap_or_default();
        return Err(AppError::Other(format!("skin request failed ({status}): {}", body.chars().take(200).collect::<String>())));
    }
    Ok(r.json().await?)
}

pub async fn profile(http: &Client, token: &str) -> AppResult<Profile> {
    parse(http.get(API).bearer_auth(token).send().await?).await
}

/// Uploads a 64x64 (or legacy 64x32) PNG. variant: "classic" | "slim".
pub async fn upload(http: &Client, token: &str, png: &Path, variant: &str) -> AppResult<Profile> {
    let bytes = std::fs::read(png).map_err(|e| AppError::Storage(e.to_string()))?;
    if bytes.len() > 512 * 1024 || !bytes.starts_with(&[0x89, b'P', b'N', b'G']) {
        return Err(AppError::Other("choose a PNG skin file (64x64)".into()));
    }
    let part = reqwest::multipart::Part::bytes(bytes).file_name("skin.png").mime_str("image/png").map_err(|e| AppError::Other(e.to_string()))?;
    let form = reqwest::multipart::Form::new().text("variant", variant.to_string()).part("file", part);
    parse(http.post(format!("{API}/skins")).bearer_auth(token).multipart(form).send().await?).await
}

pub async fn reset(http: &Client, token: &str) -> AppResult<Profile> {
    parse(http.delete(format!("{API}/skins/active")).bearer_auth(token).send().await?).await
}

pub async fn set_cape(http: &Client, token: &str, cape_id: Option<&str>) -> AppResult<Profile> {
    let r = match cape_id {
        Some(id) => http.put(format!("{API}/capes/active")).bearer_auth(token).json(&serde_json::json!({ "capeId": id })).send().await?,
        None => http.delete(format!("{API}/capes/active")).bearer_auth(token).send().await?,
    };
    parse(r).await
}

// ------------------------------------------------------------ lookup by name (Mojang / Ely.by / TLauncher)

use base64::Engine;

#[derive(Serialize, Clone)]
pub struct Found {
    pub source: String,
    pub name: String,
    pub variant: String,
    /// data:image/png;base64,...
    pub skin: String,
    pub cape: Option<String>,
}

pub fn valid_name(name: &str) -> bool {
    (1..=32).contains(&name.len()) && name.chars().all(|c| c.is_ascii_alphanumeric() || c == '_' || c == '-')
}

fn allowed_host(url: &reqwest::Url) -> bool {
    let h = url.host_str().unwrap_or("");
    h == "textures.minecraft.net" || h == "ely.by" || h.ends_with(".ely.by") || h == "tlauncher.org" || h.ends_with(".tlauncher.org")
}

async fn png(http: &Client, url: &str) -> AppResult<Vec<u8>> {
    let u = reqwest::Url::parse(url).map_err(|e| AppError::Other(e.to_string()))?;
    if !allowed_host(&u) {
        return Err(AppError::Other("texture host not allowed".into()));
    }
    let bytes = http.get(u).send().await?.error_for_status()?.bytes().await?;
    if bytes.len() > 1024 * 1024 || !bytes.starts_with(&[0x89, b'P', b'N', b'G']) {
        return Err(AppError::Other("not a PNG texture".into()));
    }
    Ok(bytes.to_vec())
}

fn data_url(bytes: &[u8]) -> String {
    format!("data:image/png;base64,{}", base64::engine::general_purpose::STANDARD.encode(bytes))
}

/// Textures JSON in the Mojang/Ely.by form: {"SKIN":{"url":..,"metadata":{"model":"slim"}},"CAPE":{"url":..}}
fn parse_textures(v: &serde_json::Value) -> Option<(String, String, Option<String>)> {
    let skin = v.get("SKIN")?;
    let url = skin.get("url")?.as_str()?.to_string();
    let slim = skin.pointer("/metadata/model").and_then(|m| m.as_str()) == Some("slim");
    let cape = v.pointer("/CAPE/url").and_then(|c| c.as_str()).map(String::from);
    Some((url, if slim { "slim" } else { "classic" }.into(), cape))
}

async fn textures_of(http: &Client, name: &str, source: &str) -> AppResult<Option<(String, String, Option<String>)>> {
    match source {
        "mojang" => {
            let r = http.get(format!("https://api.mojang.com/users/profiles/minecraft/{name}")).send().await?;
            if !r.status().is_success() || r.status().as_u16() == 204 {
                return Ok(None);
            }
            let id: serde_json::Value = r.json().await?;
            let Some(id) = id.get("id").and_then(|i| i.as_str()) else { return Ok(None) };
            let p: serde_json::Value = http.get(format!("https://sessionserver.mojang.com/session/minecraft/profile/{id}")).send().await?.error_for_status()?.json().await?;
            let Some(value) = p.get("properties").and_then(|a| a.as_array()).and_then(|a| a.iter().find(|x| x.get("name").and_then(|n| n.as_str()) == Some("textures"))).and_then(|x| x.get("value")).and_then(|v| v.as_str()) else {
                return Ok(None);
            };
            let raw = base64::engine::general_purpose::STANDARD.decode(value).map_err(|e| AppError::Other(e.to_string()))?;
            let t: serde_json::Value = serde_json::from_slice(&raw)?;
            Ok(t.get("textures").and_then(parse_textures))
        }
        "elyby" | "tlauncher" => {
            let url = if source == "elyby" {
                format!("https://skinsystem.ely.by/textures/{name}")
            } else {
                format!("https://auth.tlauncher.org/skin/profile/texture/login/{name}")
            };
            let r = http.get(url).send().await?;
            if !r.status().is_success() || r.status().as_u16() == 204 {
                return Ok(None);
            }
            let text = r.text().await?;
            if text.trim().is_empty() {
                return Ok(None);
            }
            let v: serde_json::Value = serde_json::from_str(&text)?;
            Ok(parse_textures(&v))
        }
        _ => Err(AppError::Other("unknown skin source".into())),
    }
}

/// Finds a player's skin by name on one source. Ok(None) = that source has no skin for the name.
pub async fn lookup(http: &Client, name: &str, source: &str) -> AppResult<Option<(Found, Vec<u8>)>> {
    if !valid_name(name) {
        return Err(AppError::Other("invalid player name".into()));
    }
    let Some((url, variant, cape_url)) = textures_of(http, name, source).await? else { return Ok(None) };
    let bytes = png(http, &url).await?;
    let cape = match cape_url {
        Some(c) => png(http, &c).await.ok().map(|b| data_url(&b)),
        None => None,
    };
    Ok(Some((Found { source: source.into(), name: name.into(), variant, skin: data_url(&bytes), cape }, bytes)))
}

// ------------------------------------------------------------ backups of the account's own skin

#[derive(Serialize)]
pub struct Backup {
    pub file: String,
    pub path: String,
    pub variant: String,
    pub time: u64,
    pub skin: String,
}

fn backup_dir(root: &Path) -> std::path::PathBuf {
    root.join("skins").join("backup")
}

/// Saves the account's current skin before it is replaced, so nobody loses a skin.
/// Skips the save when the newest backup is the same picture. Keeps the newest 40.
pub async fn backup_current(http: &Client, token: &str, root: &Path) -> AppResult<()> {
    let p = profile(http, token).await?;
    let Some(active) = p.skins.iter().find(|s| s.state == "ACTIVE") else { return Ok(()) };
    let bytes = png(http, &active.url).await?;
    let dir = backup_dir(root);
    std::fs::create_dir_all(&dir).map_err(|e| AppError::Storage(e.to_string()))?;
    let mut list = list_files(&dir);
    if let Some(last) = list.last() {
        if std::fs::read(last).ok().as_deref() == Some(&bytes[..]) {
            return Ok(());
        }
    }
    let variant = if active.variant.as_deref().map(|v| v.eq_ignore_ascii_case("slim")).unwrap_or(false) { "slim" } else { "classic" };
    let time = std::time::SystemTime::now().duration_since(std::time::UNIX_EPOCH).map(|d| d.as_secs()).unwrap_or(0);
    let file = dir.join(format!("{time}-{variant}.png"));
    std::fs::write(&file, &bytes).map_err(|e| AppError::Storage(e.to_string()))?;
    list.push(file);
    while list.len() > 40 {
        let _ = std::fs::remove_file(list.remove(0));
    }
    Ok(())
}

fn list_files(dir: &Path) -> Vec<std::path::PathBuf> {
    let mut v: Vec<_> = std::fs::read_dir(dir)
        .map(|r| r.flatten().map(|e| e.path()).filter(|p| p.extension().map(|e| e == "png").unwrap_or(false)).collect())
        .unwrap_or_default();
    v.sort();
    v
}

pub fn backups(root: &Path) -> Vec<Backup> {
    let mut out = vec![];
    for p in list_files(&backup_dir(root)).into_iter().rev() {
        let file = p.file_name().map(|f| f.to_string_lossy().into_owned()).unwrap_or_default();
        let stem = file.trim_end_matches(".png");
        let (time, variant) = stem.split_once('-').unwrap_or((stem, "classic"));
        let Ok(bytes) = std::fs::read(&p) else { continue };
        out.push(Backup {
            file: file.clone(),
            path: p.to_string_lossy().into_owned(),
            variant: if variant == "slim" { "slim".into() } else { "classic".into() },
            time: time.parse().unwrap_or(0),
            skin: data_url(&bytes),
        });
    }
    out
}

pub fn delete_backup(root: &Path, file: &str) -> AppResult<()> {
    if file.contains(['/', '\\']) || file.contains("..") || !file.ends_with(".png") {
        return Err(AppError::Other("invalid file".into()));
    }
    std::fs::remove_file(backup_dir(root).join(file)).map_err(|e| AppError::Storage(e.to_string()))
}

// ------------------------------------------------------------ per-player skin source (in game, CustomSkinLoader)

#[derive(Serialize, Deserialize, Clone)]
pub struct Override {
    pub name: String,
    /// mojang | elyby | tlauncher
    pub source: String,
}

fn overrides_file(root: &Path) -> std::path::PathBuf {
    root.join("skins").join("overrides.json")
}

pub fn overrides(root: &Path) -> Vec<Override> {
    std::fs::read_to_string(overrides_file(root)).ok().and_then(|s| serde_json::from_str(&s).ok()).unwrap_or_default()
}

pub fn set_overrides(root: &Path, list: &[Override]) -> AppResult<Vec<Override>> {
    let mut clean: Vec<Override> = vec![];
    for o in list {
        let name = o.name.trim().to_string();
        if !valid_name(&name) || !["mojang", "elyby", "tlauncher"].contains(&o.source.as_str()) {
            return Err(AppError::Other(format!("invalid entry: {name}")));
        }
        clean.retain(|c| !c.name.eq_ignore_ascii_case(&name));
        clean.push(Override { name, source: o.source.clone() });
    }
    let f = overrides_file(root);
    std::fs::create_dir_all(f.parent().unwrap()).map_err(|e| AppError::Storage(e.to_string()))?;
    std::fs::write(&f, serde_json::to_string_pretty(&clean)?).map_err(|e| AppError::Storage(e.to_string()))?;
    Ok(clean)
}

/// Writes the chosen players' skins into the profile for CustomSkinLoader: an extra "Viento" source
/// (local folder, checked before all others) holding only those players. Everyone else keeps the
/// normal order (Mojang, Ely.by, TLauncher...). A failed download keeps the old file.
pub async fn write_overrides(http: &Client, profile_dir: &Path, list: &[Override]) {
    let csl = profile_dir.join("CustomSkinLoader");
    let skins = csl.join("VientoSkins").join("skins");
    let _ = std::fs::create_dir_all(&skins);
    let extra = csl.join("ExtraList");
    if std::fs::create_dir_all(&extra).is_ok() {
        let entry = serde_json::json!({
            "name": "Viento", "type": "Legacy", "checkPNG": false, "model": "auto",
            "skin": "VientoSkins/skins/{USERNAME}.png"
        });
        let _ = std::fs::write(extra.join("Viento.json"), entry.to_string());
    }
    // remove players that are no longer in the list
    for p in list_files(&skins) {
        let stem = p.file_stem().map(|s| s.to_string_lossy().to_lowercase()).unwrap_or_default();
        if !list.iter().any(|o| o.name.to_lowercase() == stem) {
            let _ = std::fs::remove_file(p);
        }
    }
    for o in list {
        match lookup(http, &o.name, &o.source).await {
            Ok(Some((_, bytes))) => {
                let _ = std::fs::write(skins.join(format!("{}.png", o.name)), bytes);
            }
            Ok(None) => eprintln!("skin override: {} has no skin on {}", o.name, o.source),
            Err(e) => eprintln!("skin override {}: {e:?}", o.name),
        }
    }
}
