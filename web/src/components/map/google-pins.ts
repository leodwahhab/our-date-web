import type { MapFeature } from "@/lib/map/features";
import { badgeArtUrl, markerArtUrl } from "./marker-images";

/** Pins (the tall kinds) sit on their point; discs are centred on it. */
const PIN_KINDS = new Set(["jointVisited", "planned", "soloVisited"]);

/** From this zoom on, every pin shows its name (Google clusters the rest below it). */
export const LABEL_MIN_ZOOM = 14;

/**
 * The HTML for one of our pins on the Google map: the same artwork as the MapLibre markers, the
 * partner badge, and the place's name underneath. Built with DOM calls (names are user-visible
 * provider text: never parsed as HTML).
 */
export function pinElement(feature: MapFeature, selected: boolean): HTMLElement {
  const root = document.createElement("div");
  root.className = "od-pin";
  root.dataset.key = feature.key;
  root.dataset.selected = String(selected);
  root.dataset.anchor = PIN_KINDS.has(feature.kind) ? "bottom" : "center";

  const icon = document.createElement("div");
  icon.className = "od-pin-icon";
  const img = document.createElement("img");
  img.src = markerArtUrl(feature.kind, feature.category);
  img.alt = "";
  img.draggable = false;
  icon.append(img);

  if (feature.badge) {
    const badge = document.createElement("span");
    badge.className = "od-pin-badge";
    badge.dataset.badge = feature.badge;
    badge.style.backgroundImage = `url("${badgeArtUrl(feature.badge)}")`;
    badge.textContent = feature.badgeText ?? "";
    icon.append(badge);
  }
  root.append(icon);

  const label = document.createElement("span");
  label.className = "od-pin-label";
  label.textContent = feature.name;
  root.append(label);
  return root;
}

/** The cluster bubble: how many places it holds. */
export function clusterElement(count: number): HTMLElement {
  const root = document.createElement("div");
  root.className = "od-cluster";
  root.dataset.size = count >= 50 ? "l" : count >= 10 ? "m" : "s";
  root.textContent = count >= 1000 ? `${Math.floor(count / 1000)}k` : String(count);
  return root;
}
