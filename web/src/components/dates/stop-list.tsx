"use client";

import { useEffect, useRef, useState } from "react";
import { Icon, categoryIcon } from "@/components/map/icons";
import { moveItem, type StopDraft } from "@/lib/dates";
import { categoryName } from "@/lib/places";

type StopListProps = {
  stops: StopDraft[];
  onChange: (stops: StopDraft[]) => void;
  disabled?: boolean;
};

/** Gap between rows (`gap-2`), added to a row's height when dragging. */
const ROW_GAP = 8;
/** Used when the row can't be measured (e.g. no layout). */
const FALLBACK_ROW = 64;

type Drag = { index: number; startY: number; rowHeight: number; pointerId: number };

/**
 * The ordered stops of a date. Reorder by dragging the handle (mouse or touch), with the arrow keys
 * on the handle, or with the Move up / Move down buttons. Each move is announced.
 */
export function StopList({ stops, onChange, disabled }: StopListProps) {
  const [drag, setDrag] = useState<Drag | null>(null);
  const [dy, setDy] = useState(0);
  const [announcement, setAnnouncement] = useState("");
  const rows = useRef(new Map<string, HTMLLIElement>());
  const refocus = useRef<{ key: string; control: "up" | "down" | "handle" } | null>(null);

  useEffect(() => {
    const target = refocus.current;
    if (!target) return;
    refocus.current = null;
    const row = rows.current.get(target.key);
    const button =
      row?.querySelector<HTMLButtonElement>(`[data-control="${target.control}"]:not(:disabled)`) ??
      row?.querySelector<HTMLButtonElement>('[data-control="handle"]');
    button?.focus();
  }, [stops]);

  function move(from: number, to: number, control: "up" | "down" | "handle") {
    if (to < 0 || to >= stops.length || from === to) return;
    const stop = stops[from];
    refocus.current = { key: stop.key, control };
    setAnnouncement(`${stop.place.name} is now stop ${to + 1} of ${stops.length}.`);
    onChange(moveItem(stops, from, to));
  }

  function remove(index: number) {
    const stop = stops[index];
    setAnnouncement(`Removed ${stop.place.name}.`);
    onChange(stops.filter((_, i) => i !== index));
  }

  const target = drag
    ? Math.max(0, Math.min(stops.length - 1, drag.index + Math.round(dy / drag.rowHeight)))
    : null;

  function endDrag() {
    if (drag && target !== null && target !== drag.index) move(drag.index, target, "handle");
    setDrag(null);
    setDy(0);
  }

  if (stops.length === 0) return null;

  return (
    <>
      <ol aria-label="Stops, in order" className="flex flex-col gap-2">
        {stops.map((stop, index) => {
          const dragging = drag?.index === index;
          // Rows between the dragged one and its target shift to make room.
          const shift =
            drag && !dragging && target !== null
              ? index > drag.index && index <= target
                ? -drag.rowHeight
                : index < drag.index && index >= target
                  ? drag.rowHeight
                  : 0
              : 0;
          const name = stop.place.name;
          return (
            <li
              key={stop.key}
              ref={(el) => {
                if (el) rows.current.set(stop.key, el);
                else rows.current.delete(stop.key);
              }}
              style={{ transform: `translateY(${dragging ? dy : shift}px)` }}
              className={`flex items-center gap-2 rounded-2xl bg-raised px-2 py-2 ${
                dragging
                  ? "relative z-10 shadow-lg shadow-black/40"
                  : drag
                    ? "transition-transform duration-150 ease-out"
                    : ""
              }`}
            >
              <button
                type="button"
                data-control="handle"
                disabled={disabled}
                aria-label={`Reorder ${name}, stop ${index + 1} of ${stops.length}. Drag, or use the up and down arrow keys.`}
                onPointerDown={(e) => {
                  if (disabled) return;
                  const row = e.currentTarget.closest("li");
                  const height = row?.offsetHeight ? row.offsetHeight + ROW_GAP : FALLBACK_ROW;
                  e.currentTarget.setPointerCapture?.(e.pointerId);
                  setDrag({ index, startY: e.clientY, rowHeight: height, pointerId: e.pointerId });
                  setDy(0);
                }}
                onPointerMove={(e) => {
                  if (drag && drag.pointerId === e.pointerId) setDy(e.clientY - drag.startY);
                }}
                onPointerUp={endDrag}
                onPointerCancel={() => {
                  setDrag(null);
                  setDy(0);
                }}
                onKeyDown={(e) => {
                  if (e.key === "ArrowUp") {
                    e.preventDefault();
                    move(index, index - 1, "handle");
                  } else if (e.key === "ArrowDown") {
                    e.preventDefault();
                    move(index, index + 1, "handle");
                  }
                }}
                className="flex h-11 w-8 shrink-0 cursor-grab touch-none items-center justify-center rounded-xl text-muted hover:bg-surface active:cursor-grabbing disabled:cursor-default"
              >
                <svg viewBox="0 0 24 24" width={18} height={18} fill="currentColor" aria-hidden="true">
                  {[6, 12, 18].map((y) => (
                    <g key={y}>
                      <circle cx="9" cy={y} r="1.6" />
                      <circle cx="15" cy={y} r="1.6" />
                    </g>
                  ))}
                </svg>
              </button>
              <span
                aria-hidden="true"
                className="flex h-7 w-7 shrink-0 items-center justify-center rounded-full bg-brand text-sm font-extrabold text-background"
              >
                {index + 1}
              </span>
              <span className="min-w-0 flex-1">
                <span className="block truncate font-bold">{name}</span>
                <span className="flex items-center gap-1 text-xs text-muted">
                  <Icon name={categoryIcon(stop.place.category)} size={12} />
                  {categoryName(stop.place.category)}
                </span>
              </span>
              <span className="flex shrink-0 items-center">
                <IconButton
                  control="up"
                  label={`Move ${name} up`}
                  disabled={disabled || index === 0}
                  onClick={() => move(index, index - 1, "up")}
                  path="M6 15l6-6 6 6"
                />
                <IconButton
                  control="down"
                  label={`Move ${name} down`}
                  disabled={disabled || index === stops.length - 1}
                  onClick={() => move(index, index + 1, "down")}
                  path="M6 9l6 6 6-6"
                />
                <IconButton
                  control="remove"
                  label={`Remove ${name}`}
                  disabled={disabled}
                  onClick={() => remove(index)}
                  path="M6 6l12 12M18 6L6 18"
                />
              </span>
            </li>
          );
        })}
      </ol>
      <p aria-live="polite" className="sr-only">
        {announcement}
      </p>
    </>
  );
}

function IconButton({
  control,
  label,
  disabled,
  onClick,
  path,
}: {
  control: string;
  label: string;
  disabled?: boolean;
  onClick: () => void;
  path: string;
}) {
  return (
    <button
      type="button"
      data-control={control}
      aria-label={label}
      disabled={disabled}
      onClick={onClick}
      className="flex h-11 w-9 items-center justify-center rounded-xl text-muted enabled:hover:bg-surface enabled:hover:text-foreground disabled:opacity-30"
    >
      <svg
        viewBox="0 0 24 24"
        width={18}
        height={18}
        fill="none"
        stroke="currentColor"
        strokeWidth={2}
        strokeLinecap="round"
        strokeLinejoin="round"
        aria-hidden="true"
      >
        <path d={path} />
      </svg>
    </button>
  );
}
