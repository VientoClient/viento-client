// Online Emotes 2.1.2 for Forge says it supports 1.18.2, but it was compiled for 1.19: it brings a copy of
// a network library the game already has, and calls three classes and one method by their 1.19 names.
// This corrects the player's own downloaded copy (nothing changed is distributed). Tested in the game 2026-12-29.

use std::io::{Error, Read, Result, Write};
use std::path::Path;

const NAMES: &[(&str, &str)] = &[
    ("ClientPlayerNetworkEvent$LoggingIn", "ClientPlayerNetworkEvent$LoggedInEvent"),
    ("ClientPlayerNetworkEvent$LoggingOut", "ClientPlayerNetworkEvent$LoggedOutEvent"),
    ("client/ConfigScreenHandler$ConfigScreenFactory", "client/ConfigGuiHandler$ConfigGuiFactory"),
    ("client/ConfigScreenHandler", "client/ConfigGuiHandler"),
    ("m_20148_", "m_142081_"), // Entity.getUUID
];
const NESTED: &str = "META-INF/jarjar/metadata.json";

fn bad(m: &str) -> Error {
    Error::other(m.to_string())
}

/// The class with the names in its constant pool replaced, and how many were.
fn rename(class: &[u8]) -> Result<(Vec<u8>, usize)> {
    let short = || bad("damaged class file");
    let u16_at = |i: usize| class.get(i..i + 2).map(|b| u16::from_be_bytes([b[0], b[1]]) as usize).ok_or_else(short);
    let count = u16_at(8)?;
    let mut out = class[..10].to_vec();
    let (mut at, mut entry, mut changed) = (10, 1, 0);
    while entry < count {
        let tag = *class.get(at).ok_or_else(short)?;
        let size = match tag {
            1 => 3 + u16_at(at + 1)?,
            3 | 4 | 9 | 10 | 11 | 12 | 17 | 18 => 5,
            5 | 6 => 9,
            7 | 8 | 16 | 19 | 20 => 3,
            15 => 4,
            _ => return Err(short()),
        };
        let raw = class.get(at..at + size).ok_or_else(short)?;
        match std::str::from_utf8(&raw[raw.len().min(3)..]) {
            Ok(text) if tag == 1 && NAMES.iter().any(|(from, _)| text.contains(from)) => {
                let new = NAMES.iter().fold(text.to_string(), |t, (from, to)| t.replace(from, to));
                out.push(1);
                out.extend(u16::try_from(new.len()).map_err(|_| short())?.to_be_bytes());
                out.extend(new.as_bytes());
                changed += 1;
            }
            _ => out.extend(raw),
        }
        at += size;
        entry += if matches!(tag, 5 | 6) { 2 } else { 1 }; // long and double take two places
    }
    out.extend(&class[at..]);
    Ok((out, changed))
}

/// Corrects the jar once; a corrected one, or a version without the nested library, stays as it is.
pub fn online_emotes_1_18_2(jar: &Path) -> Result<()> {
    let mut zip = zip::ZipArchive::new(std::fs::File::open(jar)?)?;
    if zip.by_name(NESTED).is_err() {
        return Ok(());
    }
    let tmp = jar.with_extension("viento-tmp");
    let mut out = zip::ZipWriter::new(std::fs::File::create(&tmp)?);
    let opts = zip::write::SimpleFileOptions::default().compression_method(zip::CompressionMethod::Deflated);
    let mut changed = 0;
    for i in 0..zip.len() {
        let mut e = zip.by_index(i)?;
        let name = e.name().to_string();
        if e.is_dir() || name.starts_with("META-INF/jarjar/") || name.starts_with("META-INF/jars/") {
            continue;
        }
        let mut bytes = Vec::new();
        e.read_to_end(&mut bytes)?;
        if name.contains("/online_emotes/") && name.ends_with(".class") {
            let (new, n) = rename(&bytes)?;
            bytes = new;
            changed += n;
        }
        out.start_file(name, opts)?;
        out.write_all(&bytes)?;
    }
    out.finish()?.sync_all()?;
    drop(zip);
    if changed == 0 {
        let _ = std::fs::remove_file(&tmp);
        return Err(bad("another Online Emotes build than expected"));
    }
    std::fs::rename(&tmp, jar)
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn renames_and_drops_the_nested_library_once() {
        let mut class = vec![0xCA, 0xFE, 0xBA, 0xBE, 0, 0, 0, 61, 0, 5, 5, 0, 0, 0, 0, 0, 0, 0, 9, 1, 0, 8];
        class.extend(b"m_20148_");
        class.extend([7, 0, 3, 0xAA]);
        let dir = std::env::temp_dir().join(format!("viento-oe-{}", crate::profiles::new_id()));
        std::fs::create_dir_all(&dir).unwrap();
        let jar = dir.join("a.jar");
        let mut z = zip::ZipWriter::new(std::fs::File::create(&jar).unwrap());
        let o = zip::write::SimpleFileOptions::default();
        for (n, b) in [(NESTED, &b"{}"[..]), ("META-INF/jars/x.jar", b"x"), ("a/online_emotes/B.class", &class), ("icon.png", b"p")] {
            z.start_file(n, o).unwrap();
            z.write_all(b).unwrap();
        }
        z.finish().unwrap();
        online_emotes_1_18_2(&jar).unwrap();
        let first = std::fs::read(&jar).unwrap();
        online_emotes_1_18_2(&jar).unwrap();
        assert_eq!(first, std::fs::read(&jar).unwrap());
        let mut zip = zip::ZipArchive::new(std::fs::File::open(&jar).unwrap()).unwrap();
        assert_eq!(zip.len(), 2);
        let mut b = Vec::new();
        zip.by_name("a/online_emotes/B.class").unwrap().read_to_end(&mut b).unwrap();
        assert_eq!(&b[19..], &[&[1, 0, 9][..], b"m_142081_", &[7, 0, 3, 0xAA]].concat()[..]);
        assert!(rename(&class[..20]).is_err());
        drop(zip);
        let _ = std::fs::remove_dir_all(&dir);
    }
}
