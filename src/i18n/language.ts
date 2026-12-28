// Languages of the app. tr and en are written by hand (tr.ts, en.ts); the others are flat JSON files in
// langs/ ("page/key": "text"), made and checked with tools/i18n. A missing text falls back to English.

export interface Language {
  code: string;
  /** in its own language */
  name: string;
}

export const LANGUAGES: Language[] = [
  { code: "tr", name: "Türkçe" },
  { code: "en", name: "English (US)" },
  { code: "en-GB", name: "English (UK)" },
  { code: "en-AU", name: "English (Australia)" },
  { code: "en-CA", name: "English (Canada)" },
  { code: "en-PT", name: "Pirate Speak" },
  { code: "az", name: "Azərbaycanca" },
  { code: "id", name: "Bahasa Indonesia" },
  { code: "de", name: "Deutsch" },
  { code: "es", name: "Español" },
  { code: "fr", name: "Français" },
  { code: "it", name: "Italiano" },
  { code: "nl", name: "Nederlands" },
  { code: "uz", name: "Oʻzbekcha" },
  { code: "pl", name: "Polski" },
  { code: "pt-BR", name: "Português (Brasil)" },
  { code: "tk", name: "Türkmençe" },
  { code: "el", name: "Ελληνικά" },
  { code: "bg", name: "Български" },
  { code: "kk", name: "Қазақша" },
  { code: "ky", name: "Кыргызча" },
  { code: "ru", name: "Русский" },
  { code: "tt", name: "Татарча" },
  { code: "uk", name: "Українська" },
  { code: "ar", name: "العربية" },
  { code: "hi", name: "हिन्दी" },
  { code: "ja", name: "日本語" },
  { code: "ko", name: "한국어" },
  { code: "zh-CN", name: "简体中文" },
];

const KEY = "viento.lang";

/** The language for a list of wishes ("de-AT", "en-US"...), or null. Exact code first, then the language alone. */
export function match(wishes: readonly string[]): string | null {
  for (const w of wishes) {
    const exact = LANGUAGES.find((l) => l.code.toLowerCase() === w.toLowerCase());
    if (exact) return exact.code;
    const base = w.toLowerCase().split("-")[0];
    const same = LANGUAGES.find((l) => l.code.toLowerCase().split("-")[0] === base);
    if (same) return same.code;
  }
  return null;
}

function pick(): string {
  try {
    const saved = localStorage.getItem(KEY);
    if (saved && LANGUAGES.some((l) => l.code === saved)) return saved;
  } catch {
    /* no storage: use the system language */
  }
  return (typeof navigator !== "undefined" && match(navigator.languages?.length ? navigator.languages : [navigator.language ?? ""])) || "en";
}

/** Chosen in Settings, else the language of Windows. */
export const language: string = pick();

/** For dates and letter case. */
export const locale: string = language === "en" ? "en-US" : language === "en-PT" ? "en-GB" : language;

export function setLanguage(code: string) {
  try {
    localStorage.setItem(KEY, code);
  } catch {
    /* ignore */
  }
  window.location.reload();
}
