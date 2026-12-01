"use client";

import { CATEGORIES, type PlaceCategory } from "@/lib/places";
import { Icon, categoryIcon } from "./icons";

type CategoryChipsProps = {
  active: PlaceCategory | null;
  /** The chip pressed again turns off (`null`). */
  onChange: (category: PlaceCategory | null) => void;
};

/** One category at a time: its places in the visible area show on the map. */
export function CategoryChips({ active, onChange }: CategoryChipsProps) {
  return (
    <div
      role="group"
      aria-label="Show places by category"
      className="pointer-events-auto -mx-4 flex gap-2 overflow-x-auto px-4 pb-1 [scrollbar-width:none]"
    >
      {CATEGORIES.map(({ value, label }) => {
        const pressed = active === value;
        return (
          <button
            key={value}
            type="button"
            aria-pressed={pressed}
            onClick={() => onChange(pressed ? null : value)}
            className={`flex h-9 shrink-0 items-center gap-1.5 rounded-full px-3.5 text-sm font-bold shadow-md shadow-black/30 transition-colors duration-150 ${
              pressed ? "bg-highlight text-background" : "bg-surface text-foreground hover:bg-raised"
            }`}
          >
            <Icon name={categoryIcon(value)} size={16} />
            {label}
          </button>
        );
      })}
    </div>
  );
}
