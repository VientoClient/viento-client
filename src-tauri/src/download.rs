// Parallel downloader: skips files that already exist with the right SHA1,
// verifies every download, retries, and reports progress to the UI.

use crate::error::{AppError, AppResult};
use futures::{stream, StreamExt};
use reqwest::Client;
use serde::Serialize;
use sha1::{Digest, Sha1};
use std::path::{Path, PathBuf};
use std::sync::atomic::{AtomicU64, Ordering};
use std::sync::Arc;
use std::time::{Duration, Instant};
use tauri::{AppHandle, Emitter};

const PARALLEL: usize = 16;
const PARALLEL_LIMITED: usize = 3;
const RETRIES: usize = 3;
const MAX_RESERVE: u64 = 64 * 1024 * 1024;
const MAX_UNSIZED: u64 = 4 * 1024 * 1024 * 1024;

// ------------------------------------------------------------ speed limit
//
// Global token bucket shared by all downloads, so the launcher can stay below a
// user-chosen speed (e.g. while gaming, to keep ping low). 0 = unlimited.

static LIMIT_BPS: AtomicU64 = AtomicU64::new(0);

struct Bucket {
    last: Instant,
    tokens: f64,
}

static BUCKET: std::sync::LazyLock<tokio::sync::Mutex<Bucket>> =
    std::sync::LazyLock::new(|| tokio::sync::Mutex::new(Bucket { last: Instant::now(), tokens: 0.0 }));

/// Sets the global download limit in KB/s (0 = unlimited).
pub fn set_limit_kbps(kbps: u32) {
    LIMIT_BPS.store(kbps as u64 * 1024, Ordering::Relaxed);
}

fn limited() -> bool {
    LIMIT_BPS.load(Ordering::Relaxed) > 0
}

/// Waits until `n` bytes may be consumed under the current limit.
async fn throttle(n: usize) {
    let rate = LIMIT_BPS.load(Ordering::Relaxed) as f64;
    if rate <= 0.0 {
        return;
    }
    let wait = {
        let mut b = BUCKET.lock().await;
        let now = Instant::now();
        let elapsed = now.duration_since(b.last).as_secs_f64();
        b.last = now;
        // Allow at most a quarter second of burst.
        b.tokens = (b.tokens + elapsed * rate).min(rate * 0.25);
        b.tokens -= n as f64;
        if b.tokens < 0.0 { -b.tokens / rate } else { 0.0 }
    };
    if wait > 0.0 {
        tokio::time::sleep(Duration::from_secs_f64(wait)).await;
    }
}

#[derive(Clone)]
pub struct Job {
    pub url: String,
    pub path: PathBuf,
    pub sha1: Option<String>,
    pub size: Option<u64>,
}

#[derive(Serialize, Clone)]
pub struct Progress {
    pub stage: String,
    pub done: u64,
    pub total: u64,
}

pub fn emit(app: &AppHandle, stage: &str, done: u64, total: u64) {
    let _ = app.emit("install-progress", Progress { stage: stage.into(), done, total });
}

/// True for a single safe Windows file or folder name: no separators, no "..", no drive or
/// alternate data stream (":"), no device names, no names that Windows silently trims.
pub fn is_plain_name(name: &str) -> bool {
    if name.is_empty() || name.ends_with(['.', ' ']) {
        return false;
    }
    if name.chars().any(|c| c.is_control() || matches!(c, '/' | '\\' | ':' | '*' | '?' | '"' | '<' | '>' | '|')) {
        return false;
    }
    let stem = name.split('.').next().unwrap_or("").trim_end().to_ascii_uppercase();
    let numbered = |p: &str| {
        stem.strip_prefix(p).is_some_and(|n| {
            let mut c = n.chars();
            matches!((c.next(), c.next()), (Some('0'..='9' | '\u{b9}' | '\u{b2}' | '\u{b3}'), None))
        })
    };
    !(matches!(stem.as_str(), "CON" | "PRN" | "AUX" | "NUL" | "CONIN$" | "CONOUT$") || numbered("COM") || numbered("LPT"))
}

