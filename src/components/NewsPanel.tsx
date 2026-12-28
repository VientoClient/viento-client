import { invoke } from "@tauri-apps/api/core";
import { openUrl } from "@tauri-apps/plugin-opener";
import { ExternalLink, Megaphone, MessageCircle } from "lucide-react";
import { useEffect, useState } from "react";
import { DISCORD_INVITE } from "../config";
import { tr } from "../i18n/tr";
import { isTauri } from "../lib/accounts";

interface NewsItem {
  id: string;
  date: string;
  title: Record<string, string>;
  body: Record<string, string>;
  url?: string | null;
}

function lang(): "tr" | "en" {
  try {
    return localStorage.getItem("viento.lang") === "en" ? "en" : "tr";
  } catch {
    return "tr";
  }
}

/** Right column of Home: news from the repository (hidden when offline) and the Discord button. */
export function NewsPanel() {
  const [items, setItems] = useState<NewsItem[]>([]);
  const l = lang();

  useEffect(() => {
    if (!isTauri()) return;
    invoke<NewsItem[]>("get_news").then(setItems).catch(() => setItems([]));
  }, []);

  const day = (d: string) => {
    const t = new Date(`${d}T00:00:00`);
    return Number.isNaN(t.getTime()) ? d : t.toLocaleDateString(l, { day: "numeric", month: "long" });
  };

  return (
    <>
      {items.length > 0 && (
        <section className="grow rounded-2xl bg-panel border border-line p-4">
          <h2 className="text-sm font-semibold flex items-center gap-2">
            <Megaphone size={15} /> {tr.news.title}
          </h2>
          <div className="divide-y divide-line">
            {items.slice(0, 3).map((n) => (
              <article key={n.id} className="py-3 last:pb-0">
                <div className="text-[11px] text-muted">{day(n.date)}</div>
                <div className="font-semibold text-sm mt-0.5">{n.title[l] ?? n.title.tr}</div>
                <p className="text-xs text-muted mt-1 leading-relaxed line-clamp-4">{n.body[l] ?? n.body.tr}</p>
                {n.url && (
                  <button onClick={() => openUrl(n.url!)} className="mt-1.5 text-xs text-accent flex items-center gap-1 hover:underline">
                    {tr.news.more} <ExternalLink size={12} />
                  </button>
                )}
              </article>
            ))}
          </div>
        </section>
      )}
      {DISCORD_INVITE && (
        <button
          onClick={() => openUrl(DISCORD_INVITE)}
          className="shrink-0 h-11 rounded-xl bg-[#5865F2]/20 text-[#aab3ff] text-[13px] font-semibold flex items-center justify-center gap-2 hover:bg-[#5865F2]/30"
        >
          <MessageCircle size={16} /> {tr.news.discord}
        </button>
      )}
    </>
  );
}
