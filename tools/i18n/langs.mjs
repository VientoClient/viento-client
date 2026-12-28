// Keeps the language files in order. English and Turkish are the sources; the rest is translated from English.
//   node tools/i18n/langs.mjs          makes the English variants and copies the HUD texts where they are needed
//                                      (regional codes, client-mod-legacy), then checks every file
//   node tools/i18n/langs.mjs todo     prints the texts that are missing per language (for a translator)
import fs from "node:fs";
import path from "node:path";

const root = path.resolve(import.meta.dirname, "../..");
const APP = path.join(root, "src/i18n/langs");
const HUD = path.join(root, "client-mod/src/main/resources/assets/viento-hud/lang");
const LEGACY = path.join(root, "client-mod-legacy/src/lang");
const read = (p) => JSON.parse(fs.readFileSync(p, "utf8"));
const write = (p, o) => fs.writeFileSync(p, JSON.stringify(o, null, 2) + "\n");

// App texts as "page/key" -> text. The .ts files hold only plain data, so Node can load them with the import removed.
async function strings(file, name) {
  const code = fs.readFileSync(path.join(root, "src/i18n", file), "utf8").replace(/^import .*$/gm, "").replace(/^export type[\s\S]*$/m, "").replace(`const ${name}`, `;const ${name}`);
  const body = code.replace(/export ;/, "").replace(/: Strings =/, " =") + `\nexport { ${name} };`;
  const tmp = path.join(root, ".tmp", `i18n-${name}.ts`);
  fs.mkdirSync(path.dirname(tmp), { recursive: true });
  fs.writeFileSync(tmp, body);
  return flat((await import(`file://${tmp.replaceAll("\\", "/")}`))[name]);
}
function flat(o, prefix = "", out = {}) {
  for (const [k, v] of Object.entries(o)) typeof v === "string" ? (out[prefix + k] = v) : flat(v, `${prefix}${k}/`, out);
  return out;
}

const app = await strings("en.ts", "en");
const appTr = await strings("tr.ts", "trStrings");
const hud = read(path.join(HUD, "en_us.json"));
const legacyKeys = Object.keys(read(path.join(LEGACY, "en_us.json")));

// ------------------------------------------------------------ English variants: only the texts that differ
const our = [[/\b([Cc])olor/g, "$1olour"], [/\b([Ff])avorite/g, "$1avourite"], [/\b([Aa])rmor/g, "$1rmour"], [/\b([Cc])enter\b/g, "$1entre"], [/\bLicense\b/g, "Licence"], [/\b([Gg])ray\b/g, "$1rey"]];
const ise = [[/\b([Oo])ptimiz/g, "$1ptimis"], [/\b([Cc])ustomiz/g, "$1ustomis"], [/\b([Rr])ecogniz/g, "$1ecognis"]];
const variant = (src, rules) => Object.fromEntries(Object.entries(src).map(([k, v]) => [k, rules.reduce((t, [a, b]) => t.replace(a, b), v)]).filter(([k, v]) => v !== src[k]));
for (const [code, rules] of [["en-GB", [...our, ...ise]], ["en-AU", [...our, ...ise]], ["en-CA", our]]) {
  write(path.join(APP, `${code}.json`), variant(app, rules));
  write(path.join(HUD, `${code.toLowerCase().replace("-", "_")}.json`), variant(hud, rules));
}
fs.copyFileSync(path.join(HUD, "en_gb.json"), path.join(HUD, "en_nz.json"));

// ------------------------------------------------------------ the same language in other regions of the game's list
const REGIONS = { es_es: ["es_mx", "es_ar", "es_cl", "es_ec", "es_uy", "es_ve"], fr_fr: ["fr_ca"], de_de: ["de_at", "de_ch"], nl_nl: ["nl_be"], pt_br: ["pt_pt"] };
for (const [from, to] of Object.entries(REGIONS)) {
  const file = path.join(HUD, `${from}.json`);
  if (fs.existsSync(file)) for (const t of to) fs.copyFileSync(file, path.join(HUD, `${t}.json`));
}
// 1.8.9 and 1.12.2 know fewer texts; their own en_us and tr_tr are written by hand
for (const f of fs.readdirSync(HUD)) {
  if (f === "en_us.json" || f === "tr_tr.json") continue;
  const all = read(path.join(HUD, f));
  write(path.join(LEGACY, f), Object.fromEntries(legacyKeys.filter((k) => k in all).map((k) => [k, all[k]])));
}

// ------------------------------------------------------------ check
const marks = (s) => (s.match(/\{[a-z_]+\}|%(?:\d\$)?[sd]|%%|\u00a7.|\n|https?:\S+/gi) || []).sort().join("|");
let bad = 0;
function check(name, texts, source, partial) {
  const missing = partial ? [] : Object.keys(source).filter((k) => !texts[k]?.trim?.());
  const unknown = Object.keys(texts).filter((k) => !(k in source));
  const broken = Object.keys(texts).filter((k) => k in source && marks(texts[k]) !== marks(source[k]));
  if (process.argv[2] === "todo") missing.length && console.log(name, JSON.stringify(Object.fromEntries(missing.map((k) => [k, source[k]]))));
  else if (missing.length + unknown.length + broken.length) console.log(name, { missing: missing.length, unknown, broken });
  bad += unknown.length + broken.length + missing.length;
}
check("app tr", appTr, app);
const partial = (f) => /^en[-_]/.test(f);
for (const f of fs.readdirSync(APP)) check(`app ${f}`, read(path.join(APP, f)), app, partial(f));
for (const f of fs.readdirSync(HUD)) check(`hud ${f}`, read(path.join(HUD, f)), hud, partial(f));
const list = [...fs.readFileSync(path.join(root, "src/i18n/language.ts"), "utf8").matchAll(/code: "([\w-]+)"/g)].map((m) => m[1]);
const noFile = list.filter((c) => c !== "tr" && c !== "en" && !fs.existsSync(path.join(APP, `${c}.json`)));
if (noFile.length) console.log("in the list of language.ts but without a file:", noFile);
console.log(`${fs.readdirSync(APP).length + 2} app languages, ${fs.readdirSync(HUD).length} HUD files, ${bad + noFile.length} problems`);
process.exitCode = bad + noFile.length && process.argv[2] !== "todo" ? 1 : 0;
