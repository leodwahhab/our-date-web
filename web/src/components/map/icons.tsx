import type { PlaceCategory } from "@/lib/places";

/**
 * Line icons on a 24x24 grid (stroke 2, round caps). Shared by the React UI and the map marker
 * images (`marker-images.ts` draws the same paths on a canvas).
 */
export const ICON_PATHS = {
  heart: "M12 20s-7-4.35-7-10a4 4 0 0 1 7-2.65A4 4 0 0 1 19 10c0 5.65-7 10-7 10z",
  bookmark: "M7 4h10a1 1 0 0 1 1 1v15l-6-4-6 4V5a1 1 0 0 1 1-1z",
  pin: "M12 21s-6.5-6.2-6.5-11.5a6.5 6.5 0 0 1 13 0C18.5 14.8 12 21 12 21z",
  calendar: "M5 7h14v12H5zM5 11h14M9 4v4M15 4v4",
  check: "M8 12l3 3 5-6",
  restaurant: "M7 3v8M5 3v5a2 2 0 0 0 4 0V3M7 11v10M17 3c-1.7 1-3 3.5-3 6.5V13h3v8",
  bar: "M5 4h14l-7 8zM12 12v8M8 20h8",
  cafe: "M5 9h11v5a5 5 0 0 1-5 5h-1a5 5 0 0 1-5-5zM16 11h1.5a2 2 0 0 1 0 4H16M8 3v3M11 3v3M14 3v3",
  club: "M9 18V6l10-2v12M9 18a3 3 0 1 1-6 0 3 3 0 0 1 6 0zM19 16a3 3 0 1 1-6 0 3 3 0 0 1 6 0z",
  park: "M12 21v-5M12 3l-6 8h3l-3 5h12l-3-5h3z",
  theater: "M4 4h16v7a8 8 0 0 1-16 0zM8 9h.01M16 9h.01M9 14c1.8 1.3 4.2 1.3 6 0",
  cinema: "M4 5h16v14H4zM8 5v14M16 5v14M4 9h4M4 15h4M16 9h4M16 15h4",
  museum: "M3 9l9-5 9 5M5 10v8M9.5 10v8M14.5 10v8M19 10v8M3 20h18",
  place: "M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6z",
  search: "M11 18a7 7 0 1 1 0-14 7 7 0 0 1 0 14zM20 20l-4-4",
  layers: "M12 3l9 5-9 5-9-5zM3 13l9 5 9-5",
  close: "M6 6l12 12M18 6L6 18",
  star: "M12 3.5l2.6 5.3 5.9.9-4.25 4.1 1 5.85L12 16.9l-5.25 2.75 1-5.85L3.5 9.7l5.9-.9z",
  pencil: "M4 20h4L19 9l-4-4L4 16zM13.5 6.5l4 4",
  trash: "M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13",
  footprints: "M8 4c1.7 0 2.5 2 2.5 4.5S9.5 13 8 13s-2.5-2-2.5-4.5S6.3 4 8 4zM6 16h4M16 9c1.7 0 2.5 2 2.5 4.5S17.5 18 16 18s-2.5-2-2.5-4.5S14.3 9 16 9zM14 21h4",
} as const;

export type IconName = keyof typeof ICON_PATHS;

const CATEGORY_ICONS: Record<PlaceCategory, IconName> = {
  RESTAURANT: "restaurant",
  BAR: "bar",
  CAFE: "cafe",
  CLUB: "club",
  PARK: "park",
  THEATER: "theater",
  CINEMA: "cinema",
  MUSEUM: "museum",
  OTHER: "place",
};

export function categoryIcon(category: PlaceCategory): IconName {
  return CATEGORY_ICONS[category];
}

type IconProps = {
  name: IconName;
  size?: number;
  /** Fill the shape too (e.g. an active heart). */
  filled?: boolean;
  className?: string;
};

/** Decorative icon (hidden from assistive tech: label the button or text next to it). */
export function Icon({ name, size = 20, filled = false, className }: IconProps) {
  return (
    <svg
      viewBox="0 0 24 24"
      width={size}
      height={size}
      fill={filled ? "currentColor" : "none"}
      stroke="currentColor"
      strokeWidth={2}
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
      focusable="false"
      className={className}
    >
      <path d={ICON_PATHS[name]} />
    </svg>
  );
}
