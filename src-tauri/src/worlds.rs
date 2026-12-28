// World safety helpers: backups before changing a world, and datapack validation.

use crate::error::{AppError, AppResult};
use std::path::{Path, PathBuf};

/// Zips a whole world folder into <profile>/backups/<world>-<unix time>.zip.
/// session.lock is skipped (it is locked while the game runs).
pub fn backup_world(profile_dir: &Path, world: &str) -> AppResult<PathBuf> {
    let src = profile_dir.join("saves").join(world);
    let dir = profile_dir.join("backups");
    std::fs::create_dir_all(&dir).map_err(|e| AppError::Storage(e.to_string()))?;
    let dest = dir.join(format!("{world}-{}.zip", crate::profiles::now()));
    // Written under another name first: a half finished zip must never count as a backup.
    let part = dest.with_extension("zip.part");
    let done = write_zip(&src, &part).and_then(|_| std::fs::rename(&part, &dest).map_err(|e| AppError::Storage(e.to_string())));
    if let Err(e) = done {
        let _ = std::fs::remove_file(&part);
        return Err(e);
    }
    Ok(dest)
}

fn write_zip(src: &Path, dest: &Path) -> AppResult<()> {
    let file = std::fs::File::create(dest).map_err(|e| AppError::Storage(e.to_string()))?;
    let mut zw = zip::ZipWriter::new(file);
    let opts = zip::write::SimpleFileOptions::default().compression_method(zip::CompressionMethod::Deflated).large_file(true);

    fn walk(base: &Path, dir: &Path, zw: &mut zip::ZipWriter<std::fs::File>, opts: zip::write::SimpleFileOptions) -> AppResult<()> {
        for e in std::fs::read_dir(dir).map_err(|e| AppError::Storage(e.to_string()))?.filter_map(Result::ok) {
            let p = e.path();
            if crate::download::is_link(&p) {
                continue;
            }
            if p.is_dir() {
                walk(base, &p, zw, opts)?;
            } else if e.file_name() != "session.lock" {
                let rel = p.strip_prefix(base).unwrap().to_string_lossy().replace('\\', "/");
                zw.start_file(rel, opts).map_err(|e| AppError::Storage(e.to_string()))?;
                let mut data = std::fs::File::open(&p).map_err(|e| AppError::Storage(e.to_string()))?;
                std::io::copy(&mut data, zw).map_err(|e| AppError::Storage(e.to_string()))?;
            }
        }
        Ok(())
    }
    walk(src, src, &mut zw, opts)?;
    zw.finish().map_err(|e| AppError::Storage(e.to_string()))?;
    Ok(())
}

/// Backs up every world whose newest backup is older than `max_age` seconds (or missing).
/// Used before risky changes (experimental loader bridges). Returns the worlds backed up.
pub fn backup_stale(profile_dir: &Path, max_age: u64) -> AppResult<Vec<String>> {
    let Ok(rd) = std::fs::read_dir(profile_dir.join("saves")) else { return Ok(vec![]) };
    let now = crate::profiles::now();
    let backups: Vec<String> = std::fs::read_dir(profile_dir.join("backups"))
        .map(|r| r.filter_map(Result::ok).map(|e| e.file_name().to_string_lossy().into_owned()).collect())
        .unwrap_or_default();
    let mut done = vec![];
    for e in rd.filter_map(Result::ok).filter(|e| e.path().is_dir()) {
        let world = e.file_name().to_string_lossy().into_owned();
        let newest = backups
            .iter()
            .filter_map(|b| b.strip_prefix(&format!("{world}-"))?.strip_suffix(".zip")?.parse::<u64>().ok())
            .max()
            .unwrap_or(0);
        if now.saturating_sub(newest) > max_age {
            backup_world(profile_dir, &world)?;
            done.push(world);
        }
    }
    Ok(done)
}

/// A datapack zip must contain pack.mcmeta at its root.
pub fn is_valid_datapack(zip_path: &Path) -> bool {
    std::fs::File::open(zip_path)
        .ok()
        .and_then(|f| zip::ZipArchive::new(f).ok())
        .map(|mut z| z.by_name("pack.mcmeta").is_ok())
        .unwrap_or(false)
}

