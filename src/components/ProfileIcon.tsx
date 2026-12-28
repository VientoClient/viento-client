import { Axe, Castle, Crown, Flame, Gem, Heart, Pickaxe, Rocket, Shield, Skull, Swords, TreePine, Users, Zap } from "lucide-react";

/** Pictures a profile can have (saved by name in profiles.json). */
export const profileIcons = {
  swords: Swords,
  pickaxe: Pickaxe,
  axe: Axe,
  shield: Shield,
  castle: Castle,
  tree: TreePine,
  gem: Gem,
  crown: Crown,
  flame: Flame,
  zap: Zap,
  rocket: Rocket,
  skull: Skull,
  users: Users,
  heart: Heart,
};

export function ProfileIcon({ name, color, icon, size = 48 }: { name: string; color: string; icon?: string | null; size?: number }) {
  const Icon = icon && Object.prototype.hasOwnProperty.call(profileIcons, icon) ? profileIcons[icon as keyof typeof profileIcons] : undefined;
  return (
    <div
      className="shrink-0 grid place-items-center font-bold bg-panel-2"
      style={{
        width: size,
        height: size,
        borderRadius: size * 0.26,
        color,
        fontSize: size * 0.42,
        backgroundImage: `linear-gradient(145deg, ${color}38, ${color}12)`,
        boxShadow: `inset 0 0 0 1px ${color}55`,
      }}
    >
      {Icon ? <Icon size={size * 0.48} /> : (Array.from(name.trim())[0]?.toLocaleUpperCase(document.documentElement.lang || "tr") ?? "?")}
    </div>
  );
}
