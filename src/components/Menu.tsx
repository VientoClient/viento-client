import { MoreHorizontal, type LucideIcon } from "lucide-react";
import { useEffect, useRef, useState, type ReactNode } from "react";

/** Button with a small list of actions; "up" opens it above the button. */
export function Menu({
  items,
  button,
  up,
  label,
}: {
  items: { icon: LucideIcon; label: string; run: () => void; danger?: boolean; disabled?: boolean; title?: string }[];
  button?: ReactNode;
  up?: boolean;
  label?: string;
}) {
  const [open, setOpen] = useState(false);
  const ref = useRef<HTMLDivElement>(null);
  const trigger = useRef<HTMLButtonElement>(null);
  useEffect(() => {
    if (!open) return;
    const close = (e: MouseEvent) => {
      if (ref.current && !ref.current.contains(e.target as Node)) setOpen(false);
    };
    const esc = (e: KeyboardEvent) => {
      if (e.key !== "Escape") return;
      setOpen(false);
      trigger.current?.focus();
    };
    document.addEventListener("mousedown", close);
    document.addEventListener("keydown", esc);
    return () => {
      document.removeEventListener("mousedown", close);
      document.removeEventListener("keydown", esc);
    };
  }, [open]);
  return (
    <div className="relative" ref={ref} onBlur={(e) => e.relatedTarget && !e.currentTarget.contains(e.relatedTarget) && setOpen(false)}>
      <button ref={trigger} onClick={() => setOpen((o) => !o)} aria-haspopup="menu" aria-label={label} title={label} aria-expanded={open} className={button ? "" : "text-muted hover:text-text p-1"}>
        {button ?? <MoreHorizontal size={18} />}
      </button>
      {open && (
        <div role="menu" className={`absolute z-20 w-56 ${up ? "left-0 bottom-full mb-2" : "right-0 top-full mt-1"} rounded-xl bg-panel-2 border border-line p-1 shadow-xl`}>
          {items.map((it) => (
            <button
              key={it.label}
              role="menuitem"
              title={it.title}
              disabled={it.disabled}
              onClick={() => {
                setOpen(false);
                it.run();
              }}
              className={`w-full flex items-center gap-2 px-3 py-2 rounded-lg text-sm text-left hover:bg-panel disabled:opacity-50 ${
                it.danger ? "text-red-300" : "text-text"
              }`}
            >
              <it.icon size={15} /> {it.label}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
