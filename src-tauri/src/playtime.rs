// How long each profile was played: <profile>/.viento/playtime.json. Stays on this PC.

use serde::{Deserialize, Serialize};
use std::collections::HashMap;
use std::io::ErrorKind;
use std::path::{Path, PathBuf};
use std::sync::{Mutex, MutexGuard};
use std::time::{Duration, SystemTime, UNIX_EPOCH};

#[derive(Serialize, Deserialize, Default, Clone, Debug, PartialEq)]
#[serde(default)]
pub struct Playtime {
    /// seconds
    pub total: u64,
    pub sessions: u64,
}

/// Longer than this in one go is a wrong clock or a leftover marker, not a game.
const LONGEST: u64 = 48 * 3600;

/// Running games per profile started by this Viento (the same profile can run twice).
/// Also held while playtime.json is written.
static RUNNING: Mutex<Option<HashMap<PathBuf, u32>>> = Mutex::new(None);

fn running() -> MutexGuard<'static, Option<HashMap<PathBuf, u32>>> {
    RUNNING.lock().unwrap_or_else(|e| e.into_inner())
}

fn file(dir: &Path) -> PathBuf {
    dir.join(".viento").join("playtime.json")
}

/// There while a game of the profile runs; holds its start time. Only read when Viento was closed
/// before the game: otherwise the time comes from a clock that cannot jump.
fn marker(dir: &Path) -> PathBuf {
    dir.join(".viento").join("session")
}

fn epoch(t: SystemTime) -> u64 {
    t.duration_since(UNIX_EPOCH).map(|d| d.as_secs()).unwrap_or(0)
}

pub fn read(dir: &Path) -> Playtime {
    std::fs::read(file(dir)).ok().and_then(|b| serde_json::from_slice(&b).ok()).unwrap_or_default()
}

/// Before the game starts (it replaces its log): counts a game that ended while Viento was closed,
/// up to the last line of that log.
pub fn recover(dir: &Path) {
    let run = running();
    if run.as_ref().is_some_and(|r| r.contains_key(dir)) {
        return; // the marker belongs to a game that still runs
    }
    let start = std::fs::read_to_string(marker(dir)).ok().and_then(|s| s.trim().parse::<u64>().ok());
    let _ = std::fs::remove_file(marker(dir));
    let end = std::fs::metadata(dir.join("logs").join("latest.log")).and_then(|m| m.modified());
    if let (Some(start), Ok(end)) = (start, end) {
        add(dir, epoch(end).saturating_sub(start));
    }
}

/// The game was started.
pub fn begin(dir: &Path) {
    let mut run = running();
    let n = run.get_or_insert_with(HashMap::new).entry(dir.to_path_buf()).or_insert(0);
    *n += 1;
    if *n == 1 {
        let _ = std::fs::create_dir_all(dir.join(".viento"));
        let _ = std::fs::write(marker(dir), epoch(SystemTime::now()).to_string());
    }
}

/// The game exited after `played`.
pub fn end(dir: &Path, played: Duration) {
    let mut run = running();
    if let Some(r) = run.as_mut() {
        let left = r.get(dir).map_or(0, |n| n.saturating_sub(1));
        if left == 0 {
            r.remove(dir);
            let _ = std::fs::remove_file(marker(dir));
        } else {
            r.insert(dir.to_path_buf(), left);
        }
    }
    add(dir, played.as_secs());
}

/// Call with RUNNING locked.
fn add(dir: &Path, secs: u64) {
    if secs == 0 || secs > LONGEST {
        return;
    }
    // A file that is there but cannot be read now (virus scanner) must not start again at zero.
    let mut old = std::fs::read(file(dir));
    for _ in 0..5 {
        match &old {
            Err(e) if e.kind() != ErrorKind::NotFound => std::thread::sleep(Duration::from_millis(100)),
            _ => break,
        }
        old = std::fs::read(file(dir));
    }
    let mut p: Playtime = match old {
        Ok(b) => serde_json::from_slice(&b).unwrap_or_default(),
        Err(e) if e.kind() == ErrorKind::NotFound => Playtime::default(),
        Err(_) => return,
    };
    p.total += secs;
    p.sessions += 1;
    let _ = std::fs::create_dir_all(dir.join(".viento"));
    let tmp = file(dir).with_extension("tmp");
    if std::fs::write(&tmp, serde_json::to_vec(&p).unwrap_or_default()).is_ok() {
        let _ = std::fs::rename(&tmp, file(dir));
    }
}

/// A copied profile starts at zero.
pub fn reset(dir: &Path) {
    let _ = std::fs::remove_file(file(dir));
    let _ = std::fs::remove_file(marker(dir));
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn counts_games() {
        let dir = std::env::temp_dir().join(format!("viento-playtime-{}", crate::profiles::new_id()));
        let secs = Duration::from_secs;
        recover(&dir); // nothing there
        begin(&dir);
        assert!(marker(&dir).is_file());
        end(&dir, secs(90));
        assert!(!marker(&dir).is_file());
        assert_eq!(read(&dir), Playtime { total: 90, sessions: 1 });
        // The same profile twice at once: both count, the marker stays until the last one ends.
        begin(&dir);
        recover(&dir);
        begin(&dir);
        end(&dir, secs(10));
        assert!(marker(&dir).is_file());
        end(&dir, secs(100));
        assert!(!marker(&dir).is_file());
        assert_eq!(read(&dir), Playtime { total: 200, sessions: 3 });
        end(&dir, secs(LONGEST + 1));
        assert_eq!(read(&dir).total, 200);
        // Viento was closed while the game ran: counted at the next start, up to the end of the log.
        std::fs::write(marker(&dir), (epoch(SystemTime::now()) - 600).to_string()).unwrap();
        std::fs::create_dir_all(dir.join("logs")).unwrap();
        std::fs::write(dir.join("logs/latest.log"), "x").unwrap();
        recover(&dir);
        recover(&dir);
        let p = read(&dir);
        assert!(p.sessions == 4 && (799..=810).contains(&p.total), "{p:?}");
        reset(&dir);
        assert_eq!(read(&dir), Playtime::default());
        let _ = std::fs::remove_dir_all(&dir);
    }
}