/// File names come from remote APIs: accept only a plain name inside the target folder.
pub fn plain_name(name: &str) -> AppResult<&str> {
    if is_plain_name(name) {
        Ok(name)
    } else {
        Err(AppError::Other(format!("unsafe file name: {name:?}")))
    }
}

pub fn sha1_hex(data: &[u8]) -> String {
    let mut h = Sha1::new();
    h.update(data);
    h.finalize().iter().map(|b| format!("{b:02x}")).collect()
}

/// Full hash check of existing files. Off for game starts: every file Viento downloads is hashed
/// when it arrives, so at start a present file with the right size is trusted (hashing 1+ GB of
/// assets on every start was slow). Installing a profile ("download only") turns it on = repair.
static DEEP_CHECK: std::sync::atomic::AtomicBool = std::sync::atomic::AtomicBool::new(false);

pub fn set_deep_check(on: bool) {
    DEEP_CHECK.store(on, Ordering::Relaxed);
}

/// True if the file exists and matches the expected size/hash.
fn is_valid(path: &Path, sha1: &Option<String>, size: Option<u64>) -> bool {
    let Ok(meta) = std::fs::metadata(path) else { return false };
    if let Some(sz) = size {
        if meta.len() != sz {
            return false;
        }
        if !DEEP_CHECK.load(Ordering::Relaxed) {
            return true;
        }
    }
    match sha1 {
        Some(expected) => std::fs::read(path).map(|d| &sha1_hex(&d) == expected).unwrap_or(false),
        None => true,
    }
}

/// Reads the body chunk by chunk so the speed limit applies while downloading.
async fn read_body(mut resp: reqwest::Response, size: Option<u64>) -> Result<Vec<u8>, String> {
    // Content-Length is only a hint from the server: never reserve more than 64 MiB on it.
    let cap = size.unwrap_or(0).max(resp.content_length().unwrap_or(0)).min(MAX_RESERVE);
    // Room above the announced size: a wrong size with the right hash is still accepted later.
    let limit = size.map(|s| s.saturating_mul(2).max(MAX_RESERVE)).unwrap_or(MAX_UNSIZED);
    let mut out = Vec::with_capacity(cap as usize);
    while let Some(chunk) = resp.chunk().await.map_err(|e| e.to_string())? {
        if out.len() as u64 + chunk.len() as u64 > limit {
            return Err("download is larger than expected".into());
        }
        throttle(chunk.len()).await;
        out.extend_from_slice(&chunk);
    }
    Ok(out)
}

/// True for a symlink, or (Windows) a directory junction/reparse point. Only directories are
/// judged by the reparse attribute: cloud drive files (OneDrive) are reparse points too.
pub fn is_link(path: &Path) -> bool {
    let Ok(meta) = std::fs::symlink_metadata(path) else { return false };
    if meta.file_type().is_symlink() {
        return true;
    }
    #[cfg(windows)]
    {
        use std::os::windows::fs::MetadataExt;
        if meta.is_dir() && meta.file_attributes() & 0x400 != 0 {
            return true;
        }
    }
    false
}

/// A temporary name no other download uses: a.json and a.jar must not share "a.part".
fn part_path(path: &Path) -> PathBuf {
    static NEXT: AtomicU64 = AtomicU64::new(0);
    let mut name = path.file_name().unwrap_or_default().to_os_string();
    name.push(format!(".{}.part", NEXT.fetch_add(1, Ordering::Relaxed)));
    path.with_file_name(name)
}