/// Moves the valid datapacks from a staging folder into `dest`, replacing same-named files only
/// now. Invalid files are deleted from staging. Returns the rejected names.
pub fn move_valid_datapacks(staged: &Path, dest: &Path, names: &[String]) -> AppResult<Vec<String>> {
    std::fs::create_dir_all(dest).map_err(|e| AppError::Storage(e.to_string()))?;
    let mut bad = vec![];
    for n in names {
        let src = staged.join(n);
        if !src.is_file() || !is_valid_datapack(&src) {
            let _ = std::fs::remove_file(&src);
            bad.push(n.clone());
            continue;
        }
        std::fs::rename(&src, dest.join(n)).map_err(|e| AppError::Storage(e.to_string()))?;
    }
    Ok(bad)
}

#[cfg(test)]
mod tests {
    use super::*;
    use std::io::Write;

    #[test]
    fn staged_move_keeps_existing_good_pack() {
        let root = std::env::temp_dir().join(format!("viento-stage-{}", crate::profiles::new_id()));
        let (staged, dest) = (root.join("stage"), root.join("dest"));
        std::fs::create_dir_all(&staged).unwrap();
        std::fs::create_dir_all(&dest).unwrap();
        std::fs::write(dest.join("a.zip"), b"old good").unwrap();
        std::fs::write(staged.join("a.zip"), b"not a zip").unwrap();
        let mut zw = zip::ZipWriter::new(std::fs::File::create(staged.join("b.zip")).unwrap());
        zw.start_file("pack.mcmeta", zip::write::SimpleFileOptions::default()).unwrap();
        zw.write_all(b"{}").unwrap();
        zw.finish().unwrap();

        let bad = move_valid_datapacks(&staged, &dest, &["a.zip".into(), "b.zip".into()]).unwrap();
        assert_eq!(bad, vec!["a.zip".to_string()]);
        assert_eq!(std::fs::read(dest.join("a.zip")).unwrap(), b"old good");
        assert!(dest.join("b.zip").exists() && !staged.join("b.zip").exists());
        let _ = std::fs::remove_dir_all(&root);
    }

    #[test]
    fn backup_and_validate() {
        let root = std::env::temp_dir().join(format!("viento-world-{}", crate::profiles::new_id()));
        let world = root.join("saves").join("W");
        std::fs::create_dir_all(world.join("datapacks")).unwrap();
        std::fs::write(world.join("level.dat"), b"x").unwrap();
        std::fs::write(world.join("session.lock"), b"lock").unwrap();

        let b = backup_world(&root, "W").unwrap();
        let mut z = zip::ZipArchive::new(std::fs::File::open(&b).unwrap()).unwrap();
        assert!(z.by_name("level.dat").is_ok());
        assert!(z.by_name("session.lock").is_err());

        // A failed backup leaves nothing that looks like a backup.
        let before = std::fs::read_dir(root.join("backups")).unwrap().count();
        assert!(backup_world(&root, "missing").is_err());
        assert_eq!(std::fs::read_dir(root.join("backups")).unwrap().count(), before);

        // valid pack
        let good = world.join("datapacks").join("good.zip");
        let mut zw = zip::ZipWriter::new(std::fs::File::create(&good).unwrap());
        zw.start_file("pack.mcmeta", zip::write::SimpleFileOptions::default()).unwrap();
        zw.write_all(b"{}").unwrap();
        zw.finish().unwrap();
        // invalid "pack" (e.g. a mod jar renamed)
        let bad = world.join("datapacks").join("bad.zip");
        let mut zw = zip::ZipWriter::new(std::fs::File::create(&bad).unwrap());
        zw.start_file("fabric.mod.json", zip::write::SimpleFileOptions::default()).unwrap();
        zw.finish().unwrap();

        let out = root.join("dp");
        let rejected = move_valid_datapacks(&world.join("datapacks"), &out, &["good.zip".into(), "bad.zip".into()]).unwrap();
        assert_eq!(rejected, vec!["bad.zip".to_string()]);
        assert!(out.join("good.zip").exists() && !good.exists() && !bad.exists());
        let _ = std::fs::remove_dir_all(&root);
    }
}