async fn fetch_one(http: &Client, job: &Job) -> AppResult<()> {
    if !job.url.get(..8).is_some_and(|p| p.eq_ignore_ascii_case("https://")) {
        return Err(AppError::Other(format!("refusing non-https download: {}", job.url)));
    }
    let mut last_err = String::new();
    for _ in 0..RETRIES {
        match http.get(&job.url).send().await.and_then(|r| r.error_for_status()) {
            Ok(resp) => match read_body(resp, job.size).await {
                Ok(bytes) => {
                    if let Some(expected) = &job.sha1 {
                        let got = sha1_hex(&bytes);
                        if &got != expected {
                            last_err = format!("sha1 mismatch for {}", job.url);
                            continue;
                        }
                    }
                    // Without a hash the size is the only sign of a cut or wrong answer.
                    if job.sha1.is_none() && job.size.is_some_and(|s| s != bytes.len() as u64) {
                        last_err = format!("size mismatch for {}", job.url);
                        continue;
                    }
                    if let Some(dir) = job.path.parent() {
                        tokio::fs::create_dir_all(dir).await.map_err(|e| AppError::Storage(e.to_string()))?;
                    }
                    let tmp = part_path(&job.path);
                    let mut saved = tokio::fs::write(&tmp, &bytes).await;
                    if saved.is_ok() {
                        saved = tokio::fs::rename(&tmp, &job.path).await;
                    }
                    if saved.is_err() {
                        let _ = tokio::fs::remove_file(&tmp).await;
                    }
                    return saved.map_err(|e| AppError::Storage(e.to_string()));
                }
                Err(e) => last_err = e,
            },
            Err(e) => last_err = e.to_string(),
        }
    }
    Err(AppError::Network(format!("{last_err} ({})", job.url)))
}

/// Downloads all jobs that are missing or corrupt. `stage` is shown in the UI.
pub async fn run(app: &AppHandle, http: &Client, stage: &str, jobs: Vec<Job>) -> AppResult<()> {
    let total = jobs.len() as u64;
    emit(app, stage, 0, total);

    // Check existing files off the async threads (hashing thousands of assets).
    let pending: Vec<Job> = tokio::task::spawn_blocking(move || {
        jobs.into_iter().filter(|j| !is_valid(&j.path, &j.sha1, j.size)).collect()
    })
    .await
    .map_err(|e| AppError::Other(e.to_string()))?;

    let done = Arc::new(AtomicU64::new(total - pending.len() as u64));
    emit(app, stage, done.load(Ordering::Relaxed), total);

    let results: Vec<AppResult<()>> = stream::iter(pending)
        .map(|job| {
            let done = done.clone();
            async move {
                let r = fetch_one(http, &job).await;
                let n = done.fetch_add(1, Ordering::Relaxed) + 1;
                if n % 20 == 0 || n == total {
                    emit(app, stage, n, total);
                }
                r
            }
        })
        .buffer_unordered(if limited() { PARALLEL_LIMITED } else { PARALLEL })
        .collect()
        .await;

    results.into_iter().collect::<AppResult<Vec<_>>>()?;
    emit(app, stage, total, total);
    Ok(())
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn part_names_never_collide() {
        let (a, b) = (part_path(Path::new("v/1.21.4.json")), part_path(Path::new("v/1.21.4.jar")));
        assert_ne!(a, b);
        assert_ne!(part_path(Path::new("v/1.21.4.jar")), b, "two downloads of one file");
        assert_eq!(a.parent(), Some(Path::new("v")));
        assert!(a.to_string_lossy().ends_with(".part"));
    }

    #[test]
    fn is_link_on_normal_paths() {
        let dir = std::env::temp_dir().join(format!("viento-islink-{}", std::process::id()));
        std::fs::create_dir_all(&dir).unwrap();
        let file = dir.join("a.txt");
        std::fs::write(&file, b"x").unwrap();
        assert!(!is_link(&dir));
        assert!(!is_link(&file));
        assert!(!is_link(&dir.join("missing")));
        let _ = std::fs::remove_dir_all(&dir);
    }
}
